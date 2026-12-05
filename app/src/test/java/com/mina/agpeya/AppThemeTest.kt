package com.mina.agpeya

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
    @Test
    fun headingSurfaceKeepsReadablePreferredColorsOrUsesContrastingFallback() {
        val textColors = listOf(
            Color(0xFFFFDF9B), Color(0xFF172321), Color(0xFF767676), Color(0xFF777777),
        )
        val surfaces = listOf(Color.White, Color.Black, Color(0xFF243330), Color(0xFFFFFBF4))
        for (text in textColors) {
            for (preferred in surfaces) {
                val surface = readableHeadingSurface(text, preferred)
                val textLuminance = text.luminance()
                val preferredLuminance = preferred.luminance()
                val preferredContrast = (maxOf(textLuminance, preferredLuminance) + 0.05f) /
                    (minOf(textLuminance, preferredLuminance) + 0.05f)
                val surfaceLuminance = surface.luminance()
                val actualContrast = (maxOf(textLuminance, surfaceLuminance) + 0.05f) /
                    (minOf(textLuminance, surfaceLuminance) + 0.05f)
                assertTrue("Heading contrast for $text on $surface was $actualContrast", actualContrast >= 4.5f)
                if (preferredContrast >= 4.5f) assertEquals(preferred, surface)
            }
        }
        assertEquals(Color.Black, readableHeadingSurface(Color(0xFFFFDF9B), Color.White))
    }

    @Test
    fun customSurfaceAndCardColorsAreUsed() {
        val surface = Color(0xFF123456)
        val card = Color(0xFF345678)
        val text = Color(0xFFEEEEEE)
        val palette = appColorScheme(text, Color(0xFF993355), surface, card)
        assertEquals(surface, palette.surface)
        assertEquals(card, palette.surfaceContainerLow)
        assertEquals(card, palette.surfaceVariant)
        assertEquals(text, palette.onSurface)
    }

    @Test
    fun lightAndDarkTextUseContrastingSurfaces() {
        val lightText = Color(0xFFFAF8F3)
        val darkText = Color(0xFF172321)
        val accent = Color(0xFF633CAF)
        val darkPalette = appColorScheme(lightText, accent)
        val lightPalette = appColorScheme(darkText, accent)

        assertEquals(lightText, darkPalette.onSurface)
        assertEquals(lightText, darkPalette.onBackground)
        assertEquals(lightText, darkPalette.onSecondaryContainer)
        assertTrue(darkPalette.surface.luminance() < lightText.luminance())
        assertEquals(darkText, lightPalette.onSurface)
        assertEquals(darkText, lightPalette.onBackground)
        assertEquals(darkText, lightPalette.onSecondaryContainer)
        assertEquals(accent, lightPalette.primary)
        assertTrue(lightPalette.surface.luminance() > darkText.luminance())
    }

    @Test
    fun accentLabelsStayReadableOnSurfacesAndCards() {
        val accents = listOf(
            Color(0xFF633CAF), Color(0xFFFFDF9B), Color(0xFFC8B89A), Color(0xFF00AACC), Color(0xFF767676),
        )
        for (text in listOf(Color(0xFFFAF8F3), Color(0xFFFFDF9B), Color(0xFF172321))) {
            for (accent in accents) {
                val palette = appColorScheme(text, accent)
                for (surface in listOf(palette.surface, palette.surfaceVariant)) {
                    val a = palette.primary.luminance()
                    val b = surface.luminance()
                    val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
                    assertTrue("Accent $accent with $text on $surface was $ratio", ratio >= 4.5f)
                }
            }
        }
        assertEquals(Color(0xFFFFDF9B), appColorScheme(Color(0xFFFAF8F3), Color(0xFFFFDF9B)).primary)
    }

    @Test
    fun selectedColorAndAlphaArePreserved() {
        val color = Color(0x80404080)
        val accent = Color(0xFF235E91)
        val palette = appColorScheme(color, accent)
        assertEquals(color, palette.onSurface)
        assertEquals(accent, palette.primary)
    }

    @Test
    fun opaqueColorsHaveReadableSurfaceContrast() {
        val samples = listOf(
            Color(0xFFFAF8F3), Color.White, Color(0xFFFFDF9B),
            Color(0xFF172321), Color(0xFF573C2A), Color(0xFF243F68),
            Color(0xFF767676), Color(0xFF777777),
        )
        for (text in samples) {
            val palette = appColorScheme(text, Color(0xFF633CAF))
            for (surface in listOf(palette.surface, palette.surfaceVariant)) {
                val a = text.luminance()
                val b = surface.luminance()
                val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
                assertTrue("Contrast for $text on $surface was $ratio", ratio >= 4.5f)
            }
        }
    }

    @Test
    fun accentColorsHaveReadableButtonText() {
        val accents = listOf(
            Color(0xFF633CAF), Color(0xFFFFDF9B), Color(0xFF172321),
            Color(0xFF767676), Color(0xFF00AACC),
        )
        for (accent in accents) {
            val palette = appColorScheme(Color(0xFFFAF8F3), accent)
            val accentLuminance = palette.primary.luminance()
            val textLuminance = palette.onPrimary.luminance()
            val ratio = (maxOf(accentLuminance, textLuminance) + 0.05f) /
                (minOf(accentLuminance, textLuminance) + 0.05f)
            assertTrue("Accent text contrast for $accent was $ratio", ratio >= 4.5f)
        }
    }
}
