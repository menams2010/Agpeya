package com.mina.agpeya

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.ColourCatalogueSync
import com.mina.agpeya.data.ColourCatalogues
import com.mina.agpeya.data.DesignColours
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.hasDarkColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The Colours page: the design in use, a live preview that steps through its palettes, the
 * catalogue, then fine adjustments. Every choice is kept per design, so another design keeps its own.
 */
@Composable
internal fun DesignColoursPage(
    settings: ReaderFontSettings,
    enabled: Boolean,
    onChange: (DesignColours) -> Unit,
    onRefresh: () -> Unit,
    onThemeModeChanged: (ThemeMode) -> Unit,
    onChangeDesign: () -> Unit,
    onMaterialYouChanged: (Boolean) -> Unit,
) {
    val style = settings.layoutStyle
    val dark = settings.hasDarkColors
    val revision by ColourCatalogueSync.revision.collectAsState()
    LaunchedEffect(style) { onRefresh() }
    val catalogue = remember(style, revision) { ColourCatalogues.get(style.name) }
    val palettes = catalogue.palettes
    val choice = settings.designColours[style.name] ?: DesignColours()
    val index = palettes.indexOfFirst { it.id == choice.paletteId }.coerceAtLeast(0)
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val paletteName = palettes.getOrNull(index)?.name(arabic).orEmpty()
    // Stepping to another palette keeps the tone and strength set for this design.
    fun stepPalette(by: Int) {
        if (palettes.isEmpty()) return
        val next = palettes[(index + by + palettes.size) % palettes.size]
        onChange(choice.copy(paletteId = next.id, accent = null))
    }

    // The design in use, and the way back to the Designs page.
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
            Modifier.padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DesignPreview(
                style, choice, dark, settings,
                Modifier.width(56.dp).aspectRatio(PREVIEW_ASPECT)
                    .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.ui_current_design_colours), style = MaterialTheme.typography.labelMedium)
                Text(stringResource(style.title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    pluralStringResource(R.plurals.ui_catalogue_count, palettes.size, palettes.size),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            TextButton(onClick = onChangeDesign, enabled = enabled) { Text(stringResource(R.string.ui_change_design)) }
        }
    }

    // The home and prayer screens as they look now; the arrows step through this design's palettes.
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.ui_live_preview), style = MaterialTheme.typography.titleMedium)
            ThemeModeSwitch(settings.themeMode, onThemeModeChanged, enabled)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepArrowButton(false, stringResource(R.string.ui_previous_palette), enabled && palettes.size > 1) { stepPalette(-1) }
                PreviewColumn(stringResource(R.string.ui_preview_home_screen), Modifier.weight(1f)) {
                    AppBackground(settings)
                    LayoutHomeScreen(
                        layout = style,
                        prayers = emptyList(),
                        fontSettings = settings,
                        onOpenPrayer = {},
                        onPrayerSettings = {},
                        onOpenEvents = {},
                        preview = true,
                    )
                }
                PreviewColumn(stringResource(R.string.ui_preview_prayer_screen), Modifier.weight(1f)) {
                    SampleReadingScreen(settings)
                }
                StepArrowButton(true, stringResource(R.string.ui_next_palette), enabled && palettes.size > 1) { stepPalette(1) }
            }
        }
    }

    // This design's catalogue.
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.ui_design_catalogue, stringResource(style.title)),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.ui_palette_position, paletteName, index + 1, palettes.size),
                style = MaterialTheme.typography.bodySmall,
            )
            DesignPaletteRow(style, dark, choice.paletteId, enabled) { onChange(choice.copy(paletteId = it, accent = null)) }
        }
    }

    DesignAdjustCard(style, dark, settings.accentColor, choice, paletteName, enabled, onChange)

    if (android.os.Build.VERSION.SDK_INT >= 31) {
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(
                        value = settings.materialYou,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = onMaterialYouChanged,
                    )
                    .padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.ui_material_you), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.ui_material_you_help), style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = settings.materialYou, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}

/** Accent, background tone and colour strength for the palette in use, kept for this design only. */
@Composable
private fun DesignAdjustCard(
    style: AppLayoutStyle,
    dark: Boolean,
    currentAccent: Int,
    choice: DesignColours,
    paletteName: String,
    enabled: Boolean,
    onChange: (DesignColours) -> Unit,
) {
    val revision by ColourCatalogueSync.revision.collectAsState()
    val catalogue = remember(style, revision) { ColourCatalogues.get(style.name) }
    var showAccentPicker by rememberSaveable { mutableStateOf(false) }
    val paletteAccents = remember(style, dark, catalogue) {
        catalogue.palettes.map { designPalette(style, dark, DesignColours(paletteId = it.id)).accent }.distinct()
    }
    val ownAccent = remember(style, dark, choice.paletteId, catalogue) {
        designPalette(style, dark, DesignColours(paletteId = choice.paletteId)).accent
    }
    val shownAccent = choice.accent ?: ownAccent
    val accents = (listOf(ownAccent) + paletteAccents + listOfNotNull(choice.accent)).distinct()
    val adjusted = choice != DesignColours(paletteId = choice.paletteId)

    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ui_adjust_palette, paletteName),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = { onChange(DesignColours(paletteId = choice.paletteId)) },
                    enabled = enabled && adjusted,
                ) { Text(stringResource(R.string.ui_back_to_original)) }
            }

            Text(stringResource(R.string.ui_suggested_accent_sample), style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(accents) { colour ->
                    val selected = colour == shownAccent
                    Box(
                        Modifier.size(48.dp).alpha(if (enabled) 1f else DISABLED_CONTENT_ALPHA).clip(CircleShape)
                            .border(
                                if (selected) 3.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                                CircleShape,
                            )
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Color(colour))
                            .selectable(
                                selected = selected,
                                enabled = enabled,
                                role = Role.RadioButton,
                                onClick = { onChange(choice.copy(accent = if (colour == ownAccent) null else colour)) },
                            )
                            .semantics { contentDescription = "#%06X".format(colour and 0xFFFFFF) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = if (Color(colour).luminance() > 0.179f) Color.Black else Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                item {
                    Box(
                        Modifier.size(48.dp).alpha(if (enabled) 1f else DISABLED_CONTENT_ALPHA).clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable(enabled = enabled, role = Role.Button) { showAccentPicker = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_add),
                            contentDescription = stringResource(R.string.ui_custom_colour),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            AdjustSlider(
                title = stringResource(R.string.ui_colour_tone),
                value = when {
                    choice.tone < 0f -> stringResource(R.string.ui_colour_tone_lighter, (-choice.tone * 100).roundToInt())
                    choice.tone > 0f -> stringResource(R.string.ui_colour_tone_darker, (choice.tone * 100).roundToInt())
                    else -> stringResource(R.string.ui_normal)
                },
                start = stringResource(R.string.ui_tone_lighter_end),
                end = stringResource(R.string.ui_tone_darker_end),
            ) {
                Slider(
                    value = choice.tone,
                    onValueChange = { onChange(choice.copy(tone = it)) },
                    valueRange = -1f..1f,
                    steps = 19,
                    enabled = enabled,
                )
            }
            AdjustSlider(
                title = stringResource(R.string.ui_colour_strength),
                value = if (abs(choice.strength - 1f) < 0.01f) stringResource(R.string.ui_normal)
                    else stringResource(R.string.ui_percentage, (choice.strength * 100).roundToInt()),
                start = stringResource(R.string.ui_strength_softer),
                end = stringResource(R.string.ui_strength_stronger),
            ) {
                Slider(
                    value = choice.strength,
                    onValueChange = { onChange(choice.copy(strength = it)) },
                    valueRange = DesignColours.MIN_STRENGTH..DesignColours.MAX_STRENGTH,
                    steps = 9,
                    enabled = enabled,
                )
            }
            Text(stringResource(R.string.ui_adjust_note), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (showAccentPicker) {
        ReaderColorPickerDialog(
            initialColor = choice.accent ?: currentAccent,
            title = stringResource(R.string.ui_suggested_accent_sample),
            allowTransparency = false,
            backgroundPalette = paletteAccents,
            onDismiss = { showAccentPicker = false },
            onColorSelected = {
                onChange(choice.copy(accent = it))
                showAccentPicker = false
            },
        )
    }
}

/** A slider with its title and value above it and what each end does under it. */
@Composable
private fun AdjustSlider(title: String, value: String, start: String, end: String, slider: @Composable () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
        slider()
        Row(Modifier.fillMaxWidth()) {
            Text(start, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(end, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** A screen drawn small under its label; it only shows, taps never reach it. */
@Composable
private fun PreviewColumn(label: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().aspectRatio(PREVIEW_ASPECT)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                .clearAndSetSemantics {},
        ) {
            val scale = maxWidth.value / 360f
            Box(
                Modifier.align(Alignment.Center).requiredSize(360.dp, 600.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale },
            ) { content() }
            Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
        }
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** The reading screen with sample text, in the current colours and background. */
@Composable
private fun SampleReadingScreen(settings: ReaderFontSettings) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val sectionOne = stringResource(R.string.ui_preview_section_one)
    val sectionTwo = stringResource(R.string.ui_preview_section_two)
    val text = stringResource(R.string.ui_preview_text)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reading = remember(sectionOne, sectionTwo, text, rtl) {
        PrayerReading(
            prayer = PrayerCatalog.canonicalPrayers.first(),
            sections = listOf(
                PrayerSection(-1, "Prime", "preview_1", 0, sectionOne, text),
                PrayerSection(-2, "Prime", "preview_2", 1, sectionTwo, text),
            ),
            language = if (rtl) PrayerLanguage.ARABIC else PrayerLanguage.ENGLISH,
        )
    }
    ReadingScreen(reading, drawer, paged = false, fontSettings = settings)
}

/** The palettes made for [style], each drawn small in its own colours; one is chosen per design. */
@Composable
internal fun DesignPaletteRow(
    style: AppLayoutStyle,
    dark: Boolean,
    selectedId: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    val revision by ColourCatalogueSync.revision.collectAsState()
    val catalogue = remember(style, revision) { ColourCatalogues.get(style.name) }
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(catalogue.palettes, key = { it.id }) { palette ->
            val selected = selectedId == palette.id
            val colours = remember(style, palette, dark) {
                designPalette(style, dark, DesignColours(paletteId = palette.id))
            }
            Column(
                Modifier.width(88.dp)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = { onSelect(palette.id) },
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(80.dp, 64.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(Color(colours.surface))
                        .border(
                            if (selected) 3.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            MaterialTheme.shapes.small,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        Modifier.clip(MaterialTheme.shapes.small).background(Color(colours.card))
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.size(16.dp).background(Color(colours.accent), CircleShape))
                        Box(Modifier.size(16.dp).background(Color(colours.text), CircleShape))
                    }
                    if (selected) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(4.dp).size(22.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Text(
                    palette.name(arabic),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else null,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(min = 20.dp),
                )
            }
        }
    }
}
