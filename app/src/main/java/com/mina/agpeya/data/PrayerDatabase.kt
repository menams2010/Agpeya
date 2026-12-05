package com.mina.agpeya.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.database.sqlite.SQLiteDatabase
import java.io.File

@Entity(tableName = "prayers")
data class PrayerEntity(
    @PrimaryKey
    @ColumnInfo(name = "_id")
    val id: Int,
    val title: String,
    val content: String,
    @ColumnInfo(name = "prayer_key")
    val prayerKey: String,
    @ColumnInfo(name = "title_en", defaultValue = "''")
    val englishTitle: String = "",
    @ColumnInfo(name = "content_en", defaultValue = "''")
    val englishContent: String = "",
    @ColumnInfo(name = "provenance_en", defaultValue = "''")
    val englishProvenance: String = "",
)

@Entity(tableName = "prayer_titles_en")
data class EnglishPrayerTitle(
    @PrimaryKey val prayer: String,
    val title: String,
)

@Entity(tableName = "translation_metadata")
data class TranslationMetadata(
    @PrimaryKey val key: String,
    val value: String,
)

data class EnglishPrayerText(
    val key: String,
    val title: String,
    val content: String,
    val provenance: String,
)

@Entity(tableName = "prayers_order")
data class PrayerOrderEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "_id")
    val id: Int = 0,
    val prayer: String,
    @ColumnInfo(name = "prayer_key")
    val prayerKey: String,
    @ColumnInfo(name = "prayer_order")
    val prayerOrder: Int,
)

@Entity(tableName = "prayers_reminder")
data class PrayerReminderEntity(
    @PrimaryKey
    @ColumnInfo(name = "_id")
    val id: Int,
    val prayer: String,
    @ColumnInfo(name = "prayer_time")
    val prayerTime: String,
    @ColumnInfo(name = "is_active")
    val isActive: Int,
)

data class PrayerSection(
    val id: Int,
    val prayer: String,
    val key: String,
    val position: Int,
    val title: String,
    val content: String,
) {
    val displayTitle: String
        get() {
            if (!key.startsWith("psalm_")) return title
            val opening = content.replace("\\n", "\n").trim()
                .replaceFirst(Regex("^\\([0-9٠-٩]+\\)\\s*"), "")
                .split(Regex("[،,.!؟?؛;\\n]"), limit = 2).first().trim()
            if (opening.isBlank()) return title
            val words = opening.split(Regex("\\s+"))
            val preview = words.take(6).joinToString(" ") + if (words.size > 6) "…" else ""
            return "${title.trim()} — $preview"
        }
}

@Dao
interface PrayerDao {
    @Query(
        """
        SELECT prayers_order._id AS id,
               prayers_order.prayer AS prayer,
               prayers_order.prayer_key AS `key`,
               prayers_order.prayer_order AS position,
               prayers.title AS title,
               prayers.content AS content
        FROM prayers_order
        INNER JOIN prayers ON prayers.prayer_key = prayers_order.prayer_key
        WHERE prayers_order.prayer = :prayer
        ORDER BY prayers_order.prayer_order, prayers_order._id
        """,
    )
    suspend fun getSections(prayer: String): List<PrayerSection>

    @Query("SELECT prayer FROM prayers_order GROUP BY prayer ORDER BY MIN(_id)")
    suspend fun getPrayerGroups(): List<String>

    @Query("SELECT * FROM prayers_reminder ORDER BY _id")
    suspend fun getBundledReminders(): List<PrayerReminderEntity>

    @Query("""
        SELECT prayer_key AS `key`, title_en AS title, content_en AS content, provenance_en AS provenance
        FROM prayers WHERE prayer_key IN (SELECT prayer_key FROM prayers_order)
    """)
    suspend fun getEnglishTexts(): List<EnglishPrayerText>

    @Query("SELECT * FROM prayer_titles_en")
    suspend fun getEnglishTitles(): List<EnglishPrayerTitle>

    @Query("SELECT * FROM translation_metadata")
    suspend fun getTranslationMetadata(): List<TranslationMetadata>

    @Query("SELECT value FROM translation_metadata WHERE `key` = 'content_version'")
    suspend fun getContentVersion(): String?
}

const val PRAYER_DATABASE_VERSION = 3
const val PRAYER_DATABASE_NAME = "agpeya.db"

@Database(
    entities = [
        PrayerEntity::class,
        PrayerOrderEntity::class,
        PrayerReminderEntity::class,
        EnglishPrayerTitle::class,
        TranslationMetadata::class,
    ],
    version = PRAYER_DATABASE_VERSION,
    exportSchema = false,
)
abstract class PrayerDatabase : RoomDatabase() {
    abstract fun prayerDao(): PrayerDao

    companion object {
        @Volatile
        private var instance: PrayerDatabase? = null

        fun get(context: Context): PrayerDatabase =
            instance ?: synchronized(this) {
                instance ?: run {
                    PrayerContentSync.applyPending(context.applicationContext)
                    Room.databaseBuilder(
                        context.applicationContext,
                        PrayerDatabase::class.java,
                        PRAYER_DATABASE_NAME,
                    )
                        .createFromAsset(PRAYER_DATABASE_NAME)
                        .addMigrations(englishMigration(context.applicationContext), INTRODUCTION_TITLES_MIGRATION)
                        .build()
                }.also { instance = it }
            }

        const val INTRODUCTION_TITLE = "مقدمة الصلاة"

        val INTRODUCTION_TITLES_MIGRATION: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE prayers SET title = ? WHERE trim(title) = '' " +
                        "AND (prayer_key LIKE '%\\_start' ESCAPE '\\' OR prayer_key = 'compline_strart')",
                    arrayOf(INTRODUCTION_TITLE),
                )
            }
        }

        fun englishMigration(context: Context): Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE prayers ADD COLUMN title_en TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE prayers ADD COLUMN content_en TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE prayers ADD COLUMN provenance_en TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS prayer_titles_en (prayer TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS translation_metadata (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
                val seed = File.createTempFile("agpeya-translation-", ".db", context.cacheDir)
                try {
                    context.assets.open("agpeya.db").use { input ->
                        seed.outputStream().use { input.copyTo(it) }
                    }
                    SQLiteDatabase.openDatabase(seed.path, null, SQLiteDatabase.OPEN_READONLY).use { source ->
                        source.rawQuery(
                            "SELECT prayer_key, title_en, content_en, provenance_en FROM prayers WHERE title_en != ''",
                            null,
                        ).use { rows ->
                            db.compileStatement(
                                "UPDATE prayers SET title_en = ?, content_en = ?, provenance_en = ? WHERE prayer_key = ?",
                            ).use { update ->
                                while (rows.moveToNext()) {
                                    update.bindString(1, rows.getString(1))
                                    update.bindString(2, rows.getString(2))
                                    update.bindString(3, rows.getString(3))
                                    update.bindString(4, rows.getString(0))
                                    // Published content may add sections a v1 install lacks; content sync
                                    // replaces the whole database afterwards.
                                    check(update.executeUpdateDelete() <= 1) {
                                        "Duplicate installed prayer: ${rows.getString(0)}"
                                    }
                                }
                            }
                        }
                        for ((table, key) in listOf("prayer_titles_en" to "prayer", "translation_metadata" to "key")) {
                            source.rawQuery("SELECT `$key`, ${if (key == "prayer") "title" else "value"} FROM $table", null)
                                .use { rows ->
                                    while (rows.moveToNext()) {
                                        // The installed Arabic text is still the original; let sync fetch content.
                                        if (rows.getString(0) == PrayerContentSync.CONTENT_VERSION_KEY) continue
                                        db.execSQL(
                                            "INSERT INTO $table VALUES (?, ?)",
                                            arrayOf(rows.getString(0), rows.getString(1)),
                                        )
                                    }
                                }
                        }
                    }
                } finally {
                    if (!seed.delete()) {
                        android.util.Log.w("PrayerDatabase", "Unable to remove temporary translation seed")
                    }
                }
            }
        }
    }
}
