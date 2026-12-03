package com.mina.agpeya

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal fun appColorScheme(textColor: Color): ColorScheme {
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
    val surface = contrastingSurface(if (darkSurface) Color(0xFF111B1A) else Color(0xFFFFFBF4))
    val raised = contrastingSurface(if (darkSurface) Color(0xFF243330) else Color(0xFFECE9DF))
    val base = if (darkSurface) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = textColor,
        onPrimary = surface,
        primaryContainer = raised,
        onPrimaryContainer = textColor,
        secondary = textColor,
        onSecondary = surface,
        secondaryContainer = raised,
        onSecondaryContainer = textColor,
        background = surface,
        onBackground = textColor,
        surface = surface,
        onSurface = textColor,
        surfaceVariant = raised,
        onSurfaceVariant = textColor,
        surfaceContainerLowest = surface,
        surfaceContainerLow = surface,
        surfaceContainer = raised,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
        surfaceTint = Color.Transparent,
        outline = textColor.copy(alpha = 0.65f),
        outlineVariant = textColor.copy(alpha = 0.35f),
    )
}

@Composable
internal fun AgpeyaTheme(textColor: Color, content: @Composable () -> Unit) {
    val colors = appColorScheme(textColor)
    MaterialTheme(
        colorScheme = colors,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(24.dp),
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides textColor, content = content)
    }
}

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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        content = content,
    )
}
