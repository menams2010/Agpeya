package com.mina.agpeya

import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.PsalmMode
import com.mina.agpeya.data.ReaderBackground
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ReaderFontStyle
import com.mina.agpeya.data.SettingsBackup
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SettingsBackupTest {
    private val original = SettingsDraft(
        prayers = PrayerCatalog.canonicalPrayers.map {
            PrayerPreference(it.key, true, it.defaultTime, 0.4f, PsalmMode.FIXED, 3, setOf("psalm_01"), 8,
                "content://local-device/ringtone")
        },
        font = ReaderFontSettings(
            scale = 1.3f,
            family = ReaderFontFamily.MONOSPACE,
            style = ReaderFontStyle.BOLD_ITALIC,
            color = 0xFFAABBCC.toInt(),
            accentColor = 0xFF235E91.toInt(),
            shadowColor = 0xFF112233.toInt(),
            background = ReaderBackground.CHURCH,
            backgroundTransparency = 0.3f,
            backgroundContrast = 1.7f,
        ),
        pagedReading = true,
        prayerLanguage = PrayerLanguage.ENGLISH,
    )

    @Test
    fun customColorsRoundTripAndImportedFontRemainsDeviceLocal() {
        val configured = original.copy(font = original.font.copy(
            uiTextColor = 0xFF123456.toInt(),
            surfaceColor = 0xFF223344.toInt(),
            cardColor = 0xFF556677.toInt(),
            overlayColor = 0xFF987654.toInt(),
            importedFont = "first-device.font",
        ))
        val encoded = SettingsBackup.encode(configured)
        assertFalse(encoded.contains("first-device.font"))
        val local = original.copy(font = original.font.copy(importedFont = "second-device.font"))
        val restored = SettingsBackup.decode(encoded, local)
        assertEquals(configured.font.copy(importedFont = "second-device.font"), restored.font)
        assertNull(SettingsBackup.decode(encoded, original).font.importedFont)
    }

    @Test
    fun oldBackupsUseAutomaticInterfaceColors() {
        val json = JSONObject(SettingsBackup.encode(original))
        val font = json.getJSONObject("font")
        listOf("uiTextColor", "surfaceColor", "cardColor", "overlayColor", "usesImportedFont")
            .forEach(font::remove)
        val restored = SettingsBackup.decode(json.toString(), original).font
        assertNull(restored.uiTextColor)
        assertNull(restored.surfaceColor)
        assertNull(restored.cardColor)
        assertEquals(0xFF000000.toInt(), restored.overlayColor)
        assertNull(restored.importedFont)
    }

    @Test
    fun roundTripPreservesAllPortableSettingsAndLocalRingtones() {
        val encoded = SettingsBackup.encode(original)
        assertFalse(encoded.contains("content://"))
        val local = original.copy(
            prayers = original.prayers.map { it.copy(soundUri = "content://other-device/tone") },
            font = ReaderFontSettings(),
            pagedReading = false,
            prayerLanguage = PrayerLanguage.ARABIC,
        )
        val restored = SettingsBackup.decode(encoded, local)
        assertEquals(original.copy(prayers = local.prayers), restored)
        assertEquals(ReaderFontSettings(), local.font)
    }

    @Test
    fun automaticShadowAndAllEnumsRoundTrip() {
        for (background in ReaderBackground.entries) {
            val settings = original.copy(font = original.font.copy(background = background, shadowColor = null))
            assertEquals(settings, SettingsBackup.decode(SettingsBackup.encode(settings), settings))
        }
        val noShadow = original.copy(font = original.font.copy(shadowEnabled = false))
        assertEquals(noShadow, SettingsBackup.decode(SettingsBackup.encode(noShadow), noShadow))
        for (mode in PsalmMode.entries) {
            val settings = original.copy(prayers = original.prayers.map { it.copy(psalmMode = mode) })
            assertEquals(settings, SettingsBackup.decode(SettingsBackup.encode(settings), settings))
        }
    }

    @Test
    fun unsupportedVersionDoesNotChangeLocalSettings() {
        reject { it.put("version", 2) }
        assertEquals(ReaderBackground.CHURCH, original.font.background)
    }

    @Test
    fun legacyBackupsDefaultToArabic() {
        val json = JSONObject(SettingsBackup.encode(original))
        json.remove("prayerLanguage")
        assertEquals(PrayerLanguage.ARABIC, SettingsBackup.decode(json.toString(), original).prayerLanguage)
    }

    @Test
    fun legacyBackupsDefaultToTheCurrentAccentColor() {
        val json = JSONObject(SettingsBackup.encode(original))
        json.getJSONObject("font").remove("accentColor")
        assertEquals(
            ReaderFontSettings().accentColor,
            SettingsBackup.decode(json.toString(), original).font.accentColor,
        )
    }

    @Test
    fun layoutStyleRoundTripsAndLegacyBackupsUseGrid() {
        for (style in AppLayoutStyle.entries) {
            val settings = original.copy(font = original.font.copy(layoutStyle = style))
            assertEquals(settings, SettingsBackup.decode(SettingsBackup.encode(settings), settings))
        }
        val json = JSONObject(SettingsBackup.encode(original.copy(font = original.font.copy(layoutStyle = AppLayoutStyle.MINIMAL))))
        json.getJSONObject("font").remove("layoutStyle")
        assertEquals(AppLayoutStyle.GRID, SettingsBackup.decode(json.toString(), original).font.layoutStyle)
    }

    @Test
    fun themeModeRoundTripsAndLegacyBackupsKeepTheirLook() {
        for (mode in com.mina.agpeya.data.ThemeMode.entries) {
            val settings = original.copy(font = original.font.copy(themeMode = mode))
            assertEquals(settings, SettingsBackup.decode(SettingsBackup.encode(settings), settings))
        }
        val light = original.copy(font = original.font.copy(surfaceColor = 0xFFFFFFFF.toInt()))
        val json = JSONObject(SettingsBackup.encode(light))
        json.getJSONObject("font").remove("themeMode")
        assertEquals(com.mina.agpeya.data.ThemeMode.LIGHT, SettingsBackup.decode(json.toString(), original).font.themeMode)
    }

    @Test
    fun legacyBackupsKeepTextShadowEnabled() {
        val json = JSONObject(SettingsBackup.encode(original))
        json.getJSONObject("font").remove("shadowEnabled")
        assertEquals(true, SettingsBackup.decode(json.toString(), original).font.shadowEnabled)
    }

    @Test
    fun rejectsUnknownPrayerLanguage() {
        reject { it.put("prayerLanguage", "UNKNOWN") }
    }

    @Test
    fun backupsFromBeforeTheVeilHourKeepTheLocalVeilSettings() {
        val json = JSONObject(SettingsBackup.encode(original))
        val prayers = json.getJSONArray("prayers")
        val veil = (0 until prayers.length()).first { prayers.getJSONObject(it).getString("key") == "Viel" }
        prayers.remove(veil)
        val local = original.updatePrayer("Viel") { it.copy(time = "22:30", enabled = false) }

        val restored = SettingsBackup.decode(json.toString(), local)

        assertEquals(local.prayers.first { it.key == "Viel" }, restored.prayers.first { it.key == "Viel" })
        assertEquals(original.prayers.first { it.key == "Prime" }, restored.prayers.first { it.key == "Prime" })
    }

    @Test
    fun hiddenHomePrayersRoundTripAndOldBackupsShowEveryHour() {
        val configured = original.copy(font = original.font.copy(hiddenPrayers = setOf("Viel", "Midnight_2")))
        assertEquals(configured.font.hiddenPrayers,
            SettingsBackup.decode(SettingsBackup.encode(configured), original).font.hiddenPrayers)

        val legacy = JSONObject(SettingsBackup.encode(configured))
        legacy.getJSONObject("font").remove("hiddenPrayers")
        assertTrue(SettingsBackup.decode(legacy.toString(), original).font.hiddenPrayers.isEmpty())
    }

    @Test
    fun rejectsMissingDuplicateAndUnknownPrayers() {
        reject { it.getJSONArray("prayers").remove(0) }
        reject {
            val prayers = it.getJSONArray("prayers")
            prayers.put(1, prayers.getJSONObject(0))
        }
        reject { it.getJSONArray("prayers").getJSONObject(0).put("key", "unknown") }
    }

    @Test
    fun rejectsInvalidAppearanceValues() {
        reject { it.getJSONObject("font").put("scale", 5) }
        reject { it.getJSONObject("font").put("backgroundTransparency", -1) }
        reject { it.getJSONObject("font").put("backgroundContrast", 3) }
        reject { it.getJSONObject("font").put("background", "missing") }
        reject { it.getJSONObject("font").put("family", "missing") }
        reject { it.getJSONObject("font").put("style", "missing") }
    }

    @Test
    fun rejectsInvalidAlarmAndPsalmValues() {
        reject { it.getJSONArray("prayers").getJSONObject(0).put("time", "24:00") }
        reject { it.getJSONArray("prayers").getJSONObject(0).put("volume", 2) }
        reject { it.getJSONArray("prayers").getJSONObject(0).put("psalmCount", 0) }
        reject { it.getJSONArray("prayers").getJSONObject(0).put("sequentialOffset", -1) }
        reject { it.getJSONArray("prayers").getJSONObject(0).put("psalmMode", "missing") }
    }

    @Test
    fun rejectsOversizedAndMalformedBackups() {
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.decode(" ".repeat(SettingsBackup.MAX_BYTES + 1), original)
        }
        assertThrows(org.json.JSONException::class.java) {
            SettingsBackup.decode("invalid JSON", original)
        }
    }

    private fun reject(change: (JSONObject) -> Unit) {
        val json = JSONObject(SettingsBackup.encode(original))
        change(json)
        assertThrows(Exception::class.java) { SettingsBackup.decode(json.toString(), original) }
    }
}
