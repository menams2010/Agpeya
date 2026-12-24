package com.mina.agpeya.data

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Entity(tableName = "catalogues")
data class StoredCatalogue(
    @PrimaryKey val design: String,
    val version: Long,
    val json: String,
)

@Dao
interface StoredCatalogueDao {
    @Query("SELECT * FROM catalogues")
    suspend fun all(): List<StoredCatalogue>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(catalogue: StoredCatalogue)

    @Query("DELETE FROM catalogues WHERE design = :design")
    suspend fun remove(design: String)
}

/** Kept apart from the prayer database, which a content update replaces as a whole file. */
@Database(entities = [StoredCatalogue::class], version = 1, exportSchema = false)
abstract class ColourCatalogueDatabase : RoomDatabase() {
    abstract fun catalogues(): StoredCatalogueDao

    companion object {
        @Volatile
        private var instance: ColourCatalogueDatabase? = null

        fun get(context: Context): ColourCatalogueDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, ColourCatalogueDatabase::class.java, "colour_catalogues.db",
            ).fallbackToDestructiveMigration(dropAllTables = true).build().also { instance = it }
        }
    }
}

/**
 * Keeps each design's colour catalogue current while downloading as little as possible.
 *
 * The app ships every catalogue. Remote Config [REMOTE_CONFIG_KEY] lists only designs whose
 * catalogue changed since, as `{"DESIGN": version}` (about 15 bytes per design). A design's
 * catalogue (about 600 bytes compressed) is downloaded only when it is newer than the one the
 * app has and that design is in use or its Colours page is open. A failed download waits for
 * the next app start, a rejected version is never downloaded again, and a daily cap bounds reads.
 */
object ColourCatalogueSync {
    const val REMOTE_CONFIG_KEY = "colour_catalogue_versions"
    private const val ASSET = "colour_catalogues.json"
    private const val COLLECTION = "colour_catalogues"
    private const val PREFERENCES = "colour_catalogues"
    private const val DAILY_LIMIT = 20
    private const val MAX_RESPONSE_BYTES = 64 * 1024
    private const val TAG = "ColourCatalogueSync"
    private val DESIGN = Regex("[A-Z0-9_]{1,40}")

    private val loadLock = Mutex()
    private val refreshLock = Mutex()
    private val attempted = mutableSetOf<String>()

    @Volatile
    private var loaded = false

    /** Changes whenever a catalogue is replaced, so open screens can show the new palettes. */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    /** Installs the bundled catalogues, then any newer downloaded ones. Safe to call repeatedly. */
    suspend fun load(context: Context) {
        if (loaded) return
        loadLock.withLock {
            if (loaded) return
            withContext(Dispatchers.IO) {
                val bundled = runCatching {
                    context.assets.open(ASSET).bufferedReader().use { ColourCatalogues.parseBundle(it.readText()) }
                }.onFailure { Log.e(TAG, "Unable to read bundled colour catalogues", it) }.getOrDefault(emptyMap())
                val stored = runCatching { ColourCatalogueDatabase.get(context).catalogues().all() }
                    .getOrDefault(emptyList())
                val merged = bundled.toMutableMap()
                stored.forEach { row ->
                    val catalogue = runCatching { ColourCatalogues.parseCatalogue(row.json) }.getOrNull()
                    if (catalogue != null && catalogue.version > (merged[row.design]?.version ?: 0L)) {
                        merged[row.design] = catalogue
                    }
                }
                ColourCatalogues.install(merged)
            }
            loaded = true
            _revision.value++
        }
    }

    /** Versions published after this app was built; empty when nothing changed or offline. */
    fun publishedVersions(context: Context): Map<String, Long> = parseVersions(
        AgpeyaRemoteConfig.string(context, REMOTE_CONFIG_KEY),
    )

    internal fun parseVersions(json: String?): Map<String, Long> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(json)
            root.keys().asSequence().filter(DESIGN::matches)
                .mapNotNull { key -> root.optLong(key, 0L).takeIf { it > 0L }?.let { key to it } }
                .toMap()
        }.getOrDefault(emptyMap())
    }

    /** Downloads [design]'s catalogue when a newer one is published; returns true when it changed. */
    suspend fun refresh(context: Context, design: String): Boolean {
        load(context)
        val available = publishedVersions(context)[design] ?: return false
        return refreshLock.withLock {
            if (available <= ColourCatalogues.version(design) || design in attempted) return@withLock false
            val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            if (preferences.getLong("rejected_$design", 0L) == available) return@withLock false
            if (!takeDailyRead(preferences)) return@withLock false
            attempted += design
            val config = AgpeyaFirebase.config(context) ?: return@withLock false
            val json = try {
                download(config, design)
            } catch (error: CancellationException) {
                attempted -= design
                throw error
            } catch (error: IOException) {
                Log.w(TAG, "Unable to download the $design colour catalogue", error)
                return@withLock false
            }
            val catalogue = try {
                parseDocument(json).also {
                    require(it.version >= available) { "The published catalogue is older than announced" }
                }
            } catch (error: Exception) {
                Log.e(TAG, "Rejected the $design colour catalogue $available", error)
                preferences.edit { putLong("rejected_$design", available) }
                return@withLock false
            }
            withContext(Dispatchers.IO) {
                ColourCatalogueDatabase.get(context).catalogues().put(
                    StoredCatalogue(design, catalogue.version, catalogueJson(json)),
                )
            }
            ColourCatalogues.update(design, catalogue)
            _revision.value++
            true
        }
    }

    private fun takeDailyRead(preferences: android.content.SharedPreferences): Boolean {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
        val count = if (preferences.getString("day", null) == today) preferences.getInt("reads", 0) else 0
        if (count >= DAILY_LIMIT) return false
        preferences.edit { putString("day", today).putInt("reads", count + 1) }
        return true
    }

    /** The Firestore document keeps the catalogue as one string field, `json`. */
    internal fun parseDocument(document: String): ColourCatalogue =
        ColourCatalogues.parseCatalogue(catalogueJson(document))

    private fun catalogueJson(document: String): String =
        JSONObject(document).getJSONObject("fields").getJSONObject("json").getString("stringValue")

    private suspend fun download(config: FirebaseClientConfig, design: String): String = withContext(Dispatchers.IO) {
        val project = URLEncoder.encode(config.projectId, "UTF-8")
        val key = URLEncoder.encode(config.apiKey, "UTF-8")
        val url = URL(
            "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents/" +
                "$COLLECTION/$design?key=$key",
        )
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Accept-Encoding", "gzip")
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("Colour catalogue download failed (HTTP $status)")
            val stream = if (connection.contentEncoding.equals("gzip", ignoreCase = true)) {
                java.util.zip.GZIPInputStream(connection.inputStream)
            } else connection.inputStream
            stream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > MAX_RESPONSE_BYTES) throw IOException("Colour catalogue is too large")
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }
        } finally {
            connection.disconnect()
        }
    }
}
