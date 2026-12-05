package com.mina.agpeya

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

internal fun readableHeadingSurface(textColor: Color, preferredSurface: Color): Color {
    val textLuminance = textColor.copy(alpha = 1f).luminance()
    val surface = preferredSurface.copy(alpha = 1f)
    val surfaceLuminance = surface.luminance()
    val contrast = (maxOf(textLuminance, surfaceLuminance) + 0.05f) /
        (minOf(textLuminance, surfaceLuminance) + 0.05f)
    if (contrast >= 4.5f) return surface
    return if ((textLuminance + 0.05f) / 0.05f >= 1.05f / (textLuminance + 0.05f)) {
        Color.Black
    } else {
        Color.White
    }
}

private fun contrastBetween(first: Color, second: Color): Float {
    val a = first.copy(alpha = 1f).luminance()
    val b = second.copy(alpha = 1f).luminance()
    return (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
}

/** Keeps the chosen accent when labels drawn with it stay readable; otherwise blends it toward the text color. */
internal fun readableAccent(accent: Color, textColor: Color, surfaces: List<Color>): Color {
    for (step in 0..10) {
        val candidate = lerp(accent.copy(alpha = 1f), textColor.copy(alpha = 1f), step / 10f)
        if (surfaces.all { contrastBetween(candidate, it) >= 4.5f }) return candidate
    }
    return textColor.copy(alpha = 1f)
}

internal fun appColorScheme(
    textColor: Color,
    accentColor: Color,
    surfaceColor: Color? = null,
    cardColor: Color? = null,
): ColorScheme {
    val luminance = textColor.copy(alpha = 1f).luminance()
    val darkSurface = (luminance + 0.05f) / 0.05f >= 1.05f / (luminance + 0.05f)
    fun contrastingSurface(tinted: Color): Color {
        val surfaceLuminance = tinted.luminance()
        val ratio = if (darkSurface) {
            (luminance + 0.05f) / (surfaceLuminance + 0.05f)
        } else {
            (surfaceLuminance + 0.05f) / (luminance + 0.05f)
        }
        return if (ratio >= 4.5f) tinted else if (darkSurface) Color.Black else Color.White
    }
    val surface = surfaceColor ?: contrastingSurface(if (darkSurface) Color(0xFF111B1A) else Color(0xFFFFFBF4))
    val raised = cardColor ?: contrastingSurface(if (darkSurface) Color(0xFF243330) else Color(0xFFECE9DF))
    val base = if (darkSurface) darkColorScheme() else lightColorScheme()
    @Suppress("NAME_SHADOWING")
    val accentColor = readableAccent(accentColor, textColor, listOf(surface, raised))
    val onAccent = if (accentColor.luminance() > 0.179f) Color.Black else Color.White
    return base.copy(
        primary = accentColor,
        onPrimary = onAccent,
        primaryContainer = raised,
        onPrimaryContainer = textColor,
        secondary = accentColor,
        onSecondary = onAccent,
        secondaryContainer = raised,
        onSecondaryContainer = textColor,
        tertiary = accentColor,
        onTertiary = onAccent,
        tertiaryContainer = raised,
        onTertiaryContainer = textColor,
        error = accentColor,
        onError = onAccent,
        errorContainer = raised,
        onErrorContainer = textColor,
        background = surface,
        onBackground = textColor,
        surface = surface,
        onSurface = textColor,
        surfaceVariant = raised,
        onSurfaceVariant = textColor,
        surfaceBright = surface,
        surfaceDim = surface,
        surfaceContainerLowest = surface,
        surfaceContainerLow = raised,
        surfaceContainer = raised,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
        inverseSurface = textColor,
        inverseOnSurface = surface,
        inversePrimary = accentColor,
        primaryFixed = accentColor,
        primaryFixedDim = accentColor,
        onPrimaryFixed = onAccent,
        onPrimaryFixedVariant = onAccent,
        secondaryFixed = accentColor,
        secondaryFixedDim = accentColor,
        onSecondaryFixed = onAccent,
        onSecondaryFixedVariant = onAccent,
        tertiaryFixed = accentColor,
        tertiaryFixedDim = accentColor,
        onTertiaryFixed = onAccent,
        onTertiaryFixedVariant = onAccent,
        surfaceTint = Color.Transparent,
        outline = textColor.copy(alpha = 0.65f),
        outlineVariant = textColor.copy(alpha = 0.35f),
    )
}

@Composable
internal fun AgpeyaTheme(
    textColor: Color,
    accentColor: Color = Color(0xFF633CAF),
    surfaceColor: Color? = null,
    cardColor: Color? = null,
    fontFamily: FontFamily? = null,
    content: @Composable () -> Unit,
) {
    val colors = appColorScheme(textColor, accentColor, surfaceColor, cardColor)
    val defaults = Typography()
    val typography = if (fontFamily == null) defaults else defaults.copy(
        displayLarge = defaults.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = defaults.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = defaults.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = defaults.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = defaults.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = defaults.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = defaults.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = defaults.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = defaults.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = defaults.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = defaults.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = defaults.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = defaults.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = defaults.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = defaults.labelSmall.copy(fontFamily = fontFamily),
    )
    val view = LocalView.current
    if (!view.isInEditMode) {
        val lightBars = colors.surface.luminance() > 0.4f
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }
    }
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides textColor, content = content)
    }
}

/** Dim enough to read as unavailable, still legible on the photo backgrounds. */
internal const val DISABLED_CONTENT_ALPHA = 0.5f
/** The border a disabled outlined button draws (Material's own value), so both kinds match. */
internal const val DISABLED_BORDER_ALPHA = 0.12f

@Composable
internal fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.outlineVariant
            else MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_BORDER_ALPHA),
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            // No fill when disabled: a filled button reads as tappable, so it must look like the
            // disabled outlined buttons beside it.
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA),
        ),
        content = content,
    )
}
