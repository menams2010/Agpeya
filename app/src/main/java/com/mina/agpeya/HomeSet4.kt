package com.mina.agpeya

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.dayKey
import com.mina.agpeya.domain.ChurchDay
import com.mina.agpeya.domain.ChurchSeason
import kotlin.math.cos
import kotlin.math.sin

private val IconRed = Color(0xFF9E2A1E)
private val IconGold = Color(0xFFD9A93E)
private val IconDark = Color(0xFF2A1A10)

@Composable
internal fun Set4Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.COPTIC_ICON -> CopticIconHome(ctx, modifier)
        AppLayoutStyle.SANCTUARY_LAMPS -> SanctuaryLampsHome(ctx, modifier)
        AppLayoutStyle.COPTIC_ARABIC -> CopticArabicHome(ctx, modifier)
        AppLayoutStyle.MONASTERY_DOMES -> MonasteryDomesHome(ctx, modifier)
        AppLayoutStyle.CENSER -> CenserHome(ctx, modifier)
        AppLayoutStyle.COPTIC_TEXTILE -> CopticTextileHome(ctx, modifier)
        AppLayoutStyle.SYNAXARIUM -> SynaxariumHome(ctx, modifier)
        else -> ChurchDomeHome(ctx, modifier)
    }
}

/** One dot for each page: a bar for the page in sight, and the accent colour also for [now], the current hour. */
@Composable
internal fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier, now: Int = current) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Box(
                Modifier.size(if (i == current) 18.dp else 8.dp, 8.dp).clip(CircleShape)
                    .background(if (i == current || i == now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

/** One hour painted as an icon; it keeps its own red and gold in both looks, as a painted icon does. */
@Composable
private fun HourIcon(ctx: HomeContext, key: String) {
    val now = key == ctx.current
    val nowText = stringResource(R.string.ui_now)
    val name = prayerTitle(key) + " " + ctx.time(key)
    val frame = RoundedCornerShape(6.dp)
    val wide = LocalWideHome.current
    // "Jesus" on the left and "Christ" on the right, as on every icon, whatever the reading direction.
    val letters = @Composable {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("ⲒⲤ", color = IconGold, fontSize = 22.sp)
                Text("ⲠⲬⲤ", color = IconGold, fontSize = 22.sp)
            }
        }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = if (wide) 0.dp else LayoutSpacing.Screen).clip(frame).border(6.dp, IconGold, frame).padding(6.dp)
            .background(IconRed).clickable(role = Role.Button) { ctx.open(key) }
            .clearAndSetSemantics {
                contentDescription = name
                role = Role.Button
                if (now) stateDescription = nowText
                onClick { ctx.open(key); true }
            },
    ) {
        if (!wide) letters()
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f).padding(top = if (wide) LayoutSpacing.Text else 0.dp, bottom = if (wide) LayoutSpacing.Text else LayoutSpacing.Item),
            contentAlignment = Alignment.Center,
        ) {
            // On a phone on its side the letters stand in the corners beside the ring, which leaves the picture their height.
            if (wide) Box(Modifier.align(Alignment.TopCenter)) { letters() }
            val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
            Box(Modifier.size(minOf(maxWidth, maxHeight)).clip(CircleShape).background(IconGold).padding(tuneDp("ring.width", 8.dp)).clip(CircleShape)) {
                HourPane(key, zoom, Modifier.fillMaxSize())
            }
        }
        Text(
            prayerTitle(key),
            Modifier.fillMaxWidth().background(IconDark).padding(LayoutSpacing.Item),
            color = IconGold,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CopticIconHome(ctx: HomeContext, modifier: Modifier) {
    val pager = rememberHourPager(ctx)
    val key = ctx.keys[pager.currentPage.coerceIn(ctx.keys.indices)]
    val today = @Composable { place: Modifier ->
        ReadablePanel(place) {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val words = @Composable { place: Modifier, kyrie: Boolean ->
        ReadablePanel(place) {
            if (kyrie) Text(stringResource(R.string.ui_kyrie), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PrayNowButton(ctx, key = key)
                Text(hourTimeLabel(ctx, key), style = MaterialTheme.typography.labelLarge)
            }
            PageDots(ctx.keys.size, pager.currentPage, Modifier.align(Alignment.CenterHorizontally), now = ctx.schedule.currentIndex)
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            text = {
                today(Modifier)
                words(Modifier, true)
            },
            picture = {
                HorizontalPager(
                    pager,
                    Modifier.fillMaxWidth().weight(1f).ignoreVerticalSwipes(),
                    pageSpacing = LayoutSpacing.Section,
                    flingBehavior = easyTurn(pager),
                ) { page -> HourIcon(ctx, ctx.keys[page]) }
            },
        )
        return
    }
    val sides = Modifier.padding(horizontal = LayoutSpacing.Screen)
    // Only the icons move, sideways; they take the height left over. A low screen, or large text, leaves out the Coptic line.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val short = maxHeight < tuneDp("short.height", 520.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        Column(Modifier.fillMaxSize().padding(vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            today(sides)
            HorizontalPager(pager, Modifier.fillMaxWidth().weight(1f).ignoreVerticalSwipes(), flingBehavior = easyTurn(pager)) { page -> HourIcon(ctx, ctx.keys[page]) }
            words(sides, !short)
        }
    }
}

/** An hour as a hanging lamp: only the current one is lit, outlined and glows; the ones prayed today carry a check mark. */
@Composable
private fun Lamp(ctx: HomeContext, key: String, prayed: Boolean, chain: Dp, modifier: Modifier) {
    val now = key == ctx.current
    val label = if (prayed) "✓\u00A0" + shortPrayerTitle(key) else shortPrayerTitle(key)
    val gold = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.outlineVariant
    val chainColor = MaterialTheme.colorScheme.outline
    val name = prayerTitle(key) + " " + ctx.time(key)
    val state = listOfNotNull(
        if (now) stringResource(R.string.ui_now) else null,
        if (prayed) stringResource(R.string.ui_prayed) else null,
    ).joinToString(" · ")
    val shape = MaterialTheme.shapes.small
    Column(
        modifier.clip(shape).then(if (now) Modifier.border(tuneDp("now.borderWidth", 2.dp), gold, shape).currentHourOutline(true, shape) else Modifier)
            .clickable(role = Role.Button) { ctx.open(key) }
            .clearAndSetSemantics {
                contentDescription = name
                role = Role.Button
                if (state.isNotEmpty()) stateDescription = state
                onClick { ctx.open(key); true }
            }.padding(horizontal = 3.dp, vertical = LayoutSpacing.Text),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(30.dp, chain + 22.dp)) {
            val rim = chain.toPx()
            val middle = Offset(size.width / 2, rim + 3.dp.toPx())
            drawLine(chainColor, Offset(size.width / 2, 0f), Offset(size.width / 2, rim), 1.dp.toPx())
            if (now) {
                val glow = 28.dp.toPx()
                drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = 0.55f), Color.Transparent), middle, glow), glow, middle)
            }
            val bowl = 22.dp.toPx()
            drawArc(if (now) gold else dim, 0f, 180f, true, topLeft = Offset(0f, rim - bowl), size = Size(size.width, bowl * 2))
            if (now) drawCircle(Color(0xFFFFE9A8), radius = 4.dp.toPx(), center = middle)
        }
        if (LocalWideHome.current) FittedText(
            label,
            MaterialTheme.typography.labelMedium,
            Modifier.padding(horizontal = 3.dp),
            fontWeight = if (now) FontWeight.Bold else null,
        ) else WholeWordsText(
            label,
            MaterialTheme.colorScheme.onSurface,
            MaterialTheme.typography.labelMedium.let { if (now) it.copy(fontWeight = FontWeight.Bold) else it },
        )
    }
}

@Composable
private fun SanctuaryLampsHome(ctx: HomeContext, modifier: Modifier) {
    val prayed = rememberHistory(ctx.preview).prayedOn(dayKey())
    val name = prayerTitle(ctx.current) + " " + ctx.time(ctx.current)
    val nowText = stringResource(R.string.ui_now)
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    if (LocalWideHome.current) {
        // All the lamps hang in one row under the picture and the words.
        WideHome(
            modifier,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                ReadablePanel {
                    FittedText(prayerTitle(ctx.current), MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        PrayNowButton(ctx)
                        Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
            picture = {
                Box(
                    Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { ctx.open() }
                        .semantics {
                            contentDescription = name
                            stateDescription = nowText
                        },
                ) { WholeHourPicture(ctx.current, zoom, Modifier.fillMaxSize()) }
            },
            below = {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ctx.keys.forEach { key -> Lamp(ctx, key, key in prayed, tuneDp("wide.chainLength", 18.dp), Modifier.weight(1f, fill = false).width(84.dp)) }
                }
            },
        )
        return
    }
    // Nothing scrolls: the picture takes the height left over. On a low screen, or with large text, the chains are shorter.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val short = maxHeight < tuneDp("short.height", 600.dp) * density.fontScale.coerceAtLeast(1f)
        // On a very low screen the picture is a small one beside the button, or none with large text.
        val largeText = density.fontScale > 1.2f
        val low = maxHeight < tuneDp("low.height", 500.dp) + 150.dp * (density.fontScale - 1f).coerceAtLeast(0f)
        val chain = if (low && largeText) 0.dp else if (short) tuneDp("chain.shortLength", 6.dp) else tuneDp("chain.length", 22.dp)
        Column(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
            ReadablePanel {
                // The short names grow with the text size only so far, so the current prayer keeps its place on the screen.
                CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(if (low) 1f else 1.5f))) {
                    evenParts(ctx.keys, (ctx.keys.size + 4) / 5).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { key -> Lamp(ctx, key, key in prayed, chain, Modifier.weight(1f, fill = false).widthIn(max = 84.dp)) }
                        }
                    }
                }
            }
            if (!low) {
                Box(
                    Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { ctx.open() }
                        .semantics {
                            contentDescription = name
                            stateDescription = nowText
                        },
                ) { WholeHourPicture(ctx.current, zoom, Modifier.fillMaxSize()) }
            }
            ReadablePanel {
                val nameStyle = if (low && largeText) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
                Text(prayerTitle(ctx.current), style = nameStyle, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    if (low && !largeText) {
                        Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.small)) { HourPane(ctx.current, zoom, Modifier.fillMaxSize()) }
                    }
                }
            }
        }
    }
}

/** Coptic name of each hour; marked for review in the design notes. */
internal fun copticHourName(key: String): String = when (key) {
    "Prime" -> "Ⲡⲓϣⲱⲣⲡ"
    "Terce", "Sext", "None" -> "Ϯⲟⲩⲛⲟⲩ ⲙ̀ⲙⲁϩ " + copticHourNumeral(key)
    "Vespers" -> "Ⲡⲓⲣⲟⲩϩⲓ"
    "Compline" -> "Ⲡⲓⲉⲛⲕⲟⲧ"
    "Viel" -> "Ⲡⲓⲕⲁⲧⲁⲡⲉⲧⲁⲥⲙⲁ"
    else -> "Ⲡⲓⲉϫⲱⲣϩ " + copticHourNumeral(key)
}

@Composable
private fun CopticStripe(modifier: Modifier = Modifier, vertical: Boolean = false) {
    val colors = listOf(Color(0xFFB0302A), Color(0xFF2F5D8A), Color(0xFFD9A93E), Color(0xFF3F6212))
    Canvas(modifier) {
        val step = 10.dp.toPx()
        var i = 0
        var position = 0f
        val length = if (vertical) size.height else size.width
        while (position < length) {
            val c = colors[i % colors.size]
            if (vertical) drawRect(c, Offset(0f, position), Size(size.width, step * 0.8f)) else drawRect(c, Offset(position, 0f), Size(step * 0.8f, size.height))
            position += step
            i++
        }
    }
}

/** Makes a row one button for its hour, read out with the full name and the time, after [about] where the row tells more; the current hour is outlined. */
@Composable
internal fun Modifier.hourButton(ctx: HomeContext, key: String, outline: Color = MaterialTheme.colorScheme.primary, shape: Shape = MaterialTheme.shapes.small, about: String? = null): Modifier {
    val now = key == ctx.current
    val name = (if (about == null) "" else "$about, ") + prayerTitle(key) + " " + ctx.time(key)
    val nowText = stringResource(R.string.ui_now)
    return clip(shape)
        .then(if (now) Modifier.border(tuneDp("now.borderWidth", 2.dp), outline, shape) else Modifier)
        .clickable(role = Role.Button) { ctx.open(key) }
        .clearAndSetSemantics {
            contentDescription = name
            role = Role.Button
            if (now) stateDescription = nowText
            onClick { ctx.open(key); true }
        }
}

/** One hour in both languages: its Arabic (or English) name at the start and its Coptic name at the end; the current one is outlined. */
@Composable
private fun CopticHourRow(ctx: HomeContext, key: String, compact: Boolean, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val weight = if (key == ctx.current) FontWeight.Bold else null
    Row(
        modifier.hourButton(ctx, key).padding(horizontal = LayoutSpacing.Text),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
    ) {
        if (compact) {
            WholeWordsText(shortPrayerTitle(key), LocalContentColor.current, MaterialTheme.typography.labelMedium.copy(fontWeight = weight), Modifier.weight(0.85f))
            WholeWordsText(copticHourName(key), accent, MaterialTheme.typography.labelMedium, Modifier.weight(1.15f))
        } else {
            val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
            Box(Modifier.size(tuneDp("thumb.size", 28.dp)).clip(CircleShape)) { HourPane(key, zoom, Modifier.fillMaxSize()) }
            Text(prayerTitle(key), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
            Text(copticHourName(key), color = accent, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun CopticArabicHome(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val zoom = tuneCount("image.zoomPercent", 116, 100..150) / 100f
    val density = LocalDensity.current
    val today = @Composable {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)) {
            CopticStripe(Modifier.fillMaxWidth().height(tuneDp("stripe.height", 10.dp)))
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
        }
    }
    val currentCard = @Composable { low: Boolean, picture: Dp ->
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        ) {
            val coptic = copticHourName(ctx.current)
            val nameStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            if (low) {
                // No room for the picture: the name takes the whole width, and the rest one line below it.
                Text(prayerTitle(ctx.current), color = accent, style = nameStyle)
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    PrayNowButton(ctx)
                    Text(ctx.time(ctx.current), style = MaterialTheme.typography.labelLarge)
                    if (coptic.isNotEmpty()) WholeWordsText(coptic, accent, MaterialTheme.typography.titleSmall, Modifier.weight(1f))
                }
            } else {
                // Arabic at one side, Coptic at the other, the picture between them.
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(prayerTitle(ctx.current), color = accent, style = nameStyle)
                        Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                    }
                    Box(Modifier.size(picture).clip(MaterialTheme.shapes.medium)) { HourPane(ctx.current, zoom, Modifier.fillMaxSize()) }
                    Column(Modifier.weight(1f)) {
                        if (coptic.isNotEmpty()) WholeWordsText(coptic, accent, nameStyle, align = TextAlign.End)
                        // "Christ our God"
                        Text("Ⲡⲓⲭⲣⲓⲥⲧⲟⲥ ⲡⲉⲛⲛⲟⲩϯ", Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    PrayNowButton(ctx)
                    Text(hourVerse(ctx.current), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    val hours = @Composable { compact: Boolean, place: Modifier ->
        BoxWithConstraints(
            place.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text),
        ) {
            val rows = ctx.keys.chunked(if (compact) 2 else 1)
            // The text grows with the text size only as far as two lines fit in a row (one line in the full list).
            val lines = maxHeight / rows.size.coerceAtLeast(1) / if (compact) 34.dp else 22.dp
            val textScale = density.fontScale.coerceAtMost(lines.coerceIn(0.8f, 1.5f))
            CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    rows.forEach { row ->
                        // With few hours the rows don't stretch into tall boxes.
                        Row(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 56.dp), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                            // A lone last hour stands in the middle.
                            val lone = compact && row.size == 1
                            if (lone) Spacer(Modifier.weight(0.5f))
                            row.forEach { CopticHourRow(ctx, it, compact, Modifier.weight(1f).fillMaxHeight()) }
                            if (lone) Spacer(Modifier.weight(0.5f))
                        }
                    }
                }
            }
        }
    }
    if (LocalWideHome.current) {
        WideHome(
            modifier,
            text = {
                today()
                currentCard(false, tuneDp("wide.currentImageSize", 88.dp))
            },
            picture = { hours(false, Modifier.fillMaxWidth().weight(1f)) },
        )
        return
    }
    // Nothing scrolls: the ten hours share the height left by the date and the current hour.
    BoxWithConstraints(modifier.fillMaxSize()) {
        // On a short or narrow screen, or with large text, the hours stand in two columns with their short names.
        val scale = density.fontScale.coerceAtLeast(1f)
        val compact = maxHeight < tuneDp("short.height", 620.dp) * scale || maxWidth < tuneDp("list.minWidth", 380.dp) * scale
        val low = maxHeight < tuneDp("low.height", 500.dp) * scale
        // The lower the page, the less large text may grow, or the cards above would leave the hours no room.
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 360.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                today()
                currentCard(low, tuneDp("current.imageSize", 72.dp))
                hours(compact, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

/** The current hour's dome between the hours before and after it, each under its cross. */
@Composable
private fun MonasteryDomes(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val nowText = stringResource(R.string.ui_now)
    val crossRoom = with(LocalDensity.current) { 28.sp.toDp() }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // With few hours shown, fewer domes, so no hour appears twice.
        val beside = ((ctx.keys.size - 1) / 2).coerceIn(0, 2)
        val mainWidth = minOf((maxWidth - LayoutSpacing.Text * (beside * 2)) * 2f / (2f + beside * 2), 200.dp)
        // Domes keep a shape wide enough for the arms of a cross.
        val mainHeight = minOf(maxHeight - crossRoom, mainWidth * 1.4f)
        val sideWidth = mainWidth / 2
        val sideHeight = minOf(sideWidth / 0.7f, mainHeight * 0.75f)
        // The sun stands above the side domes, where there is sky enough for it.
        val sun = 64.dp
        if (maxHeight - sideHeight - crossRoom >= sun) {
            Box(Modifier.padding(start = LayoutSpacing.Section).size(sun).background(Brush.radialGradient(listOf(Color(0xFFFFD27A), Color(0x00FFD27A))), CircleShape))
        }
        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Bottom,
        ) {
            (-beside..beside).forEach { offset ->
                val key = ctx.schedule.keyFromCurrent(offset)
                val main = offset == 0
                val name = prayerTitle(key) + " " + ctx.time(key)
                Column(Modifier.width(if (main) mainWidth else sideWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("✠", Modifier.clearAndSetSemantics {}, color = accent, fontSize = if (main) 22.sp else 16.sp, lineHeight = if (main) 28.sp else 20.sp)
                    HourPane(
                        key,
                        zoom,
                        Modifier.fillMaxWidth().height(if (main) mainHeight else sideHeight)
                            .border(if (main) tuneDp("dome.borderWidth", 3.dp) else 1.dp, accent, ArchShape)
                            .clip(ArchShape)
                            .semantics {
                                contentDescription = name
                                if (main) stateDescription = nowText
                            }
                            .clickable(role = Role.Button) { ctx.open(key) },
                    )
                }
            }
        }
    }
}

/** An hour as a card of its own, its name and time close together, so no time seems to belong to the hour beside it. */
@Composable
private fun HourPill(ctx: HomeContext, key: String, modifier: Modifier) {
    val current = key == ctx.current
    val weight = if (current) FontWeight.Bold else null
    val card = MaterialTheme.shapes.medium
    Row(
        modifier.hourCard(current, card).hourButton(ctx, key, shape = card).currentHourOutline(current, card).padding(horizontal = LayoutSpacing.Text),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(shortPrayerTitle(key), style = MaterialTheme.typography.labelLarge, fontWeight = weight)
        Text(ctx.time(key), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = weight)
    }
}

/** On a phone on its side: [hours] five in a row, under the rest of the page. */
@Composable
private fun WideHourRows(ctx: HomeContext, hours: List<String>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
        hours.chunked(5).forEach { row ->
            // A row of fewer hours stands in the middle, its hours as wide as the others.
            val side = (5 - row.size) / 2f
            Row(Modifier.fillMaxWidth().height(tuneDp("wide.rowHeight", 38.dp)), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                if (side > 0f) Spacer(Modifier.weight(side))
                row.forEach { key -> HourPill(ctx, key, Modifier.weight(1f).fillMaxHeight()) }
                if (side > 0f) Spacer(Modifier.weight(side))
            }
        }
    }
}

@Composable
private fun MonasteryDomesHome(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val now = @Composable { smallDome: Boolean ->
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                Text(prayerTitle(ctx.current), color = accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                }
            }
            if (smallDome) {
                HourPane(
                    ctx.current,
                    tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                    Modifier.size(56.dp, 76.dp).border(2.dp, accent, ArchShape).clip(ArchShape),
                )
            }
        }
    }
    if (LocalWideHome.current) {
        // The domes stand beside the words, and all the hours in two rows under both.
        WideHome(
            modifier,
            textShare = 0.42f,
            text = {
                today()
                now(false)
            },
            picture = { MonasteryDomes(ctx, Modifier.weight(1f)) },
            below = { WideHourRows(ctx, ctx.keys) },
        )
        return
    }
    // Nothing scrolls: the domes take the height the cards leave.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val scale = density.fontScale.coerceAtLeast(1f)
        // On a short screen, or with large text, there is no room for the domes: the current hour keeps a small one in its card.
        val domes = maxHeight >= tuneDp("cards.height", 450.dp) * scale + tuneDp("domes.minHeight", 150.dp)
        val smallDome = !domes && maxHeight >= tuneDp("smallDome.minPage", 440.dp) * scale
        // The lower the page, the less large text may grow, or the cards above would leave the hours no room.
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 360.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                today()
                if (domes) MonasteryDomes(ctx, Modifier.weight(1f))
                now(smallDome)
                // All the hours in two columns, with their short names.
                val rows = ctx.keys.chunked(2)
                val rowHeight = tuneDp("row.height", 36.dp) * scale
                BoxWithConstraints(
                    Modifier.fillMaxWidth()
                        .then(if (domes) Modifier.height((rowHeight + LayoutSpacing.Text) * rows.size - LayoutSpacing.Text) else Modifier.weight(1f)),
                ) {
                    // The text grows with the text size only as far as a name and its time fit in one line of a card.
                    val columnRoom = (maxWidth - LayoutSpacing.Item) / 2 - LayoutSpacing.Text * 2
                    val fits = minOf(columnRoom / 118.dp, (maxHeight / rows.size.coerceAtLeast(1) - LayoutSpacing.Text) / 24.dp)
                    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(fits.coerceIn(0.8f, 1.5f)))) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically)) {
                            rows.forEach { row ->
                                Row(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 56.dp), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                                    // A lone last hour stands in the middle.
                                    if (row.size == 1) Spacer(Modifier.weight(0.5f))
                                    row.forEach { key -> HourPill(ctx, key, Modifier.weight(1f).fillMaxHeight()) }
                                    if (row.size == 1) Spacer(Modifier.weight(0.5f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A hanging censer: a ring, three chains, the bowl and its foot. */
@Composable
private fun Censer(modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val line = Stroke(1.5.dp.toPx())
        drawCircle(accent, radius = h * 0.06f, center = Offset(w / 2, h * 0.07f), style = line)
        listOf(0.14f, 0.5f, 0.86f).forEach { x -> drawLine(accent, Offset(w / 2, h * 0.13f), Offset(w * x, h * 0.56f), line.width) }
        val bowl = Path().apply {
            moveTo(w * 0.08f, h * 0.56f)
            lineTo(w * 0.92f, h * 0.56f)
            cubicTo(w * 0.9f, h * 0.82f, w * 0.7f, h * 0.88f, w * 0.5f, h * 0.88f)
            cubicTo(w * 0.3f, h * 0.88f, w * 0.1f, h * 0.82f, w * 0.08f, h * 0.56f)
            close()
        }
        drawPath(bowl, accent)
        drawRect(accent, Offset(w * 0.34f, h * 0.92f), Size(w * 0.32f, h * 0.08f))
    }
}

/** An hour on its own small panel: those before and after the current one, and in landscape the current one too, outlined. */
@Composable
private fun IncenseHour(ctx: HomeContext, key: String, prayed: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(50)
    val prayedText = stringResource(R.string.ui_prayed)
    val nowText = stringResource(R.string.ui_now)
    val current = key == ctx.current
    val label = ctx.time(key) + " · " + prayerTitle(key)
    Text(
        (if (prayed) "✓ " else "") + ctx.time(key) + " · " + shortPrayerTitle(key),
        modifier.clip(shape).background(MaterialTheme.colorScheme.solidSurface)
            .then(if (current) Modifier.currentHourOutline(true, shape) else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape))
            .clickable(role = Role.Button) { ctx.open(key) }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                val states = listOfNotNull(nowText.takeIf { current }, prayedText.takeIf { prayed })
                if (states.isNotEmpty()) stateDescription = states.joinToString()
                onClick { ctx.open(key); true }
            }
            .padding(LayoutSpacing.Text),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (current) FontWeight.Bold else null,
        textAlign = TextAlign.Center,
    )
}

/** The current hour's card: its words beside its picture, or under it when the text is large. [outlined] marks it among other hours. */
@Composable
private fun NowCard(ctx: HomeContext, outlined: Boolean, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = MaterialTheme.shapes.large
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val name = @Composable { align: TextAlign ->
        Text(prayerTitle(ctx.current), color = accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = align)
    }
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surface)
            .then(if (outlined) Modifier.border(tuneDp("now.borderWidth", 3.dp), accent, shape) else Modifier).padding(LayoutSpacing.Item),
    ) {
        val room = maxHeight
        val half = (maxWidth - LayoutSpacing.Item) / 2
        // The words need their full height beside the picture.
        if (scale <= 1.3f && room >= (if (scale > 1.05f) 140.dp else 124.dp) * scale) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    name(TextAlign.Start)
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                    PrayNowButton(ctx)
                }
                // Near a square: wider would cut the foot of the cross, higher its arms.
                val wide = LocalWideHome.current
                val high = if (wide) minOf(room, tuneDp("wide.imageSize", 178.dp)) else minOf(room, tuneDp("image.maxHeight", 220.dp), half * 1.4f)
                HourPane(ctx.current, zoom, Modifier.size(if (wide) high else minOf(half, high * 0.95f), high).clip(RoundedCornerShape(WholePictureCorner)))
            }
        } else if (room < 78.dp * scale) {
            // On the smallest phones the button stands beside the words, not under them.
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(prayerTitle(ctx.current), color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    // The name comes first where it leaves no line for the time.
                    if (room >= 60.dp * scale) Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelMedium)
                }
                PrayNowButton(ctx)
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                if (room >= 84.dp * scale + 44.dp) WholeHourPicture(ctx.current, zoom, Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.medium))
                name(TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CenserHome(ctx: HomeContext, modifier: Modifier) {
    val prayed = rememberHistory(ctx.preview).prayedOn(dayKey())
    val density = LocalDensity.current
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val incense = @Composable { place: Modifier ->
        Censer(place.size(tuneDp("censer.width", 64.dp), tuneDp("censer.height", 56.dp)))
        Text(
            stringResource(R.string.ui_incense_verse),
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
    if (LocalWideHome.current) {
        // The censer hangs under the date, the current hour's card beside them, and all the hours in two rows under both.
        WideHome(
            modifier,
            text = {
                today()
                incense(Modifier.align(Alignment.CenterHorizontally))
            },
            picture = { NowCard(ctx, outlined = true, Modifier.weight(1f)) },
            below = {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    ctx.schedule.timeline.chunked(5).forEach { row ->
                        // A row of fewer hours stands in the middle, its hours as wide as the others.
                        val side = (5 - row.size) / 2f
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                            if (side > 0f) Spacer(Modifier.weight(side))
                            row.forEach { IncenseHour(ctx, it, it in prayed, Modifier.weight(1f)) }
                            if (side > 0f) Spacer(Modifier.weight(side))
                        }
                    }
                }
            },
        )
        return
    }
    // Nothing scrolls: the hours share the height left between the date and the censer.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val censer = maxHeight >= tuneDp("censer.minPage", 640.dp) * density.fontScale.coerceAtLeast(1f)
        // The lower the page, the less large text may grow.
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                today()
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    // All the other hours, two in a row: the earlier ones above the current hour, the later ones below it.
                    // By time, as the hours' times can be changed in the settings.
                    val before = ctx.schedule.timeline.takeWhile { it != ctx.current }.chunked(2)
                    val after = ctx.schedule.timeline.dropWhile { it != ctx.current }.drop(1).chunked(2)
                    // The longest short name and its time stay in one line, and the current hour keeps its room.
                    val hourHeight = tuneDp("hour.height", 34.dp)
                    val left = (maxHeight - tuneDp("now.minHeight", 112.dp) * pageScale.coerceAtLeast(1f)) / (before.size + after.size).coerceAtLeast(1)
                    val fits = minOf(((maxWidth - LayoutSpacing.Text) / 2 - LayoutSpacing.Text * 2) / 146.dp, (left - LayoutSpacing.Text) / hourHeight)
                    val hourScale = pageScale.coerceAtMost(fits.coerceIn(0.8f, 1.5f))
                    val hours = @Composable { rows: List<List<String>> ->
                        CompositionLocalProvider(LocalDensity provides Density(density.density, hourScale)) {
                            rows.forEach { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally)) {
                                    // One left over stands in the middle, as wide as the others.
                                    row.forEach { IncenseHour(ctx, it, it in prayed, if (row.size == 1) Modifier.fillMaxWidth(0.49f) else Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        hours(before)
                        NowCard(ctx, outlined = true, Modifier.weight(1f))
                        hours(after)
                    }
                }
                if (censer) incense(Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

/** An hour's picture in a woven ring: red threads around a gold one. */
@Composable
private fun WovenMedallion(key: String, modifier: Modifier) {
    val zoom = tuneCount("image.zoomPercent", 110, 100..150) / 100f
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val d = size.minDimension
            val wide = d * 0.055f
            val threads = 48
            val thread = Math.PI.toFloat() * (d - wide) / threads
            drawCircle(Color(0xFFB0302A), radius = (d - wide) / 2, style = Stroke(wide, pathEffect = PathEffect.dashPathEffect(floatArrayOf(thread * 0.62f, thread * 0.38f))))
            drawCircle(Color(0xFFD9A93E), radius = d * 0.425f, style = Stroke(d * 0.018f))
        }
        HourPane(key, zoom, Modifier.fillMaxSize(0.82f).clip(CircleShape))
    }
}

/** All the hours as small medallions, five in a row, with their short names and times; the current one is outlined. */
@Composable
private fun TextileHours(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.Text),
    ) {
        val rows = ctx.keys.chunked(5)
        val hourScale = density.fontScale.coerceAtMost(1.3f)
        // A name may take two lines, its time one; the picture gets the rest, and goes where that is too little.
        val picture = (maxHeight / rows.size.coerceAtLeast(1) - 50.dp * hourScale.coerceAtLeast(1f) - LayoutSpacing.Text).coerceAtMost(tuneDp("hour.imageSize", 56.dp))
        CompositionLocalProvider(LocalDensity provides Density(density.density, hourScale)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        row.forEach { key ->
                            val style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                            Column(
                                // Few hours keep the width of a fifth of the row.
                                Modifier.fillMaxWidth(1f / (5 - row.indexOf(key))).hourButton(ctx, key).padding(horizontal = 4.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                if (picture >= 24.dp) TextileThumb(key, picture)
                                WholeWordsText(shortPrayerTitle(key), LocalContentColor.current, style)
                                Text(ctx.time(key), style = style)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** On a phone on its side: all the hours in one row, each a card of its own with its medallion, short name and time. */
@Composable
private fun WideTextileHours(ctx: HomeContext) {
    val shape = MaterialTheme.shapes.medium
    // With few hours the cards keep the width of a tenth of the row, in the middle of it.
    val side = (10 - ctx.keys.size).coerceAtLeast(0) / 2f
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
        if (side > 0f) Spacer(Modifier.weight(side))
        ctx.keys.forEach { key ->
            val current = key == ctx.current
            val weight = if (current) FontWeight.Bold else null
            Column(
                Modifier.weight(1f).hourCard(current, shape).hourButton(ctx, key, shape = shape).currentHourOutline(current, shape).padding(vertical = LayoutSpacing.Text),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TextileThumb(key, tuneDp("wide.hourImageSize", 48.dp))
                // A name that is made smaller to fit keeps its line's height, so all the cards are equally tall.
                Box(Modifier.heightIn(min = 22.dp), contentAlignment = Alignment.Center) {
                    FittedText(shortPrayerTitle(key), MaterialTheme.typography.labelMedium, Modifier.padding(horizontal = 5.dp), fontWeight = weight)
                }
                Text(ctx.time(key), style = MaterialTheme.typography.labelMedium, fontWeight = weight)
            }
        }
        if (side > 0f) Spacer(Modifier.weight(side))
    }
}

/** An hour's small medallion: a blue ring around a gold one. */
@Composable
private fun TextileThumb(key: String, size: Dp) {
    HourPane(
        key,
        tuneCount("image.zoomPercent", 110, 100..150) / 100f,
        Modifier.size(size).border(3.dp, Color(0xFF2F5D8A), CircleShape).padding(3.dp).border(1.5.dp, Color(0xFFD9A93E), CircleShape).clip(CircleShape),
    )
}

@Composable
private fun CopticTextileHome(ctx: HomeContext, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current
    val stripe = tuneDp("stripe.width", 14.dp)
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    // [big]: the current hour has its big medallion outside this card. [small]: it has a small one in it.
    val now = @Composable { big: Boolean, small: Boolean ->
        Row(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                horizontalAlignment = if (big) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                Text(prayerTitle(ctx.current), color = accent, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    PrayNowButton(ctx)
                    Text(if (big) hourTimeLabel(ctx, ctx.current) else ctx.time(ctx.current), style = MaterialTheme.typography.labelLarge)
                }
            }
            if (small) WovenMedallion(ctx.current, Modifier.size(tuneDp("small.imageSize", 76.dp)))
        }
    }
    if (LocalWideHome.current) {
        Box(modifier.fillMaxSize()) {
            CopticStripe(Modifier.align(Alignment.CenterStart).width(stripe).fillMaxHeight(), vertical = true)
            CopticStripe(Modifier.align(Alignment.CenterEnd).width(stripe).fillMaxHeight(), vertical = true)
            WideHome(
                Modifier,
                padding = PaddingValues(horizontal = stripe + LayoutSpacing.Item, vertical = LayoutSpacing.Item),
                text = {
                    today()
                    now(true, false)
                },
                picture = { WovenMedallion(ctx.current, Modifier.weight(1f).align(Alignment.CenterHorizontally)) },
                below = { WideTextileHours(ctx) },
            )
        }
        return
    }
    // Nothing scrolls: the big medallion takes the height the cards leave.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val scale = density.fontScale.coerceAtLeast(1f)
        // On a short page, or with large text, the current hour has a small medallion in its card instead.
        val big = maxHeight >= tuneDp("cards.height", 456.dp) * scale + tuneDp("medallion.minSize", 140.dp)
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val small = !big && pageScale <= 1.3f && maxWidth >= 190.dp + 140.dp * pageScale && maxHeight >= tuneDp("small.minPage", 440.dp) * pageScale
        CopticStripe(Modifier.align(Alignment.CenterStart).width(stripe).fillMaxHeight(), vertical = true)
        CopticStripe(Modifier.align(Alignment.CenterEnd).width(stripe).fillMaxHeight(), vertical = true)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = stripe + LayoutSpacing.Item, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                today()
                if (big) WovenMedallion(ctx.current, Modifier.weight(1f))
                now(big, small)
                TextileHours(ctx, if (big) Modifier.height(tuneDp("hours.rowHeight", 112.dp) * scale * ((ctx.keys.size + 4) / 5)) else Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun tuneText(day: ChurchDay): String = stringResource(
    when (day.season) {
        ChurchSeason.KIAHK -> R.string.ui_tune_kiahk
        ChurchSeason.GREAT_LENT, ChurchSeason.JONAH_FAST -> R.string.ui_tune_fasting
        ChurchSeason.HOLY_WEEK -> R.string.ui_tune_passion
        ChurchSeason.HOLY_FIFTY, ChurchSeason.RESURRECTION, ChurchSeason.NATIVITY, ChurchSeason.THEOPHANY -> R.string.ui_tune_joyful
        else -> R.string.ui_tune_annual
    },
)

/** The day's leaf: the big Coptic day beside the full date, the commemoration and what the day carries, with the gatherings under it. */
@Composable
private fun SynaxariumLeaf(ctx: HomeContext, prayed: Int, short: Boolean) {
    val day = rememberChurchDay()
    val ink = MaterialTheme.colorScheme.solidSurface
    val occasion = listOfNotNull(feastText(day), seasonText(day)).distinct().ifEmpty { listOf(stringResource(R.string.ui_ordinary_day)) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)) {
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.onSurface).padding(horizontal = LayoutSpacing.CardPadding, vertical = if (short) LayoutSpacing.Text else LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        ) {
            // The whole width, or the date gets too small on a narrow phone.
            TodayDateLine(MaterialTheme.typography.titleSmall, ink)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        String.format(currentLocale(), "%d", day.coptic.day),
                        color = ink,
                        style = if (short) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (!short) Text(stringArrayResource(R.array.coptic_months)[day.coptic.month - 1], color = ink, style = MaterialTheme.typography.labelLarge)
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(ink.copy(alpha = 0.4f)))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    val words = occasion.joinToString(" · ")
                    Text(
                        "✠ $words",
                        Modifier.clearAndSetSemantics { contentDescription = words },
                        color = ink,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (!short && day.daysToNativity in 1..43) {
                        Text(pluralStringResource(R.plurals.ui_days_to_nativity, day.daysToNativity, day.daysToNativity), color = ink, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!short) {
                Text(
                    stringResource(R.string.ui_tune) + ": " + tuneText(day) + "  ·  " + stringResource(R.string.ui_prayed_today_short) + ": " + stringResource(R.string.ui_count_of, prayed, ctx.keys.size),
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
}

/** The current hour's card, with all the hours in two columns under it; the hours keep their rows and the card takes the height left. */
@Composable
private fun NowAndHours(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // By time, as the hours' times can be changed in the settings.
        val rows = ctx.schedule.timeline.chunked(2)
        val large = density.fontScale.coerceAtLeast(1f)
        val left = maxHeight - LayoutSpacing.Item - LayoutSpacing.Text * (rows.size - 1).coerceAtLeast(0) - tuneDp("now.minHeight", 124.dp) * large
        val rowHeight = (left / rows.size.coerceAtLeast(1)).coerceIn(20.dp, tuneDp("row.height", 36.dp) * large)
        // A short name and its time stay in one line.
        val column = (maxWidth - LayoutSpacing.Item) / 2 - LayoutSpacing.Text * 2
        val hourScale = density.fontScale.coerceAtMost(minOf(column / 128.dp, rowHeight / 24.dp).coerceIn(0.8f, 1.5f))
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            NowCard(ctx, outlined = false, Modifier.weight(1f))
            CompositionLocalProvider(LocalDensity provides Density(density.density, hourScale)) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    rows.forEach { row ->
                        Row(Modifier.fillMaxWidth().height(rowHeight), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                            // A lone last hour stands in the middle.
                            if (row.size == 1) Spacer(Modifier.weight(0.5f))
                            row.forEach { key -> HourPill(ctx, key, Modifier.weight(1f).fillMaxHeight()) }
                            if (row.size == 1) Spacer(Modifier.weight(0.5f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SynaxariumHome(ctx: HomeContext, modifier: Modifier) {
    val history = rememberHistory(ctx.preview)
    val prayed = ctx.keys.count { it in history.prayedOn(dayKey()) }
    val density = LocalDensity.current
    if (LocalWideHome.current) {
        // The day's leaf beside the current hour's card, and all the hours in two rows under both.
        WideHome(
            modifier,
            text = { SynaxariumLeaf(ctx, prayed, short = false) },
            picture = { NowCard(ctx, outlined = false, Modifier.weight(1f)) },
            below = { WideHourRows(ctx, ctx.schedule.timeline) },
        )
        return
    }
    // Nothing scrolls: the hours keep their rows and the current hour takes the height left.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val short = maxHeight < tuneDp("short.height", 580.dp) * density.fontScale.coerceAtLeast(1f)
        // The lower the page, the less large text may grow.
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                SynaxariumLeaf(ctx, prayed, short)
                NowAndHours(ctx, Modifier.weight(1f))
            }
        }
    }
}

private val DomeBlue = Color(0xFF1E3A6E)
private val DomeGold = Color(0xFFD9A93E)
private val DomeInk = Color(0xFFFFF8E7)

/** The current hour's sector. */
private val DomeNow = Color(0xFF8A1F2D)

/** The painted dome: the current hour in the middle and all the hours around it, clockwise from the top. It keeps its own blue and gold in both looks. */
@Composable
private fun Dome(ctx: HomeContext, size: Dp) {
    val density = LocalDensity.current
    val zoom = tuneCount("image.zoomPercent", 110, 100..150) / 100f
    val outline = tuneDp("now.borderWidth", 2.dp)
    val hours = ctx.schedule.timeline
    // Read out clockwise, by time.
    Box(Modifier.size(size).semantics { isTraversalGroup = true }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2
            drawCircle(DomeBlue, r)
            drawCircle(DomeGold, r - 3.dp.toPx(), style = Stroke(6.dp.toPx()))
            drawCircle(Brush.radialGradient(listOf(DomeGold.copy(alpha = 0.6f), Color.Transparent), center, r * 0.46f), r * 0.46f)
            // The ribs between the hours show at the middle and at the rim, clear of the names.
            if (hours.size > 1) hours.indices.forEach { i ->
                val a = Math.toRadians(-90.0 + (i + 0.5) * 360.0 / hours.size)
                val ray = Offset(cos(a).toFloat(), sin(a).toFloat()) * r
                drawLine(DomeGold, center + ray * 0.38f, center + ray * 0.48f, 2.dp.toPx())
                drawLine(DomeGold, center + ray * 0.88f, center + ray, 2.dp.toPx())
            }
            // The current hour is marked by its own sector, in another colour and outlined; a lone hour has the whole ring.
            val now = hours.indexOf(ctx.current)
            if (now >= 0 && hours.size == 1) {
                drawCircle(DomeNow, r * 0.685f, style = Stroke(r * 0.51f))
                drawCircle(DomeInk, r * 0.94f, style = Stroke(outline.toPx()))
                drawCircle(DomeInk, r * 0.43f, style = Stroke(outline.toPx()))
            } else if (now >= 0) {
                val sweep = 360f / hours.size - 2f
                val start = -90f + now * 360f / hours.size - sweep / 2
                val sector = Path().apply {
                    arcTo(Rect(center, r * 0.94f), start, sweep, true)
                    arcTo(Rect(center, r * 0.43f), start + sweep, -sweep, false)
                    close()
                }
                drawPath(sector, DomeNow)
                drawPath(sector, DomeInk, style = Stroke(outline.toPx(), join = StrokeJoin.Round))
            }
        }
        HourPane(ctx.current, zoom, Modifier.size(size * 0.38f).clip(CircleShape).border(4.dp, DomeGold, CircleShape))
        // The names grow only as far as the ring has room, and with the dome itself on a tablet.
        val textScale = density.fontScale.coerceAtMost((size / 330.dp).coerceIn(1f, 1.3f)) * (size / 380.dp).coerceIn(1f, 2f)
        val wide = size * 0.175f
        val high = size * 0.2f
        val ring = size * 0.36f
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale), LocalContentColor provides DomeInk) {
            hours.forEachIndexed { i, key ->
                val a = Math.toRadians(-90.0 + i * 360.0 / hours.size)
                val style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                Column(
                    Modifier.absoluteOffset(ring * cos(a).toFloat(), ring * sin(a).toFloat()).size(wide, high)
                        .semantics { traversalIndex = i.toFloat() }.hourButton(ctx, key, Color.Transparent).padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.weight(1f).aspectRatio(1f, matchHeightConstraintsFirst = true)) {
                        HourPane(key, zoom, Modifier.fillMaxSize().clip(CircleShape).border(2.dp, DomeGold, CircleShape))
                    }
                    // In one line, whatever its length.
                    WholeWordsText(shortPrayerTitle(key).replace(' ', '\u00A0'), DomeInk, style)
                    Text(ctx.time(key), style = style)
                }
            }
        }
    }
}

@Composable
private fun ChurchDomeHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val today = @Composable {
        ReadablePanel {
            TodayDateLine()
            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        }
    }
    val now = @Composable {
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        ) {
            Text(prayerTitle(ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                PrayNowButton(ctx)
                Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    if (LocalWideHome.current) {
        // The dome takes the whole height of the page, the words stand beside it.
        WideHome(
            modifier,
            text = {
                today()
                now()
            },
            picture = { BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Dome(ctx, minOf(maxWidth, maxHeight)) } },
        )
        return
    }
    // Nothing scrolls: the dome takes the height the two cards leave.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val scale = density.fontScale.coerceAtLeast(1f)
        // Where the names around the dome would be too small to read, the hours stand in a list instead.
        val least = tuneDp("dome.minSize", 300.dp)
        val dome = scale <= 1.3f && maxWidth - LayoutSpacing.Screen * 2 >= least && maxHeight - tuneDp("cards.height", 260.dp) * scale >= least
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                today()
                if (dome) {
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Dome(ctx, minOf(maxWidth, maxHeight)) }
                    now()
                } else {
                    NowAndHours(ctx, Modifier.weight(1f))
                }
            }
        }
    }
}
