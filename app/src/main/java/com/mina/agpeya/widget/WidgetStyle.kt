package com.mina.agpeya.widget

import android.content.Context
import androidx.core.content.edit

private const val PREFERENCES = "agpeya_widgets"
private const val TRANSPARENCY = "background_transparency"

/** How see-through every Agpeya widget's background is: 0 = solid, 1 = fully clear. */
internal fun widgetTransparency(context: Context): Float =
    context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getFloat(TRANSPARENCY, 0f).coerceIn(0f, 1f)

/** Saves the transparency and redraws the placed widgets with it. */
internal suspend fun saveWidgetTransparency(context: Context, transparency: Float) {
    context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        .edit { putFloat(TRANSPARENCY, transparency.coerceIn(0f, 1f)) }
    WidgetRefresh.refreshAll(context)
}

/** The wallpaper's main colour, or null where the phone does not report it (before Android 8.1). */
internal fun wallpaperColor(context: Context): Int? =
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O_MR1) null
    else runCatching {
        android.app.WallpaperManager.getInstance(context)
            .getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
    }.getOrNull()

/**
 * The text colour for a card drawn at [alpha] over the wallpaper: [text] while it still reads well
 * on what shows behind it, otherwise whichever of [light] and [dark] reads better there. With no
 * wallpaper colour, the wallpaper is taken as dark, as most home screens are.
 */
internal fun readableText(text: Int, background: Int, alpha: Float, wallpaper: Int?, light: Int, dark: Int): Int {
    if (alpha >= 1f) return text
    val behind = blend(background, wallpaper ?: DARK_WALLPAPER, alpha)
    if (contrast(text, behind) >= READABLE_CONTRAST) return text
    return if (contrast(light, behind) >= contrast(dark, behind)) light else dark
}

/** [front] drawn at [alpha] over [back], as an opaque colour. */
internal fun blend(front: Int, back: Int, alpha: Float): Int {
    fun mix(shift: Int) =
        ((front ushr shift and 0xFF) * alpha + (back ushr shift and 0xFF) * (1 - alpha)).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
}

/** WCAG contrast ratio of two opaque colours, 1 to 21. */
internal fun contrast(a: Int, b: Int): Double {
    val (high, low) = listOf(luminance(a), luminance(b)).sortedDescending()
    return (high + 0.05) / (low + 0.05)
}

private fun luminance(color: Int): Double {
    fun channel(shift: Int): Double {
        val c = (color ushr shift and 0xFF) / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}

private const val READABLE_CONTRAST = 4.5
private const val DARK_WALLPAPER = 0xFF202020.toInt()
