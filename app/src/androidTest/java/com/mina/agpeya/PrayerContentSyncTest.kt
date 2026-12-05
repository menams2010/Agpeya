package com.mina.agpeya

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mina.agpeya.data.PRAYER_DATABASE_NAME
import com.mina.agpeya.data.PrayerContentSync
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrayerContentSyncTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val target get() = context.getDatabasePath(PRAYER_DATABASE_NAME)
    private val pending get() = context.getDatabasePath(PrayerContentSync.PENDING_FILE)

    private fun deleteDatabase(file: File) =
        listOf("", "-wal", "-shm", "-journal").forEach { File(file.path + it).delete() }

    @Before
    @After
    fun clean() {
        deleteDatabase(target)
        deleteDatabase(pending)
    }

    private fun publishedContent(version: Long, title: String = "Updated"): ByteArray {
        val file = File.createTempFile("published-", ".db", context.cacheDir)
        try {
            context.assets.open(PRAYER_DATABASE_NAME).use { input -> file.outputStream().use { input.copyTo(it) } }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                db.execSQL(
                    "INSERT OR REPLACE INTO translation_metadata (`key`, value) VALUES (?, ?)",
                    arrayOf(PrayerContentSync.CONTENT_VERSION_KEY, version.toString()),
                )
                db.execSQL("UPDATE prayers SET title = ? WHERE prayer_key = 'prime_start'", arrayOf(title))
            }
            return file.readBytes()
        } finally {
            file.delete()
        }
    }

    private fun primeTitle(file: File): String =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT title FROM prayers WHERE prayer_key = 'prime_start'", null)
                .use { it.moveToFirst(); it.getString(0) }
        }

    @Test
    fun stagedContentReplacesInstalledDatabaseOnNextStart() = runBlocking {
        context.assets.open(PRAYER_DATABASE_NAME).use { input ->
            target.parentFile?.mkdirs()
            target.outputStream().use { input.copyTo(it) }
        }
        assertEquals(PrayerContentSync.BUNDLED_CONTENT_VERSION, PrayerContentSync.readContentVersion(target))

        PrayerContentSync.stage(context, publishedContent(2), expectedVersion = 2)
        assertEquals(2L, PrayerContentSync.pendingVersion(context))

        PrayerContentSync.applyPending(context)
        assertFalse(pending.exists())
        assertEquals(2L, PrayerContentSync.readContentVersion(target))
        assertEquals("Updated", primeTitle(target))
    }

    @Test
    fun rejectsContentWithUnexpectedVersion() = runBlocking {
        try {
            PrayerContentSync.stage(context, publishedContent(2), expectedVersion = 3)
            fail("Mismatched content version must be rejected")
        } catch (expected: IllegalArgumentException) {
        }
        assertNull(PrayerContentSync.pendingVersion(context))
    }

    @Test
    fun rejectsCorruptDatabase() = runBlocking {
        val corrupt = publishedContent(2).also { it.fill(7, 4096, 8192) }
        try {
            PrayerContentSync.stage(context, corrupt, expectedVersion = 2)
            fail("Corrupt content must be rejected")
        } catch (expected: Exception) {
        }
        assertNull(PrayerContentSync.pendingVersion(context))
    }

    @Test
    fun discardsPendingContentThatIsNotNewer() = runBlocking {
        target.parentFile?.mkdirs()
        target.writeBytes(publishedContent(3, title = "Installed"))
        PrayerContentSync.stage(context, publishedContent(2), expectedVersion = 2)

        PrayerContentSync.applyPending(context)
        assertFalse(pending.exists())
        assertTrue(target.isFile)
        assertEquals("Installed", primeTitle(target))
    }
}
