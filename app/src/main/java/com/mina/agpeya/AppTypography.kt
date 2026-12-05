package com.mina.agpeya

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ReaderFontStyle

internal fun readerTextStyle(
    base: TextStyle,
    settings: ReaderFontSettings,
    shadow: Shadow?,
    heading: Boolean = false,
): TextStyle {
    val family = if (settings.importedFont != null && base.fontFamily != null) {
        base.fontFamily
    } else when (settings.family) {
        ReaderFontFamily.DEFAULT -> FontFamily.Default
        ReaderFontFamily.SERIF -> FontFamily.Serif
        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
    }
    val weight = when (settings.style) {
        ReaderFontStyle.REGULAR, ReaderFontStyle.ITALIC -> FontWeight.Normal
        ReaderFontStyle.BOLD, ReaderFontStyle.BOLD_ITALIC -> FontWeight.Bold
    }
    val fontStyle = when (settings.style) {
        ReaderFontStyle.REGULAR, ReaderFontStyle.BOLD -> FontStyle.Normal
        ReaderFontStyle.ITALIC, ReaderFontStyle.BOLD_ITALIC -> FontStyle.Italic
    }
    return base.copy(
        fontFamily = family,
        fontWeight = if (heading) FontWeight.Bold else weight,
        fontStyle = fontStyle,
        fontSize = base.fontSize * settings.scale,
        lineHeight = if (base.lineHeight.isSp) base.lineHeight * settings.scale else base.lineHeight,
        color = Color(settings.color),
        shadow = shadow,
    )
}
