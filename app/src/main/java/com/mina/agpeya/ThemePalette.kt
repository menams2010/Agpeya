package com.mina.agpeya

import android.content.ContentResolver
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.DEFAULT_APP_ACCENT_COLOR
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.isDarkColor

internal data class SuggestedInterfaceTheme(
    val dark: Boolean,
    val accent: Int,
    val text: Int,
    val surface: Int,
    val card: Int,
)

internal data class SuggestedReadingStyle(
    val darkOverlay: Boolean,
    val text: Int,
    val overlay: Int,
    val opacity: Float,
)

/** The original colors each app layout was designed with; applied when a layout is chosen, then freely editable. */
internal data class LayoutPalette(
    val accent: Int,
    val text: Int,
    val surface: Int,
    val card: Int,
    val reader: Int,
    val overlay: Int,
    val opacity: Float,
)

/** The colors each app layout was designed with, in its original look (light or dark). */
internal fun layoutPalette(style: AppLayoutStyle): LayoutPalette = when (style) {
    AppLayoutStyle.GRID -> LayoutPalette(
        DEFAULT_APP_ACCENT_COLOR, 0xFFFAF8F3.toInt(), 0xFF111B1A.toInt(), 0xFF243330.toInt(),
        0xFFFAF8F3.toInt(), 0xFF000000.toInt(), 0.65f,
    )
    AppLayoutStyle.TODAY -> LayoutPalette(
        0xFF9A6D1F.toInt(), 0xFF2B2118.toInt(), 0xFFF7F2EA.toInt(), 0xFFEADFCB.toInt(),
        0xFF2B2118.toInt(), 0xFFF7F2EA.toInt(), 0.8f,
    )
    AppLayoutStyle.IMMERSIVE -> LayoutPalette(
        0xFFE6C27A.toInt(), 0xFFFFF8E7.toInt(), 0xFF1A1408.toInt(), 0xFF2C2312.toInt(),
        0xFFFFF8E7.toInt(), 0xFF000000.toInt(), 0.55f,
    )
    AppLayoutStyle.PRAYER_BOOK -> LayoutPalette(
        0xFF7A1F1F.toInt(), 0xFF3A2A1A.toInt(), 0xFFF6E7C8.toInt(), 0xFFFBF7EF.toInt(),
        0xFF3A2A1A.toInt(), 0xFFF6E7C8.toInt(), 0.85f,
    )
    AppLayoutStyle.DASHBOARD -> LayoutPalette(
        0xFF2F5D8A.toInt(), 0xFF1D2733.toInt(), 0xFFEEF1F4.toInt(), 0xFFDFE6EE.toInt(),
        0xFF0B1D33.toInt(), 0xFFEEF1F4.toInt(), 0.8f,
    )
    AppLayoutStyle.MINIMAL -> LayoutPalette(
        0xFFC2410C.toInt(), 0xFF111111.toInt(), 0xFFFFFFFF.toInt(), 0xFFF6F6F6.toInt(),
        0xFF111111.toInt(), 0xFFFFFFFF.toInt(), 0.9f,
    )
    AppLayoutStyle.DAY_CLOCK -> LayoutPalette(
        0xFFD4A5FF.toInt(), 0xFFF1E9FF.toInt(), 0xFF120B1D.toInt(), 0xFF2A1D3F.toInt(),
        0xFFF1E9FF.toInt(), 0xFF120B1D.toInt(), 0.7f,
    )
    AppLayoutStyle.GOLD_NIGHT -> LayoutPalette(
        0xFFE2B55C.toInt(), 0xFFF5EEDF.toInt(), 0xFF0F0E0C.toInt(), 0xFF1E1B16.toInt(),
        0xFFF5EEDF.toInt(), 0xFF0F0E0C.toInt(), 0.82f,
    )
}

internal val LayoutPalette.isDark: Boolean get() = isDarkColor(surface)

/** The opposite look of each layout's original palette, keeping the layout's character. */
private fun counterpartPalette(style: AppLayoutStyle): LayoutPalette = when (style) {
    AppLayoutStyle.GRID -> LayoutPalette(
        0xFF5B3A9E.toInt(), 0xFF14201E.toInt(), 0xFFF2F6F5.toInt(), 0xFFDFE8E6.toInt(),
        0xFF14201E.toInt(), 0xFFF2F6F5.toInt(), 0.8f,
    )
    AppLayoutStyle.TODAY -> LayoutPalette(
        0xFFE0B25E.toInt(), 0xFFF3EBDD.toInt(), 0xFF1C1712.toInt(), 0xFF2B241B.toInt(),
        0xFFF3EBDD.toInt(), 0xFF1C1712.toInt(), 0.75f,
    )
    AppLayoutStyle.IMMERSIVE -> LayoutPalette(
        0xFF8A6416.toInt(), 0xFF2A2010.toInt(), 0xFFFBF5E6.toInt(), 0xFFF0E5C8.toInt(),
        0xFF2A2010.toInt(), 0xFFFBF5E6.toInt(), 0.75f,
    )
    AppLayoutStyle.PRAYER_BOOK -> LayoutPalette(
        0xFFE08A7A.toInt(), 0xFFF3E6CF.toInt(), 0xFF1E1610.toInt(), 0xFF2E2219.toInt(),
        0xFFF3E6CF.toInt(), 0xFF1E1610.toInt(), 0.8f,
    )
    AppLayoutStyle.DASHBOARD -> LayoutPalette(
        0xFF7FB2E5.toInt(), 0xFFE6EDF5.toInt(), 0xFF0F1722.toInt(), 0xFF1B2635.toInt(),
        0xFFE6EDF5.toInt(), 0xFF0F1722.toInt(), 0.8f,
    )
    AppLayoutStyle.MINIMAL -> LayoutPalette(
        0xFFFB923C.toInt(), 0xFFF2F2F2.toInt(), 0xFF0A0A0A.toInt(), 0xFF1A1A1A.toInt(),
        0xFFF2F2F2.toInt(), 0xFF0A0A0A.toInt(), 0.9f,
    )
    AppLayoutStyle.DAY_CLOCK -> LayoutPalette(
        0xFF6B2FB3.toInt(), 0xFF21143A.toInt(), 0xFFF6F1FF.toInt(), 0xFFE9DFFA.toInt(),
        0xFF21143A.toInt(), 0xFFF6F1FF.toInt(), 0.75f,
    )
    AppLayoutStyle.GOLD_NIGHT -> LayoutPalette(
        0xFF8C6414.toInt(), 0xFF2A2214.toInt(), 0xFFFBF7EE.toInt(), 0xFFF1E8D5.toInt(),
        0xFF2A2214.toInt(), 0xFFFBF7EE.toInt(), 0.8f,
    )
}

/** The layout's light or dark palette. */
internal fun layoutPalette(style: AppLayoutStyle, dark: Boolean): LayoutPalette {
    val original = layoutPalette(style)
    return if (original.isDark == dark) original else counterpartPalette(style)
}

internal fun resolveDark(mode: ThemeMode, systemDark: Boolean): Boolean = when (mode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.AUTO -> systemDark
}

internal fun applyLayoutPalette(
    settings: ReaderFontSettings,
    style: AppLayoutStyle,
    dark: Boolean = layoutPalette(style).isDark,
): ReaderFontSettings {
    val palette = layoutPalette(style, dark)
    return settings.copy(
        layoutStyle = style,
        accentColor = palette.accent,
        uiTextColor = palette.text,
        surfaceColor = palette.surface,
        cardColor = palette.card,
        color = palette.reader,
        overlayColor = palette.overlay,
        backgroundTransparency = palette.opacity,
        shadowColor = null,
    )
}

internal fun applyReadingSuggestion(settings: ReaderFontSettings, style: SuggestedReadingStyle): ReaderFontSettings =
    settings.copy(
        color = style.text,
        uiTextColor = settings.uiTextColor ?: settings.color,
        overlayColor = style.overlay,
        backgroundTransparency = style.opacity,
    )

internal fun suggestReadingStyles(palette: List<Int>): List<SuggestedReadingStyle> {
    if (palette.isEmpty()) return emptyList()
    val background = palette.first()
    return listOf(true, false).map { darkOverlay ->
        val overlay = mixWith(background, if (darkOverlay) 0xFF000000.toInt() else 0xFFFFFFFF.toInt(), 0.9f)
        val text = if (darkOverlay) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        var opacity = 0.0f
        val worstBackground = if (darkOverlay) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        while (opacity < 1f && colorContrast(text, mixWith(worstBackground, overlay, opacity)) < 4.5f) {
            opacity = (opacity + 0.01f).coerceAtMost(1f)
        }
        SuggestedReadingStyle(darkOverlay, text, overlay, (opacity + 0.02f).coerceAtMost(1f))
    }
}

private fun mixWith(color: Int, target: Int, amount: Float): Int {
    fun channel(shift: Int): Int {
        val source = color ushr shift and 0xFF
        val destination = target ushr shift and 0xFF
        return (source + (destination - source) * amount).toInt().coerceIn(0, 255)
    }
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

internal fun colorContrast(first: Int, second: Int): Float {
    val a = Color(first).luminance()
    val b = Color(second).luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

internal fun suggestInterfaceThemes(palette: List<Int>): List<SuggestedInterfaceTheme> {
    if (palette.isEmpty()) return emptyList()
    val background = palette.first()
    val accentSource = palette.maxBy { color ->
        val channels = listOf(color ushr 16 and 0xFF, color ushr 8 and 0xFF, color and 0xFF)
        channels.max() - channels.min()
    }
    return listOf(false, true).map { dark ->
        val end = if (dark) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        val opposite = if (dark) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        val surface = mixWith(background, end, if (dark) 0.90f else 0.94f)
        val card = mixWith(background, end, if (dark) 0.78f else 0.85f)
        var accent = accentSource or (0xFF shl 24)
        while (colorContrast(accent, surface) < 4.5f || colorContrast(accent, card) < 4.5f) {
            val next = mixWith(accent, opposite, 0.2f)
            if (next == accent) {
                accent = opposite
                break
            }
            accent = next
        }
        SuggestedInterfaceTheme(dark, accent, opposite, surface, card)
    }
}

private data class ColorBucket(
    var count: Int = 0,
    var red: Int = 0,
    var green: Int = 0,
    var blue: Int = 0,
)

internal fun colorPaletteFromPixels(pixels: IntArray, maxColors: Int = 5): List<Int> {
    require(maxColors > 0) { "Palette size must be positive" }
    val buckets = HashMap<Int, ColorBucket>()
    pixels.forEach { pixel ->
        val alpha = pixel ushr 24 and 0xFF
        if (alpha < 128) return@forEach
        val red = pixel ushr 16 and 0xFF
        val green = pixel ushr 8 and 0xFF
        val blue = pixel and 0xFF
        val key = (red shr 4 shl 8) or (green shr 4 shl 4) or (blue shr 4)
        val bucket = buckets.getOrPut(key, ::ColorBucket)
        bucket.count++
        bucket.red += red
        bucket.green += green
        bucket.blue += blue
    }

    val colors = buckets.values
        .sortedByDescending(ColorBucket::count)
        .map { bucket ->
            val red = bucket.red / bucket.count
            val green = bucket.green / bucket.count
            val blue = bucket.blue / bucket.count
            (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
        }
    val selected = mutableListOf<Int>()
    colors.forEach { color ->
        if (selected.size < maxColors && selected.all { colorDistanceSquared(it, color) >= 900 }) {
            selected += color
        }
    }
    if (selected.size < maxColors) {
        colors.filterNot(selected::contains).take(maxColors - selected.size).forEach(selected::add)
    }
    return selected
}

private fun colorDistanceSquared(first: Int, second: Int): Int {
    val red = (first ushr 16 and 0xFF) - (second ushr 16 and 0xFF)
    val green = (first ushr 8 and 0xFF) - (second ushr 8 and 0xFF)
    val blue = (first and 0xFF) - (second and 0xFF)
    return red * red + green * green + blue * blue
}

internal fun harmoniousBackgroundColors(palette: List<Int>): List<Int> =
    buildList {
        palette.forEach { color ->
            add(color or (0xFF shl 24))
            for (target in listOf(0, 255)) {
                fun blend(channel: Int): Int = (channel + target * 2) / 3
                val red = blend(color ushr 16 and 0xFF)
                val green = blend(color ushr 8 and 0xFF)
                val blue = blend(color and 0xFF)
                add((0xFF shl 24) or (red shl 16) or (green shl 8) or blue)
            }
        }
    }.distinct()

internal fun extractBackgroundPalette(resources: Resources, imageResource: Int): List<Int> {
    val options = BitmapFactory.Options().apply { inSampleSize = 8 }
    val bitmap = requireNotNull(BitmapFactory.decodeResource(resources, imageResource, options)) {
        "Unable to decode the selected reading background"
    }
    return bitmap.usePalette()
}

internal fun extractPhotoPalette(contentResolver: ContentResolver, imageUri: Uri): List<Int> {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    contentResolver.openInputStream(imageUri).use { input ->
        requireNotNull(input) { "Unable to open the selected photo" }
        BitmapFactory.decodeStream(input, null, bounds)
    }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected file is not a supported image" }
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 256 || bounds.outHeight / sampleSize > 256) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bitmap = contentResolver.openInputStream(imageUri).use { input ->
        requireNotNull(input) { "Unable to open the selected photo" }
        requireNotNull(BitmapFactory.decodeStream(input, null, options)) {
            "The selected file is not a supported image"
        }
    }
    return bitmap.usePalette()
}

private fun Bitmap.usePalette(): List<Int> = try {
    val step = maxOf(1, maxOf(width, height) / 96)
    val pixels = buildList {
        for (y in 0 until height step step) {
            for (x in 0 until width step step) add(getPixel(x, y))
        }
    }
    colorPaletteFromPixels(pixels.toIntArray())
} finally {
    recycle()
}
