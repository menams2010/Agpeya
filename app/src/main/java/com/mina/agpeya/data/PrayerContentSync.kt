package com.mina.agpeya.data

import com.mina.agpeya.withDownloadedPalette
import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
import androidx.core.content.edit
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.Calendar
import java.util.UUID
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Keeps the bundled prayer database up to date without an app release.
 *
 * Remote Config holds the latest published content version (free and unlimited); the
 * database itself is downloaded from one Firestore document only when that version is newer.
 * A verified download is staged and swapped in before Room opens on the next app start.
 */
object PrayerContentSync {
    const val BUNDLED_CONTENT_VERSION = 1L
    const val CONTENT_VERSION_KEY = "content_version"
    const val COLLECTION = "prayer_content"
    const val PENDING_FILE = "agpeya-pending.db"
    private const val DOWNLOAD_FILE = "agpeya-download.db"
    private const val WORK_NAME = "prayer-content-sync"
    private const val MANUAL_WORK_NAME = "prayer-content-sync-manual"
    private const val TAG = "PrayerContentSync"
    internal const val PREFERENCES = "prayer_content_sync"
    internal const val LAST_CHECK_AT = "last_check_at"
    private const val LAST_MANUAL_DAY = "last_manual_day"

    /** Worker output: [RESULT_UP_TO_DATE], [RESULT_UPDATED] or [RESULT_FAILED]. */
    const val RESULT_KEY = "result"
    const val RESULT_UP_TO_DATE = "up_to_date"
    const val RESULT_UPDATED = "updated"
    const val RESULT_FAILED = "failed"

    val remoteConfigKey: String get() = "prayer_content_v$PRAYER_DATABASE_VERSION"
    val documentId: String get() = "v$PRAYER_DATABASE_VERSION"

    fun schedule(context: Context) {
        if (AgpeyaFirebase.config(context) == null) return
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<PrayerContentSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build(),
        )
    }

    /** What the settings screen shows about the installed prayer texts. */
    data class Status(
        val lastCheckAt: Long?,
        val installedVersion: Long,
        val pendingVersion: Long?,
        val canSyncToday: Boolean,
        val available: Boolean,
    )

    suspend fun status(context: Context): Status = withContext(Dispatchers.IO) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        Status(
            lastCheckAt = preferences.getLong(LAST_CHECK_AT, 0L).takeIf { it > 0L },
            installedVersion = PrayerDatabase.get(context).prayerDao().getContentVersion()?.toLongOrNull()
                ?: BUNDLED_CONTENT_VERSION,
            pendingVersion = pendingVersion(context),
            canSyncToday = preferences.getInt(LAST_MANUAL_DAY, 0) != today(),
            available = AgpeyaFirebase.config(context) != null,
        )
    }

    /** Checks for new prayer texts now; allowed once per calendar day. Returns the work id, or null. */
    fun syncNow(context: Context): UUID? {
        if (AgpeyaFirebase.config(context) == null) return null
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getInt(LAST_MANUAL_DAY, 0) == today()) return null
        preferences.edit { putInt(LAST_MANUAL_DAY, today()) }
        val request = OneTimeWorkRequestBuilder<PrayerContentSyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(MANUAL_WORK_NAME, ExistingWorkPolicy.KEEP, request)
        return request.id
    }

    private fun today(): Int = Calendar.getInstance().let { it.get(Calendar.YEAR) * 1000 + it.get(Calendar.DAY_OF_YEAR) }

    /** Must run before Room opens [PRAYER_DATABASE_NAME]. */
    fun applyPending(context: Context) {
        val pending = context.getDatabasePath(PENDING_FILE)
        if (!pending.isFile) return
        val target = context.getDatabasePath(PRAYER_DATABASE_NAME)
        val pendingVersion = readContentVersion(pending)
        val installedVersion = if (target.isFile) readContentVersion(target) else null
        if (pendingVersion == null || (installedVersion != null && pendingVersion <= installedVersion)) {
            deleteDatabaseFile(pending)
            return
        }
        listOf("-wal", "-shm", "-journal").forEach { File(target.path + it).delete() }
        if (!pending.renameTo(target)) {
            Log.w(TAG, "Unable to install downloaded prayer content")
            deleteDatabaseFile(pending)
        }
    }

    fun pendingVersion(context: Context): Long? =
        context.getDatabasePath(PENDING_FILE).takeIf(File::isFile)?.let(::readContentVersion)

    fun readContentVersion(file: File): Long? = runCatching {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT value FROM translation_metadata WHERE `key` = ?", arrayOf(CONTENT_VERSION_KEY))
                .use { if (it.moveToFirst()) it.getString(0).toLong() else BUNDLED_CONTENT_VERSION }
        }
    }.getOrNull()

    /** Verifies [database] completely, then stages it for the next app start. */
    suspend fun stage(context: Context, database: ByteArray, expectedVersion: Long) = withContext(Dispatchers.IO) {
        val download = context.getDatabasePath(DOWNLOAD_FILE)
        deleteDatabaseFile(download)
        download.parentFile?.mkdirs()
        try {
            download.writeBytes(database)
            SQLiteDatabase.openDatabase(download.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                db.rawQuery("PRAGMA integrity_check", null).use {
                    require(it.moveToFirst() && it.getString(0) == "ok") { "Prayer content is corrupt" }
                }
                require(db.version == PRAYER_DATABASE_VERSION) { "Prayer content schema ${db.version} is unsupported" }
            }
            require(readContentVersion(download) == expectedVersion) { "Prayer content version mismatch" }
            val room = Room.databaseBuilder(context.applicationContext, PrayerDatabase::class.java, download.absolutePath)
                .setJournalMode(RoomDatabase.JournalMode.TRUNCATE)
                .build()
            try {
                val dao = room.prayerDao()
                val groups = dao.getPrayerGroups()
                require(groups.isNotEmpty()) { "Prayer content has no prayers" }
                val canonical = groups.associateWith { group ->
                    dao.getSections(group).also { require(it.isNotEmpty()) { "Prayer $group is empty" } }
                }
                PrayerTranslationPack.fromDatabase(
                    dao.getEnglishTexts(), dao.getEnglishTitles(), dao.getTranslationMetadata(), canonical,
                )
            } finally {
                room.close()
            }
            val pending = context.getDatabasePath(PENDING_FILE)
            deleteDatabaseFile(pending)
            if (!download.renameTo(pending)) throw IOException("Unable to stage prayer content")
        } finally {
            deleteDatabaseFile(download)
        }
    }

    internal suspend fun downloadDocument(config: FirebaseClientConfig): String = withContext(Dispatchers.IO) {
        val project = URLEncoder.encode(config.projectId, "UTF-8")
        val key = URLEncoder.encode(config.apiKey, "UTF-8")
        val url = URL(
            "https://firestore.googleapis.com/v1/projects/$project/databases/(default)/documents/" +
                "$COLLECTION/$documentId?key=$key",
        )
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.setRequestProperty("Accept", "application/json")
            val status = connection.responseCode
            if (status !in 200..299) throw IOException("Prayer content download failed (HTTP $status)")
            connection.inputStream.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    if (output.size() + count > PrayerContentPackage.MAX_RESPONSE_BYTES) {
                        throw IOException("Prayer content response is too large")
                    }
                    output.write(buffer, 0, count)
                }
                output.toString(Charsets.UTF_8.name())
            }
        } finally {
            connection.disconnect()
        }
    }

    internal fun decodeBase64(value: String): ByteArray = Base64.decode(value, Base64.DEFAULT)

    private fun deleteDatabaseFile(file: File) {
        listOf("", "-wal", "-shm", "-journal").forEach { File(file.path + it).delete() }
    }
}

@Keep
class PrayerContentSyncWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val config = AgpeyaFirebase.config(context) ?: return Result.success(workDataOf(PrayerContentSync.RESULT_KEY to PrayerContentSync.RESULT_FAILED))
        val preferences = context.getSharedPreferences(PrayerContentSync.PREFERENCES, Context.MODE_PRIVATE)

        // This is the app's only Remote Config fetch; event settings read the values it activates.
        val remoteConfig = try {
            AgpeyaRemoteConfig.fetch(context) ?: return Result.success(workDataOf(PrayerContentSync.RESULT_KEY to PrayerContentSync.RESULT_FAILED))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Unable to check prayer content version", error)
            return retryOrGiveUp()
        }
        refreshCurrentDesignColours(context)
        if (!AgpeyaRemoteConfig.boolean(context, AgpeyaRemoteConfig.CONTENT_SYNC_ENABLED, true)) {
            return Result.success(workDataOf(PrayerContentSync.RESULT_KEY to PrayerContentSync.RESULT_FAILED))
        }
        val available = remoteConfig.getLong(PrayerContentSync.remoteConfigKey)
        val installed = PrayerDatabase.get(context).prayerDao().getContentVersion()?.toLongOrNull()
            ?: PrayerContentSync.BUNDLED_CONTENT_VERSION
        val current = maxOf(installed, PrayerContentSync.pendingVersion(context) ?: 0L)
        if (available <= current || available == preferences.getLong(REJECTED_VERSION, 0L)) {
            return checked(preferences, PrayerContentSync.RESULT_UP_TO_DATE)
        }

        val document = try {
            PrayerContentSync.downloadDocument(config)
        } catch (error: IOException) {
            Log.w(TAG, "Unable to download prayer content", error)
            return retryOrGiveUp()
        }
        val database = try {
            val content = PrayerContentPackage.parseDocument(document, PrayerContentSync::decodeBase64)
            require(content.schema == PRAYER_DATABASE_VERSION) { "Prayer content schema mismatch" }
            require(content.version > current) { "Prayer content is not newer than installed content" }
            content.version to PrayerContentPackage.inflate(content)
        } catch (error: Exception) {
            return reject(preferences, available, error)
        }
        return try {
            PrayerContentSync.stage(context, database.second, database.first)
            Log.i(TAG, "Prayer content ${database.first} will be applied on next start")
            checked(preferences, PrayerContentSync.RESULT_UPDATED)
        } catch (error: CancellationException) {
            throw error
        } catch (error: SQLiteDatabaseCorruptException) {
            reject(preferences, available, error)
        } catch (error: IllegalArgumentException) {
            reject(preferences, available, error)
        } catch (error: IllegalStateException) {
            reject(preferences, available, error)
        } catch (error: Exception) {
            // Disk full, I/O, or locked database: the content may be fine, so try again later.
            Log.w(TAG, "Unable to stage prayer content", error)
            retryOrGiveUp()
        }
    }

    /** The design in use gets its newer colour catalogue now; other designs wait for their Colours page. */
    private suspend fun refreshCurrentDesignColours(context: Context) {
        try {
            val repository = PrayerSettingsRepository(context)
            val saved = repository.readerFontSettings.first()
            val design = saved.layoutStyle.name
            if (!ColourCatalogueSync.refresh(context, design)) return
            // The palette in use was updated: show its new colours from the next screen on.
            withDownloadedPalette(saved, design)?.let { updated ->
                repository.saveSettings(
                    repository.settings.first(),
                    updated,
                    repository.pagedReading.first(),
                    repository.prayerLanguage.first(),
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Unable to refresh the colour catalogue", error)
        }
    }

    private fun reject(preferences: SharedPreferences, version: Long, error: Exception): Result {
        // Never download a rejected version again; a fixed publish needs a new version number.
        Log.e(TAG, "Rejected prayer content $version", error)
        preferences.edit().putLong(REJECTED_VERSION, version).apply()
        return Result.success(workDataOf(PrayerContentSync.RESULT_KEY to PrayerContentSync.RESULT_FAILED))
    }

    /** Records a completed check so settings can show when the texts were last checked. */
    private fun checked(preferences: SharedPreferences, result: String): Result {
        preferences.edit { putLong(PrayerContentSync.LAST_CHECK_AT, System.currentTimeMillis()) }
        return Result.success(workDataOf(PrayerContentSync.RESULT_KEY to result))
    }

    private fun retryOrGiveUp(): Result = if (runAttemptCount < MAX_ATTEMPTS) Result.retry()
        else Result.success(workDataOf(PrayerContentSync.RESULT_KEY to PrayerContentSync.RESULT_FAILED))

    companion object {
        private const val TAG = "PrayerContentSync"
        private const val REJECTED_VERSION = "rejected_version"
        private const val MAX_ATTEMPTS = 3
    }
}
