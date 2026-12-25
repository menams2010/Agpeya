package com.mina.agpeya

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.HistorySnapshot
import com.mina.agpeya.data.dayKey
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.flow.first

@Composable
internal fun Set3Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.DAY_JOURNEY -> DayJourneyHome(ctx, modifier)
        AppLayoutStyle.BENTO -> BentoHome(ctx, modifier)
        AppLayoutStyle.DAY_NIGHT -> DayNightHome(ctx, modifier)
        AppLayoutStyle.HOUR_PICTURES -> HourPicturesHome(ctx, modifier)
        AppLayoutStyle.POSTER -> PosterHome(ctx, modifier)
        AppLayoutStyle.COVERFLOW -> CoverflowHome(ctx, modifier)
        AppLayoutStyle.STORIES -> StoriesHome(ctx, modifier)
        else -> FrostedGlassHome(ctx, modifier)
    }
}

internal fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** One stop of the journey: the hour's picture on the road, its name and time on the wider side of it. The whole row opens it. */
@Composable
private fun JourneyStop(ctx: HomeContext, key: String, status: HourStatus, at: Float, modifier: Modifier) {
    val now = key == ctx.current
    val nowText = stringResource(R.string.ui_now)
    val accent = MaterialTheme.colorScheme.primary
    val shape = MaterialTheme.shapes.large
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    BoxWithConstraints(
        modifier.clip(shape).clickable(role = Role.Button) { ctx.open(key) }
            .semantics(mergeDescendants = true) { if (now) stateDescription = nowText },
    ) {
        val picture = if (now) tuneDp("current.imageSize", 84.dp) else tuneDp("stop.imageSize", 60.dp)
        val centre = maxWidth * at
        val onRight = at < 0.5f
        val room = (if (onRight) maxWidth - centre else centre) - picture / 2 - LayoutSpacing.Text
        Box(
            Modifier.align(AbsoluteAlignment.CenterLeft).absoluteOffset(centre - picture / 2).size(picture).clip(CircleShape)
                .background(if (now) accent else MaterialTheme.colorScheme.solidSurface).padding(if (now) 4.dp else 2.dp).clip(CircleShape),
        ) { HourPane(key, zoom, Modifier.fillMaxSize()) }
        Box(
            Modifier.align(if (onRight) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft).width(room.coerceAtLeast(0.dp)),
            contentAlignment = if (onRight) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight,
        ) {
            Column(
                Modifier.clip(shape).background(MaterialTheme.colorScheme.solidSurface)
                    .then(if (now) Modifier.border(tuneDp("now.borderWidth", 2.dp), accent, shape) else Modifier)
                    .padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text),
            ) {
                val tick = if (status == HourStatus.PRAYED) "✓ " else ""
                Text(
                    prayerTitle(key),
                    style = if (now) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = if (now) FontWeight.Bold else null,
                )
                if (now) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        PrayNowButton(ctx)
                        Text(tick + hourTimeLabel(ctx, key), style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Text(tick + ctx.time(key), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun DayJourneyHome(ctx: HomeContext, modifier: Modifier) {
    val history = rememberHistory(ctx.preview)
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    if (LocalWideHome.current) {
        WideJourney(ctx, history, prayed, modifier)
        return
    }
    val road = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
    // The first hour is at the bottom: the day is climbed from Prime upward.
    val climb = ctx.keys.reversed()
    val current = climb.indexOf(ctx.current).coerceAtLeast(0)
    val density = LocalDensity.current
    // The stops grow with the text size, so a long name never pushes its time out of the panel.
    val textScale = density.fontScale.coerceAtLeast(1f)
    val stopHeight = tuneDp("stop.height", 88.dp) * textScale
    val currentHeight = tuneDp("current.height", 120.dp) * textScale
    val sides = listOf(0.2f, 0.3f, 0.7f, 0.8f, 0.7f, 0.3f)
    fun centreOf(i: Int): Dp =
        stopHeight * i + (if (i > current) currentHeight - stopHeight else 0.dp) + (if (i == current) currentHeight else stopHeight) / 2
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            Text(
                stringResource(R.string.ui_today_prayed, prayed, ctx.keys.size),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        // Only the journey scrolls. It starts with the current hour in the middle, from its very first frame, and is never
        // restored to an old place. When only the space changes, a list the reader has moved stays where it is.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val roadHeight = stopHeight * (climb.size - 1) + currentHeight
            val middle = with(density) {
                val last = (roadHeight.roundToPx() - constraints.maxHeight).coerceAtLeast(0)
                (centreOf(current).roundToPx() - constraints.maxHeight / 2).coerceIn(0, last)
            }
            val scroll = remember(current, climb.size) { ScrollState(middle) }
            var placed by remember(scroll) { mutableIntStateOf(middle) }
            LaunchedEffect(scroll, middle) {
                if (scroll.value == placed.coerceAtMost(scroll.maxValue)) {
                    scroll.scrollTo(middle)
                    placed = middle
                }
            }
            // A short road, when most hours are hidden, stands in the middle.
            Column(Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).verticalScroll(scroll), verticalArrangement = Arrangement.Center) {
                Box(Modifier.fillMaxWidth().height(roadHeight)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val path = Path()
                        var from = Offset.Zero
                        climb.indices.forEach { i ->
                            val to = Offset(size.width * sides[i % sides.size], centreOf(i).toPx())
                            val middle = (from.y + to.y) / 2
                            if (i == 0) path.moveTo(to.x, to.y) else path.cubicTo(from.x, middle, to.x, middle, to.x, to.y)
                            from = to
                        }
                        drawPath(path, road, style = Stroke(18.dp.toPx()))
                    }
                    climb.forEachIndexed { i, key ->
                        val height = if (i == current) currentHeight else stopHeight
                        JourneyStop(
                            ctx, key, ctx.status(key, history), sides[i % sides.size],
                            Modifier.offset(y = centreOf(i) - height / 2).fillMaxWidth().height(height),
                        )
                    }
                }
            }
        }
    }
}

/** The journey on a phone on its side: the whole road climbs across the page, from the day's first hour to its last, with nothing to scroll. */
@Composable
private fun WideJourney(ctx: HomeContext, history: HistorySnapshot, prayed: Int, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val solid = MaterialTheme.colorScheme.solidSurface
    val nowText = stringResource(R.string.ui_now)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    fun tick(key: String) = if (ctx.status(key, history) == HourStatus.PRAYED) "✓ " else ""
    val picture = @Composable { key: String, place: Modifier ->
        val now = key == ctx.current
        Box(
            place.clip(CircleShape).background(if (now) accent else solid).padding(if (now) 4.dp else 2.dp).clip(CircleShape),
        ) { HourPane(key, zoom, Modifier.fillMaxSize()) }
    }
    WideHome(
        modifier,
        text = {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                Text(
                    stringResource(R.string.ui_today_prayed, prayed, ctx.keys.size),
                    Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        },
        picture = {
            val shape = MaterialTheme.shapes.large
            Row(
                Modifier.weight(1f).fillMaxWidth().clip(shape).background(solid)
                    .border(tuneDp("now.borderWidth", 2.dp), accent, shape)
                    .clickable(role = Role.Button) { ctx.open(ctx.current) }.padding(LayoutSpacing.Item),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        PrayNowButton(ctx)
                        Text(tick(ctx.current) + hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                    }
                }
                picture(ctx.current, Modifier.fillMaxHeight().aspectRatio(1f))
            }
        },
        below = {
            BoxWithConstraints(Modifier.fillMaxWidth().height(tuneDp("wide.roadHeight", 192.dp))) {
                val count = ctx.keys.size
                val step = maxWidth / count
                val side = minOf(tuneDp("wide.stopImageSize", 58.dp), step)
                val label = 40.dp
                // Room round each stop for the outline of the current one.
                val rim = LayoutSpacing.Text
                val room = (maxHeight - side - label - rim * 2).coerceAtLeast(0.dp)
                // The road climbs in gentle waves, so it reads as a road and the last hour is the highest.
                fun topOf(i: Int): Dp {
                    val climbed = if (count < 2) 0f else i.toFloat() / (count - 1)
                    val wave = 0.2f * sin(climbed * 3 * Math.PI).toFloat()
                    return room * (1f - climbed + wave).coerceIn(0f, 1f)
                }
                Canvas(Modifier.fillMaxSize()) {
                    val path = Path()
                    var from = Offset.Zero
                    ctx.keys.indices.forEach { i ->
                        val along = step.toPx() * (i + 0.5f)
                        val to = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - along else along, (topOf(i) + rim + side / 2).toPx())
                        val middle = (from.x + to.x) / 2
                        if (i == 0) path.moveTo(to.x, to.y) else path.cubicTo(middle, from.y, middle, to.y, to.x, to.y)
                        from = to
                    }
                    drawPath(path, accent.copy(alpha = 0.3f), style = Stroke(14.dp.toPx()))
                }
                ctx.keys.forEachIndexed { i, key ->
                    val now = key == ctx.current
                    val name = prayerTitle(key)
                    val shape = MaterialTheme.shapes.large
                    // The current stop stands in an outline, picture, name and time together, as its card above does.
                    Column(
                        Modifier.offset(x = step * i, y = topOf(i)).width(step).clip(shape)
                            .then(if (now) Modifier.background(solid).border(tuneDp("wide.nowBorderWidth", 3.dp), accent, shape) else Modifier)
                            .clickable(role = Role.Button) { ctx.open(key) }
                            .semantics(mergeDescendants = true) { if (now) stateDescription = nowText }
                            .padding(vertical = rim),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        picture(key, Modifier.size(side))
                        Column(
                            Modifier.height(label).clip(MaterialTheme.shapes.small).background(solid).padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            FittedText(
                                shortPrayerTitle(key),
                                MaterialTheme.typography.labelLarge,
                                Modifier.clearAndSetSemantics { contentDescription = name },
                                fontWeight = if (now) FontWeight.Bold else null,
                            )
                            FittedText(tick(key) + ctx.time(key), MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        },
    )
}

/** An hour's picture filling a tile, with its name and time on a dark band; [label] stands above the name. */
@Composable
private fun BentoPicture(ctx: HomeContext, key: String, modifier: Modifier, label: String? = null) {
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.large).background(Color(0xFF1B1512)).clickable(role = Role.Button) { ctx.open(key) }) {
        // In a low tile the text grows only a little, or not at all, so the name and time are never cut.
        val low = maxHeight < 100.dp * density.fontScale
        CompositionLocalProvider(LocalDensity provides Density(density.density, if (low) density.fontScale.coerceAtMost(if (maxHeight < 100.dp) 1f else 1.25f) else density.fontScale)) {
            Column(Modifier.fillMaxSize()) {
                WholeHourPicture(key, zoom, Modifier.weight(1f).fillMaxWidth())
                Column(Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text)) {
                    // In a low tile the time stands beside the label, which saves a line.
                    val inOneLine = low && label != null
                    if (label != null) Text(if (inOneLine) label + " · " + ctx.time(key) else label, color = Color.White, style = MaterialTheme.typography.labelMedium)
                    Text(prayerTitle(key), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (!inOneLine) Text(ctx.time(key), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun BentoHome(ctx: HomeContext, modifier: Modifier) {
    val history = rememberHistory(ctx.preview)
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    val next = ctx.schedule.nextKey
    // The hour after the next one; none when the day has too few hours to show a third.
    val later = ctx.schedule.keyFromCurrent(2).takeIf { it != next && it != ctx.current }
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val tile = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
    val inside = Modifier.padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item)
    val currentCard = @Composable { place: Modifier, pictureHeight: Dp ->
        Box(
            // At least this high: a long name in large text makes the card taller instead of being cut.
            place
                .clip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button) { ctx.open() },
        ) {
            BlurredHourArt(ctx.current, 0.6f, Modifier.matchParentSize())
            // The whole picture at the end side (left in Arabic, right in English), the words beside it.
            HourPane(ctx.current, zoom, Modifier.align(Alignment.CenterEnd).padding(LayoutSpacing.Text).size(pictureHeight - LayoutSpacing.Text * 2).clip(RoundedCornerShape(WholePictureCorner)))
            Column(
                Modifier.align(Alignment.CenterStart)
                    .padding(start = LayoutSpacing.CardPadding, end = pictureHeight + LayoutSpacing.Item, top = LayoutSpacing.Text, bottom = LayoutSpacing.Text),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
            ) {
                Text(hourTimeLabel(ctx, ctx.current), color = Color.White, style = MaterialTheme.typography.labelLarge)
                Text(prayerTitle(ctx.current), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                PrayNowButton(ctx)
            }
        }
    }
    val streak = @Composable { place: Modifier ->
        Column(place.then(tile).background(MaterialTheme.colorScheme.onSurface).then(inside).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.ui_streak_short), color = MaterialTheme.colorScheme.solidSurface, style = MaterialTheme.typography.labelLarge)
            Text(history.streak().toString(), color = MaterialTheme.colorScheme.solidSurface, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
    val prayedToday = @Composable { place: Modifier ->
        Column(place.then(tile).background(MaterialTheme.colorScheme.surface).then(inside).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.ui_prayed_today_short), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.ui_count_of, prayed, ctx.keys.size), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
    val psalms = @Composable { place: Modifier ->
        // With large text this name grows less, to leave the next prayer room for its own.
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.25f))) {
            Column(
                place.then(tile).background(MaterialTheme.colorScheme.surface)
                    .clickable(role = Role.Button) { ctx.onPrayerSettings(ctx.current) }.then(inside),
            ) {
                Text(stringResource(R.string.ui_hour_psalms), style = MaterialTheme.typography.labelLarge)
                Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            above = { WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents) },
            text = {
                BoxWithConstraints(Modifier.weight(1f)) { currentCard(Modifier.fillMaxSize().currentHourOutline(true, MaterialTheme.shapes.extraLarge), minOf(maxHeight, maxWidth / 2)) }
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    streak(Modifier.weight(1f).fillMaxHeight())
                    prayedToday(Modifier.weight(1f).fillMaxHeight())
                }
            },
            picture = {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    BentoPicture(ctx, next, Modifier.weight(1f).fillMaxHeight(), stringResource(R.string.ui_next_prayer))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        if (later != null) BentoPicture(ctx, later, Modifier.fillMaxWidth().weight(1f))
                        psalms(if (later == null) Modifier.weight(1f) else Modifier)
                    }
                }
            },
        )
        return
    }
    // Nothing scrolls: the tiles share the height left by the date and the current hour. On a short screen, or with
    // large text, the current hour's picture is lower and the third picture gives its place to the two numbers.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val short = maxHeight < tuneDp("short.height", 610.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val aspect = if (short) tune("current.shortAspect", 3.4f) else tune("current.aspect", 2.3f)
        val pictureHeight = (maxWidth - LayoutSpacing.Screen * 2) / aspect.coerceIn(1.5f, 4f)
        val third = later.takeUnless { short }
        Column(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
            currentCard(Modifier.fillMaxWidth().heightIn(min = pictureHeight), pictureHeight)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    val share = if (third == null) Modifier.weight(1f) else Modifier
                    streak(share)
                    prayedToday(share)
                    if (third != null) BentoPicture(ctx, third, Modifier.fillMaxWidth().weight(1f))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    BentoPicture(ctx, next, Modifier.fillMaxWidth().weight(1f), stringResource(R.string.ui_next_prayer))
                    psalms(Modifier)
                }
            }
        }
    }
}

internal fun HomeContext.isDayHour(key: String) = minutesOf(key) in 300..1110

@Composable
private fun DayNightHome(ctx: HomeContext, modifier: Modifier) {
    val day = ctx.keys.filter { ctx.isDayHour(it) }
    val night = ctx.keys - day.toSet()
    val surface = MaterialTheme.colorScheme.solidSurface
    val dayInk = MaterialTheme.colorScheme.onSurface
    // As much gold as the theme's text colour can still be read on.
    val dayBg = listOf(0.4f, 0.3f, 0.2f, 0.1f).map { lerp(surface, NightHighlight, it) }
        .firstOrNull { colorContrast(dayInk.toArgb(), it.toArgb()) >= 4.5f } ?: surface
    val nightBg = Color(0xFF2A2350)
    val nowText = stringResource(R.string.ui_now)
    val current = prayerTitle(ctx.current) + " " + ctx.time(ctx.current)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    if (LocalWideHome.current) {
        WideDayNight(ctx, day, night, dayBg, dayInk, nightBg, modifier)
        return
    }
    // A horizon: the day sits above it, the night below it, and the current hour is the sun or moon on that line.
    // Nothing scrolls: the sun takes the height left over. On a short screen, or with large text, the rows are lower.
    BoxWithConstraints(modifier.fillMaxSize()) {
        // A half with more than five hours takes a second row of pictures.
        val extra = if (maxOf(day.size, night.size) > 5) tuneDp("thumb.size", 60.dp) + LayoutSpacing.Section * 2 else 0.dp
        val short = maxHeight < (tuneDp("short.height", 580.dp) + extra) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val thumb = if (short) tuneDp("thumb.shortSize", 44.dp) else tuneDp("thumb.size", 60.dp)
        val part = Modifier.fillMaxWidth()
        Column(Modifier.fillMaxSize()) {
            Column(
                part.background(dayBg).padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                if (day.isNotEmpty()) {
                    if (!short) HorizonTitle("☀  " + stringResource(R.string.ui_day_hours), dayInk)
                    HourCircles(ctx, day, thumb, dayInk, if (dayBg.luminance() > 0.3f) DayHighlight else NightHighlight)
                }
            }
            BoxWithConstraints(part.weight(1f), contentAlignment = Alignment.Center) {
                Column(Modifier.fillMaxSize()) {
                    Box(part.weight(1f).background(dayBg))
                    Box(part.weight(1f).background(nightBg))
                }
                val sun = (minOf(maxHeight, maxWidth) - LayoutSpacing.Item * 2).coerceIn(0.dp, tuneDp("sun.maxSize", 220.dp))
                Box(
                    Modifier.size(sun).clip(CircleShape).background(NightHighlight).clickable(role = Role.Button) { ctx.open() }
                        .semantics {
                            contentDescription = current
                            stateDescription = nowText
                        }.padding(4.dp).clip(CircleShape),
                ) { HourPane(ctx.current, zoom, Modifier.fillMaxSize()) }
            }
            Column(
                part.background(nightBg).padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, bottom = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(prayerTitle(ctx.current), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                if (night.isNotEmpty()) {
                    if (!short) HorizonTitle("☾  " + stringResource(R.string.ui_night_hours), Color.White)
                    HourCircles(ctx, night, thumb, Color.White, NightHighlight)
                }
            }
        }
    }
}

/** The horizon on a phone on its side: day above, night below, their hours at the start side and the sun on the line at the end. */
@Composable
private fun WideDayNight(ctx: HomeContext, day: List<String>, night: List<String>, dayBg: Color, dayInk: Color, nightBg: Color, modifier: Modifier) {
    val nowText = stringResource(R.string.ui_now)
    val current = prayerTitle(ctx.current) + " " + ctx.time(ctx.current)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val thumb = tuneDp("wide.thumbSize", 54.dp)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val horizon = maxHeight * 0.53f
        val sun = tuneDp("wide.sunSize", 196.dp)
        val beside = PaddingValues(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen + sun + LayoutSpacing.Section)
        val hours = @Composable { title: String, keys: List<String>, ink: Color, highlight: Color ->
            if (keys.isNotEmpty()) Row(
                Modifier.fillMaxWidth().padding(beside),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizonTitle(title, ink)
                Box(Modifier.weight(1f)) { HourCircles(ctx, keys, thumb, ink, highlight, oneRow = true) }
            }
        }
        Column(
            Modifier.fillMaxSize().drawBehind {
                // Each half runs on to its edge of the screen.
                val beyond = 64.dp.toPx()
                val line = horizon.toPx()
                drawRect(dayBg, Offset(0f, -beyond), Size(size.width, line + beyond))
                drawRect(nightBg, Offset(0f, line), Size(size.width, size.height - line + beyond))
            },
        ) {
            Column(Modifier.fillMaxWidth().height(horizon).padding(top = LayoutSpacing.Item)) {
                Box(Modifier.padding(horizontal = LayoutSpacing.Screen)) { WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    hours("☀  " + stringResource(R.string.ui_day_hours), day, dayInk, if (dayBg.luminance() > 0.3f) DayHighlight else NightHighlight)
                }
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(bottom = LayoutSpacing.Text),
                verticalArrangement = Arrangement.SpaceEvenly,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(beside),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FittedText(prayerTitle(ctx.current), MaterialTheme.typography.titleLarge, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.White)
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                hours("☾  " + stringResource(R.string.ui_night_hours), night, Color.White, NightHighlight)
            }
        }
        Box(
            Modifier.align(Alignment.TopEnd).offset(x = -LayoutSpacing.Screen, y = horizon - sun / 2).size(sun).clip(CircleShape)
                .background(NightHighlight).clickable(role = Role.Button) { ctx.open() }
                .semantics {
                    contentDescription = current
                    stateDescription = nowText
                }.padding(4.dp).clip(CircleShape),
        ) { HourPane(ctx.current, zoom, Modifier.fillMaxSize()) }
    }
}

// Highlights contrast with the part behind them: gold on the night navy, dark amber on the day cream.
private val NightHighlight = Color(0xFFF6C56B)
private val DayHighlight = Color(0xFF7A4A00)

@Composable
private fun HorizonTitle(text: String, ink: Color) {
    Text(text, color = ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

/** Hours as round pictures with their short names; the current one has a [highlight] ring, and on a phone on its side an outline round it all. */
@Composable
private fun HourCircles(ctx: HomeContext, keys: List<String>, thumb: Dp, ink: Color, highlight: Color, oneRow: Boolean = false) {
    val nowText = stringResource(R.string.ui_now)
    val outlined = LocalWideHome.current
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    // More than five hours in one half (the user can move an hour's time) take two rows, so no name is squeezed.
    val rows = if (keys.size > 5 && !oneRow) keys.chunked((keys.size + 1) / 2) else listOf(keys)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                row.forEach { key ->
                    val now = key == ctx.current
                    val name = prayerTitle(key) + " " + ctx.time(key)
                    Column(
                        Modifier.weight(1f).clip(if (outlined) MaterialTheme.shapes.medium else MaterialTheme.shapes.small)
                            .then(if (outlined && now) Modifier.border(3.dp, highlight, MaterialTheme.shapes.medium) else Modifier)
                            .clickable(role = Role.Button) { ctx.open(key) }
                            .padding(horizontal = if (oneRow) LayoutSpacing.Text else 0.dp, vertical = if (outlined) LayoutSpacing.Text else 0.dp)
                            .clearAndSetSemantics {
                                contentDescription = name
                                role = Role.Button
                                if (now) stateDescription = nowText
                                onClick { ctx.open(key); true }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.widthIn(max = thumb).fillMaxWidth().aspectRatio(1f).clip(CircleShape)
                                .background(if (now) highlight else ink.copy(alpha = 0.4f)).padding(if (now) 4.dp else 1.dp).clip(CircleShape),
                        ) { HourPane(key, zoom, Modifier.fillMaxSize()) }
                        if (outlined) FittedText(
                            shortPrayerTitle(key),
                            MaterialTheme.typography.labelMedium,
                            Modifier.padding(horizontal = if (oneRow) 0.dp else LayoutSpacing.Text),
                            fontWeight = if (now) FontWeight.Bold else null,
                            color = ink,
                        ) else WholeWordsText(shortPrayerTitle(key), ink, MaterialTheme.typography.labelMedium.let { if (now) it.copy(fontWeight = FontWeight.Bold) else it })
                    }
                }
            }
        }
    }
}

/** One photo on the line: white paper, the hour's picture and its short name. The current hour hangs straight, larger and outlined. */
@Composable
private fun HangingPhoto(ctx: HomeContext, key: String, tilt: Float, modifier: Modifier) {
    val now = key == ctx.current
    val nowText = stringResource(R.string.ui_now)
    val name = prayerTitle(key) + " " + ctx.time(key)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val paper = RoundedCornerShape(2.dp)
    Column(
        modifier.zIndex(if (now) 1f else 0f).scale(if (now) 1.06f else 1f).rotate(if (now) 0f else tilt)
            .background(Color(0xFFFFFDF8), paper)
            .then(if (now) Modifier.border(tuneDp("now.borderWidth", 4.dp), MaterialTheme.colorScheme.primary, paper) else Modifier)
            .clickable(role = Role.Button) { ctx.open(key) }
            .clearAndSetSemantics {
                contentDescription = name
                role = Role.Button
                if (now) stateDescription = nowText
                onClick { ctx.open(key); true }
            }.padding(LayoutSpacing.Text),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth().clip(paper)) { HourPane(key, zoom, Modifier.fillMaxSize()) }
        // The photo paper stays white, so its caption is always dark.
        WholeWordsText(shortPrayerTitle(key), Color(0xFF2B2118), MaterialTheme.typography.labelMedium.let { if (now) it.copy(fontWeight = FontWeight.Bold) else it })
    }
}

@Composable
private fun HourPicturesHome(ctx: HomeContext, modifier: Modifier) {
    val string = MaterialTheme.colorScheme.outline
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val photoLine = @Composable { line: Int, keys: List<String>, photo: Dp, place: Modifier ->
        Box(place.fillMaxWidth()) {
            Canvas(Modifier.fillMaxWidth().height(24.dp)) {
                val path = Path().apply { moveTo(0f, 0f); quadraticTo(size.width / 2, size.height, size.width, 0f) }
                drawPath(path, string, style = Stroke(2.dp.toPx()))
            }
            Row(Modifier.fillMaxSize().padding(top = LayoutSpacing.Text), horizontalArrangement = Arrangement.SpaceEvenly) {
                keys.forEachIndexed { i, key ->
                    HangingPhoto(ctx, key, if ((i + line) % 2 == 0) -3f else 3f, Modifier.width(photo).heightIn(max = photo * (if (LocalWideHome.current) 1.02f else 1.2f) + 34.dp * LocalDensity.current.fontScale).fillMaxHeight())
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
            textShare = 0.36f,
            text = {
                today()
                now()
            },
            picture = {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val lines = evenParts(ctx.keys, if (ctx.keys.size > 5) 2 else 1)
                    val longest = lines.maxOf { it.size }
                    val photo = ((maxWidth - LayoutSpacing.Text * (longest - 1)) / longest).coerceIn(0.dp, 140.dp)
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        lines.forEachIndexed { line, keys -> photoLine(line, keys, photo, Modifier.weight(1f)) }
                    }
                }
            },
        )
        return
    }
    // Nothing scrolls: the photos hang on two or three lines that share the height left by the two panels.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val short = maxHeight < tuneDp("short.height", 580.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        // A few hours hang two in a line, so that their photos are large.
        val perLine = if (short) 5 else if (ctx.keys.size <= 4) 2 else 4
        val lines = evenParts(ctx.keys, (ctx.keys.size + perLine - 1) / perLine)
        val longest = lines.maxOf { it.size }
        val gap = LayoutSpacing.Text
        val photo = ((maxWidth - LayoutSpacing.Screen * 2 - gap * (longest - 1)) / longest).coerceIn(0.dp, tuneDp("photo.maxSize", 220.dp))
        Column(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            today()
            // The lines of a few hours are only as high as their photos and hang in the middle of the page.
            val most = photo * 1.2f + 34.dp * LocalDensity.current.fontScale + LayoutSpacing.Section
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterVertically)) {
                lines.forEachIndexed { line, keys -> photoLine(line, keys, photo, Modifier.weight(1f, fill = false).heightIn(max = most)) }
            }
            now()
        }
    }
}

/** Hour of the day each prayer keeps, for the large number on the poster. */
internal fun hourOfDay(key: String): Int = when (key) {
    "Prime" -> 1
    "Terce" -> 3
    "Sext" -> 6
    "None" -> 9
    "Vespers" -> 11
    "Compline", "Viel" -> 12
    "Midnight_1" -> 1
    "Midnight_2" -> 2
    "Midnight_3" -> 3
    else -> 0
}

/** The hour before or after the current one at the foot of the poster: its name and time; tapping opens it. */
@Composable
private fun PosterNeighbour(ctx: HomeContext, key: String, label: String, modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
            .clickable(role = Role.Button) { ctx.open(key) }.padding(LayoutSpacing.Text),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        Text(ctx.time(key), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PosterHome(ctx: HomeContext, modifier: Modifier) {
    val before = ctx.schedule.keyFromCurrent(-1)
    val after = ctx.schedule.nextKey
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val bigNumber = @Composable { number: Dp ->
        val numberSize = with(LocalDensity.current) { number.toSp() }
        Text(
            String.format(currentLocale(), "%d", hourOfDay(ctx.current)),
            Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            fontSize = numberSize,
            fontWeight = FontWeight.Bold,
            lineHeight = numberSize,
            maxLines = 1,
            softWrap = false,
        )
    }
    val picture = @Composable { place: Modifier ->
        val open = prayerTitle(ctx.current) + " " + ctx.time(ctx.current)
        Box(
            place.clip(MaterialTheme.shapes.large)
                .clickable(role = Role.Button) { ctx.open() }.semantics { contentDescription = open },
        ) { HourPane(ctx.current, zoom, Modifier.fillMaxSize()) }
    }
    val name = @Composable { style: TextStyle ->
        Text(
            prayerTitle(ctx.current),
            style = style,
            fontWeight = FontWeight.Bold,
        )
    }
    val pray = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            PrayNowButton(ctx)
            Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
        }
    }
    val neighbours = @Composable {
        if (ctx.keys.size > 1) {
            HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                if (before != after) {
                    PosterNeighbour(ctx, before, stringResource(R.string.ui_before, prayerTitle(before)), Modifier.weight(1f))
                }
                PosterNeighbour(ctx, after, stringResource(R.string.ui_after, prayerTitle(after)), Modifier.weight(1f))
            }
        }
    }
    if (LocalWideHome.current) {
        Column(
            modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents)
            // The poster lies on its side: the number and the words at the start, the whole picture at the end.
            Row(
                Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
            ) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    Row(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        bigNumber(tuneDp("wide.numberSize", 120.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                            name(MaterialTheme.typography.headlineSmall)
                            pray()
                        }
                    }
                    neighbours()
                }
                picture(Modifier.fillMaxHeight().aspectRatio(1f))
            }
        }
        return
    }
    // Nothing scrolls: the poster fills the page, and its number and picture take the height left over.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val short = maxHeight < tuneDp("short.height", 580.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val gap = if (short) LayoutSpacing.Text else LayoutSpacing.Item
        Column(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = LayoutSpacing.CardPadding, vertical = gap),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    // The number is a picture of the hour, so it follows the poster's size and not the text size.
                    val number = minOf(tuneDp("number.size", 130.dp), maxHeight * 0.8f, maxWidth * 0.36f)
                    Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        bigNumber(number)
                        picture(Modifier.weight(1f).fillMaxHeight())
                    }
                }
                name(if (short) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium)
                pray()
                neighbours()
            }
        }
    }
}

@Composable
private fun CoverflowHome(ctx: HomeContext, modifier: Modifier) {
    val pager = rememberHourPager(ctx)
    val key = ctx.keys[pager.currentPage.coerceIn(ctx.keys.indices)]
    val nowText = stringResource(R.string.ui_now)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    // The covers beside the middle one turn their faces to it in both reading directions.
    val turn = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -40f else 40f
    val today = @Composable { place: Modifier ->
        ReadablePanel(place) {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val covers = @Composable { place: Modifier ->
        BoxWithConstraints(place, contentAlignment = Alignment.Center) {
            // On a phone on its side the covers beside the middle one stand whole, partly behind it.
            val wide = LocalWideHome.current
            val cover = maxWidth * (tuneCount("wide.coverPercent", 48, 30..60) / 100f)
            val side = if (wide) (maxWidth - cover) / 2 else tuneDp("cover.sidePadding", 72.dp)
            // On a tall phone the covers stop growing, or the arms of the crosses would be cut.
            val coverHeight = minOf(maxHeight, (maxWidth - side * 2) * 1.4f)
            HorizontalPager(
                pager,
                Modifier.fillMaxWidth().height(coverHeight).ignoreVerticalSwipes(),
                contentPadding = PaddingValues(horizontal = side),
                pageSpacing = if (wide) cover * -0.32f else (-24).dp,
                flingBehavior = easyTurn(pager),
            ) { page ->
                val pageKey = ctx.keys[page]
                val now = pageKey == ctx.current
                val name = prayerTitle(pageKey) + " " + ctx.time(pageKey)
                val shape = MaterialTheme.shapes.extraLarge
                Box(
                    Modifier.zIndex(if (page == pager.currentPage) 1f else 0f).fillMaxSize().graphicsLayer {
                        val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        val distance = abs(offset).coerceAtMost(1f)
                        rotationY = offset.coerceIn(-1f, 1f) * turn
                        scaleX = 1f - distance * 0.18f
                        scaleY = 1f - distance * 0.18f
                        alpha = 1f - distance * 0.4f
                        cameraDistance = 12 * density
                    }.clip(shape)
                        .border(
                            if (now) tuneDp("now.borderWidth", 5.dp) else 2.dp,
                            if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.solidSurface,
                            shape,
                        )
                        .clickable(role = Role.Button) { ctx.open(pageKey) }
                        .semantics {
                            contentDescription = name
                            if (now) stateDescription = nowText
                        },
                ) { HourPane(pageKey, zoom, Modifier.fillMaxSize()) }
            }
        }
    }
    val words = @Composable { place: Modifier ->
        ReadablePanel(place) {
            // Every name is laid out and one is seen, so the panel, and with it the covers, keep their height while swiping.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ctx.keys.forEach { name ->
                    Text(
                        prayerTitle(name),
                        if (name == key) Modifier else Modifier.alpha(0f).clearAndSetSemantics {},
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrayNowButton(ctx, key = key)
                Text(hourTimeLabel(ctx, key), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            textShare = 0.36f,
            text = {
                today(Modifier)
                words(Modifier)
            },
            picture = { covers(Modifier.weight(1f).fillMaxWidth()) },
        )
        return
    }
    val sides = Modifier.padding(horizontal = LayoutSpacing.Screen)
    // Only the covers move, sideways; they take the height left over by the two panels.
    Column(modifier.fillMaxSize().padding(vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
        today(sides)
        covers(Modifier.weight(1f).fillMaxWidth())
        words(sides)
    }
}

@Composable
private fun StoriesHome(ctx: HomeContext, modifier: Modifier) {
    val context = LocalContext.current
    val verse = hourVerse(ctx.current)
    val title = prayerTitle(ctx.current)
    val name = title + " " + ctx.time(ctx.current)
    val nowText = stringResource(R.string.ui_now)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val stories = @Composable { thumb: Dp ->
        ReadablePanel {
            // The short names grow with the text size only so far: larger, they would push the prayer's own card off the screen.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.5f))) {
                HourCircles(
                    ctx,
                    ctx.keys,
                    thumb,
                    MaterialTheme.colorScheme.onSurface,
                    MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    val post = @Composable { place: Modifier, showVerse: Boolean, showMore: Boolean ->
        Column(place.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)) {
            Row(
                Modifier.padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (showMore) Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
            }
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RectangleShape).clickable(role = Role.Button) { ctx.open() }
                    .semantics {
                        contentDescription = name
                        stateDescription = nowText
                    },
            ) { WholeHourPicture(ctx.current, zoom, Modifier.fillMaxSize()) }
            if (showVerse) {
                Text(
                    verse,
                    Modifier.padding(start = LayoutSpacing.CardPadding, end = LayoutSpacing.CardPadding, top = LayoutSpacing.Item),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                PrayNowButton(ctx)
                if (showMore) {
                    TextButton(onClick = { ctx.onPrayerSettings(ctx.current) }) { Text(stringResource(R.string.ui_psalms_short)) }
                    TextButton(onClick = { if (!ctx.preview) shareText(context, "$title\n$verse") }) { Text(stringResource(R.string.ui_share)) }
                } else {
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            text = {
                today()
                stories(tuneDp("wide.thumbSize", 50.dp))
            },
            picture = { post(Modifier.fillMaxWidth().weight(1f), true, true) },
        )
        return
    }
    // Every hour is a story circle in sight, and the current one is the post below; its picture takes the height left over.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val textScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val short = maxHeight < tuneDp("short.height", 620.dp) * textScale
        // On a low screen, or with large text, the verse gives its place to the picture.
        val showVerse = maxHeight >= tuneDp("verse.minHeight", 580.dp) + 200.dp * (textScale - 1f)
        // With very large text only "Pray now" is left and the time moves beside it, so the name has the whole width and nothing is cut.
        val showMore = maxHeight >= tuneDp("more.minHeight", 400.dp) * textScale
        Column(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            today()
            stories(if (short) tuneDp("thumb.shortSize", 40.dp) else tuneDp("thumb.size", 56.dp))
            post(Modifier.fillMaxWidth().weight(1f), showVerse, showMore)
        }
    }
}

/** A sheet of frosted glass; the picture behind shows through just enough for every text to stay readable. */
@Composable
private fun GlassPanel(content: @Composable ColumnScope.() -> Unit) {
    val shape = MaterialTheme.shapes.extraLarge
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.solidSurface.copy(alpha = tuneCount("glass.percent", 90, 50..100) / 100f))
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f), shape)
            .padding(horizontal = LayoutSpacing.CardPadding, vertical = if (LocalWideHome.current) LayoutSpacing.Item else LayoutSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        content = content,
    )
}

@Composable
private fun FrostedGlassHome(ctx: HomeContext, modifier: Modifier) {
    val history = rememberHistory(ctx.preview)
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    val name = prayerTitle(ctx.current) + " " + ctx.time(ctx.current)
    val nowText = stringResource(R.string.ui_now)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val today = @Composable {
        GlassPanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val picture = @Composable { place: Modifier ->
        Box(
            place.clip(MaterialTheme.shapes.extraLarge).clickable(role = Role.Button) { ctx.open() }
                .semantics {
                    contentDescription = name
                    stateDescription = nowText
                },
        ) { WholeHourPicture(ctx.current, zoom, Modifier.fillMaxSize()) }
    }
    val now = @Composable {
        GlassPanel {
            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                PrayNowButton(ctx)
                Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    val numbers = @Composable {
        GlassPanel {
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                listOf(
                    history.streak().toString() to stringResource(R.string.ui_streak_short),
                    stringResource(R.string.ui_count_of, prayed, ctx.keys.size) to stringResource(R.string.ui_prayed_today_short),
                    timeLeft(ctx.schedule.minutesUntilNext) to if (LocalWideHome.current) shortPrayerTitle(ctx.schedule.nextKey) else prayerTitle(ctx.schedule.nextKey),
                ).forEachIndexed { index, (value, label) ->
                    // The last one can hold a long prayer name.
                    Column(Modifier.weight(if (index == 2) 1.4f else 1f).semantics(mergeDescendants = true) {}) {
                        val ink = MaterialTheme.colorScheme.onSurface
                        WholeWordsText(value, ink, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        WholeWordsText(label, ink, MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
    val wide = LocalWideHome.current
    val veil = MaterialTheme.colorScheme.solidSurface.copy(alpha = 0.5f)
    // On a phone on its side the blurred picture runs on behind the status and gesture bars.
    BoxWithConstraints(modifier.fillMaxSize().then(if (wide) Modifier else Modifier.clip(RectangleShape))) {
        // With very large text the numbers give their place to the picture and the prayer's name.
        val showNumbers = maxHeight >= tuneDp("numbers.minHeight", 430.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        // Blurred picture behind everything (a plain dimmed picture before Android 12, which has no blur).
        // It is larger than the page, because a blur fades out at its edges.
        HourArt(
            ctx.current,
            Modifier.fillMaxSize().scale(1.3f).then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(30.dp) else Modifier),
            RectangleShape,
        )
        Box(Modifier.fillMaxSize().homeBackground(SolidColor(MaterialTheme.colorScheme.solidSurface.copy(alpha = 0.35f))))
        // The clock and the battery stand on the light strip that the other designs give them.
        if (wide) Box(
            Modifier.fillMaxWidth().drawBehind {
                val above = 64.dp.toPx()
                drawRect(veil, Offset(0f, -above), Size(size.width, above))
            },
        )
        if (wide) {
            WideHome(
                Modifier,
                text = {
                    today()
                    now()
                    numbers()
                },
                picture = { picture(Modifier.fillMaxWidth().weight(1f)) },
            )
            return@BoxWithConstraints
        }
        // Nothing scrolls: the picture takes the height left over by the glass panels.
        Column(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            today()
            picture(Modifier.fillMaxWidth().weight(1f))
            now()
            if (showNumbers) {
                numbers()
            }
        }
    }
}
