package com.mina.agpeya

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ReaderFontStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class AppTypographyTest {
    private fun styles(typography: Typography): List<TextStyle> = listOf(
        typography.displayLarge, typography.displayMedium, typography.displaySmall,
        typography.headlineLarge, typography.headlineMedium, typography.headlineSmall,
        typography.titleLarge, typography.titleMedium, typography.titleSmall,
        typography.bodyLarge, typography.bodyMedium, typography.bodySmall,
        typography.labelLarge, typography.labelMedium, typography.labelSmall,
    )

    @Test
    fun allTextStylesUseTheSelectedFontAndScale() {
        val base = Typography()
        val settings = ReaderFontSettings(
            scale = 1.6f,
            family = ReaderFontFamily.MONOSPACE,
            style = ReaderFontStyle.BOLD_ITALIC,
        )
        val result = appTypography(base, settings)

        styles(base).zip(styles(result)).forEach { (original, adjusted) ->
            assertEquals(original.fontSize * settings.scale, adjusted.fontSize)
            assertEquals(original.lineHeight * settings.scale, adjusted.lineHeight)
            assertEquals(FontFamily.Monospace, adjusted.fontFamily)
            assertEquals(FontWeight.Bold, adjusted.fontWeight)
            assertEquals(FontStyle.Italic, adjusted.fontStyle)
            assertEquals(original.color, adjusted.color)
            assertEquals(original.shadow, adjusted.shadow)
        }
    }

    @Test
    fun eachFamilyAndStyleIsMappedCorrectly() {
        val families = mapOf(
            ReaderFontFamily.DEFAULT to FontFamily.Default,
            ReaderFontFamily.SERIF to FontFamily.Serif,
            ReaderFontFamily.MONOSPACE to FontFamily.Monospace,
        )
        val styles = mapOf(
            ReaderFontStyle.REGULAR to (FontWeight.Normal to FontStyle.Normal),
            ReaderFontStyle.BOLD to (FontWeight.Bold to FontStyle.Normal),
            ReaderFontStyle.ITALIC to (FontWeight.Normal to FontStyle.Italic),
            ReaderFontStyle.BOLD_ITALIC to (FontWeight.Bold to FontStyle.Italic),
        )
        for ((family, expectedFamily) in families) {
            for ((style, expectedStyle) in styles) {
                val result = appTypography(Typography(), ReaderFontSettings(family = family, style = style))
                assertEquals(expectedFamily, result.bodyLarge.fontFamily)
                assertEquals(expectedStyle.first, result.bodyLarge.fontWeight)
                assertEquals(expectedStyle.second, result.bodyLarge.fontStyle)
            }
        }
    }
}
