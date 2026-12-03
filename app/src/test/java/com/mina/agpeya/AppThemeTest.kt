package com.mina.agpeya

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
    @Test
    fun lightAndDarkTextUseContrastingSurfaces() {
        val lightText = Color(0xFFFAF8F3)
        val darkText = Color(0xFF172321)
        val darkPalette = appColorScheme(lightText)
        val lightPalette = appColorScheme(darkText)

        assertEquals(lightText, darkPalette.onSurface)
        assertEquals(lightText, darkPalette.onBackground)
        assertEquals(lightText, darkPalette.onSecondaryContainer)
        assertTrue(darkPalette.surface.luminance() < lightText.luminance())
        assertEquals(darkText, lightPalette.onSurface)
        assertEquals(darkText, lightPalette.onBackground)
        assertEquals(darkText, lightPalette.onSecondaryContainer)
        assertTrue(lightPalette.surface.luminance() > darkText.luminance())
    }

    @Test
    fun selectedColorAndAlphaArePreserved() {
        val color = Color(0x80404080)
        val palette = appColorScheme(color)
        assertEquals(color, palette.onSurface)
        assertEquals(color, palette.primary)
    }

    @Test
    fun opaqueColorsHaveReadableSurfaceContrast() {
        val samples = listOf(
            Color(0xFFFAF8F3), Color.White, Color(0xFFFFDF9B),
            Color(0xFF172321), Color(0xFF573C2A), Color(0xFF243F68),
            Color(0xFF767676), Color(0xFF777777),
        )
        for (text in samples) {
            val palette = appColorScheme(text)
            for (surface in listOf(palette.surface, palette.surfaceVariant)) {
                val a = text.luminance()
                val b = surface.luminance()
                val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
                assertTrue("Contrast for $text on $surface was $ratio", ratio >= 4.5f)
            }
        }
    }
}
