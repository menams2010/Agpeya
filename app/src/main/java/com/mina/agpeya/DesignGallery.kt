package com.mina.agpeya

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.DesignColours
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.hasDarkColors

/** Every design in one grid by its number, the one in use first; choosing one opens [DesignDetail]. */
@Composable
internal fun DesignGallery(
    settings: ReaderFontSettings,
    enabled: Boolean,
    state: LazyGridState,
    onOpen: (AppLayoutStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = settings.hasDarkColors
    LazyVerticalGrid(
        columns = GridCells.Adaptive(100.dp),
        modifier = modifier.fillMaxWidth(),
        state = state,
        contentPadding = PaddingValues(
            start = LayoutSpacing.Screen, end = LayoutSpacing.Screen,
            top = LayoutSpacing.Section, bottom = LayoutSpacing.Bottom,
        ),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        item(key = "current", span = { GridItemSpan(maxLineSpan) }) {
            CurrentDesignCard(settings, dark, enabled) { onOpen(settings.layoutStyle) }
        }
        items(AppLayoutStyle.entries, key = { it.name }, contentType = { "design" }) { style ->
            val inUse = style == settings.layoutStyle
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
                    .selectable(selected = inUse, enabled = enabled, role = Role.Button) { onOpen(style) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
            ) {
                DesignPicture(style, dark, settings, marked = inUse, Modifier.fillMaxWidth())
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) {
                            append("${style.ordinal + 1}")
                        }
                        append(" " + stringResource(style.title))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (inUse) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (inUse) FontWeight.Bold else null,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun CurrentDesignCard(settings: ReaderFontSettings, dark: Boolean, enabled: Boolean, onOpen: () -> Unit) {
    val style = settings.layoutStyle
    Card(onClick = onOpen, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(LayoutSpacing.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DesignPicture(style, dark, settings, marked = false, Modifier.width(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                Text(stringResource(R.string.ui_your_design_now), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(style.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(designPosition(style), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** One design large, light or dark, with the others in a strip under it. Nothing is saved from here but by the Save bar. */
@Composable
internal fun DesignDetail(
    style: AppLayoutStyle,
    dark: Boolean,
    settings: ReaderFontSettings,
    enabled: Boolean,
    onStyle: (AppLayoutStyle) -> Unit,
    onDark: (Boolean) -> Unit,
    onFullScreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Too low for the picture above the strip (landscape): the picture goes beside the rest.
        val beside = maxHeight < 420.dp
        if (beside) {
            Row(
                Modifier.fillMaxSize().padding(LayoutSpacing.Screen),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LargePicture(style, dark, settings, enabled, onFullScreen, Modifier.fillMaxHeight())
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    DesignFacts(style, dark, enabled, onDark)
                    DesignStrip(style, dark, settings, enabled, onStyle)
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(vertical = LayoutSpacing.Item),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                LargePicture(style, dark, settings, enabled, onFullScreen, Modifier.weight(1f))
                DesignFacts(style, dark, enabled, onDark)
                DesignStrip(style, dark, settings, enabled, onStyle)
            }
        }
    }
}

/** The large picture with its full-screen button beside it, so the button never covers part of the design. */
@Composable
private fun LargePicture(
    style: AppLayoutStyle,
    dark: Boolean,
    settings: ReaderFontSettings,
    enabled: Boolean,
    onFullScreen: () -> Unit,
    modifier: Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.Bottom) {
        // As wide as the button, so the picture stays in the middle.
        Spacer(Modifier.width(48.dp))
        DesignPicture(
            style, dark, settings, marked = false,
            Modifier.fillMaxHeight().clickable(enabled = enabled, onClickLabel = stringResource(R.string.ui_full_screen), onClick = onFullScreen),
        )
        FilledTonalIconButton(onClick = onFullScreen, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(painterResource(R.drawable.ic_fullscreen), contentDescription = stringResource(R.string.ui_full_screen))
        }
    }
}

/** The design's number and what it is, with the light and dark switch for the picture only. */
@Composable
private fun DesignFacts(style: AppLayoutStyle, dark: Boolean, enabled: Boolean, onDark: (Boolean) -> Unit) {
    Column(
        Modifier.padding(horizontal = LayoutSpacing.Screen).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
    ) {
        Text(designPosition(style), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(style.description), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Box(Modifier.width(240.dp)) {
            PillChoices(
                options = listOf(
                    false to stringResource(R.string.ui_theme_mode_light),
                    true to stringResource(R.string.ui_theme_mode_dark),
                ),
                selected = dark,
                onChange = onDark,
                enabled = { enabled },
            )
        }
    }
}

@Composable
private fun DesignStrip(
    style: AppLayoutStyle,
    dark: Boolean,
    settings: ReaderFontSettings,
    enabled: Boolean,
    onStyle: (AppLayoutStyle) -> Unit,
) {
    val all = AppLayoutStyle.entries
    // Opens with the shown design near the middle; a tap moves only as far as needed to keep its neighbours in view.
    val state = rememberLazyListState((style.ordinal - 2).coerceAtLeast(0))
    LaunchedEffect(style) { state.animateScrollToItem((style.ordinal - 2).coerceAtLeast(0)) }
    LazyRow(
        Modifier.fillMaxWidth().height(94.dp),
        state = state,
        contentPadding = PaddingValues(horizontal = LayoutSpacing.Screen),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
    ) {
        items(all, key = { it.name }, contentType = { "design" }) { other ->
            val name = "${other.ordinal + 1} " + stringResource(other.title)
            DesignPicture(
                other, dark, settings, marked = other == style,
                Modifier.fillMaxHeight()
                    .selectable(selected = other == style, enabled = enabled, role = Role.Button) { onStyle(other) }
                    .semantics { contentDescription = name },
            )
        }
    }
}

/** A design's real screen drawn small in its saved colours; [marked] rings it and ticks it. */
@Composable
private fun DesignPicture(style: AppLayoutStyle, dark: Boolean, settings: ReaderFontSettings, marked: Boolean, modifier: Modifier) {
    val shape = MaterialTheme.shapes.small
    Box(
        modifier.aspectRatio(PREVIEW_ASPECT).clip(shape).border(
            if (marked) 3.dp else 1.dp,
            if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            shape,
        ),
    ) {
        DesignPreview(
            style, settings.designColours[style.name] ?: DesignColours(), dark, settings,
            Modifier.fillMaxSize().padding(if (marked) 3.dp else 1.dp),
        )
        if (marked) {
            Box(
                Modifier.align(Alignment.TopStart).padding(LayoutSpacing.Text).size(20.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun designPosition(style: AppLayoutStyle): String =
    stringResource(R.string.ui_position_of, style.ordinal + 1, AppLayoutStyle.entries.size)
