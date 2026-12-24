package com.mina.agpeya

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.hasDarkColors

class ThemePaletteTest {
    @Test
    fun everyLayoutAppliesItsOwnReadableOriginalColorsAndKeepsFonts() {
        val initial = ReaderFontSettings(scale = 1.3f, importedFont = "my.ttf", shadowColor = 0xFF00FF00.toInt())
        AppLayoutStyle.entries.forEach { style ->
            val palette = layoutPalette(style)
            val result = applyLayoutPalette(initial, style)
            assertEquals(style, result.layoutStyle)
            assertEquals(palette.accent, result.accentColor)
            assertEquals(palette.surface, result.surfaceColor)
            assertEquals(palette.reader, result.color)
            assertEquals(null, result.shadowColor)
            assertEquals(1.3f, result.scale)
            assertEquals("my.ttf", result.importedFont)
            assertTrue(style.name, colorContrast(palette.text, palette.surface) >= 4.5f)
            assertTrue(style.name, colorContrast(palette.text, palette.card) >= 4.5f)
            assertTrue(style.name, colorContrast(palette.reader, palette.overlay) >= 4.5f)
        }
        assertEquals(AppLayoutStyle.entries.size, AppLayoutStyle.entries.map { layoutPalette(it).surface }.distinct().size)
    }

    @Test
    fun everyLayoutHasReadableLightAndDarkPalettes() {
        listOf(false, true).forEach { dark ->
            AppLayoutStyle.entries.forEach { style ->
                val palette = layoutPalette(style, dark)
                val name = "${style.name} dark=$dark"
                assertEquals(name, dark, palette.isDark)
                assertTrue(name, colorContrast(palette.text, palette.surface) >= 4.5f)
                assertTrue(name, colorContrast(palette.text, palette.card) >= 4.5f)
                assertTrue(name, colorContrast(palette.reader, palette.overlay) >= 4.5f)
                val applied = applyLayoutPalette(ReaderFontSettings(), style, dark)
                assertEquals(name, dark, applied.hasDarkColors)
            }
            assertEquals(
                AppLayoutStyle.entries.size,
                AppLayoutStyle.entries.map { layoutPalette(it, dark).surface }.distinct().size,
            )
        }
        assertEquals(false, resolveDark(ThemeMode.LIGHT, systemDark = true))
        assertEquals(true, resolveDark(ThemeMode.DARK, systemDark = false))
        assertEquals(true, resolveDark(ThemeMode.AUTO, systemDark = true))
    }
    @Test
    fun readingSuggestionPreservesInterfaceTextAndOtherSettings() {
        val initial = ReaderFontSettings(color = 0xFF123456.toInt(), uiTextColor = null)
        val style = suggestReadingStyles(listOf(0xFF987654.toInt())).first()
        val result = applyReadingSuggestion(initial, style)
        assertEquals(initial.color, result.uiTextColor)
        assertEquals(style.text, result.color)
        assertEquals(style.overlay, result.overlayColor)
        assertEquals(style.opacity, result.backgroundTransparency)
        assertEquals(initial.accentColor, result.accentColor)
        val custom = initial.copy(uiTextColor = 0xFF112233.toInt())
        assertEquals(custom.uiTextColor, applyReadingSuggestion(custom, style).uiTextColor)
    }

    @Test
    fun readingSuggestionsContrastAgainstEveryPossibleBackgroundPixel() {
        val backgrounds = listOf(
            0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF767676.toInt(),
            0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(),
        )
        assertTrue(suggestReadingStyles(emptyList()).isEmpty())
        backgrounds.forEach { source ->
            val suggestions = suggestReadingStyles(listOf(source))
            assertEquals(listOf(true, false), suggestions.map { it.darkOverlay })
            suggestions.forEach { suggestion ->
                for (red in 0..255 step 17) {
                    for (green in 0..255 step 17) {
                        for (blue in 0..255 step 17) {
                            fun blend(channel: Int, shift: Int): Int {
                                val overlay = suggestion.overlay ushr shift and 0xFF
                                return (channel * (1f - suggestion.opacity) + overlay * suggestion.opacity).toInt()
                            }
                            val blended = (0xFF shl 24) or (blend(red, 16) shl 16) or
                                (blend(green, 8) shl 8) or blend(blue, 0)
                            assertTrue("Reading contrast for $source on $blended", colorContrast(suggestion.text, blended) >= 4.5f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun interfaceThemesFollowBackgroundAndKeepTextAndAccentReadable() {
        val backgrounds = listOf(
            0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF767676.toInt(),
            0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(),
            0xFFDAB895.toInt(),
        )
        assertTrue(suggestInterfaceThemes(emptyList()).isEmpty())
        backgrounds.forEach { color ->
            val themes = suggestInterfaceThemes(listOf(color))
            assertEquals(listOf(false, true), themes.map { it.dark })
            themes.forEach { theme ->
                listOf(theme.surface, theme.card).forEach { background ->
                    assertTrue("Text contrast for $color on $background", colorContrast(theme.text, background) >= 4.5f)
                    assertTrue("Accent contrast for $color on $background", colorContrast(theme.accent, background) >= 4.5f)
                }
            }
        }
        assertTrue(
            suggestInterfaceThemes(listOf(0xFFFF0000.toInt())).first().card !=
                suggestInterfaceThemes(listOf(0xFF0000FF.toInt())).first().card,
        )
    }

    @Test
    fun suggestionsContainBackgroundColorsAndTheirLightAndDarkVariants() {
        assertEquals(
            listOf(0xFF336699.toInt(), 0xFF112233.toInt(), 0xFFBBCCDD.toInt()),
            harmoniousBackgroundColors(listOf(0xFF336699.toInt())),
        )
        assertEquals(emptyList<Int>(), harmoniousBackgroundColors(emptyList()))
        assertEquals(2, harmoniousBackgroundColors(listOf(0xFF000000.toInt())).size)
    }

    @Test
    fun returnsMostFrequentDistinctOpaqueColors() {
        val pixels = intArrayOf(
            0xFFFF0000.toInt(),
            0xFFFF0000.toInt(),
            0xFFFF0000.toInt(),
            0xFF0000FF.toInt(),
            0xFF0000FF.toInt(),
            0x00FFFFFF,
        )

        assertEquals(
            listOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt()),
            colorPaletteFromPixels(pixels),
        )
    }

    /** Below this the see-through cards of the home designs turn solid. */
    @Test
    fun everyDesignsWordsAreReadableOnItsOwnOverlay() {
        AppLayoutStyle.entries.forEach { style ->
            listOf(false, true).forEach { dark ->
                val palette = layoutPalette(style, dark)
                assertTrue("$style dark=$dark", colorContrast(palette.text, palette.overlay) >= 4.5f)
            }
        }
    }
}
