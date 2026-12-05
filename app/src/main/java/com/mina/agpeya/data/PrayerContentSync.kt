package com.mina.agpeya.data

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
    private const val TAG = "PrayerContentSync"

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
        val config = AgpeyaFirebase.config(context) ?: return Result.success()
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

        // This is the app's only Remote Config fetch; event settings read the values it activates.
        val remoteConfig = try {
            AgpeyaRemoteConfig.fetch(context) ?: return Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Unable to check prayer content version", error)
            return retryOrGiveUp()
        }
        if (!AgpeyaRemoteConfig.boolean(context, AgpeyaRemoteConfig.CONTENT_SYNC_ENABLED, true)) {
            return Result.success()
        }
        val available = remoteConfig.getLong(PrayerContentSync.remoteConfigKey)
        val installed = PrayerDatabase.get(context).prayerDao().getContentVersion()?.toLongOrNull()
            ?: PrayerContentSync.BUNDLED_CONTENT_VERSION
        val current = maxOf(installed, PrayerContentSync.pendingVersion(context) ?: 0L)
        if (available <= current || available == preferences.getLong(REJECTED_VERSION, 0L)) {
            return Result.success()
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
            Result.success()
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

    private fun reject(preferences: SharedPreferences, version: Long, error: Exception): Result {
        // Never download a rejected version again; a fixed publish needs a new version number.
        Log.e(TAG, "Rejected prayer content $version", error)
        preferences.edit().putLong(REJECTED_VERSION, version).apply()
        return Result.success()
    }

    private fun retryOrGiveUp(): Result = if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()

    companion object {
        private const val TAG = "PrayerContentSync"
        private const val PREFERENCES = "prayer_content_sync"
        private const val REJECTED_VERSION = "rejected_version"
        private const val MAX_ATTEMPTS = 3
    }
}
