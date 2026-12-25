package com.mina.agpeya

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.ContentScale
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.PrayerHistory
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.PrayerSpec
import com.mina.agpeya.data.homePrayers
import com.mina.agpeya.events.PrayerEvent
import kotlinx.coroutines.launch

@Composable
internal fun readerTextShadow(
    color: Color,
    shadowColor: Int? = null,
    enabled: Boolean = true,
): Shadow? = if (!enabled) {
    null
} else with(LocalDensity.current) {
    Shadow(
        color = if (shadowColor != null) Color(shadowColor)
        else if (color.luminance() > 0.5f) Color.Black.copy(alpha = 0.9f)
        else Color.White.copy(alpha = 0.9f),
        offset = Offset(0f, 1.dp.toPx()),
        blurRadius = 2.dp.toPx(),
    )
}

/**
 * The GRID home design: today's date with the open gathering under it, then the hours in equal cards that share
 * the height left, so nothing scrolls. Only the hours scroll, when the screen is too short to show every card at its minimum height.
 */
@Composable
internal fun HomeScreen(
    schedule: DaySchedule,
    events: List<PrayerEvent>,
    onOpenPrayer: (String) -> Unit,
    onPrayerSettings: (String) -> Unit,
    onOpenEvents: () -> Unit,
    fontSettings: ReaderFontSettings,
    modifier: Modifier = Modifier,
) {
    val headingColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 1f)
    val headingSurface = MaterialTheme.colorScheme.surface.let { readableHeadingSurface(headingColor, it).copy(alpha = it.alpha) }
    val headingShadow = readerTextShadow(headingColor, enabled = fontSettings.shadowEnabled)
    Column(
        modifier = modifier.fillMaxSize().padding(LayoutSpacing.Screen),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        val heading = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(headingSurface).padding(LayoutSpacing.CardPadding)
        val dateStyle = MaterialTheme.typography.titleMedium.copy(shadow = headingShadow)
        if (LocalWideHome.current) {
            // Beside each other on a phone on its side, to leave the height to the hours.
            Row(heading, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TodayDateLine(dateStyle, headingColor) }
                LiveEventCard(events, schedule, onOpenEvents, Modifier.weight(1f), showNext = true, flat = true, showEmpty = true)
            }
        } else Column(heading, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            TodayDateLine(dateStyle, headingColor)
            LiveEventCard(events, schedule, onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val columns = if (LocalWideHome.current) tuneCount("wide.columns", 5, 3..6) else tuneCount("grid.columns", 3, 1..5)
            val gap = LayoutSpacing.Item
            val rows = fontSettings.homePrayers.chunked(columns)
            val cardWidth = (maxWidth - gap * (columns - 1)) / columns
            val padding = tuneDp("card.paddingHorizontal", 4.dp)
            // The names are measured, so a card is never too short for one in any language or text size.
            val measurer = rememberTextMeasurer()
            val nameStyle = MaterialTheme.typography.labelLarge
            val nameWidth = with(LocalDensity.current) { (cardWidth - padding * 2).roundToPx().coerceAtLeast(1) }
            val nameHeights = rows.map { row ->
                val tallest = row.maxOf { prayer ->
                    measurer.measure(prayerTitle(prayer.key), nameStyle, constraints = Constraints(maxWidth = nameWidth)).size.height
                }
                with(LocalDensity.current) { tallest.toDp() }
            }
            val around = LayoutSpacing.Text * 3
            val minHeight = (nameHeights.maxOrNull() ?: 0.dp) + around + tuneDp("image.minSize", 34.dp)
            val sharedHeight = (maxHeight - gap * (rows.size - 1)) / rows.size.coerceAtLeast(1)
            val fits = sharedHeight >= minHeight
            // When most hours are hidden the cards keep their shape instead of growing into columns.
            val rowHeight = maxOf(minOf(sharedHeight, tuneDp("card.maxHeight", 160.dp)), minHeight)
            // Leaves the corners free for the settings icon.
            val widestImage = minOf(tuneDp("image.maxSize", 60.dp), cardWidth - tuneDp("settings.reserved", 28.dp) * 2)
                .coerceAtLeast(0.dp)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState(), enabled = !fits),
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically),
            ) {
                rows.forEachIndexed { index, row ->
                    // One picture size per row, so its pictures and names line up.
                    val imageSize = minOf(widestImage, rowHeight - around - nameHeights[index])
                    // A row with fewer cards keeps them centred.
                    Row(
                        Modifier.fillMaxWidth().height(rowHeight),
                        horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    ) {
                        row.forEach { prayer ->
                            GridHourCard(
                                prayer = prayer,
                                now = prayer.key == schedule.currentKey,
                                imageSize = imageSize,
                                nameHeight = nameHeights[index],
                                padding = padding,
                                onClick = { onOpenPrayer(prayer.key) },
                                onSettings = { onPrayerSettings(prayer.key) },
                                modifier = Modifier.width(cardWidth).fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A card of the GRID design; [now] marks the current hour, [nameHeight] is the tallest name in its row. */
@Composable
private fun GridHourCard(
    prayer: PrayerSpec,
    now: Boolean,
    imageSize: Dp,
    nameHeight: Dp,
    padding: Dp,
    onClick: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = prayerTitle(prayer.key)
    val nowText = stringResource(R.string.ui_now)
    Card(
        onClick = onClick,
        modifier = if (now) modifier.semantics { stateDescription = nowText } else modifier,
        border = if (now) BorderStroke(tuneDp("now.borderWidth", 3.dp), MaterialTheme.colorScheme.primary) else null,
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = padding, vertical = LayoutSpacing.Text),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically),
            ) {
                Image(painterResource(prayerImage(prayer.key)), contentDescription = null, modifier = Modifier.size(imageSize))
                Text(
                    title,
                    modifier = Modifier.heightIn(min = nameHeight),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
            // Moved into the corner, so the icon stays clear of the picture.
            val shift = tuneDp("settings.cornerShift", 6.dp)
            IconButton(onClick = onSettings, modifier = Modifier.align(Alignment.TopEnd).offset(x = shift, y = -shift)) {
                Icon(
                    painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.ui_prayer_settings_description, title),
                    modifier = Modifier.size(tuneDp("settings.iconSize", 18.dp)),
                )
            }
        }
    }
}

@Composable
internal fun PrayerHourCard(
    prayer: PrayerSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(onClick = onClick, modifier = modifier) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 20.dp)
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Image(
                    painterResource(prayerImage(prayer.key)),
                    contentDescription = null,
                    // 144.dp, or smaller in a narrower card.
                    modifier = Modifier.widthIn(max = 144.dp).fillMaxWidth().aspectRatio(1f),
                )
                Text(
                    PrayerCatalog.titleFor(prayer.key, LocalContext.current),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@DrawableRes
internal fun prayerImage(prayerKey: String): Int = when (prayerKey) {
    "Prime" -> R.drawable.prayer_prime_art
    "Terce" -> R.drawable.prayer_terce_art
    "Sext" -> R.drawable.prayer_sext_art
    "None" -> R.drawable.prayer_ninth_art
    "Vespers" -> R.drawable.prayer_vespers_art
    "Compline" -> R.drawable.prayer_compline_art
    "Midnight_1" -> R.drawable.prayer_midnight_2_art
    "Midnight_2" -> R.drawable.prayer_midnight_1_art
    "Midnight_3" -> R.drawable.prayer_midnight_3_art
    "Viel" -> R.drawable.prayer_veil_art
    else -> R.drawable.prayer_midnight_icon
}

@Composable
internal fun PrayerNavigationDrawer(
    prayerGroups: List<String>,
    selectedPrayerKey: String?,
    onOpenPrayer: (String) -> Unit,
) {
    ModalDrawerSheet(
        Modifier.widthIn(max = 340.dp),
        drawerShape = RoundedCornerShape(
            topStart = 16.dp,
            bottomStart = 16.dp,
            topEnd = 0.dp,
            bottomEnd = 0.dp,
        ),
        windowInsets = WindowInsets(0, 0, 0, 0),
    ) {
        LazyColumn(contentPadding = PaddingValues(12.dp)) {
            item {
                Text(
                    stringResource(R.string.ui_prayers),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(16.dp),
                )
            }
            items(PrayerCatalog.canonicalPrayers, key = PrayerSpec::key) { prayer ->
                NavigationDrawerItem(
                    label = { Text(PrayerCatalog.titleFor(prayer.key, LocalContext.current)) },
                    selected = selectedPrayerKey == prayer.key,
                    onClick = { onOpenPrayer(prayer.key) },
                )
            }
            val additional = prayerGroups.filterNot(PrayerCatalog::isCanonical)
            if (additional.isNotEmpty()) {
                item {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text(stringResource(R.string.ui_other_prayers), modifier = Modifier.padding(16.dp))
                }
                items(additional, key = { it }) { prayerKey ->
                    NavigationDrawerItem(
                        label = { Text(PrayerCatalog.titleFor(prayerKey, LocalContext.current)) },
                        selected = selectedPrayerKey == prayerKey,
                        onClick = { onOpenPrayer(prayerKey) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReadingScreen(
    reading: PrayerReading,
    drawerState: DrawerState,
    paged: Boolean,
    fontSettings: ReaderFontSettings,
    modifier: Modifier = Modifier,
) {
    if (reading.sections.isEmpty()) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.ui_no_prayer_text))
        }
        return
    }
    key(reading.prayer.key) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (reading.language == PrayerLanguage.ENGLISH) {
                LayoutDirection.Ltr
            } else LayoutDirection.Rtl,
        ) {
            PrayerReader(
                reading.prayer.key,
                reading.sections,
                drawerState,
                paged,
                fontSettings,
                readerTextShadow(
                    Color(fontSettings.color),
                    fontSettings.shadowColor,
                    fontSettings.shadowEnabled,
                ),
                modifier,
            )
        }
    }
}

@Composable
private fun PrayerReader(
    prayerKey: String,
    sections: List<PrayerSection>,
    drawerState: DrawerState,
    paged: Boolean,
    fontSettings: ReaderFontSettings,
    textShadow: Shadow?,
    modifier: Modifier,
) {
    val layout = fontSettings.layoutStyle
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { sections.size })
    val scope = rememberCoroutineScope()
    val currentIndex by remember(paged, pagerState, listState) {
        derivedStateOf { if (paged) pagerState.currentPage else listState.firstVisibleItemIndex }
    }
    // The furthest part on screen counts as read: the last part marks the hour prayed for the history layouts.
    val reached by remember(paged, pagerState, listState) {
        derivedStateOf {
            if (paged) pagerState.currentPage else listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        }
    }
    val context = LocalContext.current
    LaunchedEffect(prayerKey, sections) {
        val start = ReaderStart.take(prayerKey)?.let { id -> sections.indexOfFirst { it.id == id } } ?: -1
        if (start > 0) {
            if (paged) pagerState.scrollToPage(start) else listState.scrollToItem(start)
        }
    }
    LaunchedEffect(prayerKey, reached, sections.size) {
        if (sections.isNotEmpty()) PrayerHistory.record(context, prayerKey, reached + 1, sections.size)
    }
    fun goTo(index: Int) {
        val target = index.coerceIn(0, sections.lastIndex)
        scope.launch {
            if (paged) pagerState.animateScrollToPage(target) else listState.animateScrollToItem(target)
        }
    }
    val openSections: () -> Unit = { scope.launch { drawerState.open() } }
    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier.fillMaxSize(),
        drawerContent = {
            ModalDrawerSheet(
                Modifier.widthIn(max = 340.dp),
                windowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                LazyColumn(contentPadding = PaddingValues(12.dp)) {
                    item {
                        Text(
                            stringResource(R.string.ui_prayer_sections),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                    itemsIndexed(sections, key = { _, section -> section.id }) { index, section ->
                        NavigationDrawerItem(
                            label = { Text(section.displayTitle) },
                            selected = index == currentIndex,
                            onClick = {
                                scope.launch {
                                    if (paged) {
                                        pagerState.scrollToPage(index)
                                    } else {
                                        listState.scrollToItem(index)
                                    }
                                    drawerState.close()
                                }
                            },
                        )
                    }
                }
            }
        },
    ) {
        Column(Modifier.fillMaxSize()) {
            when (layout) {
                AppLayoutStyle.TODAY -> LinearProgressIndicator(
                    progress = { (currentIndex + 1f) / sections.size },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    trackColor = MaterialTheme.colorScheme.surface,
                )
                AppLayoutStyle.DASHBOARD -> SectionChips(prayerKey, sections, currentIndex, ::goTo)
                else -> Unit
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (layout == AppLayoutStyle.DAY_CLOCK) {
                    ReadingProgressRail(currentIndex, sections.size, ::goTo)
                }
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val floatingSpace = if (layout == AppLayoutStyle.IMMERSIVE) 84.dp else 8.dp
                    if (paged) {
                        HorizontalPager(
                            state = pagerState,
                            key = { sections[it].id },
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.Top,
                        ) { page ->
                            Column(
                                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                                    .padding(top = LayoutSpacing.Section, bottom = floatingSpace + LayoutSpacing.Section),
                            ) {
                                PrayerSectionCard(sections[page], fontSettings, textShadow, page, sections.size)
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = LayoutSpacing.Section, bottom = floatingSpace + LayoutSpacing.Section),
                            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                        ) {
                            itemsIndexed(sections, key = { _, section -> section.id }) { index, section ->
                                PrayerSectionCard(section, fontSettings, textShadow, index, sections.size)
                            }
                        }
                    }
                    if (layout == AppLayoutStyle.IMMERSIVE) {
                        Row(
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                                .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val previousLabel = stringResource(R.string.ui_previous)
                            val nextLabel = stringResource(R.string.ui_next)
                            TextButton(
                                onClick = { goTo(currentIndex - 1) },
                                enabled = currentIndex > 0,
                                modifier = Modifier.semantics { contentDescription = previousLabel },
                            ) { Text("‹", Modifier.clearAndSetSemantics {}) }
                            IconButton(onClick = openSections) {
                                Icon(
                                    painterResource(R.drawable.ic_menu),
                                    contentDescription = stringResource(R.string.ui_prayer_sections),
                                )
                            }
                            Text(stringResource(R.string.ui_page_number, currentIndex + 1, sections.size))
                            TextButton(
                                onClick = { goTo(currentIndex + 1) },
                                enabled = currentIndex < sections.lastIndex,
                                modifier = Modifier.semantics { contentDescription = nextLabel },
                            ) { Text("›", Modifier.clearAndSetSemantics {}) }
                        }
                    }
                }
            }
            when (layout) {
                AppLayoutStyle.GRID -> if (paged) ReaderNavRow(currentIndex, sections.size, ::goTo)
                AppLayoutStyle.IMMERSIVE -> Unit
                AppLayoutStyle.TODAY, AppLayoutStyle.DAY_CLOCK, AppLayoutStyle.DASHBOARD, AppLayoutStyle.GOLD_NIGHT ->
                    ReaderNavRow(currentIndex, sections.size, ::goTo, openSections)
                AppLayoutStyle.PRAYER_BOOK -> ReaderNavRow(
                    currentIndex,
                    sections.size,
                    ::goTo,
                    pageLabel = "— ${currentIndex + 1} —",
                )
                AppLayoutStyle.MINIMAL -> ReaderNavRow(currentIndex, sections.size, ::goTo, compact = true)
                else -> ReaderNavRow(currentIndex, sections.size, ::goTo, openSections)
            }
        }
    }
}

@Composable
private fun ReaderNavRow(
    currentIndex: Int,
    count: Int,
    goTo: (Int) -> Unit,
    onSections: (() -> Unit)? = null,
    pageLabel: String? = null,
    compact: Boolean = false,
) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { goTo(currentIndex - 1) }, enabled = currentIndex > 0) {
            Text(if (compact) "‹" else stringResource(R.string.ui_previous))
        }
        if (onSections != null) {
            TextButton(onClick = onSections) { Text("☰ " + stringResource(R.string.ui_prayer_sections)) }
        }
        Text(pageLabel ?: stringResource(R.string.ui_page_number, currentIndex + 1, count))
        TextButton(onClick = { goTo(currentIndex + 1) }, enabled = currentIndex < count - 1) {
            Text(if (compact) "›" else stringResource(R.string.ui_next))
        }
    }
}

@Composable
private fun SectionChips(
    prayerKey: String,
    sections: List<PrayerSection>,
    currentIndex: Int,
    goTo: (Int) -> Unit,
) {
    val chipsState = rememberLazyListState()
    LaunchedEffect(currentIndex) { chipsState.animateScrollToItem(currentIndex) }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Image(
            painterResource(prayerImage(prayerKey)),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(96.dp).padding(top = 8.dp),
        )
        LazyRow(
            state = chipsState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(sections, key = { _, section -> section.id }) { index, section ->
                FilterChip(
                    selected = index == currentIndex,
                    onClick = { goTo(index) },
                    label = { Text(section.title, maxLines = 1) },
                )
            }
        }
    }
}

@Composable
private fun ReadingProgressRail(currentIndex: Int, count: Int, goTo: (Int) -> Unit) {
    Column(
        Modifier.fillMaxHeight().width(34.dp).padding(vertical = 12.dp, horizontal = 6.dp)
            .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        val shown = count.coerceAtMost(24)
        repeat(shown) { slot ->
            val index = if (shown == count) slot else slot * (count - 1) / (shown - 1).coerceAtLeast(1)
            val reached = index <= currentIndex
            Box(
                Modifier.size(if (index == currentIndex) 14.dp else 9.dp).clip(CircleShape)
                    .background(
                        if (reached) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                    )
                    .clickable { goTo(index) },
            )
        }
    }
}

@Composable
private fun PrayerSectionCard(
    section: PrayerSection,
    fontSettings: ReaderFontSettings,
    textShadow: Shadow?,
    index: Int,
    count: Int,
) {
    val layout = fontSettings.layoutStyle
    val readerColor = Color(fontSettings.color)
    val content: @Composable () -> Unit = {
        Column(
            Modifier.padding(if (layout == AppLayoutStyle.MINIMAL) LayoutSpacing.Item else LayoutSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            Text(
                section.displayTitle,
                style = readerTextStyle(MaterialTheme.typography.titleMedium, fontSettings, textShadow, heading = true),
                modifier = Modifier.fillMaxWidth(),
                textAlign = if (layout == AppLayoutStyle.PRAYER_BOOK) TextAlign.Center else TextAlign.Start,
            )
            if (layout == AppLayoutStyle.PRAYER_BOOK) {
                HorizontalDivider(color = readerColor.copy(alpha = 0.6f))
            }
            Text(
                section.content.replace("\\n", "\n"),
                style = readerTextStyle(MaterialTheme.typography.bodyLarge, fontSettings, textShadow),
                textAlign = TextAlign.Start,
            )
            if (layout == AppLayoutStyle.PRAYER_BOOK) {
                Text(
                    "— ${index + 1} / $count —",
                    style = readerTextStyle(MaterialTheme.typography.labelLarge, fontSettings, textShadow),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
    when (layout) {
        AppLayoutStyle.PRAYER_BOOK -> Box(
            Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Screen)
                .border(2.dp, readerColor, MaterialTheme.shapes.small)
                .padding(4.dp)
                .border(1.dp, readerColor.copy(alpha = 0.7f), MaterialTheme.shapes.small),
        ) { content() }
        AppLayoutStyle.IMMERSIVE -> Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Screen),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = Color(fontSettings.overlayColor).copy(alpha = 0.45f),
            ),
        ) { content() }
        AppLayoutStyle.MINIMAL -> Box(Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Screen)) { content() }
        else -> Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Screen),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        ) { content() }
    }
}
