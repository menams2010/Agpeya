package com.mina.agpeya

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.HistorySnapshot
import com.mina.agpeya.data.PrayerHistory
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.dayKey
import com.mina.agpeya.domain.ChurchDay
import com.mina.agpeya.domain.ChurchSeason
import com.mina.agpeya.domain.CopticCalendar
import com.mina.agpeya.events.PrayerEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** Everything a designed home layout needs. [preview] is true for the small picture in the layout picker. */
internal data class HomeContext(
    val schedule: DaySchedule,
    val fontSettings: ReaderFontSettings,
    val onOpenPrayer: (String) -> Unit,
    val onPrayerSettings: (String) -> Unit,
    val onOpenEvents: () -> Unit,
    val preview: Boolean = false,
    val source: SectionSource? = null,
    val events: List<PrayerEvent> = emptyList(),
) {
    val keys: List<String> get() = schedule.keys
    val current: String get() = schedule.currentKey
    fun time(key: String): String = schedule.times[key].orEmpty()
    fun open(key: String = current) = onOpenPrayer(key)
    fun openAt(key: String, sectionId: Int) = source?.openPrayerAt(key, sectionId) ?: onOpenPrayer(key)
}

/** Where an hour stands today. */
internal enum class HourStatus { PRAYED, NOW, PASSED, UPCOMING }

internal fun HomeContext.status(key: String, history: HistorySnapshot): HourStatus = when {
    key in history.prayedOn(dayKey()) -> HourStatus.PRAYED
    key == current -> HourStatus.NOW
    key in schedule.passedKeys -> HourStatus.PASSED
    else -> HourStatus.UPCOMING
}

@Composable
internal fun rememberHistory(preview: Boolean): HistorySnapshot {
    if (preview) return HistorySnapshot()
    val context = LocalContext.current
    val flow = remember { PrayerHistory.snapshot(context) }
    return flow.collectAsState().value ?: HistorySnapshot()
}

/** The parts a prayer opens with, in the prayer language and by the hour's psalm settings; empty in the picker preview. */
@Composable
internal fun rememberSections(ctx: HomeContext, key: String): List<com.mina.agpeya.data.PrayerSection> =
    // A new hour starts empty, so it never shows the parts of the hour before it.
    // The day is a key too: psalms chosen at random change with it.
    key(key) { produceState(emptyList(), key, ctx.source, dayKey()) { ctx.source?.sectionsFor(key)?.collect { value = it } }.value }

@Composable
internal fun rememberChurchDay(): ChurchDay {
    val day by produceState(CopticCalendar.today()) {
        while (true) {
            delay(60_000)
            value = CopticCalendar.today()
        }
    }
    return day
}

/** The app's locale, read so a language change recomposes. */
@Composable
internal fun currentLocale(): java.util.Locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]

@Composable
internal fun copticDateText(day: ChurchDay): String {
    val months = stringArrayResource(R.array.coptic_months)
    return stringResource(R.string.ui_coptic_date, day.coptic.day, months[day.coptic.month - 1], day.coptic.year)
}

@Composable
internal fun seasonText(day: ChurchDay): String? =
    if (day.season == ChurchSeason.NONE) null else stringArrayResource(R.array.coptic_seasons)[day.season.ordinal]

@Composable
internal fun feastText(day: ChurchDay): String? =
    (day.feast ?: day.monthly)?.let { stringArrayResource(R.array.coptic_feasts)[it.ordinal] }

/** Index of an hour in the per-hour arrays (verses, salvation events). */
private fun hourIndex(key: String): Int = when (key) {
    "Prime" -> 0
    "Terce" -> 1
    "Sext" -> 2
    "None" -> 3
    "Vespers" -> 4
    "Compline" -> 5
    "Viel" -> 7
    else -> 6
}

@Composable
internal fun hourVerse(key: String): String = stringArrayResource(R.array.coptic_verses)[hourIndex(key)]

@Composable
internal fun hourEvent(key: String): String = stringArrayResource(R.array.coptic_events)[hourIndex(key)]

/** Coptic numeral of the hour of the day each prayer keeps (1st, 3rd, 6th, 9th, 11th, 12th). */
internal fun copticHourNumeral(key: String): String = when (key) {
    "Prime" -> "ⲁ̅"
    "Terce" -> "ⲅ̅"
    "Sext" -> "ⲋ̅"
    "None" -> "ⲑ̅"
    "Vespers" -> "ⲓ̅ⲁ̅"
    "Compline" -> "ⲓ̅ⲃ̅"
    "Viel" -> "ⲓ̅ⲃ̅"
    "Midnight_1" -> "ⲁ̅"
    "Midnight_2" -> "ⲃ̅"
    "Midnight_3" -> "ⲅ̅"
    else -> ""
}

@Composable
internal fun HourArt(
    key: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    scale: ContentScale = ContentScale.Crop,
    align: Alignment = Alignment.Center,
) {
    Image(
        painterResource(prayerImage(key)),
        contentDescription = null,
        contentScale = scale,
        alignment = align,
        modifier = modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

/** How far down each picture the part worth seeing starts: just above the cross, dove or face nearest its top. */
private fun pictureTop(key: String): Float = when (key) {
    "Sext" -> 0.03f
    "Terce" -> 0.04f
    "None" -> 0.05f
    "Vespers" -> 0.06f
    "Compline", "Midnight_1", "Midnight_3" -> 0.08f
    "Midnight_2" -> 0.07f
    "Prime" -> 0.15f
    "Viel" -> 0.22f
    else -> 0f
}

/**
 * An hour's picture filling a space of any shape. What doesn't fit is cut from the bottom rather than from both ends,
 * so the cross stays whole. [zoom] keeps the frame painted into the pictures out of sight.
 */
@Composable
internal fun HourPane(key: String, zoom: Float, modifier: Modifier = Modifier) {
    val painter = painterResource(prayerImage(key))
    Canvas(modifier.clipToBounds()) {
        val art = painter.intrinsicSize
        val fit = maxOf(size.width / art.width, size.height / art.height) * zoom
        val drawn = Size(art.width * fit, art.height * fit)
        val top = (pictureTop(key) * drawn.height).coerceAtMost(drawn.height * 0.94f - size.height).coerceAtLeast(0f)
        // The cross on the wall of the third hour stands at the left edge of its picture.
        val middle = (drawn.width - size.width) / 2
        val left = if (key == "Terce") minOf(middle, drawn.width * 0.045f) else middle
        translate(-left, -top) { with(painter) { draw(drawn) } }
    }
}

/** Corner of a whole picture, in percent: round enough to hide the corners of the frame painted into the pictures. */
internal const val WholePictureCorner = 20

/** A blurred, darkened copy of an hour's picture. Android 11 and older can't blur: the copy is darker there instead. */
@Composable
internal fun BlurredHourArt(key: String, dim: Float, modifier: Modifier) {
    Box(modifier.clipToBounds()) {
        HourArt(key, Modifier.matchParentSize().scale(1.3f).blur(24.dp), RectangleShape)
        val dark = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) dim else 0.75f
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = dark)))
    }
}

/**
 * An hour's picture in a wide space, whole: it stands in the middle, on a blurred copy of itself that fills the sides.
 * A space about as high as it is wide is filled by [HourPane] alone.
 */
@Composable
internal fun WholeHourPicture(key: String, zoom: Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        // Too low for a picture that says anything.
        if (maxHeight < 40.dp) return@BoxWithConstraints
        BlurredHourArt(key, 0.2f, Modifier.fillMaxSize())
        val space = if (maxWidth > maxHeight * 1.15f) Modifier.fillMaxHeight().aspectRatio(1f) else Modifier.fillMaxSize()
        HourPane(key, zoom, space.clip(RoundedCornerShape(WholePictureCorner)))
    }
}

/** The visible side under a raised button. */
internal val RaisedEdge = 2.dp

/** A button standing out of the page: a shadow, a darker side under it and light from above; on a dark page, where a shadow is lost, also a light rim. */
internal fun Modifier.raised(color: Color, shape: Shape): Modifier {
    val dark = color.luminance() < 0.18f
    return shadow(3.dp, shape)
        .background(lerp(color, Color.Black, if (dark) 0.45f else 0.22f), shape)
        .padding(bottom = RaisedEdge)
        .background(Brush.verticalGradient(listOf(lerp(color, Color.White, if (dark) 0.14f else 0.6f), if (dark) lerp(color, Color.White, 0.06f) else color)), shape)
        .then(if (dark) Modifier.border(1.dp, Color.White.copy(alpha = 0.2f), shape) else Modifier)
}

/** The main button of a home page: in [color] with a thin [rim], and only a light shadow under it, since a large button looks heavy when it is [raised]. */
@Composable
internal fun RaisedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceVariant.compositeOver(MaterialTheme.colorScheme.solidSurface),
    ink: Color = MaterialTheme.colorScheme.onSurface,
    rim: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable () -> Unit,
) {
    Box(
        modifier.shadow(2.dp, CircleShape).background(color, CircleShape).border(1.dp, rim, CircleShape).clip(CircleShape).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 24.dp, vertical = LayoutSpacing.Text),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides ink, LocalTextStyle provides MaterialTheme.typography.labelLarge.copy(textAlign = TextAlign.Center), content = content)
    }
}

/** The words of a [RaisedButton], in one line: where it is short of room they get smaller rather than cut or broken over two lines. */
@Composable
internal fun ButtonWords(text: String, fontWeight: FontWeight? = null) {
    val style = LocalTextStyle.current
    Text(text, fontWeight = fontWeight, autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.7f, maxFontSize = style.fontSize), maxLines = 1)
}

@Composable
internal fun PrayNowButton(ctx: HomeContext, modifier: Modifier = Modifier, key: String = ctx.current, label: String? = null) {
    RaisedButton(onClick = { ctx.open(key) }, modifier = modifier) {
        ButtonWords(label ?: stringResource(R.string.ui_pray_now), FontWeight.Bold)
    }
}

/** "Now · 15:00", or the hour's time. */
@Composable
internal fun hourTimeLabel(ctx: HomeContext, key: String): String =
    if (key == ctx.current) stringResource(R.string.ui_now) + " · " + ctx.time(key) else ctx.time(key)

@Composable
internal fun HomeList(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
        content = content,
    )
}

/** One hour in a list: status mark, name, time; tapping opens it. */
@Composable
internal fun HourRow(
    ctx: HomeContext,
    key: String,
    history: HistorySnapshot,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val status = ctx.status(key, history)
    val now = status == HourStatus.NOW
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
            .background(if (now) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable { ctx.open(key) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        val content = if (now) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        leading?.invoke()
        Text(
            prayerTitle(key),
            Modifier.weight(1f),
            color = content,
            fontWeight = if (now) FontWeight.Bold else null,
            textDecoration = if (status == HourStatus.PRAYED) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            when (status) {
                HourStatus.PRAYED -> "✓"
                HourStatus.NOW -> stringResource(R.string.ui_now)
                else -> ctx.time(key)
            },
            color = content,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Current hour: picture, title, time and the pray button. */
@Composable
internal fun NowCard(ctx: HomeContext, modifier: Modifier = Modifier, imageSize: Int = 96) {
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(LayoutSpacing.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.CardPadding),
    ) {
        HourArt(ctx.current, Modifier.size(imageSize.dp), RoundedCornerShape(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleLarge)
            PrayNowButton(ctx)
        }
    }
}

/** Today's prayed count and the streak, as one line. */
@Composable
internal fun ProgressLine(ctx: HomeContext, history: HistorySnapshot, modifier: Modifier = Modifier) {
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    val streak = history.streak()
    Text(
        stringResource(R.string.ui_today_prayed, prayed, ctx.keys.size) +
            if (streak > 0) " · " + pluralStringResource(R.plurals.ui_streak_days, streak, streak) else "",
        modifier,
        style = MaterialTheme.typography.labelLarge,
    )
}

/** Coptic date, season and feast in one panel. */
@Composable
internal fun ChurchDayLine(day: ChurchDay, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    val parts = listOfNotNull(copticDateText(day), seasonText(day), feastText(day))
    Text(parts.joinToString(" · "), modifier, style = MaterialTheme.typography.labelLarge, color = color, textAlign = TextAlign.Center)
}

@Composable
internal fun StatusDot(status: HourStatus, size: Int = 14) {
    val color = when (status) {
        HourStatus.PRAYED, HourStatus.NOW -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(if (status == HourStatus.UPCOMING) Color.Transparent else color)
            .border(2.dp, color, CircleShape),
    )
}

@Composable
internal fun Gap(height: Int) = Spacer(Modifier.size(width = 0.dp, height = height.dp))

@Composable
internal fun HGap(width: Int) = Spacer(Modifier.width(width.dp))

/** On a phone on its side, the outline round everything that belongs to the [current] hour (picture, name and time), so it is found at a glance. */
@Composable
internal fun Modifier.currentHourOutline(current: Boolean, shape: Shape): Modifier =
    if (current && LocalWideHome.current) border(3.dp, MaterialTheme.colorScheme.primary, shape) else this

/** The card of one hour in a list, with a thin outline of its own so the hours don't run into each other; the [current] hour gets its accent outline elsewhere. */
@Composable
internal fun Modifier.hourCard(current: Boolean, shape: Shape): Modifier =
    clip(shape).background(MaterialTheme.colorScheme.surface)
        .then(if (current) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))

/** A design's own background, on a phone on its side drawn on behind the status and gesture bars too, so it ends at the edges of the screen. */
@Composable
internal fun Modifier.homeBackground(brush: Brush): Modifier {
    if (!LocalWideHome.current) return background(brush)
    return drawBehind {
        val beyond = 64.dp.toPx()
        drawRect(brush, Offset(0f, -beyond), Size(size.width, size.height + beyond * 2))
    }
}

/**
 * A dark background of a phone on its side: the [sky] goes on behind the gesture bar, over a [ground] as high as [groundHeight],
 * while the strip of the clock keeps the colour [bar] of the side bar, so that both are read.
 */
internal fun Modifier.wideNight(bar: Color, sky: Brush, ground: Color = Color.Transparent, groundHeight: Dp = 0.dp): Modifier = drawBehind {
    val beyond = 64.dp.toPx()
    drawRect(sky, Offset.Zero, Size(size.width, size.height + beyond))
    drawRect(ground, Offset(0f, size.height - groundHeight.toPx()), Size(size.width, groundHeight.toPx() + beyond))
    drawRect(bar, Offset(0f, -beyond), Size(size.width, beyond))
}

/**
 * A home page on a phone on its side: two columns as high as the screen. [text] stands at the start (right in Arabic), and
 * [picture], the design's main drawing, at the end. Nothing scrolls: in each column a part with a weight takes the height left over,
 * and without one the parts spread over the height. [above] and [below] run over and under both columns.
 */
@Composable
internal fun WideHome(
    modifier: Modifier,
    textShare: Float = 0.5f,
    padding: PaddingValues = PaddingValues(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
    text: @Composable ColumnScope.() -> Unit,
    above: (@Composable ColumnScope.() -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    picture: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
        above?.invoke(this)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section)) {
            listOf(textShare to text, 1f - textShare to picture).forEach { (share, part) ->
                Column(
                    Modifier.weight(share).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = SpreadAtLeast(LayoutSpacing.Item),
                    content = part,
                )
            }
        }
        below?.invoke(this)
    }
}

/** The designed layouts, by set. */
@Composable
internal fun DesignedHome(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout.set) {
        1 -> Set1Home(layout, ctx, modifier)
        2 -> Set2Home(layout, ctx, modifier)
        3 -> Set3Home(layout, ctx, modifier)
        4 -> Set4Home(layout, ctx, modifier)
        5 -> Set5Home(layout, ctx, modifier)
        6 -> Set6Home(layout, ctx, modifier)
        7 -> Set7Home(layout, ctx, modifier)
        8, 9, 10 -> WinterHome(layout, ctx, modifier)
        else -> FallbackHome(ctx, modifier)
    }
}

@Composable
internal fun FallbackHome(ctx: HomeContext, modifier: Modifier) {
    val history = rememberHistory(ctx.preview)
    HomeList(modifier) {
        item { NowCard(ctx) }
        item { Column { ctx.keys.forEach { HourRow(ctx, it, history) } } }
    }
}

/** A short caption, centred unless [align] says otherwise, whose words are never broken: a word wider than the space makes the text smaller instead. */
@Composable
internal fun WholeWordsText(text: String, color: Color, style: TextStyle, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = when (align) { TextAlign.End -> Alignment.CenterEnd; TextAlign.Start -> Alignment.CenterStart; else -> Alignment.Center }) {
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        // Through pixels: with large text Android enlarges small sizes more than big ones, so a smaller sp doesn't shrink in step.
        fun TextUnit.shrunk(fit: Float) = if (isSp && fit < 1f) with(density) { (toPx() * fit).toSp() } else this
        fun fitted(fit: Float) = style.copy(fontSize = style.fontSize.shrunk(fit), lineHeight = style.lineHeight.shrunk(fit), letterSpacing = style.letterSpacing.shrunk(fit))
        val words = text.split(' ', '\n')
        fun widest(fit: Float) = words.maxOf { measurer.measure(it, fitted(fit), softWrap = false, maxLines = 1).size.width }
        var fit = 1f
        // Letters are rounded to whole pixels, so the smaller size is measured again until it really fits.
        while (fit > 0.3f && widest(fit) > constraints.maxWidth) fit -= 0.04f
        Text(text, color = color, style = fitted(fit), textAlign = align)
    }
}

/** Pages of the [hours], opened at the current one. A new hour turns to its page; otherwise the page the user swiped to stays. */
@Composable
internal fun rememberHourPager(ctx: HomeContext, hours: List<String> = ctx.keys): PagerState {
    val current = hours.indexOf(ctx.current).coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = current) { hours.size }
    var shown by rememberSaveable { mutableIntStateOf(current) }
    LaunchedEffect(current) {
        if (shown != current) {
            snapshotFlow { pager.isScrollInProgress }.first { !it }
            pager.scrollToPage(current)
            shown = current
        }
    }
    return pager
}

/** Turns the page after a quarter of its width instead of half, so a short swipe is enough. */
@Composable
internal fun easyTurn(pager: PagerState) = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = 0.25f)

/** An up or down swipe on a sideways pager does nothing; without this it would count as a tap and open the prayer. */
@Composable
internal fun Modifier.ignoreVerticalSwipes(): Modifier = draggable(rememberDraggableState {}, Orientation.Vertical)

/** The same for a sideways swipe on an up and down pager. */
@Composable
internal fun Modifier.ignoreSidewaysSwipes(): Modifier = draggable(rememberDraggableState {}, Orientation.Horizontal)
