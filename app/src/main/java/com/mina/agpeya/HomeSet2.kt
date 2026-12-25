package com.mina.agpeya

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.dayKey
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun Set2Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.TIME_RING -> TimeRingHome(ctx, modifier)
        AppLayoutStyle.CHANGING_SKY -> ChangingSkyHome(ctx, modifier)
        AppLayoutStyle.PICTURE_VERSE -> PictureVerseHome(ctx, modifier)
        AppLayoutStyle.STAINED_GLASS -> StainedGlassHome(ctx, modifier)
        AppLayoutStyle.EAST_COMPASS -> EastCompassHome(ctx, modifier)
        else -> CopticCrossHome(ctx, modifier)
    }
}

/** How far the day has moved from the current hour toward the next, 0..1. */
internal fun HomeContext.fractionToNext(): Float {
    val start = minutesOf(current)
    var span = ((minutesOf(schedule.nextKey) - start) % 1440 + 1440) % 1440
    // A lone hour comes round again after a whole day.
    if (span == 0) span = 1440
    return ((span - schedule.minutesUntilNext).toFloat() / span).coerceIn(0f, 1f)
}

@Composable
internal fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
internal fun HistoryStats(ctx: HomeContext, modifier: Modifier = Modifier) {
    val history = rememberHistory(ctx.preview)
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("$prayed/${ctx.keys.size}", stringResource(R.string.ui_prayed_today_short), Modifier.weight(1f))
        StatTile(history.streak().toString(), stringResource(R.string.ui_streak_short), Modifier.weight(1f))
        StatTile(history.totalPrayed.toString(), stringResource(R.string.ui_total_short), Modifier.weight(1f))
    }
}

@Composable
private fun TimeRingHome(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val track = accent.copy(alpha = 0.25f)
    val fraction = ctx.fractionToNext()
    val minutes = ctx.schedule.minutesUntilNext
    val left = @Composable {
        val until = @Composable {
            Text(
                stringResource(R.string.ui_left_until, prayerTitle(ctx.schedule.nextKey)),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
            )
        }
        val time = @Composable {
            Text(
                stringResource(R.string.ui_duration, minutes / 60, minutes % 60),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        // Beside each other on a phone on its side, where the height is short.
        if (LocalWideHome.current) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                until()
                time()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                until()
                time()
            }
        }
    }
    val ring = @Composable { space: Modifier ->
        BoxWithConstraints(space, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight, tuneDp("ring.maxSize", 280.dp))
            val ringWidth = tuneDp("ring.width", 14.dp)
            Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = ringWidth.toPx()
                    val topLeft = Offset(stroke / 2, stroke / 2)
                    val ring = Size((size.width - stroke).coerceAtLeast(0f), (size.height - stroke).coerceAtLeast(0f))
                    drawArc(track, 0f, 360f, false, style = Stroke(stroke), topLeft = topLeft, size = ring)
                    drawArc(accent, -90f, 360f * fraction, false, style = Stroke(stroke, cap = StrokeCap.Round), topLeft = topLeft, size = ring)
                }
                // The pictures have a frame drawn into them: enlarged inside the circle, so it stays out of sight.
                val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
                Box(Modifier.fillMaxSize().padding(minOf(ringWidth + 3.dp, side / 2)).clip(CircleShape)) {
                    HourPane(ctx.current, zoom, Modifier.fillMaxSize())
                }
            }
        }
    }
    val now = @Composable {
        Text(
            prayerTitle(ctx.current),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrayNowButton(ctx)
            Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            above = { WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents) },
            text = {
                left()
                now()
                HistoryStats(ctx)
            },
            picture = { ring(Modifier.fillMaxWidth().weight(1f)) },
        )
        return
    }
    // Fits one screen without scrolling: the ring takes the height left over.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
        left()
        ring(Modifier.fillMaxWidth().weight(1f))
        now()
        HistoryStats(ctx)
    }
}

/** Sky colour for a time of day (minutes after midnight). */
private fun skyColor(minutes: Int): Color = when (minutes / 60) {
    in 4..6 -> Color(0xFFF4A6A0)
    in 7..10 -> Color(0xFFF9D78A)
    in 11..13 -> Color(0xFF9CCBF0)
    in 14..16 -> Color(0xFFF1B266)
    in 17..18 -> Color(0xFFE07A4F)
    else -> Color(0xFF26346B)
}

@Composable
private fun partOfDay(minutes: Int): String = stringResource(
    when (minutes / 60) {
        in 4..6 -> R.string.ui_dawn
        in 7..10 -> R.string.ui_morning
        in 11..13 -> R.string.ui_noon
        in 14..16 -> R.string.ui_afternoon
        in 17..18 -> R.string.ui_sunset
        else -> R.string.ui_night
    },
)

@Composable
private fun ChangingSkyHome(ctx: HomeContext, modifier: Modifier) {
    val surface = MaterialTheme.colorScheme.solidSurface
    val minutes = ctx.minutesOf(ctx.current)
    // The sky colour is mixed into the theme's surface so the text keeps its contrast in light and dark.
    val text = MaterialTheme.colorScheme.onSurface
    val sky = listOf(0.55f, 0.45f, 0.35f, 0.25f, 0.15f, 0f).map { lerp(surface, skyColor(minutes), it) }
        .firstOrNull { colorContrast(text.toArgb(), it.toArgb()) >= 4.5f } ?: surface
    val brush = Brush.verticalGradient(listOf(sky, lerp(surface, sky, 0.4f)))
    val words = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            Text(partOfDay(minutes) + " · " + hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.titleSmall)
            // A no-break space keeps the dash of a long name at the end of its first line.
            Text(prayerTitle(ctx.current).replace(" - ", "\u00A0- "), style = MaterialTheme.typography.displaySmall.copy(lineBreak = LineBreak.Heading), fontWeight = FontWeight.Bold)
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier.homeBackground(brush),
            above = { WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents) },
            text = { Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) { words() } },
            picture = {
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section, Alignment.CenterVertically),
                ) {
                    Text(hourVerse(ctx.current), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    PrayNowButton(ctx)
                }
            },
            below = { HourChips(ctx, showTime = true, across = ctx.keys.size) },
        )
        return
    }
    Column(
        modifier.fillMaxSize().background(brush)
            .padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
        // The free space is shared between the lines; only this part scrolls, and only if large text doesn't fit.
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            words()
            PrayNowButton(ctx)
            Text(hourVerse(ctx.current), style = MaterialTheme.typography.titleMedium)
        }
        HourChips(ctx, showTime = true)
    }
}

/** Every hour of the day as chips in rows of [across]; each name wraps inside its chip, so none is cut. */
@Composable
internal fun HourChips(ctx: HomeContext, showTime: Boolean = false, across: Int = 5) {
    val nowText = stringResource(R.string.ui_now)
    val shape = RoundedCornerShape(tuneDp("chip.corner", 14.dp))
    ctx.keys.chunked(across).forEach { row ->
        // A row of fewer hours stands in the middle, its chips as wide as the others.
        val side = (across - row.size) / 2f
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            if (side > 0f) Spacer(Modifier.weight(side))
            row.forEach { key ->
                val now = key == ctx.current
                Column(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = tuneDp("chip.minHeight", 48.dp)).raised(MaterialTheme.colorScheme.solidSurface, shape).clip(shape)
                        .then(if (now) Modifier.border(tuneDp("now.borderWidth", 2.dp), MaterialTheme.colorScheme.onSurface, shape) else Modifier)
                        .clickable(role = Role.Button) { ctx.open(key) }
                        .semantics { if (now) stateDescription = nowText }
                        .padding(horizontal = 2.dp, vertical = LayoutSpacing.Text),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(shortPrayerTitle(key), style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp), textAlign = TextAlign.Center)
                    if (showTime) Text(ctx.time(key), style = MaterialTheme.typography.labelMedium)
                }
            }
            if (side > 0f) Spacer(Modifier.weight(side))
        }
    }
}

/** Picture card with the title and pray button on a dark scrim, readable in light and dark. */
@Composable
internal fun PictureCard(ctx: HomeContext, modifier: Modifier = Modifier, key: String = ctx.current, ratio: Float = 1f) {
    Box(modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.extraLarge)) {
        HourArt(key, Modifier.fillMaxSize(), RoundedCornerShape(0.dp))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.65f), Color.Black.copy(alpha = 0.85f))))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(hourTimeLabel(ctx, key), color = Color.White, style = MaterialTheme.typography.labelLarge)
            Text(prayerTitle(key), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            PrayNowButton(ctx, key = key)
        }
    }
}

/** The hour with the furthest unfinished reading today, else the current hour. */
@Composable
internal fun continueKey(ctx: HomeContext): String {
    val history = rememberHistory(ctx.preview)
    return ctx.keys.firstOrNull { key ->
        history.progress[key]?.let { it.part < it.total } == true
    } ?: ctx.current
}

/** The current hour: its time, whole name and pray button, then the picture at the end side (left in Arabic, right in English). */
@Composable
private fun CurrentHourCard(ctx: HomeContext, modifier: Modifier = Modifier) {
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surface)
            .padding(LayoutSpacing.CardPadding),
    ) {
        val share = if (LocalWideHome.current) tuneCount("wide.imagePercent", 62, 30..70) else tuneCount("image.widthPercent", 54, 30..70)
        val side = minOf(maxHeight, maxWidth * (share / 100f))
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Scrolls by itself only if large text doesn't fit.
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
            ) {
                Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.titleSmall)
                Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                PrayNowButton(ctx)
            }
            // The pictures have a frame drawn into them: enlarged inside the corners, so it stays out of sight.
            val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
            Box(Modifier.size(side).clip(MaterialTheme.shapes.large)) {
                HourPane(ctx.current, zoom, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun PictureVerseHome(ctx: HomeContext, modifier: Modifier) {
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val verse = @Composable {
        ReadablePanel {
            Text(stringResource(R.string.ui_hour_verse), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(hourVerse(ctx.current), style = MaterialTheme.typography.bodyLarge)
        }
    }
    val settings = @Composable {
        AppButton(onClick = { ctx.onPrayerSettings(ctx.current) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ui_prayer_settings_description, prayerTitle(ctx.current)), textAlign = TextAlign.Center)
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            textShare = 0.53f,
            text = {
                today()
                Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) { HourChips(ctx, showTime = true) }
                settings()
            },
            // The verse may take two lines: the picture gives way to it.
            picture = {
                CurrentHourCard(ctx, Modifier.weight(1f))
                verse()
            },
        )
        return
    }
    // Fits one screen: the current hour's card takes the height left over.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        today()
        CurrentHourCard(ctx, Modifier.weight(1f))
        verse()
        HourChips(ctx, showTime = true)
        settings()
    }
}

/** Rows of a window: the narrow top of the arch holds one or two hours, and the rows from the bottom up hold [across] each. */
internal fun <T> archRows(items: List<T>, across: Int = 3): List<List<T>> {
    val top = when (val rest = items.size % across) {
        0 -> if (items.isEmpty()) emptyList() else listOf(1, across - 1)
        1 -> if (across > 3 && items.size > across) listOf(2, across - 1) else listOf(1)
        2 -> listOf(2)
        else -> listOf(1, rest - 1)
    }
    var from = 0
    return top.map { size -> items.subList(from, from + size).also { from += size } } + items.drop(from).chunked(across)
}

/** The current hour's whole name, its pray button and time in one card; in a card given more height they stand in its middle. */
@Composable
private fun CurrentHourPanel(ctx: HomeContext, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically),
    ) {
        Text(
            prayerTitle(ctx.current),
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrayNowButton(ctx)
            Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StainedGlassHome(ctx: HomeContext, modifier: Modifier) {
    val nowText = stringResource(R.string.ui_now)
    // Round enough to hide the corners of the frame painted into the pictures.
    val paneShape = RoundedCornerShape(tuneDp("pane.corner", 16.dp))
    // A flatter top than the icons' arch, so it doesn't cut the corners of the first full row.
    val round = tuneCount("arch.cornerPercent", 40, 0..50)
    val arch = RoundedCornerShape(topStartPercent = round, topEndPercent = round, bottomStartPercent = 6, bottomEndPercent = 6)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val window = @Composable { space: Modifier ->
        BoxWithConstraints(
            space.fillMaxWidth().clip(arch).background(Color.Black.copy(alpha = 0.6f))
                .border(3.dp, MaterialTheme.colorScheme.primary, arch)
                .padding(start = LayoutSpacing.Item, end = LayoutSpacing.Item, top = tuneDp("arch.topPadding", 28.dp), bottom = LayoutSpacing.Item),
        ) {
            // Four narrow panes in a row are close to the pictures' own shape, so the crosses in them are seen whole.
            val across = if (ctx.keys.size > 7) 4 else 3
            val windowWidth = maxWidth
            val paneWidth = (windowWidth - LayoutSpacing.Text * (across - 1)) / across
            val density = LocalDensity.current
            val rows = archRows(ctx.keys, across)
            val rowHeight = (maxHeight - LayoutSpacing.Text * (rows.size - 1)) / rows.size.coerceAtLeast(1)
            // The sixth hour's cross reaches down almost the whole picture: its row has panes no wider than their picture is high.
            val crossWidth = (rowHeight - 22.dp * density.fontScale.coerceIn(1f, 1.3f)).coerceAtLeast(72.dp)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically)) {
                rows.forEachIndexed { index, row ->
                    // A row with fewer panes has room for wider ones, which show the crosses at the sides of the pictures too.
                    // The top row stays inside the curve of the arch.
                    val room = if (index == 0) windowWidth * 0.78f else windowWidth
                    val widest = if (row.size == across) paneWidth else minOf(paneWidth * 1.4f, (room - LayoutSpacing.Text * (row.size - 1)) / row.size)
                    val width = if ("Sext" in row) minOf(widest, crossWidth) else widest
                    Row(
                        // With few hours the panes don't stretch into tall strips, which would cut the arms of the crosses.
                        Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = width * 1.4f),
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally),
                    ) {
                        row.forEach { key ->
                            val now = key == ctx.current
                            val name = prayerTitle(key) + " " + ctx.time(key)
                            Box(
                                Modifier.width(width).fillMaxHeight()
                                    .clip(paneShape).clickable(role = Role.Button) { ctx.open(key) }
                                    .clearAndSetSemantics {
                                        contentDescription = name
                                        role = Role.Button
                                        if (now) stateDescription = nowText
                                        onClick { ctx.open(key); true }
                                    },
                            ) {
                                // The name stands under the picture, so it doesn't cover the foot of the cross.
                                Column(Modifier.fillMaxSize()) {
                                    Box(Modifier.weight(1f).fillMaxWidth()) {
                                        HourPane(key, zoom, Modifier.fillMaxSize())
                                        if (!now) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.2f)))
                                    }
                                    Box(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 3.dp)) {
                                        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
                                            WholeWordsText(shortPrayerTitle(key), Color.White, MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                                // White stands out from the dark glass in every theme.
                                if (now) Box(Modifier.fillMaxSize().border(tuneDp("now.borderWidth", 3.dp), Color.White, paneShape))
                            }
                        }
                    }
                }
            }
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            textShare = 0.42f,
            text = {
                today()
                CurrentHourPanel(ctx, Modifier.weight(1f))
            },
            picture = { window(Modifier.weight(1f)) },
        )
        return
    }
    // Nothing scrolls: the window takes the height left over and its rows share it.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        today()
        window(Modifier.weight(1f))
        CurrentHourPanel(ctx)
    }
}

/** The next smoothed heading: a fifth of the shortest way to the new reading, also across north (359 to 1). */
internal fun smoothHeading(previous: Float?, reading: Float): Float {
    if (previous == null) return reading
    val turn = ((reading - previous + 540f) % 360f) - 180f
    return (previous + turn * 0.2f + 360f) % 360f
}

@Composable
private fun rememberHasCompass(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null
    }
}

/** Where the top of the screen points, in degrees from north; null until the first reading. Reads only while the app is in front. */
@Composable
private fun rememberAzimuth(enabled: Boolean): State<Float?> {
    val context = LocalContext.current
    val view = LocalView.current
    val azimuth = remember { mutableStateOf<Float?>(null) }
    LifecycleResumeEffect(enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val matrix = FloatArray(9)
        val orientation = FloatArray(3)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, orientation)
                // The sensor speaks of the phone's own top; a turned screen adds a quarter turn each time.
                val screen = (view.display?.rotation ?: 0) * 90f
                azimuth.value = smoothHeading(azimuth.value, (Math.toDegrees(orientation[0].toDouble()).toFloat() + screen + 360f) % 360f)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { manager?.unregisterListener(listener) }
    }
    return azimuth
}

/** How far east is from where the phone points, in degrees: right of it above 0, left of it below 0. */
internal fun eastFrom(azimuth: Float): Float = ((90f - azimuth + 540f) % 360f) - 180f

/**
 * The four directions round the dial, turned against the phone. The words stay upright, on the true side in both
 * languages, and end the same distance from the ring whatever their length.
 */
@Composable
private fun CompassLabels(azimuth: () -> Float, inset: Dp, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Layout(
        content = {
            Text(stringResource(R.string.ui_north))
            Text("✠\n" + stringResource(R.string.ui_east_short), color = accent, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(stringResource(R.string.ui_south))
            Text(stringResource(R.string.ui_west))
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val labels = measurables.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        // The empty space above and below the letters of a line isn't part of the word.
        val blank = 10.sp.toPx()
        layout(width, height) {
            val heading = azimuth()
            labels.forEachIndexed { index, label ->
                val angle = Math.toRadians(index * 90.0 - heading)
                val dx = sin(angle).toFloat()
                val dy = -cos(angle).toFloat()
                val reach = hypot(dx * label.width / 2f, dy * (label.height - blank) / 2f)
                val distance = (minOf(width, height) / 2f - inset.toPx() - reach).coerceAtLeast(0f)
                // Not mirrored in Arabic: east and west are real sides.
                label.place(
                    (width / 2f + dx * distance - label.width / 2f).roundToInt(),
                    (height / 2f + dy * distance - label.height / 2f).roundToInt(),
                )
            }
        }
    }
}

@Composable
private fun CompassDial(ctx: HomeContext, azimuth: () -> Float, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outline
    val tick = 10.dp
    BoxWithConstraints(modifier.clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        val dial = minOf(maxWidth, maxHeight)
        Box(Modifier.size(dial), contentAlignment = Alignment.Center) {
            // The dial turns against the phone so "East" on it points to the real east.
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = -azimuth() }) {
                val r = (size.minDimension / 2 - 2.dp.toPx()).coerceAtLeast(0f)
                fun mark(degrees: Int, length: Float, color: Color, stroke: Float) {
                    val a = Math.toRadians(degrees.toDouble())
                    val way = Offset(sin(a).toFloat(), -cos(a).toFloat())
                    drawLine(color, center + way * (r - length), center + way * r, stroke, cap = StrokeCap.Round)
                }
                drawCircle(line, r, style = Stroke(1.dp.toPx()))
                for (i in 0 until 36) mark(i * 10, if (i % 9 == 0) tick.toPx() else tick.toPx() / 2, line, 1.dp.toPx())
                mark(90, tick.toPx() - 2.5.dp.toPx(), accent, 5.dp.toPx())
            }
            CompassLabels(azimuth, tick + LayoutSpacing.Item, Modifier.fillMaxSize())
            val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
            Box(
                Modifier.size(dial * (tuneCount("dial.imagePercent", 32, 20..50) / 100f)).clip(CircleShape)
                    .border(3.dp, accent, CircleShape).padding(3.dp).clip(CircleShape),
            ) { HourPane(ctx.current, zoom, Modifier.fillMaxSize()) }
        }
    }
}

@Composable
private fun CompassText(hasCompass: Boolean, azimuth: Float?) {
    val relative = azimuth?.let { eastFrom(it) }
    val direction = when {
        !hasCompass -> stringResource(R.string.ui_compass_unavailable)
        relative == null -> null
        abs(relative) < 10f -> stringResource(R.string.ui_facing_east)
        abs(relative) > 170f -> stringResource(R.string.ui_east_behind)
        relative > 0 -> stringResource(R.string.ui_east_right, relative.roundToInt())
        else -> stringResource(R.string.ui_east_left, -relative.roundToInt())
    }
    if (direction != null) Text(direction, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    // While the compass answers, its own line says it.
    if (!hasCompass || relative == null) Text(stringResource(R.string.ui_face_east), style = MaterialTheme.typography.bodyMedium)
}

/** The compass with its text beside it. Without a sensor the dial is dimmed, as it can't follow the phone. */
@Composable
private fun CompassCard(ctx: HomeContext, modifier: Modifier = Modifier) {
    val hasCompass = rememberHasCompass()
    val azimuth = rememberAzimuth(!ctx.preview)
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surface)
            .padding(LayoutSpacing.Item),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Scrolls by itself only if large text doesn't fit.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            CompassText(hasCompass, azimuth.value)
        }
        CompassDial(
            ctx,
            { azimuth.value ?: 0f },
            // On its side the phone gives the dial the whole height of the card, and the text what is left beside it.
            (if (LocalWideHome.current) Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)
            else Modifier.weight(tune("dial.widthRatio", 1.9f).coerceIn(1f, 3f)).fillMaxHeight()).alpha(if (hasCompass) 1f else 0.4f),
        )
    }
}

@Composable
private fun EastCompassHome(ctx: HomeContext, modifier: Modifier) {
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            textShare = 0.42f,
            text = {
                today()
                CurrentHourPanel(ctx, Modifier.weight(1f))
            },
            // One row of all the hours leaves the most height for the compass.
            below = { HourChips(ctx, showTime = true, across = ctx.keys.size) },
            picture = { CompassCard(ctx, Modifier.weight(1f)) },
        )
        return
    }
    // Nothing scrolls: the compass takes the height left over.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        today()
        CompassCard(ctx, Modifier.weight(1f))
        CurrentHourPanel(ctx)
        HourChips(ctx, showTime = true)
    }
}

/** Shares items over [parts] groups in order, as evenly as possible; the first groups take what is left over. */
internal fun <T> evenParts(items: List<T>, parts: Int): List<List<T>> {
    var from = 0
    return List(parts) { part ->
        val size = items.size / parts + if (part < items.size % parts) 1 else 0
        items.subList(from, from + size).also { from += size }
    }
}

/**
 * The hours on the cross's four arms (top, right, bottom, left), so the day runs clockwise round it.
 * The right and the left arm always carry the same number, whatever hours are hidden.
 */
internal fun <T> crossArms(items: List<T>): List<List<T>> {
    val fuller = when (items.size % 4) {
        1 -> setOf(0)
        2 -> setOf(0, 2)
        3 -> setOf(0, 1, 3)
        else -> emptySet()
    }
    var from = 0
    return List(4) { arm ->
        val size = items.size / 4 + if (arm in fuller) 1 else 0
        items.subList(from, from + size).also { from += size }
    }
}

/** An hour's picture in a circle with a light edge; the frame drawn into the picture is enlarged out of sight. */
@Composable
private fun CrossPicture(key: String, border: Dp, modifier: Modifier) {
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    Box(modifier.clip(CircleShape).background(MaterialTheme.colorScheme.solidSurface).padding(border).clip(CircleShape)) {
        HourPane(key, zoom, Modifier.fillMaxSize())
    }
}

@Composable
private fun CopticCrossHome(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val nowText = stringResource(R.string.ui_now)
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val cross = @Composable { space: Modifier ->
        BoxWithConstraints(space, contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Box(Modifier.size(side)) {
                val bar = RoundedCornerShape(6.dp)
                Box(Modifier.align(Alignment.Center).width(side * 0.1f).fillMaxHeight(0.86f).clip(bar).background(accent))
                Box(Modifier.align(Alignment.Center).height(side * 0.1f).fillMaxWidth(0.86f).clip(bar).background(accent))
                val current = prayerTitle(ctx.current) + " " + ctx.time(ctx.current)
                CrossPicture(
                    ctx.current,
                    5.dp,
                    Modifier.align(Alignment.Center).size(side * (tuneCount("center.imagePercent", 36, 20..46) / 100f))
                        .currentHourOutline(true, CircleShape)
                        .clip(CircleShape).clickable(role = Role.Button) { ctx.open(ctx.current) }
                        .semantics {
                            contentDescription = current
                            stateDescription = nowText
                        },
                )
                val thumb = side * (tuneCount("arm.imagePercent", 15, 8..16) / 100f)
                val radius = side * 0.4f
                crossArms(ctx.keys - ctx.current).forEachIndexed { arm, keys ->
                    keys.forEachIndexed { k, key ->
                        val angle = Math.toRadians(arm * 90.0 - 90.0 + (k - (keys.size - 1) / 2.0) * 24.0)
                        val name = prayerTitle(key) + " " + ctx.time(key)
                        CrossPicture(
                            key,
                            2.dp,
                            Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(
                                side / 2 + radius * cos(angle).toFloat() - thumb / 2,
                                side / 2 + radius * sin(angle).toFloat() - thumb / 2,
                            ).size(thumb).clip(CircleShape).clickable(role = Role.Button) { ctx.open(key) }
                                .semantics { contentDescription = name },
                        )
                    }
                }
            }
        }
    }
    val now = @Composable {
        ReadablePanel {
            Text(
                prayerTitle(ctx.current),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrayNowButton(ctx)
                Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            text = {
                today()
                now()
            },
            picture = { cross(Modifier.weight(1f).fillMaxWidth()) },
        )
        return
    }
    // Nothing scrolls: the cross is as large as the height left over by the two panels.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        today()
        cross(Modifier.weight(1f).fillMaxWidth())
        now()
    }
}
