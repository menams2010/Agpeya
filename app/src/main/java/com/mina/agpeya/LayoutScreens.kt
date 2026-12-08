package com.mina.agpeya

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerPreference
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.PrayerSpec
import com.mina.agpeya.data.homePrayers
import androidx.compose.ui.graphics.luminance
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

private val ScreenPadding = PaddingValues(
    start = LayoutSpacing.Screen,
    end = LayoutSpacing.Screen,
    top = LayoutSpacing.Screen,
    bottom = LayoutSpacing.Bottom,
)

private fun nowMinutes(): Int = Calendar.getInstance().let {
    it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
}

@Composable
private fun rememberDaySchedule(prayers: List<PrayerPreference>, shown: List<PrayerSpec>): DaySchedule {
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
private fun prayerTitle(key: String): String = PrayerCatalog.titleFor(key, LocalContext.current)

@Composable
private fun timeLeft(minutes: Int): String =
    stringResource(R.string.ui_time_left, minutes / 60, minutes % 60)

private fun todayText(): String = DateFormat.getDateInstance(DateFormat.FULL).format(Date())

/** Solid user-colored backing so labels stay readable over any background photo. */
@Composable
private fun ReadablePanel(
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
private fun PrayerThumb(key: String, size: Int, highlighted: Boolean, modifier: Modifier = Modifier) {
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
) {
    if (layout == AppLayoutStyle.GRID) {
        HomeScreen(onOpenPrayer, onPrayerSettings, fontSettings, modifier)
        return
    }
    val schedule = rememberDaySchedule(prayers, fontSettings.homePrayers)
    when (layout) {
        AppLayoutStyle.GRID -> Unit
        AppLayoutStyle.TODAY -> TodayHome(schedule, onOpenPrayer, onOpenEvents, modifier)
        AppLayoutStyle.IMMERSIVE -> ImmersiveHome(schedule, onOpenPrayer, modifier)
        AppLayoutStyle.PRAYER_BOOK -> PrayerBookHome(schedule, onOpenPrayer, onPrayerSettings, modifier)
        AppLayoutStyle.DASHBOARD -> DashboardHome(schedule, onOpenPrayer, onOpenEvents, modifier)
        AppLayoutStyle.MINIMAL -> MinimalHome(schedule, onOpenPrayer, modifier)
        AppLayoutStyle.DAY_CLOCK -> DayClockHome(schedule, onOpenPrayer, modifier)
        AppLayoutStyle.GOLD_NIGHT -> GoldNightHome(schedule, onOpenPrayer, onOpenEvents, modifier)
    }
}

@Composable
private fun TodayHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        item {
            ReadablePanel {
                Text(todayText(), style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.ui_daily_prayers), style = MaterialTheme.typography.headlineSmall)
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(LayoutSpacing.CardPadding),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painterResource(prayerImage(schedule.currentKey)),
                        contentDescription = null,
                        modifier = Modifier.size(104.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        Text(
                            stringResource(R.string.ui_now) + " · " + schedule.times[schedule.currentKey].orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(prayerTitle(schedule.currentKey), style = MaterialTheme.typography.titleLarge)
                        AppButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                            Text(stringResource(R.string.ui_start_prayer))
                        }
                    }
                }
            }
        }
        item {
            ReadablePanel {
                Text(stringResource(R.string.ui_todays_hours), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(LayoutSpacing.Text))
                // Cards in a row share the tallest one's height, so a one-line name doesn't make a shorter card.
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    schedule.keys.forEach { key ->
                        val current = key == schedule.currentKey
                        Card(
                            onClick = { onOpenPrayer(key) },
                            border = if (current) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier.width(112.dp).fillMaxHeight(),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(LayoutSpacing.Item),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                            ) {
                                Image(painterResource(prayerImage(key)), null, Modifier.size(56.dp))
                                Text(
                                    prayerTitle(key),
                                    style = MaterialTheme.typography.labelLarge,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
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
            Card(onClick = { onOpenPrayer(schedule.nextKey) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Text(stringResource(R.string.ui_next_prayer), style = MaterialTheme.typography.labelLarge)
                    Text(
                        stringResource(
                            R.string.ui_next_prayer_at,
                            prayerTitle(schedule.nextKey),
                            schedule.times[schedule.nextKey].orEmpty(),
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(timeLeft(schedule.minutesUntilNext), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item { EventsShortcutCard(onOpenEvents) }
    }
}

@Composable
private fun EventsShortcutCard(onOpenEvents: () -> Unit, modifier: Modifier = Modifier) {
    Card(onClick = onOpenEvents, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            Text(stringResource(R.string.ui_prayer_events), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_open_events_help), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ImmersiveHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    modifier: Modifier,
) {
    val pagerState = rememberPagerState(initialPage = schedule.currentIndex) { schedule.keys.size }
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier.fillMaxSize()) {
        HorizontalPager(pagerState, Modifier.fillMaxSize()) { page ->
            val key = schedule.keys[page]
            Box(Modifier.fillMaxSize()) {
                Image(
                    painterResource(prayerImage(key)),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.62f)
                        .padding(24.dp).align(Alignment.TopCenter),
                )
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, surface, surface)))
                        .padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 40.dp),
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
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(schedule.keys.size) { index ->
                val selected = index == pagerState.currentPage
                Box(
                    Modifier.size(if (selected) 18.dp else 8.dp, 8.dp).clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        ),
                )
            }
        }
    }
}

@Composable
private fun PrayerBookHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    onPrayerSettings: (String) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        item {
            ReadablePanel {
                Text(
                    stringResource(R.string.ui_daily_prayers),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Text(
                    todayText(),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
        item {
            Card(
                Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    schedule.keys.forEachIndexed { index, key ->
                        val current = key == schedule.currentKey
                        val passed = key in schedule.passedKeys
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenPrayer(key) }
                                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                        ) {
                            Text(
                                schedule.times[key].orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.width(52.dp),
                            )
                            Box(contentAlignment = Alignment.Center) {
                                PrayerThumb(key, 52, current)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    prayerTitle(key),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (current) FontWeight.Bold else null,
                                )
                                Text(
                                    stringResource(
                                        when {
                                            current -> R.string.ui_now
                                            passed -> R.string.ui_done
                                            else -> R.string.ui_upcoming
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (current) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onPrayerSettings(key) }) {
                                Icon(
                                    painterResource(R.drawable.ic_settings),
                                    contentDescription = stringResource(
                                        R.string.ui_prayer_settings_description,
                                        prayerTitle(key),
                                    ),
                                )
                            }
                        }
                        if (index < schedule.keys.lastIndex) {
                            HorizontalDivider(Modifier.padding(horizontal = LayoutSpacing.CardPadding))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    val verses = stringArrayResource(R.array.ui_daily_verses)
    val verse = remember(verses) {
        verses[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % verses.size]
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ReadablePanel {
                Text(stringResource(R.string.ui_daily_prayers), style = MaterialTheme.typography.headlineSmall)
                Text(todayText(), style = MaterialTheme.typography.bodyMedium)
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(onClick = { onOpenPrayer(schedule.currentKey) }) {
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
            Card(onClick = { onOpenPrayer(schedule.nextKey) }, modifier = Modifier.fillMaxWidth().height(150.dp)) {
                Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Text(stringResource(R.string.ui_next_prayer), style = MaterialTheme.typography.labelLarge)
                    Text(prayerTitle(schedule.nextKey), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(schedule.times[schedule.nextKey].orEmpty(), style = MaterialTheme.typography.titleLarge)
                    Text(timeLeft(schedule.minutesUntilNext), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().height(150.dp)) {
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
            Card {
                Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Text(stringResource(R.string.ui_verse_of_day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(verse, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { EventsShortcutCard(onOpenEvents) }
        items(schedule.keys) { key ->
            Card(onClick = { onOpenPrayer(key) }) {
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

@Composable
private fun MinimalHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        item {
            ReadablePanel(Modifier.padding(0.dp)) {
                Text(todayText(), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(LayoutSpacing.Text))
                Text(stringResource(R.string.ui_now), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(prayerTitle(schedule.currentKey), style = MaterialTheme.typography.displaySmall)
                TextButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                    Text(stringResource(R.string.ui_pray_now) + "  →", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        item {
            ReadablePanel {
                schedule.keys.forEachIndexed { index, key ->
                    val passed = key in schedule.passedKeys
                    if (index > 0) HorizontalDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpenPrayer(key) }.padding(vertical = LayoutSpacing.Item),
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            prayerTitle(key),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (key == schedule.currentKey) FontWeight.Bold else null,
                            textDecoration = if (passed) TextDecoration.LineThrough else null,
                        )
                        Text(schedule.times[key].orEmpty(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayClockHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        item {
            ReadablePanel {
                Text(todayText(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text(stringResource(R.string.ui_tap_hour_help), style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
        item {
            val ring = MaterialTheme.colorScheme.primary
            val surface = MaterialTheme.colorScheme.surface
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) {
                val node = 54.dp
                val radius = (maxWidth - node) / 2 - 8.dp
                Canvas(Modifier.fillMaxSize().padding(node / 2 + 8.dp)) {
                    drawCircle(surface.copy(alpha = 0.9f))
                    drawCircle(ring, style = Stroke(width = 4.dp.toPx()))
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
                    Image(painterResource(prayerImage(schedule.currentKey)), null, Modifier.size(84.dp))
                    Text(
                        prayerTitle(schedule.currentKey),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.ui_now) + " · " + schedule.times[schedule.currentKey].orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 1f else -1f
                schedule.keys.forEachIndexed { index, key ->
                    val angle = Math.toRadians(index * 360.0 / schedule.keys.size)
                    PrayerThumb(
                        key,
                        54,
                        key == schedule.currentKey,
                        Modifier.align(Alignment.Center)
                            .absoluteOffset(radius * (direction * sin(angle).toFloat()), radius * (-cos(angle).toFloat()))
                            .clickable(role = Role.Button) { onOpenPrayer(key) },
                    )
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    AppButton(onClick = { onOpenPrayer(schedule.currentKey) }) {
                        Text(stringResource(R.string.ui_start_prayer))
                    }
                    Text(
                        stringResource(R.string.ui_next_prayer) + ": " + stringResource(
                            R.string.ui_next_prayer_at,
                            prayerTitle(schedule.nextKey),
                            schedule.times[schedule.nextKey].orEmpty(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Dark-and-gold home: next-prayer pill, greeting, prayer of the hour and a row of today's hours. */
@Composable
private fun GoldNightHome(
    schedule: DaySchedule,
    onOpenPrayer: (String) -> Unit,
    onOpenEvents: () -> Unit,
    modifier: Modifier,
) {
    val gold = MaterialTheme.colorScheme.primary
    val goldBorder = BorderStroke(1.dp, gold.copy(alpha = 0.45f))
    val verses = stringArrayResource(R.array.ui_daily_verses)
    val verse = remember(verses) { verses[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % verses.size] }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val morning = hour in 4..11
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        item {
            Card(
                onClick = { onOpenPrayer(schedule.nextKey) },
                shape = RoundedCornerShape(32.dp),
                border = goldBorder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(LayoutSpacing.Item),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PrayerThumb(schedule.nextKey, 56, highlighted = true)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        Text(
                            stringResource(R.string.ui_next_prayer) + ": " + prayerTitle(schedule.nextKey),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            schedule.times[schedule.nextKey].orEmpty() + " · " + timeLeft(schedule.minutesUntilNext),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
        item {
            ReadablePanel {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.CardPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(56.dp).shadow(14.dp, CircleShape, ambientColor = gold, spotColor = gold)
                            .clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, gold, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(if (morning) "☀" else "☾", color = gold, style = MaterialTheme.typography.titleLarge) }
                    Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        Text(
                            stringResource(if (morning) R.string.ui_good_morning else R.string.ui_good_evening),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(todayText(), style = MaterialTheme.typography.bodyMedium, color = gold)
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(28.dp), border = goldBorder, modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding + 4.dp),
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                            Text(
                                "✦ " + stringResource(R.string.ui_prayer_of_hour),
                                style = MaterialTheme.typography.labelLarge,
                                color = gold,
                            )
                            Text(
                                prayerTitle(schedule.currentKey),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                stringResource(R.string.ui_now) + " · " + schedule.times[schedule.currentKey].orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        PrayerThumb(schedule.currentKey, 96, highlighted = true)
                    }
                    Text(verse, style = MaterialTheme.typography.bodyLarge)
                    Button(
                        onClick = { onOpenPrayer(schedule.currentKey) },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gold,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.heightIn(min = 52.dp)
                            .shadow(12.dp, RoundedCornerShape(50), ambientColor = gold, spotColor = gold),
                    ) {
                        Text(
                            stringResource(R.string.ui_pray_now),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        item {
            ReadablePanel {
                Text(
                    stringResource(R.string.ui_todays_hours),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(LayoutSpacing.Text))
                // Cards in a row share the tallest one's height, so a one-line name doesn't make a shorter card.
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                ) {
                    schedule.keys.forEach { key ->
                        val current = key == schedule.currentKey
                        val passed = key in schedule.passedKeys
                        Card(
                            onClick = { onOpenPrayer(key) },
                            shape = RoundedCornerShape(24.dp),
                            border = if (current) BorderStroke(2.dp, gold) else goldBorder,
                            modifier = Modifier.width(150.dp).fillMaxHeight(),
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(LayoutSpacing.Item),
                                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                            ) {
                                PrayerThumb(key, 44, current)
                                Text(
                                    prayerTitle(key),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    if (passed || current) {
                                        Box(
                                            Modifier.fillMaxWidth(if (passed) 1f else 0.5f).fillMaxHeight()
                                                .background(gold),
                                        )
                                    }
                                }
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
        item { EventsShortcutCard(onOpenEvents) }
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
        AppLayoutStyle.IMMERSIVE, AppLayoutStyle.MINIMAL -> Box(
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
        else -> {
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
    }
}

@Composable
internal fun LayoutPickerCard(
    selected: AppLayoutStyle,
    onSelect: (AppLayoutStyle) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChanged: (ThemeMode) -> Unit,
    enabled: Boolean,
) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.ui_app_layout), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_app_layout_help), style = MaterialTheme.typography.bodySmall)
            ThemeModeSwitch(themeMode, onThemeModeChanged, enabled)
            LayoutChoices(selected, onSelect, enabled)
            Text(
                stringResource(selected.title) + " — " + stringResource(selected.description),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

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

@Composable
internal fun LayoutChoices(
    selected: AppLayoutStyle,
    onSelect: (AppLayoutStyle) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    LazyRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(AppLayoutStyle.entries) { _, style ->
            val isSelected = style == selected
            Column(
                Modifier.width(92.dp).selectable(
                    selected = isSelected,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = { onSelect(style) },
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LayoutThumbnail(
                    style,
                    Modifier.size(84.dp, 140.dp).border(
                        if (isSelected) 3.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        MaterialTheme.shapes.small,
                    ),
                )
                Text(
                    stringResource(style.title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else null,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

/** Schematic preview drawn with the layout's own colors, in the light or dark look currently shown. */
@Composable
private fun LayoutThumbnail(style: AppLayoutStyle, modifier: Modifier) {
    val palette = layoutPalette(style, MaterialTheme.colorScheme.surface.luminance() < 0.4f)
    val surface = Color(palette.surface)
    val card = Color(palette.card)
    val accent = Color(palette.accent)
    val line = Color(palette.text).copy(alpha = 0.55f)
    Box(modifier.clip(MaterialTheme.shapes.small).background(surface)) {
        Canvas(Modifier.fillMaxSize().padding(7.dp)) {
            val w = size.width
            val h = size.height
            fun rect(x: Float, y: Float, rw: Float, rh: Float, c: Color) = drawRoundRect(
                c, androidx.compose.ui.geometry.Offset(x * w, y * h),
                androidx.compose.ui.geometry.Size(rw * w, rh * h),
                androidx.compose.ui.geometry.CornerRadius(4f, 4f),
            )
            fun bar(y: Float, width: Float = 0.7f) = rect(0f, y, width, 0.025f, line)
            when (style) {
                AppLayoutStyle.GRID -> {
                    bar(0.02f)
                    for (r in 0 until 3) for (c in 0 until 2) rect(c * 0.52f, 0.1f + r * 0.27f, 0.48f, 0.24f, card)
                }
                AppLayoutStyle.TODAY -> {
                    bar(0.02f, 0.5f)
                    rect(0f, 0.08f, 1f, 0.28f, card)
                    rect(0.08f, 0.27f, 0.4f, 0.05f, accent)
                    for (c in 0 until 3) rect(c * 0.35f, 0.42f, 0.3f, 0.2f, card)
                    rect(0f, 0.68f, 1f, 0.12f, card)
                    rect(0f, 0.9f, 1f, 0.08f, card)
                }
                AppLayoutStyle.IMMERSIVE -> {
                    drawCircle(card, radius = w * 0.35f, center = androidx.compose.ui.geometry.Offset(w / 2, h * 0.3f))
                    bar(0.66f, 0.6f)
                    rect(0.25f, 0.74f, 0.5f, 0.07f, accent)
                    rect(0.15f, 0.9f, 0.7f, 0.07f, card)
                }
                AppLayoutStyle.PRAYER_BOOK -> {
                    bar(0.02f, 0.6f)
                    drawLine(line, androidx.compose.ui.geometry.Offset(w * 0.3f, h * 0.1f), androidx.compose.ui.geometry.Offset(w * 0.3f, h * 0.85f), 2f)
                    for (r in 0 until 6) {
                        drawCircle(if (r == 2) accent else card, radius = w * 0.08f, center = androidx.compose.ui.geometry.Offset(w * 0.3f, h * (0.14f + r * 0.13f)))
                        rect(0.45f, 0.13f + r * 0.13f, 0.5f, 0.025f, line)
                    }
                    rect(0f, 0.9f, 1f, 0.08f, accent)
                }
                AppLayoutStyle.DASHBOARD -> {
                    bar(0.02f, 0.5f)
                    rect(0f, 0.08f, 1f, 0.24f, card)
                    rect(0f, 0.35f, 0.48f, 0.2f, card)
                    rect(0.52f, 0.35f, 0.48f, 0.2f, card)
                    drawCircle(accent, radius = w * 0.1f, center = androidx.compose.ui.geometry.Offset(w * 0.76f, h * 0.45f), style = Stroke(3f))
                    rect(0f, 0.58f, 1f, 0.16f, card)
                    rect(0f, 0.77f, 0.48f, 0.1f, card)
                    rect(0.52f, 0.77f, 0.48f, 0.1f, card)
                }
                AppLayoutStyle.MINIMAL -> {
                    bar(0.04f, 0.4f)
                    rect(0f, 0.12f, 0.85f, 0.08f, line)
                    rect(0f, 0.24f, 0.3f, 0.03f, accent)
                    for (r in 0 until 7) bar(0.38f + r * 0.08f, if (r < 2) 0.6f else 0.85f)
                }
                AppLayoutStyle.DAY_CLOCK -> {
                    val center = androidx.compose.ui.geometry.Offset(w / 2, h * 0.38f)
                    val r = w * 0.4f
                    drawCircle(accent, radius = r, center = center, style = Stroke(3f))
                    val direction = if (layoutDirection == LayoutDirection.Rtl) 1f else -1f
                    for (i in 0 until 9) {
                        val a = Math.toRadians(-90.0 + i * 40.0)
                        drawCircle(
                            if (i == 3) accent else card,
                            radius = w * 0.07f,
                            center = androidx.compose.ui.geometry.Offset(center.x + direction * r * cos(a).toFloat(), center.y + r * sin(a).toFloat()),
                        )
                    }
                    drawCircle(card, radius = w * 0.16f, center = center)
                    rect(0.25f, 0.8f, 0.5f, 0.07f, accent)
                }
                AppLayoutStyle.GOLD_NIGHT -> {
                    rect(0f, 0.02f, 1f, 0.1f, card)
                    drawCircle(accent, radius = w * 0.06f, center = androidx.compose.ui.geometry.Offset(w * 0.12f, h * 0.07f))
                    drawCircle(accent, radius = w * 0.09f, center = androidx.compose.ui.geometry.Offset(w * 0.88f, h * 0.2f), style = Stroke(3f))
                    bar(0.18f, 0.6f)
                    rect(0f, 0.3f, 1f, 0.36f, card)
                    drawCircle(accent.copy(alpha = 0.6f), radius = w * 0.13f, center = androidx.compose.ui.geometry.Offset(w * 0.22f, h * 0.4f))
                    rect(0.45f, 0.35f, 0.45f, 0.03f, line)
                    rect(0.08f, 0.56f, 0.55f, 0.06f, accent)
                    rect(0f, 0.72f, 0.48f, 0.2f, card)
                    rect(0.52f, 0.72f, 0.48f, 0.2f, card)
                }
            }
        }
    }
}
