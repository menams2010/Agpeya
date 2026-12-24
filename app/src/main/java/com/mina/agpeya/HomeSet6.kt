package com.mina.agpeya

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerHistory
import com.mina.agpeya.data.PrayerProgress
import com.mina.agpeya.data.PrayerSection
import com.mina.agpeya.data.dayKey
import com.mina.agpeya.domain.CopticCalendar
import com.mina.agpeya.domain.CopticDate
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun Set6Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.LECTERN -> LecternHome(ctx, modifier)
        AppLayoutStyle.THUMB_INDEX -> ThumbIndexHome(ctx, modifier)
        AppLayoutStyle.SALVATION_EVENTS -> SalvationEventsHome(ctx, modifier)
        AppLayoutStyle.FULL_SCREEN -> FullScreenHome(ctx, modifier)
        AppLayoutStyle.SEARCH_FIRST -> SearchFirstHome(ctx, modifier)
        AppLayoutStyle.PRAYER_MAP -> PrayerMapHome(ctx, modifier)
        else -> QuietNightHome(ctx, modifier)
    }
}

/** First line of a part's text, for previews. */
internal fun PrayerSection.preview(words: Int = 12): String {
    val text = content.replace("\\n", " ").replace('\n', ' ').trim()
    val parts = text.split(Regex("\\s+"))
    return parts.take(words).joinToString(" ") + if (parts.size > words) "…" else ""
}

private val Paper = Color(0xFFF6EEDC)
private val Ink = Color(0xFF2B2118)
private val Rubric = Color(0xFF8B1E1E)

private val WoodDark = Color(0xFF4A2E17)
private val Wood = Color(0xFF7A5230)
private val WoodLight = Color(0xFFA27443)
private val Inlay = Color(0xFFE2B55C)

/** Where the list of parts was left: the home screen is built anew after a prayer, and keeps no state of its own. */
private object PartsPlace {
    var hour = ""
    var day = 0
    var scroll = 0
}

/** The parts of the current prayer on a page: they scroll inside it, and a part opens the prayer at its place. */
@Composable
private fun PartsList(ctx: HomeContext, ink: Color, modifier: Modifier) {
    val sections = rememberSections(ctx, ctx.current)
    // An empty list would lose the place it is brought back to.
    if (sections.isEmpty()) {
        Box(modifier)
        return
    }
    // Another hour starts at its first part.
    val hour = ctx.current
    val scroll = remember(hour) { ScrollState(if (PartsPlace.hour == hour && PartsPlace.day == dayKey()) PartsPlace.scroll else 0) }
    DisposableEffect(hour) {
        onDispose {
            PartsPlace.hour = hour
            PartsPlace.day = dayKey()
            PartsPlace.scroll = scroll.value
        }
    }
    Column(
        modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
            drawContent()
            // The words fade where more parts wait, whatever is behind them.
            val fade = 28.dp.toPx()
            if (scroll.canScrollBackward) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, fade), size = Size(size.width, fade), blendMode = BlendMode.DstIn)
            if (scroll.canScrollForward) {
                val top = size.height - fade
                drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), top, size.height), Offset(0f, top), Size(size.width, fade), blendMode = BlendMode.DstIn)
            }
        }.verticalScroll(scroll),
    ) {
        sections.forEach { section ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = tuneDp("part.minHeight", 40.dp)).clickable(role = Role.Button) { ctx.openAt(ctx.current, section.id) }.padding(vertical = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                // The name of the part; its first words after the dash wait for the prayer itself.
                Text(section.displayTitle.substringBefore(" — "), color = ink, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The open book with the current hour. It stays paper-coloured in both looks, with dark ink. */
@Composable
private fun LecternBook(ctx: HomeContext, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(RoundedCornerShape(topStart = LayoutSpacing.Text, topEnd = LayoutSpacing.Text)).background(Paper)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val high = maxHeight >= tuneDp("book.minPicture", 64.dp) + 140.dp * scale
        val pageWide = (maxWidth - LayoutSpacing.Item) / 2 - (if (high) LayoutSpacing.Item else LayoutSpacing.Text) * 2
        val page = Modifier.fillMaxHeight().padding(horizontal = if (high) LayoutSpacing.Item else LayoutSpacing.Text, vertical = if (high) LayoutSpacing.Item else 4.dp).semantics { isTraversalGroup = true }
        val name = @Composable { WholeWordsText(prayerTitle(ctx.current), Rubric, MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)) }
        val time = @Composable { WholeWordsText(hourTimeLabel(ctx, ctx.current), Ink, MaterialTheme.typography.labelLarge) }
        val button = @Composable {
            // The shorter label stays in one line on the narrow page.
            PrayNowButton(ctx, label = if (pageWide >= 48.dp + 74.dp * scale) stringResource(R.string.ui_start_prayer) else null)
        }
        val picture = @Composable { space: Modifier ->
            BoxWithConstraints(space.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // Higher would cut the sides of the picture.
                val tall = minOf(maxHeight, maxWidth * 1.2f)
                if (tall >= 40.dp) {
                    HourPane(
                        ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                        Modifier.size(minOf(maxWidth, tall * 0.95f), tall).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics { }.clickable { ctx.open() },
                    )
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            Column(page.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (high) LayoutSpacing.Text else 2.dp, Alignment.CenterVertically)) {
                name()
                if (high) picture(Modifier.weight(1f))
                time()
                if (high) button()
            }
            // The fold between the two pages.
            Box(Modifier.width(LayoutSpacing.Item).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color.Transparent, Ink.copy(alpha = 0.28f), Color.Transparent))))
            if (high) {
                PartsList(ctx, Ink, page.weight(1f))
            } else {
                // On a low book the other page holds the picture and the button.
                Column(page.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically)) {
                    picture(Modifier.weight(1f, fill = false))
                    button()
                }
            }
        }
    }
}

/** The hours as small panels coloured [cell], five in a row; those [done] today carry a check mark. */
@Composable
internal fun HourPanels(ctx: HomeContext, hours: List<String>, pictures: Boolean, low: Boolean, cell: Color, modifier: Modifier, ink: Color = Paper, outline: Color = Inlay, raised: Boolean = false, top: Modifier = Modifier, done: Set<String> = emptySet()) {
    val density = LocalDensity.current
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val rows = hours.chunked(5)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val prayed = stringResource(R.string.ui_prayed)
    val picture = if (pictures) tuneDp("panel.picture", 40.dp) else 0.dp
    val shape = RoundedCornerShape(LayoutSpacing.Text)
    val edge = if (low) 3.dp else LayoutSpacing.Text
    BoxWithConstraints(modifier) {
        val columns = rows.first().size
        val wide = (maxWidth - 4.dp * (columns - 1)) / columns
        // In a narrow panel the longest names take two lines rather than small letters.
        val narrow = wide < tuneDp("panel.minWidth", 66.dp) * textScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEach { row ->
                    val lines = if (narrow && row.any { ' ' in shortPrayerTitle(it) }) 3 else 2
                    Row(Modifier.fillMaxWidth().height(picture + edge * 2 + 19.dp * textScale * lines + if (raised) RaisedEdge else 0.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // A row of fewer hours stands in the middle, as wide as the others.
                        val beside = (columns - row.size) / 2f
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                        row.forEach { key ->
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                            Column(
                                Modifier.weight(1f).fillMaxHeight().then(top).then(if (raised) Modifier.raised(cell, shape) else Modifier.clip(shape).background(cell)).hourButton(ctx, key, outline, shape, if (key in done) prayed else null).padding(horizontal = if (key == ctx.current) 5.dp else 4.dp, vertical = edge),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                // The pictures of a row stand at one height.
                                verticalArrangement = if (pictures) Arrangement.Top else Arrangement.Center,
                            ) {
                                if (pictures) HourPane(key, zoom, Modifier.size(picture).clip(RoundedCornerShape(WholePictureCorner)))
                                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), ink, style)
                                WholeWordsText(if (key in done) "✓\u00A0" + ctx.time(key) else ctx.time(key), ink, style)
                            }
                        }
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                    }
                }
            }
        }
    }
}

/** The lectern: the book of the current hour lies open on it, and its body carries all the hours. */
@Composable
private fun LecternHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    // Nothing scrolls: the book takes the height left by the date and the lectern.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item)) {
                ReadablePanel(Modifier.padding(bottom = LayoutSpacing.Item)) {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                LecternBook(ctx, Modifier.padding(horizontal = LayoutSpacing.Text).fillMaxWidth().weight(1f))
                // The rest the book lies on, the body and the foot.
                val low = page < tuneDp("panel.lowPage", 500.dp)
                val board = Brush.verticalGradient(listOf(WoodLight, Wood, WoodDark))
                Box(Modifier.fillMaxWidth().height(if (low) 8.dp else LayoutSpacing.Item).clip(RoundedCornerShape(4.dp)).background(board))
                Box(Modifier.padding(horizontal = LayoutSpacing.Text)) {
                    HourPanels(
                        ctx, ctx.schedule.timeline, page >= tuneDp("panel.minPage", 620.dp), low, WoodDark,
                        Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Wood, WoodLight, Wood))).padding(LayoutSpacing.Text),
                    )
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(board))
            }
        }
    }
}

/** One tab on the edge of the book: the hour's short name and time, in one line where the tabs are low. The current one has the colour of the open page and stands out further, in an outline. */
@Composable
private fun ThumbTab(ctx: HomeContext, key: String, high: Dp, oneLine: Boolean) {
    val now = key == ctx.current
    val ink = MaterialTheme.colorScheme.onSurface
    val corner = minOf(LayoutSpacing.Item, high / 3)
    val shape = RoundedCornerShape(topEnd = corner, bottomEnd = corner)
    val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (now) FontWeight.Bold else null)
    val name = shortHourName(shortPrayerTitle(key), narrow = false)
    Box(
        Modifier.padding(end = if (now) 0.dp else LayoutSpacing.Text).fillMaxWidth().height(high).clip(shape)
            .background(if (now) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (now) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)).hourButton(ctx, key, shape = shape).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (oneLine) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                WholeWordsText(name, ink, style, Modifier.weight(1.7f))
                WholeWordsText(ctx.time(key), ink, style, Modifier.weight(1f))
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WholeWordsText(name, ink, style)
                WholeWordsText(ctx.time(key), ink, style)
            }
        }
    }
}

/** The open page of the book: the current hour, and on a high page its parts, which scroll inside it. */
@Composable
private fun ThumbPage(ctx: HomeContext, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val paper = MaterialTheme.colorScheme.surface
    BoxWithConstraints(modifier.background(paper).padding(LayoutSpacing.Item)) {
        val density = LocalDensity.current
        // Between wide tabs the words shrink rather than break the button.
        val scale = minOf(density.fontScale, maxWidth / tuneDp("page.minWidth", 124.dp))
        val large = scale.coerceAtLeast(1f)
        val parts = maxHeight >= tuneDp("parts.minPage", 390.dp) * large
        val beside = maxWidth >= 230.dp * large
        CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically)) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1.2f, fill = parts), contentAlignment = Alignment.Center) {
                    // Higher would cut the sides of the picture.
                    val tall = minOf(maxHeight, maxWidth * 1.2f)
                    if (tall >= 40.dp) {
                        HourPane(
                            ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                            Modifier.size(minOf(maxWidth, tall * 0.95f), tall).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics { }.clickable { ctx.open() },
                        )
                    }
                }
                WholeWordsText(prayerTitle(ctx.current), ink, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                if (beside) {
                    Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                        Text(hourTimeLabel(ctx, ctx.current), color = ink, style = MaterialTheme.typography.labelLarge)
                        PrayNowButton(ctx)
                    }
                } else {
                    WholeWordsText(hourTimeLabel(ctx, ctx.current), ink, MaterialTheme.typography.labelLarge)
                    PrayNowButton(ctx)
                }
                if (parts) PartsList(ctx, ink, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/** A book with a thumb index: every hour has a tab on its edge. */
@Composable
private fun ThumbIndexHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    // Nothing but the list of parts scrolls: the book takes the height left by the date.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel(Modifier.padding(horizontal = LayoutSpacing.Screen)) {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val hours = ctx.schedule.timeline
                    val gap = 3.dp
                    val high = ((maxHeight - gap * (hours.size - 1)) / hours.size).coerceAtMost(tuneDp("tab.maxHeight", 64.dp))
                    val textScale = pageScale.coerceAtMost(1.3f)
                    val oneLine = high < tuneDp("tab.twoLines", 44.dp) * textScale.coerceAtLeast(1f)
                    val tabScale = if (oneLine) minOf(textScale, high / 21.dp) else textScale
                    val wide = (if (oneLine) tuneDp("tab.wideWidth", 116.dp) else tuneDp("tab.width", 80.dp)) * tabScale.coerceAtLeast(1f)
                    Row(Modifier.fillMaxSize().padding(start = LayoutSpacing.Screen)) {
                        ThumbPage(ctx, Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topStart = LayoutSpacing.Item, bottomStart = LayoutSpacing.Item)).semantics { isTraversalGroup = true })
                        CompositionLocalProvider(LocalDensity provides Density(density.density, tabScale)) {
                            Column(Modifier.width(wide).semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(gap)) {
                                hours.forEach { ThumbTab(ctx, it, high, oneLine) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val Film = Color(0xFF15110D)
private val FilmHole = Color(0xFF5A4D3E)
private val FilmText = Color(0xFFEDE3D0)

@Composable
private fun filmStyle() = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp)

/** The short name and time of an hour, kept in one line. */
@Composable
private fun filmCaption(ctx: HomeContext, key: String): String =
    (shortHourName(shortPrayerTitle(key), narrow = false) + " · " + ctx.time(key)).replace(' ', '\u00A0')

/** The narrowest text column up to [most] that holds every caption in one line and every event in two, or in three where [tall] frames have room; else null. */
@Composable
private fun eventsWidth(ctx: HomeContext, hours: List<String>, most: Dp, tall: Boolean): Dp? {
    val measurer = rememberTextMeasurer()
    val plain = filmStyle()
    val bold = plain.copy(fontWeight = FontWeight.Bold)
    val events = hours.map { hourEvent(it) }
    val captions = hours.map { filmCaption(ctx, it) }
    val density = LocalDensity.current
    return remember(events, captions, most, tall, density, bold) {
        fun fits(text: String, wide: Dp, lines: Int, style: TextStyle) =
            measurer.measure(text, style, constraints = Constraints(maxWidth = with(density) { wide.roundToPx() }), density = density).lineCount <= lines
        fun narrowest(lines: Int) = generateSequence(72.dp) { it + 4.dp }.takeWhile { it <= most }
            .firstOrNull { wide -> events.all { fits(it, wide, lines, bold) } && captions.all { fits(it, wide, 1, plain) } }
        narrowest(2) ?: if (tall) narrowest(3) else null
    }
}

/** One frame of the film: the hour's picture beside the event it remembers, its short name and its time. Without room for the [events], whose width is measured for all frames, only the name and time stay. */
@Composable
private fun FilmFrame(ctx: HomeContext, key: String, high: Dp, events: Dp?, modifier: Modifier) {
    val large = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val now = key == ctx.current
    val shape = RoundedCornerShape(LayoutSpacing.Text)
    val style = filmStyle().copy(fontWeight = if (now) FontWeight.Bold else null)
    val name = shortHourName(shortPrayerTitle(key), narrow = false)
    val event = events != null
    val stacked = high >= 42.dp * large
    BoxWithConstraints(modifier.height(high).clip(shape).background(Color(0xFF2B231B)).hourButton(ctx, key, Inlay, shape, about = hourEvent(key)).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
        // The words keep their width: the picture is smaller on a narrow frame.
        val picture = minOf(high - LayoutSpacing.Item, tuneDp("frame.picture", 60.dp), maxWidth - LayoutSpacing.Text - (events ?: (78.dp * large)))
        Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text), verticalAlignment = Alignment.CenterVertically) {
            if (stacked) {
                Column(Modifier.weight(1f)) {
                    if (event) WholeWordsText(hourEvent(key), if (now) Inlay else FilmText, style)
                    if (event) {
                        WholeWordsText(filmCaption(ctx, key), FilmText, style.copy(fontWeight = null))
                    } else {
                        WholeWordsText(name, if (now) Inlay else FilmText, style)
                        WholeWordsText(ctx.time(key), FilmText, style)
                    }
                }
                if (picture >= tuneDp("frame.pictureMin", 32.dp)) {
                    HourPane(key, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.size(picture).clip(RoundedCornerShape(WholePictureCorner)))
                }
            } else {
                WholeWordsText(name, if (now) Inlay else FilmText, style, Modifier.weight(1.7f))
                WholeWordsText(ctx.time(key), FilmText, style, Modifier.weight(1f))
            }
        }
    }
}

/** All the hours as two strips of film, one frame under the other. */
@Composable
private fun FilmStrips(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val frames = ctx.schedule.timeline
    val rows = (frames.size + 1) / 2
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val gap = 3.dp
        val high = ((maxHeight - gap * (rows + 1)) / rows).coerceAtMost(tuneDp("frame.maxHeight", 110.dp))
        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
            // Beside the holes (20), the frame's edges (10) and the gap between the strips.
            val inside = (this@BoxWithConstraints.maxWidth - LayoutSpacing.Text) / 2 - 30.dp
            val large = LocalDensity.current.fontScale.coerceAtLeast(1f)
            // Where the events would leave no room for the pictures, the pictures stay.
            val most = inside - LayoutSpacing.Text - tuneDp("frame.pictureMin", 32.dp)
            val events = eventsWidth(ctx, frames, most, tall = high >= 74.dp * large).takeIf { high >= tuneDp("frame.eventMin", 60.dp) * large }
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                frames.chunked(rows).forEach { strip ->
                    Row(Modifier.weight(1f).height(high * rows + gap * (rows + 1)).clip(RoundedCornerShape(4.dp)).background(Film).semantics { isTraversalGroup = true }) {
                        SprocketHoles()
                        Column(Modifier.weight(1f).padding(vertical = gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                            strip.forEach { FilmFrame(ctx, it, high, events, Modifier.fillMaxWidth()) }
                        }
                        SprocketHoles()
                    }
                }
            }
        }
    }
}

/** The holes along a film strip's edge. */
@Composable
private fun SprocketHoles() {
    Canvas(Modifier.width(10.dp).fillMaxHeight()) {
        val step = 12.dp.toPx()
        val hole = Size(4.dp.toPx(), 6.dp.toPx())
        var y = (size.height % step) / 2 + (step - hole.height) / 2
        while (y + hole.height < size.height) {
            drawRoundRect(FilmHole, Offset((size.width - hole.width) / 2, y), hole, CornerRadius(1.5.dp.toPx()))
            y += step
        }
    }
}

/** The event the current hour remembers, with the hour's picture, name, time and button, and its verse on a high page. The lowest page leaves the event. */
@Composable
private fun EventPanel(ctx: HomeContext, page: Dp) {
    val high = page >= tuneDp("event.minPage", 520.dp)
    val named = page >= tuneDp("event.namePage", 430.dp)
    val verse = page >= tuneDp("verse.minPage", 690.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = if (high) LayoutSpacing.Item else LayoutSpacing.Text)) {
        val large = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val picture = tuneDp("event.picture", 112.dp).coerceAtMost(maxWidth - LayoutSpacing.Item - 150.dp * large)
        val pictured = high && picture >= 72.dp
        val beside = maxWidth - LayoutSpacing.Item - picture >= 200.dp * large
        Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(if (high) 4.dp else 0.dp)) {
                if (named) Text(hourEvent(ctx.current), color = MaterialTheme.colorScheme.primary, style = if (high) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(prayerTitle(ctx.current), style = if (high) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (!pictured || !beside) Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                // The numbers of the verse stay together.
                if (verse && beside) Text(hourVerse(ctx.current).replace(": ", ":\u00A0"), style = MaterialTheme.typography.bodySmall)
                if (pictured) {
                    Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                        if (beside) Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                        PrayNowButton(ctx)
                    }
                }
            }
            if (pictured) {
                HourPane(
                    ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                    Modifier.size(picture, picture * 1.1f).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics { }.clickable { ctx.open() },
                )
            } else {
                PrayNowButton(ctx)
            }
        }
    }
}

/** The events of salvation as a film of the day: the event of the current hour, and a frame for every hour. */
@Composable
private fun SalvationEventsHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    // Nothing scrolls: the film takes the height left by the date and the current event.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                EventPanel(ctx, page)
                FilmStrips(ctx, Modifier.weight(1f))
            }
        }
    }
}

/** The dark glass the words stand on over the picture: white on it is clear in both looks. */
private val Glass = Color.Black.copy(alpha = 0.75f)

/** A round button beside the picture with its name under it, read out with its [hour]; [on] tells whether a choice is made, null for a plain action. */
@Composable
private fun SideAction(icon: String, label: String, hour: String, named: Boolean, on: Boolean? = null, onClick: () -> Unit) {
    Column(
        Modifier.clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick).clearAndSetSemantics {
            contentDescription = "$label, $hour"
            role = Role.Button
            if (on != null) selected = on
            onClick { onClick(); true }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Glass), contentAlignment = Alignment.Center) {
            Text(icon, color = Color.White, fontSize = 20.sp)
        }
        if (named) {
            Text(
                label,
                Modifier.padding(top = 2.dp).clip(RoundedCornerShape(50)).background(Glass).padding(horizontal = LayoutSpacing.Text, vertical = 1.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

/** Favourite, share and remind for an hour, one under the other or in a row. */
@Composable
private fun SideActions(ctx: HomeContext, key: String, inRow: Boolean, named: Boolean) {
    val context = LocalContext.current
    val favourite = key in rememberHistory(ctx.preview).favourites
    val hour = prayerTitle(key)
    val words = hour + "\n" + hourVerse(key)
    val actions = @Composable {
        SideAction(if (favourite) "♥" else "♡", stringResource(R.string.ui_favourite), hour, named, favourite) {
            if (!ctx.preview) PrayerHistory.toggleFavourite(context, key)
        }
        SideAction("↗", stringResource(R.string.ui_share), hour, named) { if (!ctx.preview) shareText(context, words) }
        SideAction("⏰", stringResource(R.string.ui_remind), hour, named) { ctx.onPrayerSettings(key) }
    }
    if (inRow) {
        Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section)) { actions() }
    } else {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) { actions() }
    }
}

/** An hour on the full screen: its picture, whole, with the actions beside it, over its name, time and button. [page] is the height of the whole screen; the [last] hour has none to swipe to. */
@Composable
private fun FullScreenPage(ctx: HomeContext, key: String, page: Dp, last: Boolean) {
    Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val large = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val space = maxHeight
            val named = space >= 172.dp + 20.dp * large * 3
            // In a low space the actions stand in a row beside a small picture.
            if (space >= 72.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    SideActions(ctx, key, inRow = space < 160.dp, named)
                    BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        // Wider or higher would cut the cross.
                        val wide = minOf(maxWidth, maxHeight * 0.95f)
                        HourPane(
                            key, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                            Modifier.size(wide, minOf(maxHeight, wide * 1.2f)).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics { }.clickable { ctx.open(key) },
                        )
                    }
                }
            } else if (space >= 44.dp) {
                SideActions(ctx, key, inRow = true, named = false)
            }
        }
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Glass).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item)) {
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).semantics { isTraversalGroup = true }) {
                    Text(prayerTitle(key), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(hourTimeLabel(ctx, key), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
                PrayNowButton(ctx, key = key)
            }
            if (page >= tuneDp("verse.minPage", 620.dp)) {
                Text(hourVerse(key).replace(": ", ":\u00A0"), Modifier.padding(top = LayoutSpacing.Text), color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
            if (!last && page >= tuneDp("hint.minPage", 690.dp)) {
                Text("⌃ " + stringResource(R.string.ui_swipe_up_next), Modifier.fillMaxWidth().padding(top = LayoutSpacing.Text), color = Color.White, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
    }
}

/** An hour's picture as the whole screen: it stands whole on a blurred copy of itself, and a swipe up brings the next hour. */
@Composable
private fun FullScreenHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    // By time, like the panels below: an hour the user moved keeps its place in the day.
    val hours = ctx.schedule.timeline
    val pager = rememberHourPager(ctx, hours)
    val shown = hours[pager.currentPage.coerceIn(hours.indices)]
    // Only the hour's picture and words turn: the date and the hours stay.
    BoxWithConstraints(modifier.fillMaxSize()) {
        BlurredHourArt(shown, 0.3f, Modifier.fillMaxSize())
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                // All the cards are the same dark glass, in both looks.
                val glass = MaterialTheme.colorScheme.copy(surface = Glass, onSurface = Color.White, onSurfaceVariant = Color.White, primary = Inlay)
                MaterialTheme(glass, MaterialTheme.shapes, MaterialTheme.typography) {
                    CompositionLocalProvider(LocalContentColor provides Color.White) {
                        ReadablePanel(Modifier.padding(horizontal = LayoutSpacing.Screen)) {
                            TodayDateLine()
                            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                        }
                    }
                }
                VerticalPager(pager, Modifier.fillMaxWidth().weight(1f).ignoreSidewaysSwipes(), flingBehavior = easyTurn(pager)) { FullScreenPage(ctx, hours[it], page, last = it == hours.lastIndex) }
                HourPanels(
                    ctx, hours, pictures = false, low = page < tuneDp("panel.lowPage", 560.dp), cell = Glass,
                    Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Screen),
                )
            }
        }
    }
}

/** The search card: the question, the field, and words to start from while it is empty. [page] is the height of the whole screen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchPanel(ctx: HomeContext, query: String, page: Dp, onQuery: (String) -> Unit) {
    val hint = MaterialTheme.typography.bodyLarge
    val edge = if (page >= tuneDp("title.minPage", 520.dp)) LayoutSpacing.CardPadding else LayoutSpacing.Text
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = edge),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
    ) {
        if (query.isBlank() && page >= tuneDp("title.minPage", 520.dp)) {
            Text(stringResource(R.string.ui_what_pray), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(stringResource(R.string.ui_search_hint), autoSize = TextAutoSize.StepBased(minFontSize = hint.fontSize * 0.5f, maxFontSize = hint.fontSize), maxLines = 1, style = hint)
            },
            leadingIcon = { Text("⌕", Modifier.clearAndSetSemantics { }, fontSize = 20.sp) },
            trailingIcon = if (query.isEmpty()) null else {
                { IconButton(onClick = { onQuery("") }) { Icon(painterResource(R.drawable.ic_close), stringResource(R.string.ui_clear_search), Modifier.size(20.dp)) } }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            enabled = !ctx.preview,
        )
        if (query.isBlank() && page >= tuneDp("words.minPage", 500.dp)) {
            // The words that find no room are left out whole.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                maxLines = if (page >= tuneDp("words.twoRowsPage", 690.dp)) 2 else 1,
            ) {
                stringArrayResource(R.array.search_suggestions).forEach { suggestion ->
                    Text(
                        suggestion,
                        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(role = Role.Button, enabled = !ctx.preview) { onQuery(suggestion) }.padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

/** The search a result was opened from, to come back to after the prayer: the home screen is built anew then. */
private object SearchPlace {
    private var query = ""
    private var day = 0
    var first = 0

    fun keep(query: String, first: Int) {
        this.query = query
        this.first = first
        day = dayKey()
    }

    /** The search kept today, once. */
    fun takeQuery(): String {
        val kept = if (day == dayKey()) query else ""
        if (kept.isEmpty()) first = 0
        query = ""
        return kept
    }
}

/** What was found, scrolling under the search card; null before the first search ends. A result opens the prayer at its part. */
@Composable
private fun SearchResults(ctx: HomeContext, query: String, results: List<Pair<String, PrayerSection>>?, modifier: Modifier) {
    if (results == null) {
        Box(modifier)
        return
    }
    // The last result can be scrolled up from behind the keyboard.
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val place = rememberSaveable(query, saver = LazyListState.Saver) { LazyListState(SearchPlace.first).also { SearchPlace.first = 0 } }
    LazyColumn(modifier, place, contentPadding = PaddingValues(bottom = keyboard), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
        if (results.isEmpty()) {
            item { ReadablePanel { Text(stringResource(R.string.ui_no_results), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) } }
        }
        items(results) { (key, section) ->
            Column(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.surface)
                    .clickable(role = Role.Button) {
                        SearchPlace.keep(query, place.firstVisibleItemIndex)
                        ctx.openAt(key, section.id)
                    }.padding(LayoutSpacing.Item),
            ) {
                Text(prayerTitle(key), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(section.displayTitle, fontWeight = FontWeight.Bold)
                Text(section.preview(16), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * The current hour in the height that is left: beside its picture; in a low space its name, time and button in one row, the
 * time and then the size of the name giving way. Where even that finds no room the card is left out: the hours below mark it.
 */
@Composable
private fun CurrentHourCard(ctx: HomeContext, modifier: Modifier, pray: @Composable (Modifier) -> Unit = { PrayNowButton(ctx, it) }) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val large = density.fontScale.coerceAtLeast(1f)
        val room = maxHeight - LayoutSpacing.Text * 2
        val inside = maxWidth - LayoutSpacing.CardPadding * 2
        val name = prayerTitle(ctx.current)
        val title = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        val small = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        val measurer = rememberTextMeasurer()
        fun tall(style: TextStyle, wide: Dp) = with(density) { measurer.measure(name, style, constraints = Constraints(maxWidth = wide.roundToPx().coerceAtLeast(1)), density = density).size.height.toDp() }
        // The words keep their width, at least [wide].
        val most = minOf(room, tuneDp("now.picture", 200.dp))
        fun picture(wide: Dp) = minOf(most, inside - LayoutSpacing.Item - wide * large).takeIf { it >= 48.dp }
        fun beside(picture: Dp?) = if (picture == null) inside else inside - picture - LayoutSpacing.Item
        // The time, the button and the gaps besides the name.
        val high = room >= tall(title, beside(picture(150.dp))) + 78.dp * large
        val picture = picture(if (high) 150.dp else 250.dp)
        val words = beside(picture) - LayoutSpacing.Item - 48.dp - 58.dp * large
        val timed = high || tall(title, words) + 22.dp * large <= room
        val style = if (high || tall(title, words) <= room) title else small
        if (!high && (room < 40.dp || tall(style, words) > room)) return@BoxWithConstraints
        Row(
            Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).semantics { isTraversalGroup = true }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (timed) Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text(name, style = style)
                if (high) pray(Modifier.padding(top = LayoutSpacing.Text))
            }
            if (!high) pray(Modifier)
            if (picture != null) {
                HourPane(
                    ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                    Modifier.size(picture * 0.95f, picture).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics { }.clickable { ctx.open() },
                )
            }
        }
    }
}

/** The search comes first: under it the current hour, the prayers left unfinished today, and all the hours; while searching, the results. */
@Composable
private fun SearchFirstHome(ctx: HomeContext, modifier: Modifier) {
    var query by rememberSaveable { mutableStateOf(if (ctx.preview) "" else SearchPlace.takeQuery()) }
    val results by produceState<List<Pair<String, PrayerSection>>?>(null, query, ctx.source) {
        // The search needs two letters. While they change, what was found last stays.
        if (query.trim().length < 2) {
            value = null
            return@produceState
        }
        delay(250)
        value = ctx.source?.searchPrayers(query).orEmpty()
    }
    BackHandler(enabled = query.isNotEmpty()) { query = "" }
    val history = rememberHistory(ctx.preview)
    // The nearest hour first, going back from the current one: not all may find room.
    val hours = ctx.schedule.timeline
    val back = hours.indices.map { hours[(hours.indexOf(ctx.current).coerceAtLeast(0) - it).mod(hours.size)] }
    val unfinished = back.mapNotNull { key -> history.progress[key]?.takeIf { it.part < it.total }?.let { key to it } }
    val density = LocalDensity.current
    // Nothing but the results scrolls: the current hour takes the height left by the rest.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                // The results need the room of the date.
                if (query.isBlank()) {
                    ReadablePanel {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                    }
                }
                SearchPanel(ctx, query, page) { query = it }
                if (query.isNotBlank()) {
                    SearchResults(ctx, query, results, Modifier.fillMaxWidth().weight(1f))
                } else {
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val large = pageScale.coerceAtLeast(1f)
                        val row = tuneDp("continue.row", 40.dp) * large
                        // Besides the current hour, the gap, and the card's title and edges.
                        val room = maxHeight - (tuneDp("now.minHeight", 92.dp) + 24.dp) * large - LayoutSpacing.Item * 2
                        val shown = unfinished.take((room / row).toInt().coerceIn(0, 3))
                        Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                            CurrentHourCard(ctx, Modifier.weight(1f))
                            if (shown.isNotEmpty()) ContinueCard(ctx, shown, row)
                        }
                    }
                    HourPanels(
                        ctx, ctx.schedule.timeline, pictures = false, low = page < tuneDp("panel.lowPage", 560.dp), cell = MaterialTheme.colorScheme.solidSurface,
                        Modifier.fillMaxWidth(), ink = MaterialTheme.colorScheme.onSurface, outline = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** The prayers begun today and not finished, each with how far it was read. */
@Composable
private fun ContinueCard(ctx: HomeContext, unfinished: List<Pair<String, PrayerProgress>>, row: Dp) {
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text)) {
        Text(stringResource(R.string.ui_continue_where), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        unfinished.forEach { (key, progress) ->
            Row(Modifier.fillMaxWidth().height(row).clickable(role = Role.Button) { ctx.open(key) }, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                Text(prayerTitle(key), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp))
                Text(stringResource(R.string.ui_part_of, progress.part, progress.total), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** A number of the prayer history and what it counts. */
@Composable
private fun MapFigure(value: String, label: String, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall.copy(lineHeight = 24.sp), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp), textAlign = TextAlign.Center)
    }
}

/** The days of this Coptic month as squares, darker the more hours were prayed; [page] is the height of the whole screen. */
@Composable
private fun MonthMap(ctx: HomeContext, page: Dp) {
    // Only the hours count: the history also keeps the other prayers that were opened.
    val opened = rememberHistory(ctx.preview)
    val history = remember(opened) { opened.copy(prayed = opened.prayed.mapValues { (_, keys) -> keys.filter { PrayerCatalog.isCanonical(it) }.toSet() }) }
    val day = rememberChurchDay().coptic
    val scheme = MaterialTheme.colorScheme
    val first = CopticCalendar.copticToJdn(CopticDate(day.year, day.month, 1))
    // The little month has five or six days.
    val next = CopticCalendar.copticToJdn(if (day.month == 13) CopticDate(day.year + 1, 1, 1) else CopticDate(day.year, day.month + 1, 1))
    val prayed = (first until next).map { jdn -> history.prayedOn(CopticCalendar.jdnToDayKey(jdn)) }
    val counts = prayed.map { it.size }
    val most = prayed.flatten().groupingBy { it }.eachCount().maxByOrNull { it.value }?.key?.let { shortPrayerTitle(it) } ?: "—"
    val total = String.format(currentLocale(), "%d", counts.sum())
    val streak = String.format(currentLocale(), "%d", history.streak())
    val figures = page >= tuneDp("figures.minPage", 620.dp)
    // Where the figures find no room the squares say them.
    val spoken = listOfNotNull((R.string.ui_most_short to most).takeIf { most != "—" }, R.string.ui_month_total to total, R.string.ui_streak_short to streak).map { (label, value) -> stringResource(label) + ": " + value }.joinToString("، ".takeIf { currentLocale().language == "ar" } ?: ", ")
    fun shade(count: Int) = lerp(scheme.primary.copy(alpha = 0.25f), scheme.primary, (count / 6f).coerceAtMost(1f))
    val square = when {
        page < tuneDp("day.lowestPage", 430.dp) -> tuneDp("day.lowest", 16.dp)
        page < tuneDp("day.lowPage", 560.dp) -> tuneDp("day.low", 22.dp)
        else -> tuneDp("day.maxHeight", 40.dp)
    }
    val corner = RoundedCornerShape(4.dp)
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(scheme.surface)
            .padding(horizontal = LayoutSpacing.CardPadding, vertical = if (page < tuneDp("day.lowestPage", 430.dp)) LayoutSpacing.Text else LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringArrayResource(R.array.coptic_months)[day.month - 1] + " " + String.format(currentLocale(), "%d", day.year),
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            )
            Text(stringResource(R.string.ui_less), Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelSmall)
            listOf(1, 3, 5, 6).forEach { Box(Modifier.size(10.dp).background(shade(it))) }
            Text(stringResource(R.string.ui_more), Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelSmall)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().then(if (figures) Modifier else Modifier.semantics { contentDescription = spoken })) {
            // The squares grow with the text, as far as the width allows; on a short screen the current hour needs the room.
            val density = LocalDensity.current
            val large = density.fontScale.coerceAtLeast(1f)
            val height = minOf(if (page * large >= tuneDp("day.growScreen", 600.dp)) square * large else square, (maxWidth - 4.dp * 9) / 10)
            val digits = with(density) { (height * 0.42f).coerceIn(9.dp, 16.dp).toSp() }
            // In a narrow card the help would take two lines.
            val help = page >= tuneDp("help.minPage", 620.dp) && maxWidth >= tuneDp("help.minWidth", 340.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (help) {
                    Text(stringResource(R.string.ui_heat_sub), Modifier.padding(bottom = 2.dp), style = MaterialTheme.typography.bodySmall)
                }
                counts.chunked(10).forEachIndexed { row, chunk ->
                    Row(Modifier.fillMaxWidth().height(height).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        chunk.forEachIndexed { i, count ->
                            val number = row * 10 + i + 1
                            val today = number == day.day
                            val fill = (if (count == 0) scheme.surfaceVariant else shade(count)).compositeOver(scheme.solidSurface)
                            // The number takes whichever colour stands out more on the square; on a middle shade that is black or white.
                            fun contrast(ink: Color) = (maxOf(ink.luminance(), fill.luminance()) + 0.05f) / (minOf(ink.luminance(), fill.luminance()) + 0.05f)
                            val ink = listOf(scheme.onSurface, scheme.solidSurface).maxBy(::contrast).takeIf { contrast(it) >= 4.5f } ?: listOf(Color.Black, Color.White).maxBy(::contrast)
                            Box(
                                Modifier.weight(1f).fillMaxHeight().clip(corner).background(fill)
                                    .border(if (today) tuneDp("now.borderWidth", 3.dp) else 1.dp, if (today) scheme.onSurface else scheme.outline.copy(alpha = 0.5f), corner)
                                    // Between today's outline and a dark day.
                                    .then(if (today) Modifier.padding(tuneDp("now.borderWidth", 3.dp)).border(1.dp, scheme.solidSurface, RoundedCornerShape(2.dp)) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    String.format(currentLocale(), "%d", number), color = ink, softWrap = false,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = digits, lineHeight = digits, letterSpacing = 0.sp, fontWeight = if (today) FontWeight.Bold else null),
                                )
                            }
                        }
                        repeat(10 - chunk.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (figures) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                MapFigure(most, stringResource(R.string.ui_most_short), Modifier.weight(1f))
                MapFigure(total, stringResource(R.string.ui_month_total), Modifier.weight(1f))
                MapFigure(streak, stringResource(R.string.ui_streak_short), Modifier.weight(1f))
            }
        }
    }
}

/** The map of the month's prayers, with the current hour and all the hours under it. */
@Composable
private fun PrayerMapHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    // Nothing scrolls: the current hour takes the height left by the rest.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                MonthMap(ctx, page)
                CurrentHourCard(ctx, Modifier.weight(1f))
                val dayHours = ctx.schedule.timeline
                HourPanels(
                    ctx, dayHours, pictures = false, low = page < tuneDp("panel.lowPage", 560.dp), cell = MaterialTheme.colorScheme.solidSurface,
                    Modifier.fillMaxWidth(), ink = MaterialTheme.colorScheme.onSurface, outline = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** The visible side under a raised button. */
private val RaisedEdge = 3.dp

/** A button standing out of the page: a shadow, a darker side under it and light from above; on a dark page, where a shadow is lost, also a light rim. */
private fun Modifier.raised(color: Color, shape: Shape): Modifier {
    val dark = color.luminance() < 0.18f
    return shadow(5.dp, shape)
        .background(lerp(color, Color.Black, if (dark) 0.6f else 0.32f), shape)
        .padding(bottom = RaisedEdge)
        .background(Brush.verticalGradient(listOf(lerp(color, Color.White, if (dark) 0.22f else 0.85f), if (dark) lerp(color, Color.White, 0.06f) else color)), shape)
        .then(if (dark) Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), shape) else Modifier)
}

@Composable
private fun RaisedPrayButton(ctx: HomeContext, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.raised(color, CircleShape).clip(CircleShape).clickable(role = Role.Button) { ctx.open() }
            .heightIn(min = 45.dp).padding(horizontal = 24.dp, vertical = LayoutSpacing.Text),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.ui_pray_now), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

/** The clock over the current hour; in a low space only the hour's card. */
@Composable
private fun NightPanel(ctx: HomeContext, button: Color, modifier: Modifier) {
    val clock by produceState(clockText()) {
        while (true) {
            // Turns with the minute.
            delay(60_000 - System.currentTimeMillis() % 60_000)
            value = clockText()
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val large = density.fontScale.coerceAtLeast(1f)
        val room = maxHeight / large
        val measurer = rememberTextMeasurer()
        val inside = Constraints(maxWidth = with(density) { (maxWidth - LayoutSpacing.CardPadding * 2).roundToPx() }.coerceAtLeast(1))
        // The height of the lines after the first: each limit below counts one line.
        fun more(text: String, style: TextStyle): Dp {
            val lines = measurer.measure(text, style, constraints = inside, density = density)
            return with(density) { (lines.size.height - lines.getLineBottom(0)).coerceAtLeast(0f).toDp() } / large
        }
        val name = prayerTitle(ctx.current)
        val verse = hourVerse(ctx.current)
        val note = stringResource(R.string.ui_night_note)
        val type = MaterialTheme.typography
        val named = tuneDp("night.minHeight", 204.dp) + more(name, type.titleLarge)
        if (room < named) {
            CurrentHourCard(ctx, Modifier.fillMaxHeight()) { RaisedPrayButton(ctx, button, it) }
            return@BoxWithConstraints
        }
        val scheme = MaterialTheme.colorScheme
        // Dim only where the card is dark or light enough to read it.
        val dim = if (scheme.surface.luminance() !in 0.06f..0.6f) scheme.onSurface.copy(alpha = 0.8f) else scheme.onSurface
        val digits = (room.value * 0.18f).coerceIn(36f, 72f).sp
        val longer = named - tuneDp("night.minHeight", 204.dp) + more(verse, type.bodySmall)
        val versed = room >= tuneDp("verse.minHeight", 300.dp) + longer
        // The note speaks of a dark screen: true only in the dark look.
        val noted = scheme.surface.luminance() < 0.18f && room >= tuneDp("note.minHeight", 360.dp) + longer + more(note, type.labelSmall)
        Column(
            Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically),
        ) {
            Text(clock, color = dim, fontSize = digits, lineHeight = digits * 1.1f, fontWeight = FontWeight.Light)
            // The picture takes the height the words leave.
            BoxWithConstraints(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
                val picture = minOf(maxHeight, maxWidth, tuneDp("now.picture", 200.dp))
                if (picture >= 48.dp) {
                    HourPane(
                        ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                        Modifier.size(picture * 0.95f, picture).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics { }.clickable { ctx.open() },
                    )
                }
            }
            Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(name, style = type.titleLarge, textAlign = TextAlign.Center)
            if (versed) Text(verse, color = dim, style = type.bodySmall, textAlign = TextAlign.Center)
            RaisedPrayButton(ctx, button)
            if (noted) Text(note, color = dim, style = type.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

/** A quiet screen: the clock and the current hour in the middle, all the hours under them, in the colours of the app's look. */
@Composable
private fun QuietNightHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val own = MaterialTheme.colorScheme
    // The cards let the background through; the buttons stand out on them in the colour of the gatherings' cards.
    val card = own.surfaceContainerHighest
    val scheme = own.copy(surface = clearCard(card, own.onSurface, ctx.fontSettings))
    MaterialTheme(scheme, MaterialTheme.shapes, MaterialTheme.typography) {
        // Nothing scrolls: the middle takes the height left by the rest.
        BoxWithConstraints(modifier.fillMaxSize()) {
            val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
            val page = maxHeight / pageScale.coerceAtLeast(1f)
            CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
                Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    ReadablePanel {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                    }
                    NightPanel(ctx, card, Modifier.weight(1f))
                    val nightHours = ctx.schedule.timeline
                    HourPanels(
                        ctx, nightHours, pictures = false, low = page < tuneDp("panel.lowPage", 560.dp), cell = card,
                        Modifier.fillMaxWidth(), ink = scheme.onSurface, outline = scheme.primary, raised = true,
                    )
                }
            }
        }
    }
}

private fun clockText(): String = Calendar.getInstance().let {
    String.format(Locale.ROOT, "%02d:%02d", it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE))
}
