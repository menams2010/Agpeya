package com.mina.agpeya.data

import com.mina.agpeya.SettingsDraft
import org.json.JSONArray
import org.json.JSONObject

object SettingsBackup {
    const val MAX_BYTES = 256 * 1024

    fun encode(settings: SettingsDraft): String {
        val font = settings.font
        return JSONObject()
            .put("version", 1)
            .put("pagedReading", settings.pagedReading)
            .put("prayerLanguage", settings.prayerLanguage.name)
            .put("font", JSONObject()
                .put("scale", font.scale)
                .put("family", font.family.name)
                .put("style", font.style.name)
                .put("color", font.color)
                .put("accentColor", font.accentColor)
                .put("uiTextColor", font.uiTextColor ?: JSONObject.NULL)
                .put("surfaceColor", font.surfaceColor ?: JSONObject.NULL)
                .put("cardColor", font.cardColor ?: JSONObject.NULL)
                .put("overlayColor", font.overlayColor)
                .put("usesImportedFont", font.importedFont != null)
                .put("shadowEnabled", font.shadowEnabled)
                .put("shadowColor", font.shadowColor ?: JSONObject.NULL)
                .put("background", font.background.name)
                .put("layoutStyle", font.layoutStyle.name)
                .put("themeMode", font.themeMode.name)
                .put("hiddenPrayers", JSONArray(font.hiddenPrayers.sorted()))
                .put("designColours", encodeDesignColours(font.designColours))
                .put("materialYou", font.materialYou)
                .put("backgroundTransparency", font.backgroundTransparency)
                .put("backgroundContrast", font.backgroundContrast))
            .put("prayers", JSONArray().apply {
                settings.prayers.forEach { prayer ->
                    put(JSONObject()
                        .put("key", prayer.key)
                        .put("enabled", prayer.enabled)
                        .put("time", prayer.time)
                        .put("volume", prayer.volume)
                        .put("psalmMode", prayer.psalmMode.name)
                        .put("psalmCount", prayer.psalmCount)
                        .put("fixedPsalmKeys", JSONArray(prayer.fixedPsalmKeys.sorted()))
                        .put("sequentialOffset", prayer.sequentialOffset))
                }
            }).toString().also {
                require(it.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Settings backup is too large" }
            }
    }

    fun decode(json: String, local: SettingsDraft): SettingsDraft {
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Settings backup is too large" }
        val root = JSONObject(json)
        require(root.getInt("version") == 1) { "Unsupported settings backup version" }
        val font = root.getJSONObject("font")
        val scale = font.getDouble("scale").toFloat()
        val transparency = font.getDouble("backgroundTransparency").toFloat()
        val contrast = font.getDouble("backgroundContrast").toFloat()
        require(scale.isFinite() && scale in 0.8f..1.6f) { "Invalid font scale" }
        require(transparency.isFinite() && transparency in 0f..1f) { "Invalid transparency" }
        require(contrast.isFinite() && contrast in 0.5f..2f) { "Invalid contrast" }
        val prayers = root.getJSONArray("prayers")
        val restored = (0 until prayers.length()).map { index ->
            val prayer = prayers.getJSONObject(index)
            val key = prayer.getString("key")
            val current = local.prayers.firstOrNull { it.key == key }
                ?: error("Unknown prayer in settings backup")
            val time = prayer.getString("time")
            val volume = prayer.getDouble("volume").toFloat()
            val count = prayer.getInt("psalmCount")
            val offset = prayer.getInt("sequentialOffset")
            require(Regex("([01][0-9]|2[0-3]):[0-5][0-9]").matches(time)) { "Invalid prayer time" }
            require(volume.isFinite() && volume in 0f..1f) { "Invalid alarm volume" }
            require(count >= 1 && offset >= 0) { "Invalid psalm selection" }
            val fixed = prayer.getJSONArray("fixedPsalmKeys")
            current.copy(
                enabled = prayer.getBoolean("enabled"),
                time = time,
                volume = volume,
                psalmMode = PsalmMode.valueOf(prayer.getString("psalmMode")),
                psalmCount = count,
                fixedPsalmKeys = (0 until fixed.length()).map { fixed.getString(it) }.toSet(),
                sequentialOffset = offset,
            )
        }
        val restoredKeys = restored.map { it.key }
        val requiredKeys = local.prayers.map { it.key }.toSet() - PrayerCatalog.addedAfterBackupV1
        require(restoredKeys.distinct().size == restoredKeys.size && restoredKeys.containsAll(requiredKeys)) {
            "Settings backup has missing or duplicate prayers"
        }
        return SettingsDraft(
            prayers = local.prayers.map { prayer -> restored.firstOrNull { it.key == prayer.key } ?: prayer },
            font = ReaderFontSettings(
                scale = scale,
                family = ReaderFontFamily.valueOf(font.getString("family")),
                style = ReaderFontStyle.valueOf(font.getString("style")),
                color = font.getInt("color"),
                accentColor = font.optInt("accentColor", DEFAULT_APP_ACCENT_COLOR) or (0xFF shl 24),
                uiTextColor = if (font.isNull("uiTextColor")) null else font.getInt("uiTextColor"),
                surfaceColor = if (font.isNull("surfaceColor")) null else font.getInt("surfaceColor"),
                cardColor = if (font.isNull("cardColor")) null else font.getInt("cardColor"),
                overlayColor = font.optInt("overlayColor", 0xFF000000.toInt()),
                importedFont = if (font.optBoolean("usesImportedFont", false)) local.font.importedFont else null,
                shadowEnabled = font.optBoolean("shadowEnabled", true),
                shadowColor = if (font.isNull("shadowColor")) null else font.getInt("shadowColor"),
                background = ReaderBackground.valueOf(font.getString("background")),
                layoutStyle = font.optString("layoutStyle").let { stored ->
                    AppLayoutStyle.entries.firstOrNull { it.name == stored }
                } ?: AppLayoutStyle.GRID,
                backgroundTransparency = transparency,
                backgroundContrast = contrast,
                hiddenPrayers = font.optJSONArray("hiddenPrayers")?.let { hidden ->
                    (0 until hidden.length()).map { hidden.getString(it) }
                        .filter(PrayerCatalog::isCanonical).toSet()
                }.orEmpty(),
                designColours = decodeDesignColours(font.optString("designColours")),
                materialYou = font.optBoolean("materialYou", false),
            ).let { restoredFont ->
                val stored = font.optString("themeMode").let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                restoredFont.copy(themeMode = stored ?: legacyThemeMode(restoredFont))
            },
            pagedReading = root.getBoolean("pagedReading"),
            prayerLanguage = if (root.has("prayerLanguage")) {
                PrayerLanguage.valueOf(root.getString("prayerLanguage"))
            } else PrayerLanguage.ARABIC,
        )
    }
}
