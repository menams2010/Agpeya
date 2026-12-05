package com.mina.agpeya

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ReaderFontStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class AppTypographyTest {
    @Test
    fun prayerTextUsesSelectedAppearanceAndScalesLineHeight() {
        val base = Typography().bodyLarge
        val settings = ReaderFontSettings(
            scale = 1.6f,
            family = ReaderFontFamily.MONOSPACE,
            style = ReaderFontStyle.BOLD_ITALIC,
            color = 0xFF345678.toInt(),
        )
        val shadow = Shadow(Color.Red, Offset(0f, 2f), 4f)
        val result = readerTextStyle(base, settings, shadow)

        assertEquals(base.fontSize * settings.scale, result.fontSize)
        assertEquals(base.lineHeight * settings.scale, result.lineHeight)
        assertEquals(FontFamily.Monospace, result.fontFamily)
        assertEquals(FontWeight.Bold, result.fontWeight)
        assertEquals(FontStyle.Italic, result.fontStyle)
        assertEquals(Color(settings.color), result.color)
        assertEquals(shadow, result.shadow)
    }

    @Test
    fun prayerTextCanRenderWithoutShadow() {
        val result = readerTextStyle(Typography().bodyLarge, ReaderFontSettings(), null)

        assertEquals(null, result.shadow)
    }

    @Test
    fun eachFamilyAndStyleIsMappedCorrectlyAndHeadingsStayBold() {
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
                val settings = ReaderFontSettings(family = family, style = style)
                val result = readerTextStyle(Typography().bodyLarge, settings, Shadow())
                val heading = readerTextStyle(Typography().titleMedium, settings, Shadow(), heading = true)
                assertEquals(expectedFamily, result.fontFamily)
                assertEquals(expectedStyle.first, result.fontWeight)
                assertEquals(expectedStyle.second, result.fontStyle)
                assertEquals(FontWeight.Bold, heading.fontWeight)
                assertEquals(expectedStyle.second, heading.fontStyle)
            }
        }
    }
}
