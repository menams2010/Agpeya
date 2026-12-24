package com.mina.agpeya.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.CancellationException
import androidx.datastore.preferences.core.Preferences
import com.mina.agpeya.SettingsDraft
import com.mina.agpeya.DriveBackupWorker

private val Context.settingsDataStore by preferencesDataStore(
    name = "prayer_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private const val DEFAULT_READER_FONT_COLOR: Int = 0xFFFAF8F3.toInt()
internal const val DEFAULT_APP_ACCENT_COLOR: Int = 0xFF633CAF.toInt()

enum class PsalmMode {
    RANDOM,
    SEQUENTIAL,
    FIXED,
    ALL,
}

enum class ReaderFontFamily {
    DEFAULT,
    SERIF,
    MONOSPACE,
}

enum class ReaderFontStyle {
    REGULAR,
    BOLD,
    ITALIC,
    BOLD_ITALIC,
}

/** Home-screen layouts. [set] groups them in the picker: 0 = the first designs, 1–10 = the design sets. */
enum class AppLayoutStyle(val set: Int = 0) {
    GRID,
    TODAY,
    IMMERSIVE,
    PRAYER_BOOK,
    DASHBOARD,
    MINIMAL,
    DAY_CLOCK,
    GOLD_NIGHT,
    ICONOSTASIS(1), DAY_PATH(1), MANUSCRIPT(1), SUN_ARC(1),
    TIME_RING(2), CHANGING_SKY(2), PICTURE_VERSE(2), STAINED_GLASS(2), EAST_COMPASS(2), COPTIC_CROSS(2),
    DAY_JOURNEY(3), BENTO(3), DAY_NIGHT(3), HOUR_PICTURES(3), POSTER(3), COVERFLOW(3), STORIES(3), FROSTED_GLASS(3),
    COPTIC_ICON(4), SANCTUARY_LAMPS(4), COPTIC_ARABIC(4), MONASTERY_DOMES(4), CENSER(4), COPTIC_TEXTILE(4),
    SYNAXARIUM(4), CHURCH_DOME(4),
    AGPEYA_BOOK(5), CAVE_CHURCH(5), BELL_TOWER(5), COPTIC_NUMERALS(5), PALM_BRANCH(5), HANGING_CHURCH(5),
    HOLY_FAMILY(5), SANCTUARY_CURTAIN(5),
    LECTERN(6), THUMB_INDEX(6), SALVATION_EVENTS(6), FULL_SCREEN(6), SEARCH_FIRST(6), PRAYER_MAP(6), QUIET_NIGHT(6),
    KIDS(7), LARGE_TEXT(7),
    BETHLEHEM_CAVE(8), KIAHK_NIGHTS(8), CHRISTMAS_TREE(8),
    SNOW_GLOBE(9), FROSTED_WINDOW(9), SNOW_MODE(9),
    BETHLEHEM_VILLAGE(10), GREETING_CARD(10), SNOW_STEPS(10), SNOWFLAKE(10),
}

/** Whether layouts use their light colors, dark colors, or follow the phone's dark mode. */
enum class ThemeMode {
    AUTO,
    LIGHT,
    DARK,
}

internal fun isDarkColor(color: Int): Boolean {
    fun channel(shift: Int): Double {
        val c = (color ushr shift and 0xFF) / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0) < 0.4
}

/** True when the interface colors currently form a dark theme. */
internal val ReaderFontSettings.hasDarkColors: Boolean
    get() = surfaceColor?.let(::isDarkColor) ?: !isDarkColor(uiTextColor ?: color)

/** Settings saved before the light/dark option keep their current look instead of switching. */
internal fun legacyThemeMode(font: ReaderFontSettings): ThemeMode =
    if (font.hasDarkColors) ThemeMode.DARK else ThemeMode.LIGHT

data class ReaderFontSettings(
    val scale: Float = 1f,
    val family: ReaderFontFamily = ReaderFontFamily.SERIF,
    val style: ReaderFontStyle = ReaderFontStyle.REGULAR,
    val color: Int = DEFAULT_READER_FONT_COLOR,
    val backgroundTransparency: Float = 0.65f,
    val backgroundContrast: Float = 1f,
    val shadowEnabled: Boolean = true,
    val shadowColor: Int? = null,
    val background: ReaderBackground = ReaderBackground.INCENSE,
    val accentColor: Int = DEFAULT_APP_ACCENT_COLOR,
    val uiTextColor: Int? = null,
    val surfaceColor: Int? = null,
    val cardColor: Int? = null,
    val overlayColor: Int = 0xFF000000.toInt(),
    val importedFont: String? = null,
    val layoutStyle: AppLayoutStyle = AppLayoutStyle.GRID,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    /** Hours left off the home screen; they stay in the side menu and keep their reminders. */
    val hiddenPrayers: Set<String> = emptySet(),
    /** Each design's Colours page choice, by [AppLayoutStyle] name. */
    val designColours: Map<String, DesignColours> = emptyMap(),
    /** Takes the app colours from the phone's wallpaper (Android 12 and later) instead of the design's. */
    val materialYou: Boolean = false,
)

/** Hours shown on the home screen, in prayer order; never empty. */
val ReaderFontSettings.homePrayers: List<PrayerSpec>
    get() = PrayerCatalog.canonicalPrayers.filter { it.key !in hiddenPrayers }
        .ifEmpty { PrayerCatalog.canonicalPrayers }

data class PrayerPreference(
    val key: String,
    val enabled: Boolean,
    val time: String,
    val volume: Float,
    val psalmMode: PsalmMode,
    val psalmCount: Int,
    val fixedPsalmKeys: Set<String>,
    val sequentialOffset: Int,
    val soundUri: String? = null,
)

class PrayerSettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.settingsDataStore
    private val appContext = context.applicationContext
    private val accountKey = stringPreferencesKey("drive_backup_account")
    private val revisionKey = intPreferencesKey("drive_backup_revision")
    private val uploadedRevisionKey = intPreferencesKey("drive_uploaded_revision")
    private val statusKey = stringPreferencesKey("drive_backup_status")

    val backupAccount = dataStore.data.map { it[accountKey] }
    val backupStatus = dataStore.data.map { preferences ->
        preferences[statusKey]?.let { BackupStatus.message(appContext, it, readLanguage(preferences)) }
    }

    suspend fun connectBackup(account: String) {
        require(account.isNotBlank()) { "Missing Google account" }
        dataStore.edit {
            it[accountKey] = account
            it[revisionKey] = (it[revisionKey] ?: 0) + 1
            it[statusKey] = BackupStatus.WAITING.name
        }
        scheduleBackup()
    }

    suspend fun disconnectBackup() {
        dataStore.edit {
            it.remove(accountKey)
            it.remove(statusKey)
        }
        DriveBackupWorker.cancel(appContext)
    }

    suspend fun backupSnapshot(): BackupSnapshot {
        val preferences = dataStore.data.first()
        return BackupSnapshot(
            preferences[accountKey],
            preferences[revisionKey] ?: 0,
            preferences[uploadedRevisionKey] ?: -1,
            SettingsDraft(readPrayers(preferences), readFont(preferences),
                preferences[booleanPreferencesKey("paged_reading")] ?: false,
                readLanguage(preferences)),
        )
    }

    suspend fun recordBackupStatus(account: String, status: BackupStatus, revision: Int? = null) {
        dataStore.edit {
            if (it[accountKey] == account) {
                if (revision != null) it[uploadedRevisionKey] = revision
                it[statusKey] = if (revision != null && it[revisionKey] != revision) {
                    BackupStatus.NEW_CHANGES.name
                } else status.name
            }
        }
    }

    suspend fun saveSettings(
        prayers: List<PrayerPreference>,
        font: ReaderFontSettings,
        pagedReading: Boolean,
        prayerLanguage: PrayerLanguage = PrayerLanguage.ARABIC,
    ) {
        dataStore.edit { preferences ->
            if (preferences[accountKey] != null) {
                preferences[revisionKey] = (preferences[revisionKey] ?: 0) + 1
                preferences[statusKey] = BackupStatus.WAITING_NETWORK.name
            }
            preferences[booleanPreferencesKey("paged_reading")] = pagedReading
            preferences[stringPreferencesKey("prayer_language")] = prayerLanguage.name
            prayers.forEach { prayer ->
                val id = prayer.key
                preferences[booleanPreferencesKey("${id}_enabled")] = prayer.enabled
                preferences[stringPreferencesKey("${id}_time")] = prayer.time
                preferences[floatPreferencesKey("${id}_volume")] = prayer.volume.coerceIn(0f, 1f)
                preferences[stringPreferencesKey("${id}_psalm_mode")] = prayer.psalmMode.name
                preferences[intPreferencesKey("${id}_psalm_count")] = prayer.psalmCount.coerceAtLeast(1)
                preferences[stringPreferencesKey("${id}_fixed_psalms")] =
                    prayer.fixedPsalmKeys.sorted().joinToString("|")
                preferences[intPreferencesKey("${id}_sequential_offset")] = prayer.sequentialOffset
                val soundKey = stringPreferencesKey("${id}_sound_uri")
                if (prayer.soundUri == null) preferences.remove(soundKey)
                else preferences[soundKey] = prayer.soundUri
            }
            preferences[floatPreferencesKey("reader_font_scale")] = font.scale.coerceIn(0.8f, 1.6f)
            preferences[stringPreferencesKey("reader_font_family")] = font.family.name
            preferences[stringPreferencesKey("reader_font_style")] = font.style.name
            preferences[intPreferencesKey("reader_font_color")] = font.color
            preferences[intPreferencesKey("app_accent_color")] = font.accentColor
            listOf(
                "ui_text_color" to font.uiTextColor,
                "ui_surface_color" to font.surfaceColor,
                "ui_card_color" to font.cardColor,
            ).forEach { (name, value) ->
                val key = intPreferencesKey(name)
                if (value == null) preferences.remove(key) else preferences[key] = value
            }
            preferences[intPreferencesKey("reader_overlay_color")] = font.overlayColor
            val importedFontKey = stringPreferencesKey("imported_font")
            if (font.importedFont == null) preferences.remove(importedFontKey)
            else preferences[importedFontKey] = font.importedFont
            preferences[booleanPreferencesKey("reader_shadow_enabled")] = font.shadowEnabled
            preferences[stringPreferencesKey("reader_background")] = font.background.name
            preferences[stringPreferencesKey("app_layout_style")] = font.layoutStyle.name
            preferences[stringPreferencesKey("app_theme_mode")] = font.themeMode.name
            preferences[stringPreferencesKey("home_hidden_prayers")] = font.hiddenPrayers.sorted().joinToString("|")
            preferences[stringPreferencesKey("design_colours")] = encodeDesignColours(font.designColours)
            preferences[booleanPreferencesKey("material_you")] = font.materialYou
            val shadowKey = intPreferencesKey("reader_shadow_color")
            if (font.shadowColor == null) preferences.remove(shadowKey)
            else preferences[shadowKey] = font.shadowColor
            preferences[floatPreferencesKey("reader_background_transparency")] =
                font.backgroundTransparency.coerceIn(0f, 1f)
            preferences[floatPreferencesKey("reader_background_contrast")] =
                font.backgroundContrast.coerceIn(0.5f, 2f)
        }
        cacheAppLanguage(appContext, prayerLanguage)
        if (dataStore.data.first()[accountKey] != null) scheduleBackup()
    }

    private suspend fun scheduleBackup() {
        try {
            DriveBackupWorker.schedule(appContext)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            android.util.Log.e("PrayerSettingsRepository", "Unable to queue automatic backup", error)
            dataStore.edit {
                it[statusKey] = BackupStatus.QUEUE_FAILED.name
            }
        }
    }

    val settings: Flow<List<PrayerPreference>> = dataStore.data.map(::readPrayers).distinctUntilChanged()

    private fun readPrayers(preferences: Preferences): List<PrayerPreference> =
        PrayerCatalog.canonicalPrayers.map { spec ->
            val id = spec.key
            PrayerPreference(
                key = id,
                enabled = preferences[booleanPreferencesKey("${id}_enabled")] ?: false,
                time = preferences[stringPreferencesKey("${id}_time")] ?: spec.defaultTime,
                volume = (preferences[floatPreferencesKey("${id}_volume")] ?: 0.7f)
                    .coerceIn(0f, 1f),
                psalmMode = preferences[stringPreferencesKey("${id}_psalm_mode")]
                    ?.let { stored -> PsalmMode.entries.firstOrNull { it.name == stored } }
                    ?: PsalmMode.ALL,
                psalmCount = (preferences[intPreferencesKey("${id}_psalm_count")] ?: 5)
                    .coerceAtLeast(1),
                fixedPsalmKeys = preferences[stringPreferencesKey("${id}_fixed_psalms")]
                    ?.split('|')
                    ?.filter(String::isNotBlank)
                    ?.toSet()
                    .orEmpty(),
                sequentialOffset = (preferences[intPreferencesKey("${id}_sequential_offset")] ?: 0)
                    .coerceAtLeast(0),
                soundUri = preferences[stringPreferencesKey("${id}_sound_uri")],
            )
        }

    val pagedReading: Flow<Boolean> = dataStore.data.map {
        it[booleanPreferencesKey("paged_reading")] ?: false
    }.distinctUntilChanged()

    val prayerLanguage: Flow<PrayerLanguage> = dataStore.data.map(::readLanguage).distinctUntilChanged()

    private fun readLanguage(preferences: Preferences): PrayerLanguage =
        preferences[stringPreferencesKey("prayer_language")]
            ?.let { stored -> PrayerLanguage.entries.firstOrNull { it.name == stored } }
            ?: PrayerLanguage.ARABIC

    val readerFontSettings: Flow<ReaderFontSettings> = dataStore.data.map(::readFont).distinctUntilChanged()

    private fun readFont(preferences: Preferences): ReaderFontSettings =
        ReaderFontSettings(
            scale = (preferences[floatPreferencesKey("reader_font_scale")] ?: 1f)
                .coerceIn(0.8f, 1.6f),
            family = preferences[stringPreferencesKey("reader_font_family")]
                ?.let { stored -> ReaderFontFamily.entries.firstOrNull { it.name == stored } }
                ?: ReaderFontFamily.SERIF,
            style = preferences[stringPreferencesKey("reader_font_style")]
                ?.let { stored -> ReaderFontStyle.entries.firstOrNull { it.name == stored } }
                ?: ReaderFontStyle.REGULAR,
            color = preferences[intPreferencesKey("reader_font_color")] ?: DEFAULT_READER_FONT_COLOR,
            accentColor = preferences[intPreferencesKey("app_accent_color")] ?: DEFAULT_APP_ACCENT_COLOR,
            uiTextColor = preferences[intPreferencesKey("ui_text_color")],
            surfaceColor = preferences[intPreferencesKey("ui_surface_color")],
            cardColor = preferences[intPreferencesKey("ui_card_color")],
            overlayColor = preferences[intPreferencesKey("reader_overlay_color")] ?: 0xFF000000.toInt(),
            importedFont = preferences[stringPreferencesKey("imported_font")],
            shadowEnabled = preferences[booleanPreferencesKey("reader_shadow_enabled")] ?: true,
            shadowColor = preferences[intPreferencesKey("reader_shadow_color")],
            background = preferences[stringPreferencesKey("reader_background")]
                ?.let { stored -> ReaderBackground.entries.firstOrNull { it.name == stored } }
                ?: ReaderBackground.INCENSE,
            layoutStyle = preferences[stringPreferencesKey("app_layout_style")]
                ?.let { stored -> AppLayoutStyle.entries.firstOrNull { it.name == stored } }
                ?: AppLayoutStyle.GRID,
            backgroundTransparency =
                (preferences[floatPreferencesKey("reader_background_transparency")] ?: 0.65f)
                    .coerceIn(0f, 1f),
            backgroundContrast =
                (preferences[floatPreferencesKey("reader_background_contrast")] ?: 1f)
                    .coerceIn(0.5f, 2f),
            hiddenPrayers = preferences[stringPreferencesKey("home_hidden_prayers")]
                ?.split('|')?.filter(PrayerCatalog::isCanonical)?.toSet().orEmpty(),
            designColours = decodeDesignColours(preferences[stringPreferencesKey("design_colours")]),
            materialYou = preferences[booleanPreferencesKey("material_you")] ?: false,
        ).let { font ->
            val stored = preferences[stringPreferencesKey("app_theme_mode")]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            // Only installs that saved settings before theme modes existed keep their derived look.
            val savedBefore = preferences[stringPreferencesKey("reader_background")] != null
            font.copy(themeMode = stored ?: if (savedBefore) legacyThemeMode(font) else ThemeMode.AUTO)
        }

    val lastSystemDark: Flow<Boolean?> = dataStore.data.map { it[booleanPreferencesKey("last_system_dark")] }

    suspend fun recordSystemDark(dark: Boolean) {
        dataStore.edit { it[booleanPreferencesKey("last_system_dark")] = dark }
    }

    suspend fun setSequentialOffset(prayerKey: String, offset: Int) {
        dataStore.edit {
            it[intPreferencesKey("${prayerKey}_sequential_offset")] = offset.coerceAtLeast(0)
        }

    }

}

data class BackupSnapshot(
    val account: String?,
    val revision: Int,
    val uploadedRevision: Int,
    val settings: SettingsDraft,
)
