package com.mina.agpeya

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.mina.agpeya.data.ReaderFontFamily
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ReaderFontStyle

internal fun appTypography(base: Typography, settings: ReaderFontSettings): Typography {
    val family = when (settings.family) {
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
    fun TextStyle.adjusted() = copy(
        fontFamily = family,
        fontWeight = weight,
        fontStyle = fontStyle,
        fontSize = fontSize * settings.scale,
        lineHeight = lineHeight * settings.scale,
    )
    return base.copy(
        displayLarge = base.displayLarge.adjusted(),
        displayMedium = base.displayMedium.adjusted(),
        displaySmall = base.displaySmall.adjusted(),
        headlineLarge = base.headlineLarge.adjusted(),
        headlineMedium = base.headlineMedium.adjusted(),
        headlineSmall = base.headlineSmall.adjusted(),
        titleLarge = base.titleLarge.adjusted(),
        titleMedium = base.titleMedium.adjusted(),
        titleSmall = base.titleSmall.adjusted(),
        bodyLarge = base.bodyLarge.adjusted(),
        bodyMedium = base.bodyMedium.adjusted(),
        bodySmall = base.bodySmall.adjusted(),
        labelLarge = base.labelLarge.adjusted(),
        labelMedium = base.labelMedium.adjusted(),
        labelSmall = base.labelSmall.adjusted(),
    )
}
