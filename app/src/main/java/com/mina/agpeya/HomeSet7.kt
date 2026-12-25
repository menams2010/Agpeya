package com.mina.agpeya

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.dayKey
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
internal fun Set7Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.KIDS -> KidsHome(ctx, modifier)
        else -> LargeTextHome(ctx, modifier)
    }
}

/** The gold of the picture's frame, as in the children's books. */
private val KidsFrame = Color(0xFFF5A623)

/** The hours as buttons with a star each: full once the hour is prayed today. On a [low] page the star stands beside the time. */
@Composable
private fun KidsStars(ctx: HomeContext, hours: List<String>, prayed: Set<String>, low: Boolean, across: Int = 5) {
    val density = LocalDensity.current
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val rows = hours.chunked(across)
    val ink = MaterialTheme.colorScheme.onSurface
    val shape = if (low) MaterialTheme.shapes.small else MaterialTheme.shapes.medium
    // An earned star has to stand out more than an empty one, also on the light buttons.
    val gold = if (MaterialTheme.colorScheme.solidSurface.luminance() < 0.5f) KidsFrame else Color(0xFFA34A00)
    val star = tuneDp("star.height", 24.dp)
    val earned = stringResource(R.string.ui_star_earned)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = rows.first().size
        val narrow = (maxWidth - 4.dp * (columns - 1)) / columns < tuneDp("panel.minWidth", 66.dp) * textScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEach { row ->
                    // In a narrow button the longest names take two lines rather than small letters.
                    val lines = if (narrow && row.any { ' ' in shortPrayerTitle(it) }) 3 else 2
                    Row(
                        Modifier.fillMaxWidth().height(6.dp + 19.dp * textScale * lines + if (low) 0.dp else star * textScale),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // A row of fewer hours stands in the middle, as wide as the others.
                        val beside = (columns - row.size) / 2f
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                        row.forEach { key ->
                            val got = key in prayed
                            val inkOfStar = if (got) gold else ink
                            val side = if (key == ctx.current) 5.dp else 4.dp
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                            Column(
                                Modifier.weight(1f).fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.solidSurface)
                                    .hourButton(ctx, key, shape = shape, about = earned.takeIf { got }).padding(horizontal = side, vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                if (!low) Box(Modifier.size(star * textScale).clip(CircleShape).background(if (got) Color(0xFF14532D) else Color.Transparent), contentAlignment = Alignment.Center) {
                                    Text(if (got) "⭐" else "☆", color = ink, fontSize = if (got) 13.sp else 18.sp, lineHeight = 20.sp)
                                }
                                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), ink, style)
                                WholeWordsText(if (low) (if (got) "★" else "☆") + "\u00A0" + ctx.time(key) else ctx.time(key), if (low) inkOfStar else ink, style)
                            }
                        }
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                    }
                }
            }
        }
    }
}

/** The one big button of the children's screen. */
@Composable
private fun LetsPray(ctx: HomeContext) {
    Text(
        "▶  " + stringResource(R.string.ui_lets_pray),
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primary).clickable(role = Role.Button) { ctx.open() }
            .heightIn(min = 48.dp).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text).wrapContentHeight(),
        color = MaterialTheme.colorScheme.onPrimary,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

/** The current hour for a child: a greeting with today's stars, the framed picture, the name, and one big button. */
@Composable
private fun KidsHour(ctx: HomeContext, stars: Int, hours: Int, modifier: Modifier) {
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val frame = tuneDp("frame.width", 6.dp)
    val round = MaterialTheme.shapes.large
    val greeting = @Composable { whole: Boolean ->
        if (whole) Text(stringResource(R.string.ui_hello_hero) + " 👋", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.ui_stars_collected, stars, hours), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
    val name = @Composable {
        Column(
            Modifier.clip(round).background(Color.White).padding(horizontal = LayoutSpacing.CardPadding, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(prayerTitle(ctx.current), color = Color(0xFFB91C1C), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(hourTimeLabel(ctx, ctx.current), color = Color(0xFF1F2937), style = MaterialTheme.typography.labelLarge)
        }
    }
    // The button under the picture says the same, so the picture is not read out again.
    val picture = Modifier.clip(round).background(KidsFrame).clearAndSetSemantics {}.clickable { ctx.open() }.padding(frame)
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.Item)) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val tall = maxHeight >= tuneDp("hour.tall", 260.dp) * scale
        val pictured = maxHeight >= tuneDp("hour.pictured", 156.dp) * scale
        val beside = maxWidth * 0.42f
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            if (tall) {
                greeting(true)
                WholeHourPicture(ctx.current, zoom, Modifier.fillMaxWidth().weight(1f).then(picture).clip(round))
                name()
            } else {
                // In a low space the picture stands beside the words.
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        // The name takes its whole height first; the greeting has what is left.
                        BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                            val whole = maxHeight >= tuneDp("greeting.whole", 100.dp) * scale
                            if (whole || maxHeight >= tuneDp("greeting.stars", 40.dp) * scale) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) { greeting(whole) }
                            }
                        }
                        name()
                    }
                    if (pictured) BoxWithConstraints(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                        val high = maxHeight.coerceAtMost(beside)
                        HourPane(ctx.current, zoom, Modifier.size(high * 0.95f, high).then(picture).clip(RoundedCornerShape(WholePictureCorner)))
                    }
                }
            }
            LetsPray(ctx)
        }
    }
}

/** The children's screen on a phone on its side: the framed picture beside the greeting, the name and the big button, over a row of stars. */
@Composable
private fun WideKids(ctx: HomeContext, hours: List<String>, prayed: Set<String>, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val round = MaterialTheme.shapes.large
    WideHome(
        modifier,
        textShare = tuneCount("wide.textPercent", 58, 50..62) / 100f,
        text = {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
            Column(
                Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.extraLarge).background(scheme.surface).padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ui_hello_hero) + " 👋", color = scheme.primary, style = type.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.ui_stars_collected, hours.count { it in prayed }, hours.size), style = type.labelLarge)
                }
                Row(
                    Modifier.clip(round).background(Color.White).padding(horizontal = LayoutSpacing.CardPadding, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically,
                ) {
                    FittedText(prayerTitle(ctx.current), type.titleMedium, Modifier.weight(1f, fill = false), fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
                    Text(hourTimeLabel(ctx, ctx.current), color = Color(0xFF1F2937), style = type.labelLarge)
                }
                LetsPray(ctx)
            }
        },
        picture = {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val high = minOf(maxHeight, maxWidth / 0.95f)
                HourPane(
                    ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                    // The button beside the picture says the same, so the picture is not read out again.
                    Modifier.size(high * 0.95f, high).clip(round).background(KidsFrame).clearAndSetSemantics {}.clickable { ctx.open() }
                        .padding(tuneDp("frame.width", 6.dp)).clip(RoundedCornerShape(WholePictureCorner)),
                )
            }
        },
        below = { KidsStars(ctx, hours, prayed, low = false, across = 10) },
    )
}

/** For children: bright colours, a big picture and button, and a star for every hour prayed. */
@Composable
private fun KidsHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val hours = ctx.schedule.timeline
    val prayed = rememberHistory(ctx.preview).prayedOn(dayKey())
    if (LocalWideHome.current) {
        WideKids(ctx, hours, prayed, modifier)
        return
    }
    // Nothing scrolls: the picture takes the height left by the date and the hours.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                }
                KidsHour(ctx, hours.count { it in prayed }, hours.size, Modifier.fillMaxWidth().weight(1f))
                KidsStars(ctx, hours, prayed, low = page < tuneDp("panel.lowPage", 600.dp))
            }
        }
    }
}

private const val HOME_PREFS = "agpeya_home"
private const val LARGE_SCALE = "large_text_scale"

/** The largest size in sp, from [most] down, at which [fits] holds. */
private fun largestSize(most: Float, fits: (Float) -> Boolean): Float {
    var size = most
    while (size > 10f && !fits(size)) size = ceil(size * 2) / 2 - 0.5f
    return size
}

/** The app's own style [base] in a bold [size]; the words are measured and drawn with this same style. */
private fun largeStyle(base: TextStyle, size: Float) = base.copy(fontSize = size.sp, lineHeight = (size * 1.3f).sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold)

/** Tells [onShare] how much of its wanted size a text got: 1 is all of it, less when the page has no more room. */
@Composable
private fun ReportShare(share: Float, onShare: (Float?) -> Unit) {
    val report by rememberUpdatedState(onShare)
    LaunchedEffect(share) { report(share) }
    DisposableEffect(Unit) { onDispose { report(null) } }
}

/** [text] as large as its space allows, up to [most] sp, with every word whole. */
@Composable
private fun LargestText(text: String, most: Float, color: Color, modifier: Modifier, align: TextAlign = TextAlign.Center, onShare: (Float?) -> Unit = {}) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = LocalTextStyle.current
    BoxWithConstraints(modifier, contentAlignment = if (align == TextAlign.Center) Alignment.Center else Alignment.CenterStart) {
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        val size = remember(text, most, wide, high, density, base) {
            largestSize(most) { size ->
                val style = largeStyle(base, size)
                text.split(' ').all { measurer.measure(it, style, softWrap = false).size.width <= wide } &&
                    measurer.measure(text, style, constraints = Constraints(maxWidth = wide)).size.height <= high
            }
        }
        ReportShare(size / most, onShare)
        Text(text, color = color, style = largeStyle(base, size), textAlign = align)
    }
}

/** All the hours, two in a row, in one size: the largest at which every name stands whole beside its time. */
@Composable
private fun LargeHours(ctx: HomeContext, hours: List<String>, most: Float, modifier: Modifier, onShare: (Float?) -> Unit) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val base = LocalTextStyle.current
    val rows = hours.chunked(2)
    val gap = 4.dp
    val shape = MaterialTheme.shapes.small
    val lines = hours.map { shortPrayerTitle(it) to ctx.time(it) }
    BoxWithConstraints(modifier) {
        val room = (maxHeight - gap * (rows.size - 1)) / rows.size
        // On a phone on its side the hours have a column of their own and fill it.
        val high = if (LocalWideHome.current && rows.size >= 4) room else room.coerceAtMost(tuneDp("hour.maxHeight", 60.dp) * density.fontScale.coerceAtLeast(1f))
        val inside = LayoutSpacing.Item
        val size = with(density) {
            val wide = ((maxWidth - gap) / 2 - inside * 2 - LayoutSpacing.Item).toPx()
            val room = high.toPx()
            remember(lines, most, wide, room, density, base) {
                largestSize(most) { size ->
                    val style = largeStyle(base, size)
                    lines.all { (name, time) ->
                        val first = measurer.measure(name, style, softWrap = false).size
                        first.height <= room && first.width + measurer.measure(time, style, softWrap = false).size.width <= wide
                    }
                }
            }
        }
        ReportShare(size / most, onShare)
        val style = largeStyle(base, size).copy(color = MaterialTheme.colorScheme.onSurface)
        Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically)) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth().height(high), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    // A lone last hour stands in the middle.
                    if (row.size == 1) Spacer(Modifier.weight(0.5f))
                    row.forEach { key ->
                        Row(
                            Modifier.weight(1f).fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.solidSurface)
                                .hourButton(ctx, key, shape = shape).padding(horizontal = inside),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(shortPrayerTitle(key), style = style, softWrap = false)
                            Text(ctx.time(key), style = style, softWrap = false)
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(0.5f))
                }
            }
        }
    }
}

/** For weak sight: strong contrast, and the prayers' names as large as the page allows; the two buttons beside "pray now" change their size. */
@Composable
private fun LargeTextHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE) }
    var scale by rememberSaveable { mutableFloatStateOf(prefs.getFloat(LARGE_SCALE, 1f)) }
    val dayHours = ctx.schedule.timeline
    val shares = remember { mutableStateMapOf<String, Float>() }
    fun share(of: String): (Float?) -> Unit = { if (it == null) shares.remove(of) else shares[of] = it }
    val next = ctx.schedule.nextKey
    val dark = MaterialTheme.colorScheme.onSurface
    val ink = MaterialTheme.colorScheme.solidSurface

    @Composable
    fun SizeButton(label: String, about: String, by: Float) {
        // Where every text already fills its room, larger does nothing, and smaller starts from the size really shown.
        val got = shares.values.maxOrNull() ?: 1f
        val from = scale * got
        val to = (from + by).coerceIn(0.8f, 1.6f)
        val enabled = if (by > 0) got > 0.99f && to > from + 0.01f else to < from - 0.01f
        val shade = if (enabled) ink else ink.copy(alpha = 0.4f)
        Box(
            Modifier.size(tuneDp("size.button", 48.dp)).clip(MaterialTheme.shapes.small).border(2.dp, shade, MaterialTheme.shapes.small)
                .clickable(enabled = enabled, role = Role.Button) {
                    scale = to
                    prefs.edit { putFloat(LARGE_SCALE, to) }
                }.semantics {
                    contentDescription = about
                    stateDescription = "${(from * 100).roundToInt()}%"
                },
            contentAlignment = Alignment.Center,
        ) { Text(label, Modifier.clearAndSetSemantics {}, color = shade, style = largeStyle(LocalTextStyle.current, 20f)) }
    }

    /** The current hour's name as large as its room, with the big button and the two sizes. */
    @Composable
    fun Now(modifier: Modifier, labelled: Boolean) {
        Column(
            modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(dark).padding(LayoutSpacing.Item),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        ) {
            if (labelled) {
                Text(stringResource(R.string.ui_prayer_now_label) + " · " + ctx.time(ctx.current), color = ink, style = largeStyle(LocalTextStyle.current, 16f), textAlign = TextAlign.Center)
            }
            LargestText(prayerTitle(ctx.current), tuneCount("name.size", 30, 20..48) * scale, ink, Modifier.fillMaxWidth().weight(1f), onShare = share("name"))
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                SizeButton(stringResource(R.string.ui_smaller_text_short), stringResource(R.string.ui_smaller_text), -0.1f)
                Box(
                    Modifier.weight(1f).height(tuneDp("size.button", 48.dp)).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary)
                        .border(2.dp, ink, MaterialTheme.shapes.small).clickable(role = Role.Button) { ctx.open() },
                    contentAlignment = Alignment.Center,
                ) {
                    LargestText("▶  " + stringResource(R.string.ui_pray_now), 22f * scale, MaterialTheme.colorScheme.onPrimary, Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Text), onShare = share("pray"))
                }
                SizeButton(stringResource(R.string.ui_bigger_text), stringResource(R.string.ui_larger_text), 0.1f)
            }
        }
    }

    /** The next hour and its time. */
    @Composable
    fun After() {
        Row(
            Modifier.fillMaxWidth().height(tuneDp("next.height", 52.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)).clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surface).border(2.dp, dark, MaterialTheme.shapes.small)
                .clickable(role = Role.Button) { ctx.open(next) }.padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val most = 18f * scale
            LargestText(stringResource(R.string.ui_after, prayerTitle(next)), most, dark, Modifier.weight(1f).fillMaxHeight(), TextAlign.Start, share("next"))
            Text(ctx.time(next), color = dark, style = largeStyle(LocalTextStyle.current, most.coerceAtMost(22f)))
        }
    }

    if (LocalWideHome.current) {
        // The current hour beside all the hours, both in the whole height.
        WideHome(
            modifier,
            textShare = tuneCount("wide.textPercent", 53, 45..60) / 100f,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                Now(Modifier.weight(1f), labelled = true)
                After()
            },
            picture = { LargeHours(ctx, dayHours, tuneCount("hour.size", 17, 12..30) * scale, Modifier.fillMaxWidth().weight(1f), share("hours")) },
        )
        return
    }

    // Nothing scrolls: the words grow only as far as the page has room for them.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the hours' place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                }
                Now(Modifier.weight(1f), labelled = page >= tuneDp("label.minPage", 460.dp))
                if (page >= tuneDp("next.minPage", 600.dp)) After()
                // Fewer hours leave their room to the current one.
                val part = tuneCount("hours.sharePercent", 130, 80..200) / 100f * ((dayHours.size + 1) / 2) / 5
                LargeHours(ctx, dayHours, tuneCount("hour.size", 17, 12..30) * scale, Modifier.fillMaxWidth().weight(part), share("hours"))
            }
        }
    }
}
