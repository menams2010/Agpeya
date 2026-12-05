package com.mina.agpeya

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mina.agpeya.data.PrayerDatabase
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.PrayerTextRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PrayerDatabaseMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun freshInstallReadsBothLanguagesFromBundledDatabase() = runBlocking {
        val name = "fresh-prayers-${UUID.randomUUID()}.db"
        val database = Room.databaseBuilder(context, PrayerDatabase::class.java, name)
            .createFromAsset("agpeya.db").build()
        try {
            val dao = database.prayerDao()
            val texts = PrayerTextRepository(dao)
            assertEquals(3, database.openHelper.readableDatabase.version)
            assertEquals(140, dao.getEnglishTexts().size)
            assertEquals(20, dao.getEnglishTitles().size)
            assertEquals(PrayerLanguage.entries.toSet(), texts.availableLanguages())
            val prime = dao.getSections("Prime")
            assertTrue(prime.single { it.key == "psalm_50" }.content.startsWith("ارحمني"))
            assertEquals(PrayerDatabase.INTRODUCTION_TITLE, prime.single { it.key == "prime_start" }.title)
            assertTrue(
                texts.translate("Prime", prime, PrayerLanguage.ENGLISH).second
                    .single { it.key == "psalm_50" }.content.startsWith("Have mercy upon me"),
            )
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun versionOneUpgradeAddsEnglishWithoutReplacingExistingArabicOrReminders() = runBlocking {
        val name = "upgrade-prayers-${UUID.randomUUID()}.db"
        val file = context.getDatabasePath(name)
        check(file.parentFile!!.isDirectory || file.parentFile!!.mkdirs())
        var database: PrayerDatabase? = null
        try {
            context.assets.open("agpeya.db").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { legacy ->
                // Recreate the actual version-one table schema without the new columns.
                legacy.execSQL("ALTER TABLE prayers RENAME TO prayers_v2")
                legacy.execSQL(
                    "CREATE TABLE prayers (_id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT, " +
                        "title TEXT NOT NULL, content TEXT NOT NULL, prayer_key TEXT NOT NULL)",
                )
                legacy.execSQL(
                    "INSERT INTO prayers SELECT _id, title, content, prayer_key FROM prayers_v2",
                )
                legacy.execSQL("DROP TABLE prayers_v2")
                legacy.execSQL("DROP TABLE prayer_titles_en")
                legacy.execSQL("DROP TABLE translation_metadata")
                legacy.execSQL("DROP TABLE IF EXISTS room_master_table")
                legacy.execSQL(
                    "UPDATE prayers SET title = 'Existing Arabic title preserved' WHERE prayer_key = 'psalm_01'",
                )
                legacy.execSQL("UPDATE prayers_reminder SET prayer_time = '07:23'")
                legacy.execSQL("UPDATE prayers SET title = '' WHERE prayer_key LIKE '%start' OR prayer_key = 'compline_strart'")
                legacy.version = 1
            }
            database = Room.databaseBuilder(context, PrayerDatabase::class.java, name)
                .addMigrations(PrayerDatabase.englishMigration(context), PrayerDatabase.INTRODUCTION_TITLES_MIGRATION).build()
            val dao = database.prayerDao()
            val groups = dao.getPrayerGroups()
            assertEquals(3, database.openHelper.readableDatabase.version)
            assertEquals(20, groups.size)
            assertEquals(140, dao.getEnglishTexts().size)
            assertEquals(20, dao.getEnglishTitles().size)
            assertTrue(dao.getBundledReminders().isNotEmpty())
            assertTrue(dao.getBundledReminders().all { it.prayerTime == "07:23" })
            assertEquals(
                "Existing Arabic title preserved",
                dao.getSections("Prime").single { it.key == "psalm_01" }.title,
            )
            val texts = PrayerTextRepository(dao)
            assertEquals(PrayerLanguage.entries.toSet(), texts.availableLanguages())
            groups.forEach { group ->
                val original = dao.getSections(group)
                val english = texts.translate(group, original, PrayerLanguage.ENGLISH).second
                assertEquals(original.map { it.id }, english.map { it.id })
                assertEquals(original.map { it.key }, english.map { it.key })
                assertEquals(original.map { it.position }, english.map { it.position })
            }
        } finally {
            database?.close()
            context.deleteDatabase(name)
        }
    }
}
