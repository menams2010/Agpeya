package com.mina.agpeya

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.PrayerSpec
import kotlinx.coroutines.launch

@Composable
internal fun readerTextShadow(color: Color, shadowColor: Int? = null): Shadow = with(LocalDensity.current) {
    Shadow(
        color = if (shadowColor != null) Color(shadowColor)
        else if (color.luminance() > 0.5f) Color.Black.copy(alpha = 0.9f)
        else Color.White.copy(alpha = 0.9f),
        offset = Offset(0f, 1.dp.toPx()),
        blurRadius = 2.dp.toPx(),
    )
}

@Composable
internal fun HomeScreen(
    onOpenPrayer: (String) -> Unit,
    onPrayerSettings: (String) -> Unit,
    fontSettings: ReaderFontSettings,
    modifier: Modifier = Modifier,
) {
    val headingShadow = readerTextShadow(Color(fontSettings.color))
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.ui_daily_prayers),
                    style = MaterialTheme.typography.headlineSmall.copy(shadow = headingShadow),
                )
                Text(
                    stringResource(R.string.ui_prayers_drawer_help),
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = headingShadow),
                )
            }
        }
        items(PrayerCatalog.canonicalPrayers, key = PrayerSpec::key) { prayer ->
            Card(onClick = { onOpenPrayer(prayer.key) }) {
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
                            modifier = Modifier.size(144.dp),
                        )
                        Text(
                            PrayerCatalog.titleFor(prayer.key, LocalContext.current),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                    IconButton(
                        onClick = { onPrayerSettings(prayer.key) },
                        modifier = Modifier.align(Alignment.TopEnd),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.ui_prayer_settings_description, PrayerCatalog.titleFor(prayer.key, LocalContext.current)),
                        )
                    }
                }
            }
        }
    }
}

@DrawableRes
private fun prayerImage(prayerKey: String): Int = when (prayerKey) {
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
                reading.sections,
                drawerState,
                paged,
                fontSettings,
                readerTextShadow(Color(fontSettings.color), fontSettings.shadowColor),
                modifier,
            )
        }
    }
}

@Composable
private fun PrayerReader(
    sections: List<PrayerSection>,
    drawerState: DrawerState,
    paged: Boolean,
    fontSettings: ReaderFontSettings,
    textShadow: Shadow,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val pagerState = rememberPagerState(pageCount = { sections.size })
    val scope = rememberCoroutineScope()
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
                        val selected by remember(index, paged, pagerState, listState) {
                            derivedStateOf {
                                index == if (paged) {
                                    pagerState.currentPage
                                } else {
                                    listState.firstVisibleItemIndex
                                }
                            }
                        }
                        NavigationDrawerItem(
                            label = { Text(section.displayTitle) },
                            selected = selected,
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
            if (paged) {
                HorizontalPager(
                    state = pagerState,
                    key = { sections[it].id },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) { page ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        PrayerSectionCard(
                            sections[page],
                            fontSettings,
                            textShadow,
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                        enabled = pagerState.currentPage > 0,
                    ) { Text(stringResource(R.string.ui_previous)) }
                    Text(stringResource(R.string.ui_page_number, pagerState.currentPage + 1, sections.size))
                    TextButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        enabled = pagerState.currentPage < sections.lastIndex,
                    ) { Text(stringResource(R.string.ui_next)) }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(sections, key = PrayerSection::id) {
                        PrayerSectionCard(
                            it,
                            fontSettings,
                            textShadow,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerSectionCard(
    section: PrayerSection,
    fontSettings: ReaderFontSettings,
    textShadow: Shadow,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                section.displayTitle,
                style = readerTextStyle(MaterialTheme.typography.titleMedium, fontSettings, textShadow, heading = true),
            )
            Text(
                section.content.replace("\\n", "\n"),
                style = readerTextStyle(MaterialTheme.typography.bodyLarge, fontSettings, textShadow),
                textAlign = TextAlign.Start,
            )
        }
    }
}
