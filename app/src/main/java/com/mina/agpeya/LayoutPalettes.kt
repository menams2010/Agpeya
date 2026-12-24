package com.mina.agpeya

import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.AppLayoutStyle.*

/** Light and dark colors of a designed layout (sets 1–10); [designedDark] is the look the design shows first. */
internal class DesignedPalette(val light: LayoutPalette, val dark: LayoutPalette, val designedDark: Boolean) {
    val original: LayoutPalette get() = if (designedDark) dark else light
    val counterpart: LayoutPalette get() = if (designedDark) light else dark
}

private const val LIGHT_TEXT = 0xFF2B2118
private const val DARK_TEXT = 0xFFF3EBDD
private const val LIGHT_SURFACE = 0xFFF7F1E6
private const val DARK_SURFACE = 0xFF1C1712

private fun tone(accent: Long, text: Long, surface: Long, dark: Boolean): LayoutPalette =
    tone(accent.toInt(), text.toInt(), surface.toInt(), dark)

private fun tone(accent: Int, text: Int, surface: Int, dark: Boolean): LayoutPalette {
    val card = mixColors(surface, text, if (dark) 0.10f else 0.07f)
    return LayoutPalette(accent, text, surface, card, text, surface, 0.8f)
}

/**
 * Every layout keeps a background of its own, so choosing one always changes the screen. Where a designed layout
 * would repeat a background already used (by an original layout or an earlier designed one), it is tinted a few
 * percent toward the layout's accent (or shaded) until it is unique.
 */
private fun Map<AppLayoutStyle, DesignedPalette>.withDistinctSurfaces(): Map<AppLayoutStyle, DesignedPalette> {
    val originals = AppLayoutStyle.entries.filter { it !in this }
    val used = listOf(false, true).associateWith { dark -> originals.map { layoutPalette(it, dark).surface }.toMutableSet() }
    fun unique(palette: LayoutPalette, dark: Boolean): LayoutPalette {
        val taken = used.getValue(dark)
        // Tints toward the accent while the text stays readable on it, then shades toward black or white,
        // which only raises the contrast.
        val tinted = (0..8).map { tone(palette.accent, palette.text, mixColors(palette.surface, palette.accent, 0.03f * it), dark) }
            .filter { colorContrast(it.text, it.surface) >= 4.5f && colorContrast(it.text, it.card) >= 4.5f }
        val shaded = (1..40).map { tone(palette.accent, palette.text, mixColors(palette.surface, if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt(), 0.02f * it), dark) }
        val chosen = (tinted + shaded).first { it.surface !in taken }
        taken += chosen.surface
        return if (chosen.surface == palette.surface) palette else chosen
    }
    return mapValues { (_, designed) ->
        DesignedPalette(unique(designed.light, false), unique(designed.dark, true), designed.designedDark)
    }
}

private fun designed(
    lightAccent: Long,
    darkAccent: Long,
    lightSurface: Long = LIGHT_SURFACE,
    darkSurface: Long = DARK_SURFACE,
    designedDark: Boolean = false,
) = DesignedPalette(
    tone(lightAccent, LIGHT_TEXT, lightSurface, dark = false),
    tone(darkAccent, DARK_TEXT, darkSurface, dark = true),
    designedDark,
)

private const val GOLD = 0xFF8A6416
private const val NIGHT_GOLD = 0xFFE0B25E
private const val NIGHT_BLUE = 0xFF0F1E4A
private const val SNOW = 0xFFEEF3FA

internal val designedPalettes: Map<AppLayoutStyle, DesignedPalette> = mapOf(
    ICONOSTASIS to designed(0xFF7A1F1F, 0xFFE6B85C, designedDark = true),
    DAY_PATH to designed(GOLD, NIGHT_GOLD),
    MANUSCRIPT to designed(0xFF8B1E1E, 0xFFE8A87C, 0xFFF4E8CC, 0xFF201810),
    SUN_ARC to designed(0xFFB45309, 0xFFF59E0B, 0xFFFBF3E4),
    TIME_RING to designed(GOLD, NIGHT_GOLD),
    CHANGING_SKY to designed(0xFF1E4E8C, 0xFF93C5FD, 0xFFEEF3FA, 0xFF0B1426),
    PICTURE_VERSE to designed(GOLD, NIGHT_GOLD, designedDark = true),
    STAINED_GLASS to designed(GOLD, 0xFFF2C94C, designedDark = true),
    EAST_COMPASS to designed(0xFF0F766E, 0xFF5EEAD4, 0xFFF1F5F2, 0xFF0E1A18),
    COPTIC_CROSS to designed(0xFF9F1239, 0xFFFDA4AF),
    DAY_JOURNEY to designed(GOLD, NIGHT_GOLD),
    BENTO to designed(0xFF7C4A1E, NIGHT_GOLD),
    DAY_NIGHT to designed(0xFF3B4A8C, 0xFFC7B8FF, 0xFFF4F1EA, 0xFF121528),
    HOUR_PICTURES to designed(GOLD, NIGHT_GOLD),
    POSTER to designed(0xFFB91C1C, 0xFFFCA5A5),
    COVERFLOW to designed(GOLD, NIGHT_GOLD, designedDark = true),
    STORIES to designed(0xFF9D174D, 0xFFF9A8D4),
    FROSTED_GLASS to designed(GOLD, NIGHT_GOLD, designedDark = true),
    COPTIC_ICON to designed(GOLD, NIGHT_GOLD, designedDark = true),
    SANCTUARY_LAMPS to designed(0xFFA16207, 0xFFF2C94C, designedDark = true),
    COPTIC_ARABIC to designed(0xFF7A1F1F, 0xFFE6B85C),
    MONASTERY_DOMES to designed(GOLD, NIGHT_GOLD, 0xFFF6E7CC),
    CENSER to designed(0xFF92400E, 0xFFF5B971, designedDark = true),
    COPTIC_TEXTILE to designed(0xFF9A3412, 0xFFFDBA74),
    SYNAXARIUM to designed(0xFF7A1F1F, 0xFFE6B85C),
    CHURCH_DOME to designed(GOLD, 0xFFF2C94C, designedDark = true),
    AGPEYA_BOOK to designed(0xFF991B1B, 0xFFFCA5A5),
    CAVE_CHURCH to designed(0xFF78350F, 0xFFF5B971, designedDark = true),
    BELL_TOWER to designed(GOLD, NIGHT_GOLD),
    COPTIC_NUMERALS to designed(0xFF7A1F1F, 0xFFE6B85C),
    PALM_BRANCH to designed(0xFF3F6212, 0xFFA3E635, 0xFFF4F3E6, 0xFF121A0E),
    HANGING_CHURCH to designed(0xFF7C2D12, 0xFFFDBA74),
    HOLY_FAMILY to designed(0xFFB45309, 0xFFF59E0B, 0xFFFBF3E4),
    SANCTUARY_CURTAIN to designed(0xFF9F1239, 0xFFF2C94C, darkSurface = 0xFF2A0E0E, designedDark = true),
    LECTERN to designed(0xFF78350F, 0xFFF5B971),
    THUMB_INDEX to designed(0xFF991B1B, 0xFFFCA5A5),
    SALVATION_EVENTS to designed(0xFF7A1F1F, 0xFFE6B85C),
    FULL_SCREEN to designed(GOLD, NIGHT_GOLD, designedDark = true),
    SEARCH_FIRST to designed(GOLD, NIGHT_GOLD),
    PRAYER_MAP to designed(0xFF3F6212, 0xFF86EFAC),
    QUIET_NIGHT to designed(0xFF3730A3, 0xFFC7D2FE, 0xFFF1F0F8, 0xFF13122B, designedDark = true),
    KIDS to designed(0xFF15803D, 0xFF86EFAC, 0xFFFFF7E0, 0xFF16200F),
    LARGE_TEXT to designed(GOLD, 0xFFF2C94C, 0xFFFFFDF7),
    BETHLEHEM_CAVE to designed(0xFF92400E, 0xFFF2C94C, darkSurface = 0xFF14182B, designedDark = true),
    KIAHK_NIGHTS to designed(0xFF7A1F1F, 0xFFF2C94C, darkSurface = 0xFF1A1020, designedDark = true),
    CHRISTMAS_TREE to designed(0xFF166534, 0xFFF2C94C, darkSurface = 0xFF0F1A14, designedDark = true),
    SNOW_GLOBE to designed(0xFF1E40AF, 0xFF93C5FD, SNOW, NIGHT_BLUE),
    FROSTED_WINDOW to designed(0xFF1E3A8A, 0xFFBFDBFE, SNOW, NIGHT_BLUE),
    SNOW_MODE to designed(0xFF1E40AF, 0xFF93C5FD, SNOW, NIGHT_BLUE),
    BETHLEHEM_VILLAGE to designed(0xFFB91C1C, 0xFFF2C94C, SNOW, NIGHT_BLUE, designedDark = true),
    GREETING_CARD to designed(0xFFB91C1C, 0xFFFCA5A5, 0xFFFBF5E6, 0xFF2A0E0E),
    SNOW_STEPS to designed(0xFFB91C1C, 0xFFFCA5A5, SNOW, NIGHT_BLUE),
    SNOWFLAKE to designed(0xFF1E40AF, 0xFFF2C94C, SNOW, NIGHT_BLUE, designedDark = true),
).withDistinctSurfaces()
