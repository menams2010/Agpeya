package com.mina.agpeya

import androidx.compose.runtime.LaunchedEffect
import androidx.annotation.DrawableRes
import android.text.BidiFormatter
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.layout.widthIn
import com.mina.agpeya.data.hasDarkColors
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import com.mina.agpeya.events.PrayerEvent
import com.mina.agpeya.events.formatEventTime
import com.mina.agpeya.events.liveAt
import com.mina.agpeya.events.nextAfter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.DesignColours
import com.mina.agpeya.data.LayoutTuning
import com.mina.agpeya.data.LayoutTunings
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.PrayerSpec
import com.mina.agpeya.data.homePrayers
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin

@get:StringRes
internal val AppLayoutStyle.title: Int
    get() = when (this) {
        AppLayoutStyle.GRID -> R.string.ui_layout_grid
        AppLayoutStyle.TODAY -> R.string.ui_layout_today
        AppLayoutStyle.IMMERSIVE -> R.string.ui_layout_immersive
        AppLayoutStyle.PRAYER_BOOK -> R.string.ui_layout_prayer_book
        AppLayoutStyle.DASHBOARD -> R.string.ui_layout_dashboard
        AppLayoutStyle.MINIMAL -> R.string.ui_layout_minimal
        AppLayoutStyle.DAY_CLOCK -> R.string.ui_layout_day_clock
        AppLayoutStyle.GOLD_NIGHT -> R.string.ui_layout_gold_night
        else -> designedLayoutText.getValue(this).first
    }

@get:StringRes
internal val AppLayoutStyle.description: Int
    get() = when (this) {
        AppLayoutStyle.GRID -> R.string.ui_layout_grid_help
        AppLayoutStyle.TODAY -> R.string.ui_layout_today_help
        AppLayoutStyle.IMMERSIVE -> R.string.ui_layout_immersive_help
        AppLayoutStyle.PRAYER_BOOK -> R.string.ui_layout_prayer_book_help
        AppLayoutStyle.DASHBOARD -> R.string.ui_layout_dashboard_help
        AppLayoutStyle.MINIMAL -> R.string.ui_layout_minimal_help
        AppLayoutStyle.DAY_CLOCK -> R.string.ui_layout_day_clock_help
        AppLayoutStyle.GOLD_NIGHT -> R.string.ui_layout_gold_night_help
        else -> designedLayoutText.getValue(this).second
    }

/** One spacing scale for every layout so items never crowd each other. */
internal object LayoutSpacing {
    val Screen = 16.dp
    val Section = 16.dp
    val CardPadding = 16.dp
    val Item = 12.dp
    val Text = 6.dp
    /** Extra room so the last item never sits under the bottom navigation. */
    val Bottom = 32.dp
}

/**
 * Spaces items [minimum] apart, and spreads them over the whole height when they leave room;
 * when they don't fit, the list scrolls with [minimum] between them.
 */
private class SpreadAtLeast(private val minimum: Dp) : Arrangement.Vertical {
    override val spacing: Dp = minimum

    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        val gaps = (sizes.size - 1).coerceAtLeast(1)
        val gap = maxOf(minimum.roundToPx(), (totalSize - sizes.sum()) / gaps)
        var y = 0
        sizes.forEachIndexed { i, size ->
            outPositions[i] = y
            y += size + gap
        }
    }
}

internal val ScreenPadding = PaddingValues(
    start = LayoutSpacing.Screen,
    end = LayoutSpacing.Screen,
    top = LayoutSpacing.Screen,
    bottom = LayoutSpacing.Bottom,
)

private fun nowMinutes(): Int = Calendar.getInstance().let {
    it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
}

@Composable
internal fun rememberDaySchedule(prayers: List<PrayerPreference>, shown: List<PrayerSpec>): DaySchedule {
    val now by produceState(nowMinutes()) {
        while (true) {
            delay(30_000)
            value = nowMinutes()
        }
    }
    val times = remember(prayers, shown) {
        shown.map { spec ->
            spec.key to (prayers.firstOrNull { it.key == spec.key }?.time ?: spec.defaultTime)
        }
    }
    return remember(times, now) { daySchedule(times, now) }
}

@Composable
internal fun prayerTitle(key: String): String = PrayerCatalog.titleFor(key, LocalContext.current)

/** A short name of an hour for small labels (Sext, السادسة); the full title for other prayers. */
@Composable
internal fun shortPrayerTitle(key: String): String = when (key) {
    "Prime" -> R.string.prayer_short_prime
    "Terce" -> R.string.prayer_short_terce
    "Sext" -> R.string.prayer_short_sext
    "None" -> R.string.prayer_short_none
    "Vespers" -> R.string.prayer_short_vespers
    "Compline" -> R.string.prayer_short_compline
    "Midnight_1" -> R.string.prayer_short_midnight_1
    "Midnight_2" -> R.string.prayer_short_midnight_2
    "Midnight_3" -> R.string.prayer_short_midnight_3
    "Viel" -> R.string.prayer_short_veil
    else -> null
}?.let { stringResource(it) } ?: prayerTitle(key)

@Composable
internal fun timeLeft(minutes: Int): String =
    stringResource(R.string.ui_time_left, minutes / 60, minutes % 60)

internal fun todayText(): String = DateFormat.getDateInstance(DateFormat.FULL).format(Date())

/** Today's Gregorian and Coptic dates, centred on one line; a long date gets smaller instead of wrapping. */
@Composable
internal fun TodayDateLine(style: TextStyle = MaterialTheme.typography.titleMedium, color: Color = Color.Unspecified) {
    Text(
        todayText() + " · " + copticDateText(rememberChurchDay()),
        modifier = Modifier.fillMaxWidth(),
        color = color,
        style = style,
        textAlign = TextAlign.Center,
        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.35f, maxFontSize = style.fontSize),
        maxLines = 1,
    )
}

/**
 * The colour of the cards without their transparency: for the hours' buttons, the drawn scenes and the words on a dark
 * card, which must not let the photo through.
 */
internal val ColorScheme.solidSurface: Color get() = surfaceBright

/**
 * [card] as a see-through card for [words] over the photo and its overlay. Where the user lets more of the photo
 * through, the cards let less through, and on an overlay the words cannot be read on they stay solid.
 */
@Composable
internal fun clearCard(card: Color, words: Color, settings: ReaderFontSettings): Color {
    val clear = tuneCount("card.opacityPercent", 30, 0..100) / 100f
    if (colorContrast(words.toArgb(), settings.overlayColor) < 4.5f) return card
    return card.copy(alpha = (0.85f - (0.85f - clear) * settings.backgroundTransparency / 0.8f).coerceIn(minOf(clear, 0.85f), 1f))
}

/** The app's background: the chosen photo under its coloured overlay. */
@Composable
internal fun AppBackground(settings: ReaderFontSettings) {
    Image(
        painter = painterResource(settings.background.image),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = backgroundContrastFilter(settings.backgroundContrast),
        modifier = Modifier.fillMaxSize(),
    )
    Box(Modifier.fillMaxSize().background(Color(settings.overlayColor).copy(alpha = settings.backgroundTransparency)))
}

/** Whether a design has see-through cards: not the two that cover the photo with their own picture, not QUIET_NIGHT, which mixes its own, and of the winter sets after 7, which have their own night, only the ones over the photo. */
private fun hasClearCards(layout: AppLayoutStyle): Boolean =
    (layout.set <= 7 || layout == AppLayoutStyle.KIAHK_NIGHTS || layout == AppLayoutStyle.CHRISTMAS_TREE || layout == AppLayoutStyle.FROSTED_WINDOW || layout == AppLayoutStyle.SNOW_MODE) && layout != AppLayoutStyle.FROSTED_GLASS && layout != AppLayoutStyle.FULL_SCREEN && layout != AppLayoutStyle.QUIET_NIGHT

/** A Material card in the colour of the other cards of the page. */
@Composable
private fun clearCardColors() = CardDefaults.cardColors(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)

/** The card behind the texts of a home page, in the colour of all its cards. */
@Composable
internal fun ReadablePanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        content = content,
    )
}

@Composable
internal fun PrayerThumb(key: String, size: Int, highlighted: Boolean, modifier: Modifier = Modifier) {
    Image(
        painterResource(prayerImage(key)),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.size(size.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                if (highlighted) 3.dp else 1.dp,
                if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                CircleShape,
            ),
    )
}

@Composable
internal fun LayoutHomeScreen(
    layout: AppLayoutStyle,
    prayers: List<PrayerPreference>,
    fontSettings: ReaderFontSettings,
    onOpenPrayer: (String) -> Unit,
    onPrayerSettings: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier = Modifier,
    preview: Boolean = false,
    sections: SectionSource? = null,
    events: List<PrayerEvent> = emptyList(),
) {
    val tunings by LayoutTunings.tunings.collectAsState()
    val schedule = rememberDaySchedule(prayers, fontSettings.homePrayers)
    val shown = LocalSectionSource.current
    val source = sections ?: remember(shown) { shown?.let { PreviewSections(it, onOpenPrayer) } }
    CompositionLocalProvider(LocalLayoutTuning provides (tunings[layout.name] ?: LayoutTuning.EMPTY)) {
        val own = MaterialTheme.colorScheme
        val scheme = if (hasClearCards(layout)) own.copy(surface = clearCard(own.surface, own.onSurface, fontSettings)) else own
        MaterialTheme(scheme, MaterialTheme.shapes, MaterialTheme.typography) {
            when (layout) {
                AppLayoutStyle.GRID -> HomeScreen(schedule, events, onOpenPrayer, onPrayerSettings, onOpenEvents, fontSettings, modifier)
                AppLayoutStyle.TODAY -> TodayHome(schedule, events, onOpenPrayer, onOpenEvents, modifier)
                AppLayoutStyle.IMMERSIVE -> ImmersiveHome(schedule, events, onOpenPrayer, onOpenEvents, modifier)
                AppLayoutStyle.PRAYER_BOOK -> PrayerBookHome(schedule, events, onOpenPrayer, onPrayerSettings, onOpenEvents, modifier)
                AppLayoutStyle.DASHBOARD -> DashboardHome(schedule, events, onOpenPrayer, onOpenEvents, modifier)
                AppLayoutStyle.MINIMAL -> MinimalHome(schedule, events, onOpenPrayer, onOpenEvents, modifier)
                AppLayoutStyle.DAY_CLOCK -> DayClockHome(schedule, events, onOpenPrayer, onOpenEvents, modifier)
                AppLayoutStyle.GOLD_NIGHT -> GoldNightHome(schedule, events, onOpenPrayer, onOpenEvents, modifier)
                else -> DesignedHome(
                    layout,
                    HomeContext(schedule, fontSettings, onOpenPrayer, onPrayerSettings, onOpenEvents, preview, source, events),
                    modifier,
                )
            }
        }
    }
}

/**
 * Scroll state for a sideways row of hour cards, [LayoutSpacing.Item] apart, that opens with the current hour centred.
 * Only the row moves, never the page. It is placed again when the row's size changes, as when the saved hours load
 * after the first frame.
 */
@Composable
internal fun rememberHoursScroll(schedule: DaySchedule, cardWidth: Dp, startPadding: Dp = 0.dp): ScrollState {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(schedule.currentIndex, cardWidth) {
        val cardCentre = with(density) {
            (startPadding + (cardWidth + LayoutSpacing.Item) * schedule.currentIndex + cardWidth / 2).roundToPx()
        }
        snapshotFlow { scroll.viewportSize to scroll.maxValue }.collect { (viewport, _) ->
            if (viewport > 0) scroll.scrollTo((cardCentre - viewport / 2).coerceAtLeast(0))
        }
    }
    return scroll
}

@Composable
private fun TodayHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    // The whole day fits on one screen; the next prayer has the full width, so its name always shows whole.
    // Any room left over is shared between the sections, so the page fills the screen.
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(LayoutSpacing.Screen),
        verticalArrangement = SpreadAtLeast(LayoutSpacing.Item),
    ) {
        item {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = clearCardColors()) {
                Row(
                    Modifier.padding(LayoutSpacing.Item),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The text and the button are centred in the space beside the picture;
                    // the time sits beside the button, so the card stays two lines tall.
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                    ) {
                        Text(
                            prayerTitle(schedule.currentKey),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.ui_now) + " · " + schedule.times[schedule.currentKey].orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            AppButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                                Text(stringResource(R.string.ui_start_prayer))
                            }
                        }
                    }
                    Image(
                        painterResource(prayerImage(schedule.currentKey)),
                        contentDescription = null,
                        // Small enough that the whole day fits without scrolling.
                        modifier = Modifier.size(tuneDp("current.imageSize", 80.dp)),
                    )
                }
            }
        }
        item {
            ReadablePanel {
                Text(stringResource(R.string.ui_todays_hours), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(LayoutSpacing.Text))
                // Cards in a row share the tallest one's height, so a one-line name doesn't make a shorter card.
                val cardWidth = tuneDp("hours.cardWidth", 112.dp)
                val hoursScroll = rememberHoursScroll(schedule, cardWidth)
                Row(
                    Modifier.horizontalScroll(hoursScroll).height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    schedule.keys.forEach { key ->
                        val current = key == schedule.currentKey
                        Card(
                            onClick = { onOpenPrayer(key) },
                            border = if (current) BorderStroke(tuneDp("now.borderWidth", 2.dp), MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.width(cardWidth).fillMaxHeight(),
                        ) {
                            Column(
                                // Narrow side padding gives the long names more room.
                                Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Text, vertical = LayoutSpacing.Item),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                            ) {
                                Image(painterResource(prayerImage(key)), null, Modifier.size(tuneDp("hours.imageSize", 48.dp)))
                                Text(
                                    prayerTitle(key),
                                    style = MaterialTheme.typography.labelLarge,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    when {
                                        current -> stringResource(R.string.ui_now)
                                        key in schedule.passedKeys -> "✓ " + schedule.times[key].orEmpty()
                                        else -> schedule.times[key].orEmpty()
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(onClick = { onOpenPrayer(schedule.nextKey) }, modifier = Modifier.fillMaxWidth(), colors = clearCardColors()) {
                Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.ui_next_prayer),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(timeLeft(schedule.minutesUntilNext), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            prayerTitle(schedule.nextKey),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(schedule.times[schedule.nextKey].orEmpty(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImmersiveHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    val pagerState = rememberPagerState(initialPage = schedule.currentIndex) { schedule.keys.size }
    // A new hour turns the page to it; otherwise the page the user swiped to stays.
    var shownHour by rememberSaveable { mutableIntStateOf(schedule.currentIndex) }
    LaunchedEffect(schedule.currentIndex) {
        if (shownHour != schedule.currentIndex) {
            pagerState.scrollToPage(schedule.currentIndex)
            shownHour = schedule.currentIndex
        }
    }
    val surface = MaterialTheme.colorScheme.solidSurface
    Column(modifier.fillMaxSize()) {
        ReadablePanel(Modifier.padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Screen)) {
            TodayDateLine()
        }
        HorizontalPager(pagerState, Modifier.weight(1f).fillMaxWidth()) { page ->
            val key = schedule.keys[page]
            // The picture gets smaller when the text leaves it less height, so a long name never covers it.
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(LayoutSpacing.Section), contentAlignment = Alignment.Center) {
                    Image(
                        painterResource(prayerImage(key)),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(tuneDp("image.maxSize", 260.dp)),
                    )
                }
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, surface, surface)))
                        .padding(horizontal = LayoutSpacing.Screen),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    Text(
                        if (key == schedule.currentKey) {
                            stringResource(R.string.ui_now) + " · " + schedule.times[key].orEmpty()
                        } else schedule.times[key].orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        prayerTitle(key),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    AppButton(onClick = { onOpenPrayer(key) }) {
                        Text(stringResource(R.string.ui_pray_now))
                    }
                }
            }
        }
        // On the same surface the picture fades into, so there is no edge between the two parts.
        Column(
            Modifier.fillMaxWidth().background(surface).padding(LayoutSpacing.Screen),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
        ) {
            val dot = tuneDp("dots.size", 8.dp)
            val selectedDot = tuneDp("dots.selectedWidth", 18.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(dot)) {
                repeat(schedule.keys.size) { index ->
                    val selected = index == pagerState.currentPage
                    Box(
                        Modifier.size(if (selected) selectedDot else dot, dot).clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            ),
                    )
                }
            }
            LiveEventCard(events, schedule, onOpenEvents)
        }
    }
}

/** Prayer events, saying whether a gathering is on right now (checked again as the schedule's clock moves). */
/** The current prayer event card: shows the event running now, or the next one with [showNext]; nothing when there is none.
 * [flat] shows it as a plain centred line, for a place that is already a card.
 * [showEmpty] says that there is no gathering instead of showing nothing.
 * [maxLines] shortens a long title on a low page; it works with [flat]. */
@Composable
internal fun LiveEventCard(
    events: List<PrayerEvent>,
    schedule: DaySchedule,
    onOpenEvents: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    showNext: Boolean = false,
    flat: Boolean = false,
    showEmpty: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    val context = LocalContext.current
    val (live, next) = remember(events, schedule, showNext) {
        val now = System.currentTimeMillis()
        val live = events.liveAt(now)
        live to if (showNext && live == null) events.nextAfter(now) else null
    }
    // Keeps a title in the other writing direction from mixing with the words and date around it.
    val bidi = BidiFormatter.getInstance(currentLocale())
    val text = when {
        live != null -> stringResource(R.string.ui_event_live, bidi.unicodeWrap(live.title))
        next != null -> stringResource(R.string.ui_event_next, bidi.unicodeWrap(next.title), bidi.unicodeWrap(formatEventTime(next.startsAt, context)))
        showEmpty -> stringResource(R.string.ui_event_none)
        else -> return
    }
    val none = live == null && next == null
    if (flat) {
        Text(
            text,
            modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onOpenEvents)
                .padding(vertical = LayoutSpacing.Text),
            color = if (none) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (none) FontWeight.Normal else FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
        return
    }
    val colors = if (containerColor == null) CardDefaults.cardColors() else CardDefaults.cardColors(containerColor = containerColor)
    Card(onClick = onOpenEvents, modifier = modifier.fillMaxWidth(), colors = colors) {
        Text(
            text,
            modifier = Modifier.padding(LayoutSpacing.CardPadding),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * The day's hours, one [row] each, spread over the height; a few hours stay together in the middle of it. When they don't fit (large text, a short screen) only this
 * list scrolls, and it opens with the current hour in the middle. Every row must use the modifier it is given.
 * [listModifier] goes on the column that holds the rows, for something drawn behind them all.
 */
@Composable
internal fun FittingHours(
    schedule: DaySchedule,
    modifier: Modifier,
    padding: PaddingValues,
    listModifier: Modifier = Modifier,
    row: @Composable ColumnScope.(index: Int, key: String, rowModifier: Modifier) -> Unit,
) {
    val scroll = rememberScrollState()
    val nowText = stringResource(R.string.ui_now)
    var currentCentre by remember { mutableIntStateOf(0) }
    // Runs again when the list's length changes, as when the saved hours load after the first frame.
    LaunchedEffect(schedule.currentIndex, scroll.maxValue, currentCentre) {
        scroll.scrollTo((currentCentre - scroll.viewportSize / 2).coerceAtLeast(0))
    }
    BoxWithConstraints(modifier) {
        // When most hours are hidden the rest don't drift apart over the whole height.
        val height = minOf(maxHeight, tuneDp("row.maxHeight", 72.dp) * LocalDensity.current.fontScale * schedule.keys.size)
        // The scrolling box is separate from the rows' column, so a row's place in the column stays the same while scrolling.
        Box(Modifier.fillMaxSize().verticalScroll(scroll), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = height).padding(padding).then(listModifier),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                schedule.keys.forEachIndexed { index, key ->
                    val rowModifier = if (key == schedule.currentKey) {
                        Modifier.semantics { stateDescription = nowText }
                            .onPlaced { currentCentre = (it.positionInParent().y + it.size.height / 2f).roundToInt() }
                    } else Modifier
                    row(index, key, rowModifier)
                }
            }
        }
    }
}

@Composable
private fun PrayerBookHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onPrayerSettings: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    // Every hour fits without scrolling; with large text or a short screen only the list scrolls, opening on the
    // current hour. That hour is shaded and outlined in the colour of this design's bottom bar.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
        Card(
            Modifier.fillMaxWidth().weight(1f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = clearCardColors(),
        ) {
            val rowHeight = tuneDp("row.height", 44.dp)
            FittingHours(schedule, Modifier.fillMaxSize(), PaddingValues(LayoutSpacing.Text)) { index, key, rowModifier ->
                val current = key == schedule.currentKey
                Row(
                    rowModifier.fillMaxWidth().heightIn(min = rowHeight)
                        .clip(MaterialTheme.shapes.medium)
                        .then(
                            if (current) {
                                Modifier
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                    .border(tuneDp("now.borderWidth", 2.dp), MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
                            } else Modifier,
                        )
                        .clickable { onOpenPrayer(key) }
                        .padding(start = LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    Text(
                        schedule.times[key].orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.widthIn(min = tuneDp("time.width", 44.dp)),
                    )
                    Box(contentAlignment = Alignment.Center) {
                        PrayerThumb(key, tuneCount("thumb.size", 32, 16..96), current)
                    }
                    Text(
                        prayerTitle(key),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (current) FontWeight.Bold else null,
                        modifier = Modifier.weight(1f),
                    )
                    // No taller than the row; touches just outside it still count.
                    IconButton(onClick = { onPrayerSettings(key) }, modifier = Modifier.size(48.dp, rowHeight)) {
                        Icon(
                            painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(
                                R.string.ui_prayer_settings_description,
                                prayerTitle(key),
                            ),
                        )
                    }
                }
                // No rule beside the outlined row, so the outline stands on its own.
                val nextIsCurrent = schedule.keys.getOrNull(index + 1) == schedule.currentKey
                if (index < schedule.keys.lastIndex && !current && !nextIsCurrent) {
                    HorizontalDivider(Modifier.padding(horizontal = LayoutSpacing.Item))
                } else if (index < schedule.keys.lastIndex) {
                    Spacer(Modifier.height(1.dp))
                }
            }
        }
    }
}

@Composable
private fun DashboardHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    val verses = stringArrayResource(R.array.ui_daily_verses)
    val verse = remember(verses) {
        verses[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % verses.size]
    }
    // High enough for a prayer name on two lines above its time and the time left.
    val pairHeight = 184.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(onClick = { onOpenPrayer(schedule.currentKey) }, colors = clearCardColors()) {
                Row(
                    Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        Text(stringResource(R.string.ui_now), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(prayerTitle(schedule.currentKey), style = MaterialTheme.typography.titleLarge)
                        AppButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                            Text(stringResource(R.string.ui_start_prayer))
                        }
                    }
                    Image(painterResource(prayerImage(schedule.currentKey)), null, Modifier.size(110.dp))
                }
            }
        }
        item {
            Card(onClick = { onOpenPrayer(schedule.nextKey) }, modifier = Modifier.fillMaxWidth().height(pairHeight), colors = clearCardColors()) {
                Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Text(stringResource(R.string.ui_next_prayer), style = MaterialTheme.typography.labelLarge)
                    Text(prayerTitle(schedule.nextKey), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(schedule.times[schedule.nextKey].orEmpty(), style = MaterialTheme.typography.titleLarge)
                    Text(timeLeft(schedule.minutesUntilNext), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().height(pairHeight), colors = clearCardColors()) {
                Column(
                    Modifier.fillMaxSize().padding(LayoutSpacing.CardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(R.string.ui_today_progress), style = MaterialTheme.typography.labelLarge)
                    Box(contentAlignment = Alignment.Center) {
                        val ringDirection = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
                        CircularProgressIndicator(
                            progress = { schedule.completedCount.toFloat() / schedule.keys.size },
                            modifier = Modifier.size(72.dp).graphicsLayer { scaleX = ringDirection },
                            strokeWidth = 7.dp,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Text(
                            stringResource(R.string.ui_progress_count, schedule.completedCount, schedule.keys.size),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(colors = clearCardColors()) {
                Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Text(stringResource(R.string.ui_verse_of_day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(verse, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        // A lone last hour stands in the middle, as wide as the others.
        val lone = schedule.keys.last().takeIf { schedule.keys.size % 2 == 1 }
        items(schedule.keys, span = { GridItemSpan(if (it == lone) maxLineSpan else 1) }) { key ->
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Card(onClick = { onOpenPrayer(key) }, modifier = Modifier.fillMaxWidth(if (key == lone) 0.485f else 1f)) {
                    Row(
                        Modifier.fillMaxWidth().padding(LayoutSpacing.Item),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    ) {
                        PrayerThumb(key, 40, key == schedule.currentKey)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(prayerTitle(key), style = MaterialTheme.typography.labelLarge, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(schedule.times[key].orEmpty(), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimalHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    // Every hour fits without scrolling; the current one is outlined, and the passed ones are struck through.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(prayerTitle(schedule.currentKey), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                    Text(stringResource(R.string.ui_pray_now), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        val outline = MaterialTheme.shapes.small
        val rowHeight = tuneDp("row.height", 36.dp)
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface),
        ) {
            FittingHours(
                schedule,
                Modifier.fillMaxSize(),
                PaddingValues(horizontal = LayoutSpacing.Text, vertical = LayoutSpacing.Item),
            ) { index, key, rowModifier ->
                val current = key == schedule.currentKey
                Row(
                    rowModifier.fillMaxWidth().heightIn(min = rowHeight).clip(outline)
                        .then(
                            if (current) Modifier.border(tuneDp("now.borderWidth", 2.dp), MaterialTheme.colorScheme.primary, outline)
                            else Modifier,
                        )
                        .clickable { onOpenPrayer(key) }.padding(horizontal = LayoutSpacing.Item),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        prayerTitle(key),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (current) FontWeight.Bold else null,
                        textDecoration = if (key in schedule.passedKeys) TextDecoration.LineThrough else null,
                    )
                    Text(schedule.times[key].orEmpty(), style = MaterialTheme.typography.titleMedium)
                }
                // No rule beside the outlined row, so the outline stands on its own.
                val nextIsCurrent = schedule.keys.getOrNull(index + 1) == schedule.currentKey
                if (index < schedule.keys.lastIndex && !current && !nextIsCurrent) {
                    HorizontalDivider(Modifier.padding(horizontal = LayoutSpacing.Item))
                }
            }
        }
    }
}

@Composable
private fun DayClockHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    // Fits on one screen: the clock takes the height left over, as a circle that fits both ways.
    Column(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
            Text(stringResource(R.string.ui_tap_hour_help), style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val ring = MaterialTheme.colorScheme.primary
            val surface = MaterialTheme.colorScheme.solidSurface
            val side = minOf(maxWidth, maxHeight)
            BoxWithConstraints(Modifier.size(side).align(Alignment.Center)) {
                // On a smaller dial the pictures shrink with it, so they don't meet each other or the middle.
                val scale = (side / 320.dp).coerceAtMost(1f)
                val node = (tuneCount("node.size", 54, 32..80) * scale).roundToInt()
                // The current hour stands off the ring: a gap in the surface colour, then its own outline.
                val currentNode = tuneDp("node.currentSize", 70.dp) * scale
                val ringWidth = tuneDp("ring.width", 4.dp)
                val edge = maxOf(node.dp, currentNode) / 2
                val radius = maxWidth / 2 - edge
                Canvas(Modifier.fillMaxSize().padding(edge)) {
                    drawCircle(surface.copy(alpha = 0.9f))
                    drawCircle(ring, style = Stroke(width = ringWidth.toPx()))
                }
                Column(
                    Modifier.align(Alignment.Center).fillMaxWidth(0.5f)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.ui_start_prayer),
                        ) { onOpenPrayer(schedule.currentKey) }
                        .padding(LayoutSpacing.Text),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                ) {
                    Image(painterResource(prayerImage(schedule.currentKey)), null, Modifier.size(tuneDp("image.size", 84.dp) * scale))
                    Text(
                        prayerTitle(schedule.currentKey),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.ui_now) + " · " + schedule.times[schedule.currentKey].orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                val nowText = stringResource(R.string.ui_now)
                schedule.keys.forEachIndexed { index, key ->
                    val angle = Math.toRadians(index * 360.0 / schedule.keys.size)
                    val current = key == schedule.currentKey
                    val name = prayerTitle(key) + " " + schedule.times[key].orEmpty()
                    Box(
                        Modifier.align(Alignment.Center)
                            .absoluteOffset(radius * sin(angle).toFloat(), radius * (-cos(angle).toFloat()))
                            .then(
                                if (current) {
                                    Modifier.size(currentNode).clip(CircleShape).background(surface)
                                        .border(tuneDp("now.borderWidth", 3.dp), ring, CircleShape)
                                } else Modifier.clip(CircleShape),
                            )
                            .semantics {
                                contentDescription = name
                                if (current) stateDescription = nowText
                            }
                            .clickable(role = Role.Button) { onOpenPrayer(key) },
                        contentAlignment = Alignment.Center,
                    ) { PrayerThumb(key, node, false) }
                }
            }
        }
        Card(Modifier.fillMaxWidth(), colors = clearCardColors()) {
            Row(
                Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ui_next_prayer), style = MaterialTheme.typography.labelMedium)
                    Text(
                        stringResource(
                            R.string.ui_next_prayer_at,
                            prayerTitle(schedule.nextKey),
                            schedule.times[schedule.nextKey].orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                AppButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                    // "Now", because the next prayer is named beside it.
                    Text(stringResource(R.string.ui_pray_now))
                }
            }
        }
    }
}

/** Gold home: greeting, date and gathering, the prayer of the hour, the next one, and a row of today's hours. */
@Composable
private fun GoldNightHome(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    val gold = MaterialTheme.colorScheme.primary
    val goldBorder = BorderStroke(1.dp, gold.copy(alpha = 0.45f))
    val verses = stringArrayResource(R.array.ui_daily_verses)
    val verse = remember(verses) { verses[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % verses.size] }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val sides = Modifier.padding(horizontal = LayoutSpacing.Screen)
    LazyColumn(
        modifier.fillMaxSize(),
        // The hours row runs to the screen's edges, so each of the other sections adds its own side padding.
        contentPadding = PaddingValues(vertical = LayoutSpacing.Screen),
        verticalArrangement = SpreadAtLeast(LayoutSpacing.Item),
    ) {
        item {
            ReadablePanel(sides) {
                Row(
                    Modifier.align(Alignment.CenterHorizontally),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The variation selector keeps the sun a plain sign in the gold colour, not a coloured emoji.
                    Text(if (hour in 4..16) "☀\uFE0E" else "☾", color = gold, style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(if (hour in 4..11) R.string.ui_good_morning else R.string.ui_good_evening),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TodayDateLine()
                LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
        }
        item {
            Card(shape = RoundedCornerShape(28.dp), border = goldBorder, modifier = sides.fillMaxWidth(), colors = clearCardColors()) {
                Row(
                    Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        Text(
                            prayerTitle(schedule.currentKey),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(verse, style = MaterialTheme.typography.bodySmall)
                        // The time sits beside the button, so the whole page fits.
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { onOpenPrayer(schedule.currentKey) },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = gold,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(R.string.ui_pray_now),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                stringResource(R.string.ui_now) + " · " + schedule.times[schedule.currentKey].orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    PrayerThumb(schedule.currentKey, tuneCount("current.imageSize", 96, 48..160), highlighted = true)
                }
            }
        }
        item {
            Card(
                onClick = { onOpenPrayer(schedule.nextKey) },
                shape = RoundedCornerShape(28.dp),
                border = goldBorder,
                modifier = sides.fillMaxWidth(),
                colors = clearCardColors(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        Text(
                            stringResource(R.string.ui_next_prayer) + " · " + schedule.times[schedule.nextKey].orEmpty() +
                                " · " + timeLeft(schedule.minutesUntilNext),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            prayerTitle(schedule.nextKey),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    PrayerThumb(schedule.nextKey, tuneCount("next.imageSize", 44, 24..96), highlighted = false)
                }
            }
        }
        item {
            // One row that scrolls sideways, opening on the current hour, which has a thicker gold outline.
            // Cards share the tallest one's height, so a one-line name doesn't make a shorter card.
            val cardWidth = tuneDp("hours.cardWidth", 124.dp)
            Row(
                Modifier.horizontalScroll(rememberHoursScroll(schedule, cardWidth, LayoutSpacing.Screen))
                    .padding(horizontal = LayoutSpacing.Screen).height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                schedule.keys.forEach { key ->
                    val current = key == schedule.currentKey
                    val passed = key in schedule.passedKeys
                    Card(
                        onClick = { onOpenPrayer(key) },
                        shape = RoundedCornerShape(24.dp),
                        border = if (current) BorderStroke(tuneDp("now.borderWidth", 3.dp), gold) else goldBorder,
                        modifier = Modifier.width(cardWidth).fillMaxHeight(),
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Text, vertical = LayoutSpacing.Item),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                        ) {
                            PrayerThumb(key, tuneCount("hours.imageSize", 44, 24..96), current)
                            Text(
                                prayerTitle(key),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            // Keeps the times in line at the bottom, whatever the length of the name.
                            Spacer(Modifier.weight(1f))
                            Text(
                                when {
                                    current -> stringResource(R.string.ui_now)
                                    passed -> "✓ " + schedule.times[key].orEmpty()
                                    else -> schedule.times[key].orEmpty()
                                },
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Tab icon; the tab's text label beside it names it for screen readers. */
@Composable
private fun TabIcon(@DrawableRes icon: Int, color: Color) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(22.dp),
    )
}

@Composable
private fun GoldNightBottomBar(tabs: List<Triple<Int, Int, Int>>, selectedTab: Int, onSelect: (Int) -> Unit) {
    val gold = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .border(1.dp, gold.copy(alpha = 0.25f))
            .padding(vertical = LayoutSpacing.Text),
        verticalAlignment = Alignment.Bottom,
    ) {
        tabs.forEach { (tab, icon, label) ->
            val selected = selectedTab == tab
            Column(
                Modifier.weight(1f).selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
                    .padding(vertical = LayoutSpacing.Text),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier.size(if (selected) 50.dp else 36.dp)
                        .then(
                            if (selected) {
                                Modifier.shadow(14.dp, CircleShape, ambientColor = gold, spotColor = gold)
                                    .clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(2.dp, gold, CircleShape)
                            } else Modifier,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    TabIcon(icon, if (selected) gold else MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) gold else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (selected) FontWeight.Bold else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun LayoutBottomBar(
    layout: AppLayoutStyle,
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    val tabs = listOf(
        Triple(0, R.drawable.ic_prayers, R.string.ui_prayers),
        Triple(2, R.drawable.ic_event, R.string.ui_nav_events),
        Triple(1, R.drawable.ic_settings_gear, R.string.ui_settings),
    )
    when (layout) {
        AppLayoutStyle.GOLD_NIGHT -> GoldNightBottomBar(tabs, selectedTab, onSelect)
        else -> if (layout.set == 0 && layout != AppLayoutStyle.IMMERSIVE && layout != AppLayoutStyle.MINIMAL) {
            StandardBottomBar(layout, tabs, selectedTab, onSelect)
        } else Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Equal tab widths, one-line labels: longer translations must not squeeze a neighbour.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tabs.forEach { (tab, icon, label) ->
                    val selected = selectedTab == tab
                    TextButton(
                        onClick = { onSelect(tab) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(
                            if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                        ),
                    ) {
                        if (layout != AppLayoutStyle.MINIMAL) {
                            TabIcon(icon, MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            stringResource(label),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (selected) FontWeight.Bold else null,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StandardBottomBar(
    layout: AppLayoutStyle,
    tabs: List<Triple<Int, Int, Int>>,
    selectedTab: Int,
    onSelect: (Int) -> Unit,
) {
    val bookStyle = layout == AppLayoutStyle.PRAYER_BOOK
    val container = if (bookStyle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (bookStyle) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val colors = NavigationBarItemDefaults.colors(
        selectedIconColor = if (bookStyle) MaterialTheme.colorScheme.primary else content,
        selectedTextColor = content,
        unselectedIconColor = content.copy(alpha = 0.85f),
        unselectedTextColor = content.copy(alpha = 0.85f),
        indicatorColor = if (bookStyle) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.surfaceVariant,
    )
    NavigationBar(containerColor = container, contentColor = content) {
        tabs.forEach { (tab, icon, label) ->
            NavigationBarItem(
                selected = selectedTab == tab,
                onClick = { onSelect(tab) },
                icon = { TabIcon(icon, LocalContentColor.current) },
                label = { Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = colors,
            )
        }
    }
}

@Composable
internal fun DesignBrowserCard(
    selected: AppLayoutStyle,
    onSelect: (AppLayoutStyle) -> Unit,
    enabled: Boolean,
    settings: ReaderFontSettings,
    onFullScreen: () -> Unit,
) {
    val all = AppLayoutStyle.entries
    val index = all.indexOf(selected)
    val choice = settings.designColours[selected.name] ?: DesignColours()
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ui_design_preview),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onFullScreen, enabled = enabled) { Text(stringResource(R.string.ui_full_screen)) }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepArrowButton(forward = false, label = stringResource(R.string.ui_previous_design), enabled = enabled) {
                    onSelect(all[(index - 1 + all.size) % all.size])
                }
                listOf(false, true).forEach { dark ->
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DesignPreview(
                            selected, choice, dark, settings,
                            Modifier.fillMaxWidth().aspectRatio(PREVIEW_ASPECT)
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small),
                        )
                        Text(
                            stringResource(if (dark) R.string.ui_theme_mode_dark else R.string.ui_theme_mode_light),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                StepArrowButton(forward = true, label = stringResource(R.string.ui_next_design), enabled = enabled) {
                    onSelect(all[(index + 1) % all.size])
                }
            }
            Text(
                stringResource(selected.title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            StepProgress(index, all.size)
            Text(
                stringResource(selected.description),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** "3 of 63" and a thin bar under it, for stepping through a list with the arrows. */
@Composable
internal fun StepProgress(index: Int, count: Int) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.ui_position_of, index + 1, count), style = MaterialTheme.typography.bodySmall)
        Box(
            Modifier.fillMaxWidth(0.7f).height(4.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(
                Modifier.fillMaxWidth((index + 1f) / count.coerceAtLeast(1)).fillMaxHeight()
                    .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

/** A large round arrow; back points to the reading start, so it sits on the right in Arabic. */
@Composable
internal fun StepArrowButton(forward: Boolean, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_arrow_back),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else DISABLED_CONTENT_ALPHA),
            modifier = Modifier.size(24.dp).graphicsLayer { if (forward) rotationZ = 180f },
        )
    }
}

/** Width over height of a design preview: the phone screen the home layouts are drawn for. */
internal const val PREVIEW_ASPECT = 360f / 600f

/** Auto / Light / Dark segmented switch for the layout colors. */
@Composable
internal fun ThemeModeSwitch(mode: ThemeMode, onChange: (ThemeMode) -> Unit, enabled: Boolean) {
    PillChoices(
        options = listOf(
            ThemeMode.AUTO to "◐  " + stringResource(R.string.ui_theme_mode_auto),
            ThemeMode.LIGHT to "☀  " + stringResource(R.string.ui_theme_mode_light),
            ThemeMode.DARK to "☾  " + stringResource(R.string.ui_theme_mode_dark),
        ),
        selected = mode,
        onChange = onChange,
        enabled = { enabled },
    )
}

/** A row of pill-shaped choices with one selected, as used for the theme mode and the language. */
@Composable
internal fun <T> PillChoices(
    options: List<Pair<T, String>>,
    selected: T,
    onChange: (T) -> Unit,
    enabled: (T) -> Boolean,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val isEnabled = enabled(value)
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(50))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected = isSelected, enabled = isEnabled, role = Role.RadioButton, onClick = { onChange(value) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isEnabled -> MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTENT_ALPHA)
                    },
                    fontWeight = if (isSelected) FontWeight.Bold else null,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A design's real home screen in [choice] colours, light or dark, drawn small over the photo of [settings]; taps go to the picker, not the preview. */
@Composable
internal fun DesignPreview(style: AppLayoutStyle, choice: DesignColours, dark: Boolean, settings: ReaderFontSettings, modifier: Modifier) {
    val palette = designPalette(style, dark, choice)
    val scheme = appColorScheme(Color(palette.text), Color(palette.accent), Color(palette.surface), Color(palette.card))
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.small).background(scheme.surface).clearAndSetSemantics {}) {
        val scale = maxWidth.value / 360f
        // As the app looks: the design in use as it is, another one as it would be once chosen.
        val look = if (style == settings.layoutStyle && dark == settings.hasDarkColors) settings else applyLayoutPalette(settings.copy(designColours = settings.designColours + (style.name to choice)), style, dark)
        AppBackground(look)
        Box(
            Modifier.align(Alignment.Center).requiredSize(360.dp, 600.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        ) {
            MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                    LayoutHomeScreen(
                        layout = style,
                        prayers = emptyList(),
                        fontSettings = look,
                        onOpenPrayer = {},
                        onPrayerSettings = {},
                        onOpenEvents = {},
                        preview = true,
                    )
                }
            }
        }
        // Covers the preview so its own buttons never take a tap.
        Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
    }
}
