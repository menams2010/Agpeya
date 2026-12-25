package com.mina.agpeya

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.dayKey
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Arch: a tall shape with a round top, as the icons on an iconostasis. */
internal val ArchShape = RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomStartPercent = 6, bottomEndPercent = 6)

@Composable
internal fun Set1Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.ICONOSTASIS -> IconostasisHome(ctx, modifier)
        AppLayoutStyle.DAY_PATH -> DayPathHome(ctx, modifier)
        AppLayoutStyle.MANUSCRIPT -> ManuscriptHome(ctx, modifier)
        else -> SunArcHome(ctx, modifier)
    }
}

@Composable
private fun IconostasisHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The text grows only as far as the names stay whole, and a lower page gets tighter cards and smaller hours.
        val scale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.short", 530.dp)).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
            IconostasisPage(ctx, maxHeight / scale.coerceAtLeast(1f))
        }
    }
}

/** The page of the iconostasis on a page [high], as it would be at the normal text size. */
@Composable
private fun IconostasisPage(ctx: HomeContext, high: Dp) {
    val keys = ctx.keys
    val index = ctx.schedule.currentIndex
    fun around(offset: Int) = keys[((index + offset) % keys.size + keys.size) % keys.size]
    val sides = Modifier.padding(horizontal = LayoutSpacing.Screen)
    val nowBorder = tuneDp("now.borderWidth", 3.dp)
    val inside = if (high < tuneDp("page.low", 620.dp)) LayoutSpacing.Text else LayoutSpacing.Item
    val short = high < tuneDp("page.short", 530.dp)
    val band = high >= tuneDp("page.band", 500.dp)
    val wide = LocalWideHome.current
    val pictures = wide || high >= tuneDp("page.pictures", 440.dp)
    // The words and the hours stand on cards, so they are readable on any photo.
    val card = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
    val arches = @Composable { space: Modifier ->
        BoxWithConstraints(space) {
            // On a screen too short for them the arches go; the row below shows the same hours.
            if (maxHeight >= tuneDp("arches.minHeight", 96.dp)) {
                // With few hours shown, fewer arches, so no hour appears twice.
                val beside = ((keys.size - 1) / 2).coerceIn(0, 2)
                val gaps = LayoutSpacing.Text * (beside * 2)
                val mainWidth = minOf((maxWidth - gaps) * 2.2f / (2.2f + beside * 2), 240.dp)
                // On a tall phone the arch stops growing, or the arms of the cross would be cut.
                val mainHeight = minOf(maxHeight, mainWidth * 1.4f)
                val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
                Row(
                    Modifier.fillMaxWidth().align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    (-beside..beside).forEach { offset ->
                        val key = around(offset)
                        val main = offset == 0
                        val name = prayerTitle(key)
                        HourPane(
                            key,
                            zoom,
                            // Side arches keep a shape wide enough for the arms of a cross.
                            (if (main && beside == 0) Modifier.width(minOf(mainWidth, mainHeight * 0.9f)) else Modifier.weight(if (main) 2.2f else 1f))
                                .then(if (main) Modifier.height(mainHeight) else Modifier.aspectRatio(0.7f))
                                .border(if (main) nowBorder else 1.dp, MaterialTheme.colorScheme.primary, ArchShape)
                                .clip(ArchShape)
                                .semantics { contentDescription = name }
                                .clickable(role = Role.Button) { ctx.open(key) },
                        )
                    }
                }
            }
        }
    }
    val now = @Composable { place: Modifier ->
        Column(
            // Narrow sides, so the next prayer and its time mostly fit in one line.
            place.then(card).padding(horizontal = LayoutSpacing.Text, vertical = inside),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        ) {
            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            PrayNowButton(ctx)
            Text(
                stringResource(R.string.ui_next_prayer) + ": " + prayerTitle(ctx.schedule.nextKey) + " · " +
                    ctx.time(ctx.schedule.nextKey) + " · " + timeLeft(ctx.schedule.minutesUntilNext),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
    val hours = @Composable {
        // One row that scrolls sideways, opening on the current hour; on a phone on its side all the hours fit in it.
        val cardWidth = tuneDp("hours.cardWidth", 80.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val picture = if (wide) 0.6f else if (short) 0.55f else if (inside < LayoutSpacing.Item) 0.8f else 1f
        val nowText = stringResource(R.string.ui_now)
        Row(
            if (wide) card.padding(horizontal = LayoutSpacing.Text) else {
                sides.then(card).horizontalScroll(rememberHoursScroll(ctx.schedule, cardWidth, LayoutSpacing.CardPadding))
                    .padding(horizontal = LayoutSpacing.CardPadding, vertical = inside)
            },
            // A few hours stand in the middle of the card.
            horizontalArrangement = Arrangement.spacedBy(if (wide) LayoutSpacing.Text else LayoutSpacing.Item, Alignment.CenterHorizontally),
        ) {
            keys.forEach { key ->
                val current = key == ctx.current
                val name = prayerTitle(key)
                val outline = if (current && !pictures) Modifier.border(nowBorder, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier
                Column(
                    (if (wide) Modifier.weight(1f, fill = false).width(cardWidth) else Modifier.width(cardWidth)).then(outline)
                        .currentHourOutline(current, MaterialTheme.shapes.medium).clickable(role = Role.Button) { ctx.open(key) }
                        .padding(vertical = if (pictures && !wide) 0.dp else LayoutSpacing.Text)
                        .semantics { if (current) stateDescription = nowText },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                ) {
                    // On the lowest pages only the names are left.
                    if (pictures) HourArt(
                        key,
                        Modifier.size(tuneDp("hours.imageWidth", 72.dp) * picture, tuneDp("hours.imageHeight", 88.dp) * picture).border(
                            if (current) nowBorder else 1.dp,
                            if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ArchShape,
                        ),
                        ArchShape,
                    )
                    // The short name fits under the arch; a screen reader says the full one.
                    val nameStyle = MaterialTheme.typography.titleSmall
                    if (wide) FittedText(
                        shortPrayerTitle(key),
                        nameStyle,
                        Modifier.padding(horizontal = LayoutSpacing.Text).clearAndSetSemantics { contentDescription = name },
                        fontWeight = if (current) FontWeight.Bold else null,
                    ) else WholeWordsText(
                        shortPrayerTitle(key),
                        LocalContentColor.current,
                        if (current) nameStyle.copy(fontWeight = FontWeight.Bold) else nameStyle,
                        Modifier.clearAndSetSemantics { contentDescription = name },
                    )
                }
            }
        }
    }
    if (wide) {
        WideHome(
            Modifier,
            above = { WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents) },
            text = { now(Modifier) },
            picture = { arches(Modifier.fillMaxWidth().weight(1f)) },
            below = { hours() },
        )
        return
    }
    // Fits one screen: the arches take the height left over.
    Column(
        Modifier.fillMaxSize().padding(vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel(sides) {
            TodayDateLine()
            // A long title must not push the hours out of a low page.
            val lines = if (!band) 1 else if (inside < LayoutSpacing.Item) 2 else Int.MAX_VALUE
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
        }
        if (band) Text(
            "✠  " + stringResource(R.string.ui_current_prayer) + "  ✠",
            sides.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.primary)
                .padding(vertical = LayoutSpacing.Text),
            color = MaterialTheme.colorScheme.onPrimary,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge,
        )
        arches(sides.fillMaxWidth().weight(1f))
        now(sides)
        hours()
    }
}

@Composable
private fun DayPathHome(ctx: HomeContext, modifier: Modifier) {
    val history = rememberHistory(ctx.preview)
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    fun tick(key: String) = if (ctx.status(key, history) == HourStatus.PRAYED) "✓ " else ""
    fun dotSize(i: Int) = if (i == ctx.schedule.currentIndex) 20 else 16
    val line = MaterialTheme.colorScheme.outlineVariant
    val progress = @Composable {
        Text(
            stringResource(R.string.ui_today_prayed, prayed, ctx.keys.size),
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        LinearProgressIndicator(
            progress = { if (ctx.keys.isEmpty()) 0f else prayed.toFloat() / ctx.keys.size },
            modifier = Modifier.fillMaxWidth().height(LayoutSpacing.Text).clip(RoundedCornerShape(50)),
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )
    }
    val currentCard = @Composable { place: Modifier, picture: Dp ->
        Row(
            place.clip(MaterialTheme.shapes.large)
                .border(tuneDp("now.borderWidth", 2.dp), MaterialTheme.colorScheme.primary, MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                // The time sits beside the button, so the card stays two lines tall.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    PrayNowButton(ctx)
                    Text(tick(ctx.current) + hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                }
            }
            HourArt(ctx.current, Modifier.size(picture), RoundedCornerShape(14.dp))
        }
    }
    if (LocalWideHome.current) {
        val nowText = stringResource(R.string.ui_now)
        WideHome(
            modifier,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                ReadablePanel { progress() }
            },
            picture = { currentCard(Modifier.weight(1f), tuneDp("wide.currentImageSize", 124.dp)) },
            below = {
                // The path lies along the page, from the day's first hour to its last in the reading direction.
                Row(Modifier.fillMaxWidth()) {
                    ctx.keys.forEachIndexed { i, key ->
                        val current = key == ctx.current
                        val name = prayerTitle(key)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                            Box(
                                Modifier.fillMaxWidth().height(20.dp).drawBehind {
                                    // Each hour draws its half of the way to the dots beside it.
                                    val dot = dotSize(i).dp.toPx() / 2
                                    val before = i > 0
                                    val after = i < ctx.keys.lastIndex
                                    val rtl = layoutDirection == LayoutDirection.Rtl
                                    val y = size.height / 2
                                    if (if (rtl) after else before) drawLine(line, Offset(0f, y), Offset(size.width / 2 - dot, y), 2.dp.toPx())
                                    if (if (rtl) before else after) drawLine(line, Offset(size.width / 2 + dot, y), Offset(size.width, y), 2.dp.toPx())
                                },
                                contentAlignment = Alignment.Center,
                            ) { StatusDot(ctx.status(key, history), dotSize(i)) }
                            // The road runs above the hours, and each hour is a card of its own.
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Text / 2).hourCard(current, MaterialTheme.shapes.medium)
                                    .currentHourOutline(current, MaterialTheme.shapes.medium)
                                    .clickable(role = Role.Button) { ctx.open(key) }
                                    .semantics { if (current) stateDescription = nowText }.padding(vertical = LayoutSpacing.Text),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                PrayerThumb(key, tuneCount("wide.thumbSize", 46, 16..96), current)
                                // A name that is made smaller to fit keeps its line's height, so all the cards are equally tall.
                                Box(Modifier.heightIn(min = 24.dp), contentAlignment = Alignment.Center) {
                                    FittedText(
                                        shortPrayerTitle(key),
                                        MaterialTheme.typography.titleSmall,
                                        Modifier.padding(horizontal = LayoutSpacing.Text).clearAndSetSemantics { contentDescription = name },
                                        fontWeight = if (current) FontWeight.Bold else null,
                                    )
                                }
                                FittedText(tick(key) + ctx.time(key), MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            },
        )
        return
    }
    // The whole path fits on one screen; with large text or a short screen only the path scrolls.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            progress()
        }
        val dotColumn = 32.dp
        val rowHeight = tuneDp("row.height", 38.dp)
        // The middle of each row, by its place in the day: the path runs between the dots, not through them.
        val middles = remember(ctx.keys) { mutableStateMapOf<Int, Float>() }
        FittingHours(
            ctx.schedule,
            Modifier.fillMaxWidth().weight(1f),
            PaddingValues(0.dp),
            Modifier.drawBehind {
                val fromStart = dotColumn.toPx() / 2
                val x = if (layoutDirection == LayoutDirection.Rtl) size.width - fromStart else fromStart
                for (i in 0 until ctx.keys.lastIndex) {
                    val from = (middles[i] ?: continue) + dotSize(i).dp.toPx() / 2
                    val to = (middles[i + 1] ?: continue) - dotSize(i + 1).dp.toPx() / 2
                    if (to > from) drawLine(line, Offset(x, from), Offset(x, to), 2.dp.toPx())
                }
            },
        ) { i, key, rowModifier ->
            // The current hour keeps its card after it has been prayed.
            val current = key == ctx.current
            val status = ctx.status(key, history)
            Row(
                rowModifier.fillMaxWidth().heightIn(min = rowHeight)
                    .onPlaced { middles[i] = it.positionInParent().y + it.size.height / 2f },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(dotColumn), contentAlignment = Alignment.Center) {
                    StatusDot(status, dotSize(i))
                }
                if (current) {
                    currentCard(Modifier.weight(1f), tuneDp("current.imageSize", 76.dp))
                } else {
                    Row(
                        // Each hour is a card of its own, with a gap to the hours above and below it.
                        Modifier.weight(1f).padding(vertical = LayoutSpacing.Text / 2).heightIn(min = rowHeight - LayoutSpacing.Text)
                            .hourCard(false, MaterialTheme.shapes.medium)
                            .clickable { ctx.open(key) }.padding(horizontal = LayoutSpacing.Item, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    ) {
                        PrayerThumb(key, tuneCount("thumb.size", 28, 16..96), highlighted = false)
                        Text(prayerTitle(key), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text(tick(key) + ctx.time(key), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ManuscriptHome(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val frame = Modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
        .border(2.dp, accent, RoundedCornerShape(4.dp)).padding(5.dp)
        .border(1.dp, accent, RoundedCornerShape(2.dp)).padding(LayoutSpacing.Text)
    val heading = @Composable {
        Text("✤  ❧  ✠  ❧  ✤", Modifier.clearAndSetSemantics {}, color = accent, style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier.padding(horizontal = LayoutSpacing.Text),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
                // The time sits beside the button, which leaves the hours more height.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                }
            }
            HourArt(ctx.current, Modifier.size(tuneDp("current.imageSize", 72.dp)).border(3.dp, accent, CircleShape), CircleShape)
        }
        Text(hourVerse(ctx.current), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    val hours = @Composable { space: Modifier, rowHeight: Dp ->
        FittingHours(ctx.schedule, space, PaddingValues(0.dp)) { _, key, rowModifier ->
            val now = key == ctx.current
            val color = if (now) accent else MaterialTheme.colorScheme.onSurface
            val weight = if (now) FontWeight.Bold else null
            Box(
                rowModifier.fillMaxWidth().heightIn(min = rowHeight).clip(RoundedCornerShape(4.dp))
                    .then(if (now) Modifier.border(tuneDp("now.borderWidth", 2.dp), accent, RoundedCornerShape(4.dp)) else Modifier)
                    .clickable { ctx.open(key) }.padding(horizontal = LayoutSpacing.Text),
                contentAlignment = Alignment.Center,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    // The time is measured first, so it always has its place; the name and the leader share the rest.
                    Row(Modifier.weight(1f).alignByBaseline()) {
                        Text(prayerTitle(key), Modifier.alignByBaseline(), color = color, fontWeight = weight)
                        val dots = MaterialTheme.colorScheme.outline
                        // The dotted leader stands on the text's baseline.
                        Canvas(
                            Modifier.weight(1f).height(2.dp).padding(start = LayoutSpacing.Text)
                                .alignBy { it.measuredHeight },
                        ) {
                            drawLine(
                                dots, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f)),
                            )
                        }
                    }
                    Text(ctx.time(key), Modifier.alignByBaseline(), color = color, fontWeight = weight)
                }
            }
        }
    }
    if (LocalWideHome.current) {
        // Two facing pages of the open manuscript: the prayer of the hour, and the day's hours.
        WideHome(
            modifier,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                Column(
                    Modifier.fillMaxWidth().weight(1f).then(frame),
                    verticalArrangement = SpreadAtLeast(LayoutSpacing.Text),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) { heading() }
            },
            picture = { hours(Modifier.fillMaxWidth().weight(1f).then(frame), tuneDp("wide.rowHeight", 28.dp)) },
        )
        return
    }
    // Fits one screen: the framed page takes the height left over, and its hours share what the heading leaves.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).then(frame),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            heading()
            hours(Modifier.fillMaxWidth().weight(1f), tuneDp("row.height", 32.dp))
        }
    }
}

/** Minutes after midnight of an hour's time. */
internal fun HomeContext.minutesOf(key: String): Int = parseMinutes(time(key)) ?: 0

@Composable
private fun SunArcHome(ctx: HomeContext, modifier: Modifier) {
    val surface = MaterialTheme.colorScheme.solidSurface
    val accent = MaterialTheme.colorScheme.primary
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The hours run round a ring from the current one at the top: the ones before it on the side reading starts from,
    // the ones after it on the other, and the row below closes the ring.
    val keys = ctx.keys
    val n = keys.size
    val curIdx = keys.indexOf(ctx.current).coerceAtLeast(0)
    val backwards = (0 until n).map { keys[((curIdx - it) % n + n) % n] }
    val arcKeys = (-2..2).map { j -> j to backwards[((j % n) + n) % n] }.sortedBy { abs(it.first) }.distinctBy { it.second }
    val arcSet = arcKeys.map { it.second }.toSet()
    val restKeys = backwards.filter { it !in arcSet }
    val nowText = stringResource(R.string.ui_now)
    val nowSize = tuneCount("arc.currentSize", 100, 48..160)
    val nodeSize = tuneCount("arc.nodeSize", 68, 32..120)
    val sky = Brush.verticalGradient(listOf(accent.copy(alpha = 0.22f), surface))
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val arc = @Composable { space: Modifier ->
        BoxWithConstraints(space) {
            val fullRadius = maxWidth * 0.42f
            // On a narrow or a short screen the pictures shrink with the arc.
            val pictureScale = (maxWidth / 360.dp).coerceAtMost(1f)
            val heightScale = (maxHeight / (fullRadius + nowSize.dp * pictureScale / 2)).coerceAtMost(1f)
            val scale = pictureScale * heightScale
            val radius = fullRadius * heightScale
            val centreX = maxWidth / 2
            // The arc and its horizon stand in the middle of the height.
            val horizon = (maxHeight + radius + nowSize.dp * scale / 2) / 2
            if (maxWidth > 0.dp && maxHeight > 0.dp) Canvas(Modifier.fillMaxSize()) {
                val r = radius.toPx()
                val cy = horizon.toPx()
                drawArc(
                    accent, 180f, 180f, false,
                    topLeft = Offset(size.width / 2 - r, cy - r), size = Size(2 * r, 2 * r),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))),
                )
                drawLine(accent.copy(alpha = 0.5f), Offset(0f, cy), Offset(size.width, cy), 1.dp.toPx())
            }
            if (maxWidth > 0.dp && maxHeight > 0.dp) arcKeys.forEach { (k, key) ->
                val angle = Math.toRadians(90.0 - k * 36.0)
                val now = key == ctx.current
                val side = ((if (now) nowSize else nodeSize) * scale).roundToInt()
                val name = prayerTitle(key) + " " + ctx.time(key)
                Box(
                    Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(
                        centreX + radius * ((if (rtl) 1 else -1) * cos(angle).toFloat()) - side.dp / 2,
                        horizon - radius * sin(angle).toFloat() - side.dp / 2,
                    ).clip(CircleShape).clickable(role = Role.Button) { ctx.open(key) }.semantics {
                        contentDescription = name
                        if (now) stateDescription = nowText
                    },
                ) { PrayerThumb(key, side, highlighted = now) }
            }
        }
    }
    val others = @Composable {
        if (restKeys.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally)) {
                restKeys.forEach { key ->
                    val name = prayerTitle(key) + " " + ctx.time(key)
                    Box(
                        Modifier.clip(CircleShape).clickable(role = Role.Button) { ctx.open(key) }
                            .semantics { contentDescription = name },
                    ) { PrayerThumb(key, tuneCount("row.nodeSize", 56, 32..64), highlighted = false) }
                }
            }
        }
    }
    val words = @Composable {
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surface)
                .padding(LayoutSpacing.CardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        ) {
            Text(
                prayerTitle(ctx.current),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(hourTimeLabel(ctx, ctx.current) + " · " + hourEvent(ctx.current), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            PrayNowButton(ctx)
            Text(
                stringResource(R.string.ui_next_prayer) + ": " + prayerTitle(ctx.schedule.nextKey) + " · " +
                    ctx.time(ctx.schedule.nextKey) + " · " + timeLeft(ctx.schedule.minutesUntilNext),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier.homeBackground(sky),
            text = {
                today()
                words()
            },
            picture = {
                arc(Modifier.fillMaxWidth().weight(1f))
                others()
            },
        )
        return
    }
    // Fits one screen: the arc takes the height left over.
    Column(
        modifier.fillMaxSize().background(sky)
            .padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        today()
        arc(Modifier.fillMaxWidth().weight(1f))
        others()
        words()
    }
}
