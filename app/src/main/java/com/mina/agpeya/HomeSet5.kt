package com.mina.agpeya

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mina.agpeya.data.AppLayoutStyle

private val BookRed = Color(0xFF7A1F1A)
private val BookGold = Color(0xFFE2B55C)
private val CurtainRed = Color(0xFF8E1B17)

@Composable
internal fun Set5Home(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    when (layout) {
        AppLayoutStyle.AGPEYA_BOOK -> AgpeyaBookHome(ctx, modifier)
        AppLayoutStyle.CAVE_CHURCH -> CaveChurchHome(ctx, modifier)
        AppLayoutStyle.BELL_TOWER -> BellTowerHome(ctx, modifier)
        AppLayoutStyle.COPTIC_NUMERALS -> CopticNumeralsHome(ctx, modifier)
        AppLayoutStyle.PALM_BRANCH -> PalmBranchHome(ctx, modifier)
        AppLayoutStyle.HANGING_CHURCH -> HangingChurchHome(ctx, modifier)
        AppLayoutStyle.HOLY_FAMILY -> HolyFamilyHome(ctx, modifier)
        else -> SanctuaryCurtainHome(ctx, modifier)
    }
}

/** A Coptic cross: four arms ending in three balls each. */
@Composable
internal fun CopticCrossMark(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val c = center
        val arm = size.minDimension * 0.36f
        val bar = size.minDimension * 0.12f
        val ball = bar * 0.55f
        // The arms reach into the balls, or a slit shows between them.
        val reach = arm + ball
        drawRect(color, Offset(c.x - bar / 2, c.y - reach), Size(bar, reach * 2))
        drawRect(color, Offset(c.x - reach, c.y - bar / 2), Size(reach * 2, bar))
        listOf(Offset(0f, -1f), Offset(0f, 1f), Offset(-1f, 0f), Offset(1f, 0f)).forEach { d ->
            val end = c + Offset(d.x * arm, d.y * arm)
            drawCircle(color, ball, end + Offset(d.x * ball, d.y * ball))
            drawCircle(color, ball, end + Offset(d.y * ball * 1.4f, d.x * ball * 1.4f))
            drawCircle(color, ball, end - Offset(d.y * ball * 1.4f, d.x * ball * 1.4f))
        }
        drawCircle(color, bar * 0.9f, c)
    }
}

private val RibbonColors = listOf(BookGold, Color(0xFFB0302A), Color(0xFF2E6B4F), Color(0xFFF1E6CF), Color(0xFF2F5D8A))

/** A ribbon's end, cut like a swallow's tail. */
private object RibbonShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        // Never deeper than the space the words leave at the end.
        val cut = minOf(size.width * 0.16f, with(density) { 10.dp.toPx() })
        return Outline.Generic(
            Path().apply {
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(size.width / 2, size.height - cut)
                lineTo(0f, size.height)
                close()
            },
        )
    }
}

/** In one line, or in a [narrow] place in two, so that all the midnight services look alike. */
internal fun shortHourName(name: String, narrow: Boolean): String =
    (if (narrow) name.replaceFirst(' ', '\n') else name).replace(' ', '\u00A0')

/** The book's ribbons, one for each hour: five hang in front, and the later hours show below them on longer ones behind. On a phone on its side all hang in one row. */
@Composable
private fun BookRibbons(ctx: HomeContext) {
    val density = LocalDensity.current
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val rows = ctx.schedule.timeline.chunked(if (LocalWideHome.current) 10 else 5)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val large = textScale.coerceAtLeast(1f)
        val ribbon = (maxWidth - LayoutSpacing.Item * 2 - LayoutSpacing.Text * (rows.first().size - 1)) / rows.first().size
        // On a narrow ribbon the longest names take two lines rather than small letters.
        val narrow = ribbon < tuneDp("ribbon.minWidth", 62.dp) * large
        val part = (tuneDp("ribbon.height", 60.dp) + if (narrow) 14.dp else 0.dp) * large
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            // The longer ribbons first, so the shorter ones lie on them. A row of fewer hours hangs in the middle, its ribbons as wide as the others.
            rows.indices.reversed().forEach { line ->
                Row(Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Item), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterHorizontally)) {
                    rows[line].forEachIndexed { column, key ->
                        val paint = RibbonColors[(column + (column / 5 + line) * 2) % RibbonColors.size]
                        val ink = if (paint.luminance() > 0.4f) Color(0xFF2B2118) else Color.White
                        val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                        Box(Modifier.width(ribbon).height(part * (line + 1)).clip(RibbonShape).background(paint), contentAlignment = Alignment.BottomCenter) {
                            Column(
                                Modifier.fillMaxWidth().height(part).padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 12.dp)
                                    .hourButton(ctx, key, ink).padding(horizontal = if (key != ctx.current) 1.dp else if (LocalWideHome.current) LayoutSpacing.Text else 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), ink, style)
                                WholeWordsText(ctx.time(key), ink, style)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The current hour's picture, name, button and time on a dark ground that is the same in both looks.
 * Under an [arched] top the picture stays clear of the curve.
 * With less height the [heading], if there is one, goes first, then the picture, and at last the button stands beside the name.
 */
@Composable
private fun HourOnDark(ctx: HomeContext, modifier: Modifier, arched: Boolean = false, heading: (@Composable () -> Unit)? = null) {
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier) {
        val room = maxHeight
        val wide = maxWidth
        val name = @Composable { align: TextAlign ->
            Text(prayerTitle(ctx.current), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = align)
        }
        val open = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                PrayNowButton(ctx)
                Text(if (room >= 100.dp * scale) hourTimeLabel(ctx, ctx.current) else ctx.time(ctx.current), color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            val headed = heading != null && room >= tuneDp("title.minCover", 280.dp) * scale
            if (headed) heading?.invoke()
            if (room >= tuneDp("picture.minCover", 76.dp) + 100.dp * scale) {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(top = if (arched && !headed) LayoutSpacing.Text else 0.dp), contentAlignment = Alignment.Center) {
                    val high = minOf(maxHeight, if (arched) maxWidth * 0.6f else maxWidth)
                    val corner = RoundedCornerShape(WholePictureCorner)
                    HourPane(ctx.current, zoom, Modifier.size(high).clip(corner).border(2.dp, BookGold, corner))
                }
                name(TextAlign.Center)
                open()
            } else if (room < 78.dp * scale) {
                // On the lowest cover the button stands beside the words, and the name comes first where there is no line for the time.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(prayerTitle(ctx.current), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        if (room >= 60.dp * scale) Text(hourTimeLabel(ctx, ctx.current), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                    PrayNowButton(ctx)
                }
            } else {
                // On a lower cover the picture stands beside the words, or leaves them the room.
                val picture = minOf(room, wide * 0.36f)
                val beside = picture >= 64.dp && wide - picture >= 190.dp * scale
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        if (beside) Modifier.weight(1f) else Modifier,
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                        horizontalAlignment = if (beside) Alignment.Start else Alignment.CenterHorizontally,
                    ) {
                        name(if (beside) TextAlign.Start else TextAlign.Center)
                        open()
                    }
                    if (beside) {
                        val corner = RoundedCornerShape(WholePictureCorner)
                        HourPane(ctx.current, zoom, Modifier.size(picture).clip(corner).border(2.dp, BookGold, corner))
                    }
                }
            }
        }
    }
}

/** The book's cover with the current hour on it. It keeps its leather red and gold in both looks. */
@Composable
private fun BookCover(ctx: HomeContext, modifier: Modifier) {
    val cover = modifier.fillMaxWidth().clip(RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp, topStart = 6.dp, bottomStart = 6.dp)).background(BookRed)
        .padding(LayoutSpacing.Text).border(1.dp, BookGold, RoundedCornerShape(6.dp)).padding(LayoutSpacing.Item)
    val title = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
            CopticCrossMark(BookGold, Modifier.size(tuneDp("cross.size", 56.dp)))
            Text(stringResource(R.string.ui_agpeya), color = BookGold, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
    if (LocalWideHome.current) {
        // The book lies on its side: its title and the current hour's words beside the picture.
        Row(cover, horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                title()
                Text(prayerTitle(ctx.current), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                    PrayNowButton(ctx)
                    Text(hourTimeLabel(ctx, ctx.current), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                val corner = RoundedCornerShape(WholePictureCorner)
                HourPane(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(corner).border(2.dp, BookGold, corner))
            }
        }
    } else {
        HourOnDark(ctx, cover, heading = title)
    }
}

@Composable
private fun AgpeyaBookHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        // The date in one line above the book, and all its ribbons hanging under it in one row.
        Column(modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item)) {
            WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents)
            BookCover(ctx, Modifier.padding(top = LayoutSpacing.Item).weight(1f))
            BookRibbons(ctx)
        }
        return
    }
    val density = LocalDensity.current
    // Nothing scrolls: the cover takes the height left by the date and the ribbons.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                BookCover(ctx, Modifier.padding(top = LayoutSpacing.Item).weight(1f))
                BookRibbons(ctx)
            }
        }
    }
}

private val CaveDark = Color(0xFF3A2A1C)
private val CaveEdge = Color(0xFF8A6A4A)

/** The mouth of a cave: an arch cut unevenly into the rock. */
private val CaveShape = GenericShape { size, _ ->
    // A low cave gets a flat arch, or it would cut into the words.
    val arch = minOf(size.width, size.height) * if (size.height > size.width * 0.4f) 0.3f else 0.14f
    val corner = arch * 0.2f
    moveTo(0f, size.height - corner)
    lineTo(0f, arch * 1.1f)
    cubicTo(0f, arch * 0.45f, size.width * 0.14f, arch * 0.24f, size.width * 0.28f, arch * 0.12f)
    cubicTo(size.width * 0.4f, 0f, size.width * 0.55f, 0f, size.width * 0.68f, arch * 0.08f)
    cubicTo(size.width * 0.84f, arch * 0.18f, size.width, arch * 0.4f, size.width, arch)
    lineTo(size.width, size.height - corner)
    quadraticTo(size.width, size.height, size.width - corner, size.height)
    lineTo(corner, size.height)
    quadraticTo(0f, size.height, 0f, size.height - corner)
    close()
}

/** All the hours as small niches cut into the rock, five in a row, or all in one row on a phone on its side. */
@Composable
private fun CaveNiches(ctx: HomeContext, pictures: Boolean) {
    val density = LocalDensity.current
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val wide = LocalWideHome.current
    val rows = ctx.schedule.timeline.chunked(if (wide) 10 else 5)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = rows.first().size
        val niche = (maxWidth - LayoutSpacing.Text * (columns - 1)) / columns
        // In a narrow niche the longest names take two lines rather than small letters.
        val narrow = !wide && niche < tuneDp("niche.minWidth", 66.dp) * textScale.coerceAtLeast(1f)
        val picture = if (wide) tuneDp("wide.nichePicture", 44.dp) else if (pictures) tuneDp("niche.picture", 40.dp) else 0.dp
        val high = picture + LayoutSpacing.Text * 3 + 16.dp * textScale * (if (narrow) 3 else 2)
        val top = if (pictures) 24.dp else 14.dp
        val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = 6.dp, bottomEnd = 6.dp)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().height(high), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        // A row of fewer hours stands in the middle, as wide as the others.
                        val beside = (columns - row.size) / 2f
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                        row.forEach { key ->
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                            Column(
                                Modifier.weight(1f).fillMaxHeight().clip(shape).background(CaveDark).then(if (key == ctx.current) Modifier else Modifier.border(1.dp, CaveEdge, shape)).hourButton(ctx, key, BookGold, shape)
                                    .then(if (wide && key == ctx.current) Modifier.border(3.dp, BookGold, shape) else Modifier)
                                    .padding(horizontal = if (wide) LayoutSpacing.Text else 4.dp, vertical = LayoutSpacing.Text),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                // The pictures of a row stand at one height.
                                verticalArrangement = if (pictures) Arrangement.Top else Arrangement.Center,
                            ) {
                                if (pictures) HourPane(key, zoom, Modifier.padding(bottom = 2.dp).size(picture).clip(RoundedCornerShape(WholePictureCorner)))
                                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), Color.White, style)
                                WholeWordsText(ctx.time(key), Color.White, style)
                            }
                        }
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                    }
                }
            }
        }
    }
}

@Composable
private fun CaveChurchHome(ctx: HomeContext, modifier: Modifier) {
    val rock = lerp(MaterialTheme.colorScheme.solidSurface, CaveEdge, 0.35f)
    val density = LocalDensity.current
    val wall = Brush.verticalGradient(listOf(rock, MaterialTheme.colorScheme.solidSurface))
    if (LocalWideHome.current) {
        // The picture in the mouth of the cave, the words beside it, and all the niches in one row under both.
        WideHome(
            modifier.homeBackground(wall),
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                ReadablePanel {
                    Text(prayerTitle(ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                        PrayNowButton(ctx)
                        Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
            picture = {
                Column(
                    Modifier.fillMaxWidth().weight(1f).clip(CaveShape).background(CaveDark).border(3.dp, CaveEdge, CaveShape).padding(LayoutSpacing.Item),
                    verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val corner = RoundedCornerShape(WholePictureCorner)
                    HourPane(
                        ctx.current,
                        tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                        Modifier.weight(1f).aspectRatio(1f, matchHeightConstraintsFirst = true).clip(corner).border(2.dp, BookGold, corner),
                    )
                }
            },
            below = { CaveNiches(ctx, pictures = true) },
        )
        return
    }
    // Nothing scrolls: the cave takes the height left by the date and the niches.
    BoxWithConstraints(modifier.fillMaxSize().background(wall)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val pictures = maxHeight >= tuneDp("niche.minPage", 560.dp) * pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                HourOnDark(ctx, Modifier.fillMaxWidth().weight(1f).clip(CaveShape).background(CaveDark).border(3.dp, CaveEdge, CaveShape).padding(LayoutSpacing.Item), arched = true)
                CaveNiches(ctx, pictures)
            }
        }
    }
}

private val BellWindow = Color(0xFF2B2118)

/** One window of the tower: the hour's bell, its short name and time. The current hour's bell swings. */
@Composable
private fun Bell(ctx: HomeContext, key: String, bell: Dp, swing: State<Float>, modifier: Modifier) {
    val current = key == ctx.current
    // Without the bell a round top would cut into the name.
    val shape = if (bell > 0.dp) ArchShape else RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (current) FontWeight.Bold else null)
    Column(
        // The window is always dark, so its bell and words are always light.
        modifier.fillMaxHeight().clip(shape).background(BellWindow).then(if (current) Modifier else Modifier.border(1.dp, CaveEdge, shape))
            .hourButton(ctx, key, BookGold, shape).padding(horizontal = if (current) 5.dp else 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (bell > 0.dp) {
            Canvas(Modifier.size(bell * 0.9f, bell).graphicsLayer { rotationZ = if (current) swing.value else 0f }) {
                val path = Path().apply {
                    moveTo(size.width * 0.2f, size.height * 0.85f)
                    cubicTo(size.width * 0.2f, size.height * 0.1f, size.width * 0.8f, size.height * 0.1f, size.width * 0.8f, size.height * 0.85f)
                    lineTo(size.width, size.height * 0.9f)
                    lineTo(0f, size.height * 0.9f)
                    close()
                }
                drawPath(path, BookGold)
                drawCircle(BookGold, size.width * 0.08f, Offset(size.width / 2, size.height * 0.96f))
            }
        }
        WholeWordsText(shortHourName(shortPrayerTitle(key), narrow = false), Color.White, style)
        WholeWordsText(ctx.time(key), Color.White, style)
    }
}

private val BellCross = 32.dp
private val BellDome = 40.dp

@Composable
private fun TowerDome(high: Dp, fill: Color) {
    val round = RoundedCornerShape(topStartPercent = 100, topEndPercent = 100)
    Box(Modifier.fillMaxWidth(0.7f).height(high).clip(round).background(fill).border(2.dp, MaterialTheme.colorScheme.primary, round))
}

/** The tower of the current hour: a cross and a dome over its card. */
@Composable
private fun NowTower(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        // A low tower on a phone on its side: the words stand beside the picture.
        Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            CopticCrossMark(MaterialTheme.colorScheme.primary, Modifier.size(BellCross))
            TowerDome(BellDome, MaterialTheme.colorScheme.surface)
            Row(
                Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surface).border(2.dp, MaterialTheme.colorScheme.primary).padding(LayoutSpacing.Item),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(prayerTitle(ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                    PrayNowButton(ctx)
                }
                HourPane(
                    ctx.current,
                    tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                    Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(WholePictureCorner)),
                )
            }
        }
        return
    }
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier.fillMaxHeight()) {
        // The name, the time and the button come first on a low page.
        val crossed = maxHeight >= BellCross + 190.dp * scale
        val domed = maxHeight >= BellCross + BellDome + 190.dp * scale
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (crossed) CopticCrossMark(MaterialTheme.colorScheme.primary, Modifier.size(BellCross))
            if (domed) TowerDome(BellDome, MaterialTheme.colorScheme.surface)
            BellNowCard(ctx, Modifier.weight(1f), shape = RectangleShape, line = 2.dp)
        }
    }
}

/** Rows of stone, each laid half a stone further than the one above it. */
@Composable
private fun TowerStones(line: Color, modifier: Modifier) {
    Canvas(modifier) {
        val course = 24.dp.toPx()
        val courses = (size.height / course).toInt()
        if (courses == 0) return@Canvas
        val high = size.height / courses
        val stone = size.width / 3
        val stroke = 1.dp.toPx()
        repeat(courses) { r ->
            val top = r * high
            drawLine(line, Offset(0f, top), Offset(size.width, top), stroke)
            var x = if (r % 2 == 0) stone else stone / 2
            while (x < size.width - stroke) {
                drawLine(line, Offset(x, top), Offset(x, top + high), stroke)
                x += stone
            }
        }
    }
}

/** The bell tower, always down to the ground: a cross and a dome, a window for every hour, two in a row (five on a phone on its side), and stone under them. */
@Composable
private fun BellTower(ctx: HomeContext, modifier: Modifier) {
    val gold = MaterialTheme.colorScheme.primary
    val swing = rememberInfiniteTransition(label = "bell").animateFloat(
        -14f, 14f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "swing",
    )
    val density = LocalDensity.current
    val rows = ctx.schedule.timeline.chunked(if (LocalWideHome.current) 5 else 2)
    BoxWithConstraints(modifier.fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
        val gap = LayoutSpacing.Text
        // Higher windows on a tablet, where the tower is wider.
        val tallest = maxOf(tuneDp("window.maxHeight", 100.dp), maxWidth * 0.45f)
        val smallest = tuneDp("bell.minSize", 14.dp)
        val whole = maxHeight
        fun rowHeight(top: Dp) = ((whole - top - gap * (rows.size + 1)) / rows.size).coerceAtMost(tallest)
        val cross = BellCross
        val dome = BellDome
        fun textScale(row: Dp) = density.fontScale.coerceAtMost(minOf(1.3f, row / 38.dp))
        fun bell(row: Dp) = (row - 46.dp * textScale(row).coerceAtLeast(1f)).coerceAtMost(48.dp).let { if (it >= smallest) it else 0.dp }
        // The cross and the dome stay while the names under it can be read; on a low page the bells give way first.
        val topped = rowHeight(cross + dome) >= 38.dp * density.fontScale.coerceIn(1f, 1.3f)
        val row = rowHeight(if (topped) cross + dome else 0.dp)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale(row))) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (topped) {
                    CopticCrossMark(gold, Modifier.size(cross))
                    TowerDome(dome, MaterialTheme.colorScheme.surfaceVariant)
                }
                Column(
                    Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceVariant).border(2.dp, gold).padding(gap),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    rows.forEach { pair ->
                        Row(Modifier.fillMaxWidth().height(row), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            pair.forEach { key -> Bell(ctx, key, bell(row), swing, Modifier.weight(1f)) }
                        }
                    }
                    // With fewer hours the wall goes on under the windows.
                    TowerStones(gold.copy(alpha = 0.35f), Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

/** The current hour beside the tower, or between two of them: its picture, name, time and button. */
@Composable
private fun BellNowCard(ctx: HomeContext, modifier: Modifier, shape: Shape = MaterialTheme.shapes.large, line: Dp = 1.dp) {
    val density = LocalDensity.current
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    BoxWithConstraints(modifier.fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.surface).border(line, MaterialTheme.colorScheme.primary, shape).padding(LayoutSpacing.Item)) {
        val wide = maxWidth
        val room = maxHeight
        // The button's words stay in one line.
        val scale = density.fontScale.coerceAtMost((wide / 112.dp).coerceAtLeast(0.8f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
            val large = scale.coerceAtLeast(1f)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                if (room >= 170.dp * large + tuneDp("picture.minHeight", 64.dp)) {
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false), contentAlignment = Alignment.Center) {
                        // Near a square: higher would cut the arms of the cross.
                        val high = minOf(maxHeight, maxWidth * 1.3f)
                        HourPane(ctx.current, zoom, Modifier.size(minOf(maxWidth, high), high).clip(RoundedCornerShape(WholePictureCorner)))
                    }
                }
                Text(prayerTitle(ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                PrayNowButton(ctx)
            }
        }
    }
}

@Composable
private fun BellTowerHome(ctx: HomeContext, modifier: Modifier) {
    val ground = MaterialTheme.colorScheme.solidSurface
    // Little light in a dark sky, or the cross fades into it.
    val sky = lerp(ground, Color(0xFFBFD8EE), if (ground.luminance() < 0.3f) 0.15f else 0.45f)
    val density = LocalDensity.current
    val air = Brush.verticalGradient(listOf(sky, MaterialTheme.colorScheme.solidSurface))
    if (LocalWideHome.current) {
        // The date in one line, and the two towers side by side under it.
        Column(modifier.fillMaxSize().homeBackground(air).padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            WideTodayPanel(ctx.events, ctx.schedule, ctx.onOpenEvents)
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                val tower = tuneCount("wide.towerWidthPercent", 54, 35..65) / 100f
                NowTower(ctx, Modifier.weight(1f - tower).semantics { isTraversalGroup = true })
                BellTower(ctx, Modifier.weight(tower).semantics { isTraversalGroup = true })
            }
        }
        return
    }
    // Nothing scrolls: the tower and the card beside it take the height left by the date.
    BoxWithConstraints(modifier.fillMaxSize().background(air)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    val tower = tuneCount("tower.widthPercent", 48, 35..60)
                    // Two groups, so a screen reader doesn't jump between the windows and the card.
                    NowTower(ctx, Modifier.weight(1f - tower / 100f).semantics { isTraversalGroup = true })
                    BellTower(ctx, Modifier.weight(tower / 100f).semantics { isTraversalGroup = true })
                }
            }
        }
    }
}

/** An hour's number in Coptic letters. It is a sign more than a text, so its [size] doesn't follow the text size. */
@Composable
private fun CopticNumeral(key: String, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val letters = with(LocalDensity.current) { size.toSp() }
    // The Coptic font asks for a high line; the letters and the stroke above them need less.
    Box(modifier.height(size * 1.3f).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Text(copticHourNumeral(key), Modifier.wrapContentHeight(unbounded = true), color = color, fontSize = letters, letterSpacing = 0.sp, softWrap = false)
    }
}

/** The current hour: its number, name, time and button, and its picture beside them. With less height the number takes the picture's place. */
@Composable
private fun NumeralNowCard(ctx: HomeContext, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.solidSurface
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val numeral = tuneDp("now.numeral", 54.dp)
    BoxWithConstraints(modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.onSurface).padding(horizontal = LayoutSpacing.CardPadding)) {
        // On the lowest card the words need the height more than the edges do.
        val edge = if (maxHeight < 100.dp * scale) LayoutSpacing.Text else LayoutSpacing.Item
        val room = maxHeight - edge * 2
        // Name in two lines, the button, the gaps and a little air.
        val words = 126.dp * scale
        val pictured = room >= numeral * 1.3f + words && maxWidth >= 252.dp * scale
        val low = room < words
        Row(Modifier.fillMaxSize().padding(vertical = edge), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                val time = @Composable { Text(hourTimeLabel(ctx, ctx.current), color = ink, style = MaterialTheme.typography.labelLarge) }
                if (pictured) {
                    Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                        CopticNumeral(ctx.current, numeral, ink)
                        // Beside a number of two letters a narrow column has no room for "now" too.
                        val tight = copticHourNumeral(ctx.current).length > 2 && this@BoxWithConstraints.maxWidth * 0.55f < 170.dp * scale
                        if (tight) Text(ctx.time(ctx.current), color = ink, style = MaterialTheme.typography.labelLarge) else time()
                    }
                }
                Text(prayerTitle(ctx.current), color = ink, style = if (low) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                // Beside the button on a narrow card the longest name takes three lines.
                if (!pictured && room >= (if (low && this@BoxWithConstraints.maxWidth < 240.dp * scale) 88.dp else 68.dp) * scale) time()
                if (!low) PrayNowButton(ctx)
            }
            if (low) PrayNowButton(ctx)
            if (pictured) {
                val wide = this@BoxWithConstraints.maxWidth * 0.45f
                // Near a square: higher would cut the arms of the cross.
                val high = minOf(room, wide * 1.3f)
                HourPane(ctx.current, zoom, Modifier.size(minOf(wide, high), high).clip(RoundedCornerShape(WholePictureCorner)))
            } else if (!low || this@BoxWithConstraints.maxWidth >= 280.dp * scale) {
                CopticNumeral(ctx.current, minOf(numeral, room / 1.4f), ink)
            }
        }
    }
}

/** On a phone on its side: the current hour's words beside its picture; its number stands on a card of its own. */
@Composable
private fun WideNumeralNowCard(ctx: HomeContext, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.solidSurface
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(MaterialTheme.colorScheme.onSurface).padding(LayoutSpacing.CardPadding),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            Text(prayerTitle(ctx.current), color = ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(hourTimeLabel(ctx, ctx.current), color = ink, style = MaterialTheme.typography.labelLarge)
            PrayNowButton(ctx)
        }
        HourPane(
            ctx.current,
            tuneCount("image.zoomPercent", 112, 100..150) / 100f,
            Modifier.size(tuneDp("wide.imageSize", 178.dp)).clip(RoundedCornerShape(WholePictureCorner)),
        )
    }
}

/** All the hours by their numbers, five in a row, or all in one row on a phone on its side. On a [low] page they leave more height to the current hour. */
@Composable
private fun NumeralTiles(ctx: HomeContext, pictures: Boolean, low: Boolean) {
    val density = LocalDensity.current
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val wide = LocalWideHome.current
    val rows = ctx.schedule.timeline.chunked(if (wide) 10 else 5)
    val shape = MaterialTheme.shapes.medium
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = rows.first().size
        val tile = (maxWidth - LayoutSpacing.Text * (columns - 1)) / columns
        // In a narrow tile the longest names take two lines rather than small letters.
        val narrow = !wide && tile < tuneDp("tile.minWidth", 66.dp) * textScale.coerceAtLeast(1f)
        val picture = if (pictures) tuneDp("tile.picture", 40.dp) else 0.dp
        val numeral = if (wide) tuneDp("wide.tileNumeral", 22.dp) else if (pictures) tuneDp("tile.numeral", 30.dp) else if (low) 18.dp else 22.dp
        val air = if (low || wide) 12.dp else if (narrow) 22.dp else if (pictures) 18.dp else 12.dp
        val high = picture + numeral * 1.3f + air + 16.dp * textScale * (if (narrow) 3 else 2)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().height(high), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        // A row of fewer hours stands in the middle, as wide as the others.
                        val beside = (columns - row.size) / 2f
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                        row.forEach { key ->
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                            Column(
                                Modifier.weight(1f).fillMaxHeight().clip(shape).background(MaterialTheme.colorScheme.surfaceVariant).hourButton(ctx, key, shape = shape).padding(horizontal = if (wide) LayoutSpacing.Text else if (key == ctx.current) 5.dp else 4.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                if (pictures) HourPane(key, zoom, Modifier.size(picture).clip(RoundedCornerShape(WholePictureCorner)))
                                CopticNumeral(key, numeral, MaterialTheme.colorScheme.primary)
                                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), MaterialTheme.colorScheme.onSurface, style)
                                WholeWordsText(ctx.time(key), MaterialTheme.colorScheme.onSurface, style)
                            }
                        }
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                    }
                }
            }
        }
    }
}

@Composable
private fun CopticNumeralsHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        // The big number under the date, the current hour's card beside them, and all the hours in one row under both.
        WideHome(
            modifier,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CopticNumeral(ctx.current, tuneDp("now.numeral", 54.dp), MaterialTheme.colorScheme.primary)
                }
            },
            picture = { WideNumeralNowCard(ctx, Modifier.weight(1f)) },
            below = { NumeralTiles(ctx, pictures = true, low = false) },
        )
        return
    }
    val density = LocalDensity.current
    // Nothing scrolls: the current hour takes the height left by the date and the tiles.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val pictures = maxHeight >= tuneDp("tile.minPage", 600.dp) * pageScale.coerceAtLeast(1f)
        val low = maxHeight < 440.dp * pageScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                NumeralNowCard(ctx, Modifier.weight(1f))
                NumeralTiles(ctx, pictures, low)
            }
        }
    }
}

private val PalmStem = Color(0xFF6E8F3A)

/** A leaf that grows from the stem at the bottom corner of its inner side to a tip at the top corner of the outer side. */
private fun leafShape(first: Boolean) = GenericShape { size, direction ->
    // The first leaf of a pair stands before the stem: on the right in Arabic, on the left in English.
    val stemOnLeft = first == (direction == LayoutDirection.Rtl)
    // The curve follows the height too, or on a wide leaf it would reach the picture.
    val bend = minOf(0.26f, size.height * 0.75f / size.width)
    fun x(part: Float) = if (stemOnLeft) size.width * part else size.width * (1f - part)
    moveTo(x(0f), size.height)
    quadraticTo(x(0f), 0f, x(bend), 0f)
    lineTo(x(1f), 0f)
    quadraticTo(x(1f), size.height, x(1f - bend), size.height)
    close()
}
private val FirstLeaf = leafShape(true)
private val SecondLeaf = leafShape(false)

/** The current hour: its name, time and button, and its picture beside them. With less height the picture goes. */
@Composable
private fun PalmNowCard(ctx: HomeContext, modifier: Modifier) {
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    BoxWithConstraints(modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding)) {
        // On the lowest card the words need the height more than the edges do.
        val edge = if (maxHeight < 100.dp * scale) LayoutSpacing.Text else LayoutSpacing.Item
        val room = maxHeight - edge * 2
        val wide = maxWidth
        // Name in two lines, the time, the button and the gaps.
        val words = 126.dp * scale
        val low = room < words
        val pictured = !low && wide >= 252.dp * scale
        Row(Modifier.fillMaxSize().padding(vertical = edge), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.CardPadding), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                Text(prayerTitle(ctx.current), style = if (low) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                // Beside the button on a narrow card the longest name takes three lines.
                if (room >= (if (low && wide < 240.dp * scale) 88.dp else 68.dp) * scale) {
                    Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
                }
                if (!low) PrayNowButton(ctx)
            }
            if (low) PrayNowButton(ctx)
            if (pictured) {
                // Near a square: higher would cut the arms of the cross.
                val square = LocalWideHome.current
                val high = if (square) minOf(room, tuneDp("wide.imageSize", 172.dp)) else minOf(room, wide * 0.45f * 1.3f)
                HourPane(ctx.current, zoom, Modifier.size(if (square) high else minOf(wide * 0.45f, high), high).clip(RoundedCornerShape(WholePictureCorner)))
            }
        }
    }
}

/** One leaf: the hour's picture beside the stem, its short name and its time. Its tip points up and away from the stem. */
@Composable
private fun PalmLeaf(ctx: HomeContext, key: String, first: Boolean, high: Dp, modifier: Modifier) {
    val shape = if (first) FirstLeaf else SecondLeaf
    val ground = MaterialTheme.colorScheme.solidSurface
    val leaf = lerp(ground, Color(0xFFB7C98A), if (ground.luminance() < 0.3f) 0.25f else 0.6f)
    val ink = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val name = shortHourName(shortPrayerTitle(key), narrow = false)
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier.height(high).clip(shape).background(leaf).hourButton(ctx, key, shape = shape)
        // The picture stays clear of the curve beside the stem.
        .padding(start = if (first) LayoutSpacing.Item else 24.dp, end = if (first) 24.dp else LayoutSpacing.Item), contentAlignment = Alignment.Center) {
        val picture = high - LayoutSpacing.Item
        val pictured = high >= tuneDp("leaf.pictureMin", 44.dp) * scale && maxWidth >= picture + 76.dp * scale
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text), verticalAlignment = Alignment.CenterVertically) {
            val art = @Composable { if (pictured) HourPane(key, zoom, Modifier.size(picture).clip(RoundedCornerShape(WholePictureCorner))) }
            if (!first) art()
            if (high >= 38.dp * scale) {
                Column(Modifier.weight(1f)) {
                    WholeWordsText(name, ink, style)
                    WholeWordsText(ctx.time(key), ink, style)
                }
            } else {
                WholeWordsText(name, ink, style, Modifier.weight(1.7f))
                WholeWordsText(ctx.time(key), ink, style, Modifier.weight(1f))
            }
            if (first) art()
        }
    }
}

/** The palm branch: a stem under a cross, with a leaf for every hour, two at one height. */
@Composable
private fun PalmBranch(ctx: HomeContext, leaf: Dp, cross: Dp) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (cross > 0.dp) CopticCrossMark(PalmStem, Modifier.size(cross))
            Column(
                Modifier.fillMaxWidth().drawBehind {
                    val wide = LayoutSpacing.Text.toPx()
                    drawRect(PalmStem, Offset(center.x - wide / 2, 0f), Size(wide, size.height))
                },
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
            ) {
                ctx.schedule.timeline.chunked(2).forEach { pair ->
                    // The leaves touch the stem.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        pair.forEachIndexed { i, key -> PalmLeaf(ctx, key, i == 0, leaf, Modifier.weight(1f)) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PalmBranchHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        // The branch takes the whole height of the page, the current hour stands beside it.
        WideHome(
            modifier,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                PalmNowCard(ctx, Modifier.weight(1f))
            },
            picture = {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val cross = 32.dp
                    val pairs = (ctx.keys.size + 1) / 2
                    val leaf = ((maxHeight - cross - LayoutSpacing.Text * (pairs - 1)) / pairs.coerceAtLeast(1)).coerceAtMost(tuneDp("wide.leafHeight", 58.dp))
                    PalmBranch(ctx, leaf, cross)
                }
            },
        )
        return
    }
    val density = LocalDensity.current
    // Nothing scrolls: the current hour takes the height left by the date and the branch.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val large = pageScale.coerceIn(1f, 1.3f)
        // The page's height in lines of text, for the size of the leaves.
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        val leaf = (if (page >= tuneDp("leaf.minPage", 540.dp)) tuneDp("leaf.height", 48.dp) else if (page >= 460.dp) 42.dp else 30.dp) * large
        val cross = if (page >= tuneDp("cross.minPage", 620.dp)) 32.dp else 0.dp
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                PalmNowCard(ctx, Modifier.weight(1f))
                PalmBranch(ctx, leaf, cross)
            }
        }
    }
}

/** The arch over the door. */
private val DoorShape = GenericShape { size, _ ->
    val arch = size.width * 0.3f
    moveTo(0f, size.height)
    lineTo(0f, arch)
    cubicTo(0f, arch * 0.45f, size.width * 0.22f, 0f, size.width / 2, 0f)
    cubicTo(size.width * 0.78f, 0f, size.width, arch * 0.45f, size.width, arch)
    lineTo(size.width, size.height)
    close()
}

/** One window of the church: an hour's picture where it has room, its short name and its time. */
@Composable
private fun ChurchWindow(ctx: HomeContext, key: String, high: Dp, modifier: Modifier) {
    if (LocalWideHome.current) {
        // A low window on a phone on its side: the picture stands beside the words.
        val shape = RoundedCornerShape(topStart = LayoutSpacing.Item, topEnd = LayoutSpacing.Item, bottomStart = 4.dp, bottomEnd = 4.dp)
        val ink = MaterialTheme.colorScheme.onSurface
        val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
        Row(
            modifier.height(high).clip(shape).background(MaterialTheme.colorScheme.solidSurface).hourButton(ctx, key, shape = shape).padding(horizontal = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HourPane(key, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.size(tuneDp("wide.windowPicture", 34.dp)).clip(RoundedCornerShape(WholePictureCorner)))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow = false), ink, style)
                WholeWordsText(ctx.time(key), ink, style)
            }
        }
        return
    }
    val density = LocalDensity.current
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val textScale = density.fontScale.coerceAtMost(minOf(1.3f, high / 42.dp))
    val large = textScale.coerceAtLeast(1f)
    BoxWithConstraints(modifier.height(high)) {
        val room = (high - 18.dp - 32.dp * textScale).coerceAtMost(minOf(maxWidth * 0.7f, 64.dp))
        val picture = if (room >= tuneDp("window.pictureMin", 24.dp)) room else 0.dp
        // In a narrow window without a picture the longest names take two lines rather than small letters.
        val narrow = picture == 0.dp && maxWidth < tuneDp("window.minWidth", 74.dp) * large && high >= 60.dp * large
        // Without the picture a round top would cut into the name.
        val round = if (picture > 0.dp) maxWidth / 3 else LayoutSpacing.Item
        val shape = RoundedCornerShape(topStart = round, topEnd = round, bottomStart = 4.dp, bottomEnd = 4.dp)
        val ink = MaterialTheme.colorScheme.onSurface
        val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(
                Modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.solidSurface).hourButton(ctx, key, shape = shape).padding(horizontal = if (key == ctx.current) LayoutSpacing.Text else 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (picture > 0.dp) HourPane(key, zoom, Modifier.padding(bottom = 2.dp).size(picture).clip(RoundedCornerShape(WholePictureCorner)))
                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), ink, style)
                WholeWordsText(ctx.time(key), ink, style)
            }
        }
    }
}

/** One tower of the church, with a window for each of its hours. If [topped] it ends like a bell tower: a narrow storey, a small dome and a cross. */
@Composable
private fun ChurchTower(ctx: HomeContext, keys: List<String>, row: Dp, topped: Boolean, modifier: Modifier) {
    val gold = MaterialTheme.colorScheme.primary
    val wall = MaterialTheme.colorScheme.surfaceVariant
    val shape = if (topped) RectangleShape else RoundedCornerShape(topStart = LayoutSpacing.Item, topEnd = LayoutSpacing.Item)
    Column(modifier.fillMaxHeight().semantics { isTraversalGroup = true }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(-ChurchWall)) {
        if (topped) {
            CopticCrossMark(gold, Modifier.size(ChurchCross))
            Box(Modifier.size(TowerDome * 2.4f, TowerDome).clip(DomeShape).background(wall).border(ChurchWall, gold, DomeShape))
            Box(Modifier.size(TowerDome * 3.2f, TowerStorey).background(wall).border(ChurchWall, gold), contentAlignment = Alignment.BottomCenter) {
                // The opening where the bell hangs.
                Box(Modifier.size(10.dp, 13.dp).clip(ArchShape).background(gold))
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).clip(shape).background(wall).border(ChurchWall, gold, shape).padding(LayoutSpacing.Text),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.Bottom),
        ) {
            keys.forEach { ChurchWindow(ctx, it, row, Modifier.fillMaxWidth()) }
        }
    }
}

/** The dome over the middle: half an oval. */
private val DomeShape = GenericShape { size, _ ->
    arcTo(Rect(0f, 0f, size.width, size.height * 2), 180f, 180f, false)
    close()
}

private val ChurchWall = 2.dp
/** The three crosses are alike. */
private val ChurchCross = 28.dp
private val TowerDome = 14.dp
private val TowerStorey = 18.dp
private val TowerTop = ChurchCross + TowerDome + TowerStorey - ChurchWall * 3

/** The middle of the church, under its dome: two windows, and under them the door with the picture of the current hour. */
@Composable
private fun ChurchFront(ctx: HomeContext, keys: List<String>, row: Dp, modifier: Modifier) {
    val gold = MaterialTheme.colorScheme.primary
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    Column(
        modifier.background(MaterialTheme.colorScheme.surfaceVariant).border(ChurchWall, gold).padding(start = LayoutSpacing.Text, top = LayoutSpacing.Text, end = LayoutSpacing.Text)
            .semantics { isTraversalGroup = true },
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        if (keys.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) { keys.forEach { ChurchWindow(ctx, it, row, Modifier.weight(1f)) } }
        // The door stands on the ground.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.BottomCenter) {
            val edge = LayoutSpacing.Text + 2.dp
            // Higher would cut the sides of the picture.
            val high = minOf(maxHeight, maxWidth * 1.2f)
            val wide = minOf(maxWidth, high * 0.95f)
            val title = prayerTitle(ctx.current)
            Box(
                Modifier.size(wide, high).clip(DoorShape).background(MaterialTheme.colorScheme.solidSurface).border(tuneDp("now.borderWidth", 3.dp), gold, DoorShape)
                    .clickable { ctx.open() }.clearAndSetSemantics { contentDescription = title }
                    .padding(start = edge, end = edge, top = LayoutSpacing.Item),
            ) {
                HourPane(ctx.current, zoom, Modifier.fillMaxSize().clip(RoundedCornerShape(topStartPercent = WholePictureCorner, topEndPercent = WholePictureCorner)))
            }
        }
    }
}

/** The current hour under the church or the map: its name, time and button. On a [low] one its name is smaller. */
@Composable
private fun NowPanel(ctx: HomeContext, low: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(horizontal = LayoutSpacing.CardPadding, vertical = if (low) LayoutSpacing.Text else LayoutSpacing.Item),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(prayerTitle(ctx.current), style = if (low) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
        }
        PrayNowButton(ctx)
    }
}

/** The church on a phone on its side: all the hours in the two towers, so the door in the middle keeps a large picture. */
@Composable
private fun WideChurch(ctx: HomeContext, modifier: Modifier) {
    val gold = MaterialTheme.colorScheme.primary
    val hours = ctx.schedule.timeline
    val side = ((hours.size + 1) / 2).coerceAtLeast(1)
    val tower = tuneCount("wide.towerWidthPercent", 30, 25..35) / 100f
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val row = ((maxHeight - TowerTop - LayoutSpacing.Text * (side + 1)) / side).coerceAtMost(tuneDp("window.maxHeight", 110.dp))
        val domeWide = maxWidth * (1f - tower * 2) * (tuneCount("dome.widthPercent", 75, 40..100) / 100f)
        val dome = domeWide / 2
        // The cross over the middle ends where the narrow storeys of the towers end.
        val front = maxHeight - TowerTop + ChurchWall * 2 - dome
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(-ChurchWall), verticalAlignment = Alignment.Bottom) {
            ChurchTower(ctx, hours.take(side), row, true, Modifier.weight(tower))
            Column(Modifier.weight(1f - tower * 2), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(-ChurchWall)) {
                CopticCrossMark(gold, Modifier.size(ChurchCross))
                Box(Modifier.size(domeWide, dome).clip(DomeShape).background(MaterialTheme.colorScheme.surfaceVariant).border(ChurchWall, gold, DomeShape))
                ChurchFront(ctx, emptyList(), row, Modifier.fillMaxWidth().height(front))
            }
            ChurchTower(ctx, hours.drop(side), row, true, Modifier.weight(tower))
        }
    }
}

/** The current hour beside the map on a phone on its side: its name, time and button, and its picture. */
@Composable
private fun WideNowPanel(ctx: HomeContext) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.CardPadding),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(hourTimeLabel(ctx, ctx.current), style = MaterialTheme.typography.labelLarge)
            PrayNowButton(ctx)
        }
        HourPane(
            ctx.current,
            tuneCount("image.zoomPercent", 112, 100..150) / 100f,
            Modifier.size(tuneDp("wide.imageSize", 172.dp)).clip(RoundedCornerShape(WholePictureCorner)),
        )
    }
}

/** The front of the Hanging Church: the hours are the windows of its two towers and its middle, the current one its door. */
@Composable
private fun HangingChurchHome(ctx: HomeContext, modifier: Modifier) {
    val ground = MaterialTheme.colorScheme.solidSurface
    // Little light in a dark sky, or the church fades into it.
    val sky = lerp(ground, Color(0xFFBFD8EE), if (ground.luminance() < 0.3f) 0.15f else 0.45f)
    val density = LocalDensity.current
    val air = Brush.verticalGradient(listOf(sky, ground))
    if (LocalWideHome.current) {
        // The church takes the whole height, the date and the current hour's words stand beside it.
        WideHome(
            modifier.homeBackground(air),
            textShare = tuneCount("wide.textPercent", 44, 35..55) / 100f,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                NowPanel(ctx)
            },
            picture = { WideChurch(ctx, Modifier.weight(1f)) },
        )
        return
    }
    // Nothing scrolls: the church takes the height left by the date and the current hour.
    BoxWithConstraints(modifier.fillMaxSize().background(air)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    // On a low page the words of the current hour stand in the middle of the church, in place of the door and its windows.
                    val door = maxHeight >= tuneDp("door.minRoom", 310.dp) + 90.dp * pageScale.coerceAtLeast(1f)
                    val hours = ctx.schedule.timeline
                    val middle = if (door) (hours.size - 2).coerceIn(0, 2) else 0
                    val side = (hours.size - middle + 1) / 2
                    val wide = tuneCount("tower.widthPercent", 27, 20..32) / 100f
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                            val gap = LayoutSpacing.Text
                            val tallest = tuneDp("window.maxHeight", 110.dp)
                            val whole = maxHeight
                            val across = maxWidth
                            fun rowHeight(top: Dp) = ((whole - top - gap * (side + 1)) / side).coerceAtMost(tallest)
                            val under = rowHeight(TowerTop)
                            // On the lowest pages the windows need the height of the tower tops.
                            val topped = door || under >= 46.dp * pageScale.coerceIn(1f, 1.3f)
                            val row = if (topped) under else rowHeight(0.dp)
                            // The first tower stands on the right in Arabic: its hours come first. The walls share their edges.
                            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(-ChurchWall), verticalAlignment = Alignment.Bottom) {
                                ChurchTower(ctx, hours.take(side), row, topped, Modifier.weight(wide))
                                if (door) {
                                    // Half a circle, or flatter on a low page.
                                    val domeWide = across * (1f - wide * 2) * (tuneCount("dome.widthPercent", 75, 40..100) / 100f)
                                    val domeHigh = domeWide / 2
                                    // The cross over the middle ends where the narrow storeys of the towers end.
                                    val foot = whole - TowerTop + ChurchWall
                                    // The front takes the height that the dome leaves, so its cross stays at that height.
                                    val front = maxOf(whole * (tuneCount("front.heightPercent", 66, 60..100) / 100f), foot - domeHigh + ChurchWall)
                                    val dome = minOf(domeHigh, foot - front + ChurchWall)
                                    Column(Modifier.weight(1f - wide * 2), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(-ChurchWall)) {
                                        if (dome >= tuneDp("dome.minHeight", 24.dp)) {
                                            CopticCrossMark(MaterialTheme.colorScheme.primary, Modifier.size(ChurchCross))
                                            Box(Modifier.size(domeWide, dome).clip(DomeShape).background(MaterialTheme.colorScheme.surfaceVariant).border(ChurchWall, MaterialTheme.colorScheme.primary, DomeShape))
                                        }
                                        ChurchFront(ctx, hours.drop(side).take(middle), minOf(row, front * 0.4f), Modifier.fillMaxWidth().height(front))
                                    }
                                } else {
                                    BellNowCard(ctx, Modifier.weight(1f - wide * 2).padding(top = if (topped) TowerTop + LayoutSpacing.Text else 0.dp).semantics { isTraversalGroup = true }, RectangleShape, ChurchWall)
                                }
                                ChurchTower(ctx, hours.drop(side + middle), row, topped, Modifier.weight(wide))
                            }
                        }
                        if (door) NowPanel(ctx)
                    }
                }
            }
        }
    }
}

private val Nile = Color(0xFF7FA7C9)

/** One stop on the bank of the Nile: the hour's picture beside the river, its short name and its time. */
@Composable
private fun FamilyStop(ctx: HomeContext, key: String, first: Boolean, high: Dp, modifier: Modifier) {
    val density = LocalDensity.current
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val large = textScale.coerceAtLeast(1f)
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    val shape = RoundedCornerShape(minOf(LayoutSpacing.Item, high / 3))
    val ink = MaterialTheme.colorScheme.onSurface
    val name = shortHourName(shortPrayerTitle(key), narrow = false)
    CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
        val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
        BoxWithConstraints(modifier.height(high).clip(shape).background(MaterialTheme.colorScheme.solidSurface).hourButton(ctx, key, shape = shape).padding(horizontal = LayoutSpacing.Text), contentAlignment = Alignment.Center) {
            // The words keep their width: the picture is smaller on a narrow card.
            val picture = minOf(high - LayoutSpacing.Item, tuneDp("stop.picture", 56.dp), maxWidth - LayoutSpacing.Text - 70.dp * large)
            val pictured = picture >= tuneDp("stop.pictureMin", 32.dp) && high >= 42.dp * large
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text), verticalAlignment = Alignment.CenterVertically) {
                val art = @Composable { if (pictured) HourPane(key, zoom, Modifier.size(picture).clip(RoundedCornerShape(WholePictureCorner))) }
                if (!first) art()
                if (high >= 42.dp * large) {
                    Column(Modifier.weight(1f)) {
                        WholeWordsText(name, ink, style)
                        WholeWordsText(ctx.time(key), ink, style)
                    }
                } else {
                    WholeWordsText(name, ink, style, Modifier.weight(1.7f))
                    WholeWordsText(ctx.time(key), ink, style, Modifier.weight(1f))
                }
                if (first) art()
            }
        }
    }
}

private const val FamilyWalkMillis = 1800

/** The map of the journey: the sea, the Nile, and the route that crosses it from stop to stop, a stop for every hour. The Holy Family walks it to the current hour. */
@Composable
private fun FamilyMap(ctx: HomeContext, sea: Dp, modifier: Modifier) {
    val hours = ctx.schedule.timeline
    val land = lerp(MaterialTheme.colorScheme.surfaceVariant, Color(0xFFE9C98A), 0.35f)
    // Rounder corners would cut the outline of the last stop.
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(LayoutSpacing.Section)).background(land)) {
        // Each stop stands half a step lower than the one across the river.
        val step = (maxHeight - sea) / (hours.size + 1)
        val high = (step * 2 - if (step < 18.dp) 2.dp else LayoutSpacing.Text).coerceAtMost(tuneDp("stop.maxHeight", 120.dp))
        val river = minOf(tuneDp("river.width", 56.dp), maxWidth * 0.15f)
        val wide = (maxWidth - river) / 2 - LayoutSpacing.Text
        val current = hours.indexOf(ctx.current)
        val route = if (land.luminance() < 0.3f) Color(0xFFFF9A8A) else Color(0xFFB0302A)
        val firstRight = LocalLayoutDirection.current == LayoutDirection.Rtl
        // The family comes from the stop before, and walks on when the hour changes.
        val walk = remember { Animatable((current - 1).coerceAtLeast(0).toFloat()) }
        LaunchedEffect(current) {
            // A new day starts at the first stop, without the way back.
            if (current < walk.value) walk.snapTo(current.coerceAtLeast(0).toFloat())
            else walk.animateTo(current.toFloat(), tween(FamilyWalkMillis, easing = LinearEasing))
        }
        Canvas(Modifier.fillMaxSize()) {
            val top = sea.toPx()
            val water = Path().apply {
                moveTo(center.x, 0f)
                // A little longer than the map, or its cut end would show.
                val part = size.height / 3.9f
                for (i in 0..3) {
                    val bend = river.toPx() * if (i % 2 == 0) 0.5f else -0.5f
                    quadraticTo(center.x + bend, part * (i + 0.5f), center.x, part * (i + 1))
                }
            }
            drawPath(water, Nile, style = Stroke(LayoutSpacing.Item.toPx()))
            if (top > 0f) drawOval(Nile, Offset(-size.width * 0.1f, -top), Size(size.width * 1.2f, top * 2))
            val points = hours.indices.map { i ->
                val right = (i % 2 == 0) == firstRight
                Offset(center.x + river.toPx() / 2 * if (right) 1 else -1, top + step.toPx() * (i + 1))
            }
            points.zipWithNext().forEach { (a, b) -> drawLine(route, a, b, 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))) }
            points.forEachIndexed { i, point ->
                // The family stands on the current stop's dot.
                if (i == current) return@forEachIndexed
                drawCircle(Color.White, 6.dp.toPx(), point)
                drawCircle(route, 4.dp.toPx(), point)
            }
        }
        hours.forEachIndexed { i, key ->
            FamilyStop(
                ctx, key, i % 2 == 0, high,
                Modifier.align(if (i % 2 == 0) Alignment.TopStart else Alignment.TopEnd)
                    .padding(start = if (i % 2 == 0) LayoutSpacing.Text else 0.dp, end = if (i % 2 == 0) 0.dp else LayoutSpacing.Text)
                    .offset(y = sea + step * (i + 1) - high / 2).width(wide - LayoutSpacing.Text),
            )
        }
        if (current >= 0) {
            val family = minOf(tuneDp("family.size", 56.dp), river + LayoutSpacing.Item - 6.dp, step * 2)
            val line = MaterialTheme.colorScheme.primary
            Image(
                painterResource(R.drawable.holy_family), null,
                Modifier.align(Alignment.TopCenter)
                    .offset(y = sea - family / 2)
                    .graphicsLayer {
                        translationY = step.toPx() * (walk.value + 1)
                        // From bank to bank, up to the card of the stop.
                        val from = walk.value.toInt()
                        val bank = if ((from % 2 == 0) == firstRight) 1f else -1f
                        translationX = (river + LayoutSpacing.Text - family).toPx() / 2 * bank * (1 - 2 * (walk.value - from))
                        // It faces the stop it is walking to.
                        scaleX = if ((current % 2 == 0) == firstRight) 1f else -1f
                    }
                    .size(family).clip(CircleShape).border(2.dp, line, CircleShape),
            )
        }
    }
}

@Composable
private fun HolyFamilyHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        // The map takes the whole height, the current hour stands beside it.
        WideHome(
            modifier,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                WideNowPanel(ctx)
            },
            picture = { FamilyMap(ctx, tuneDp("wide.seaHeight", 20.dp), Modifier.weight(1f)) },
        )
        return
    }
    val density = LocalDensity.current
    // Nothing scrolls: the map takes the height left by the date and the current hour.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        val low = page < tuneDp("now.minPage", 500.dp)
        val sea = if (low) 0.dp else tuneDp("sea.height", 28.dp)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                FamilyMap(ctx, sea, Modifier.weight(1f))
                NowPanel(ctx, low)
            }
        }
    }
}

private val CurtainGold = Color(0xFFE2B55C)
private val CurtainThread = Color(0xFFFFF6E4)

/** The two halves of the curtain on their [rod]: each covers half the width when closed, and is [half] wide at its side when open. */
@Composable
private fun CurtainCloth(half: Dp, rod: Dp, open: () -> Float) {
    Canvas(Modifier.fillMaxSize()) {
        val wide = size.width / 2 + (half.toPx() - size.width / 2) * open()
        val fold = Color(0xFFA9241D)
        val folds = Brush.horizontalGradient(listOf(CurtainRed, fold, CurtainRed, fold, CurtainRed, fold, CurtainRed), 0f, wide)
        val hem = 2.dp.toPx()
        listOf(0f, size.width - wide).forEach { left ->
            translate(left) {
                drawRect(folds, size = Size(wide, size.height))
                drawRect(CurtainGold, Offset(if (left == 0f) wide - hem else 0f, 0f), Size(hem, size.height))
                drawRect(CurtainGold, Offset(0f, size.height - hem * 2), Size(wide, hem * 2))
            }
        }
        drawRect(CurtainGold, size = Size(size.width, rod.toPx()))
    }
}

/** One hour embroidered on the curtain: its picture where there is room, its short name and its time; the current one in a gold frame. */
@Composable
private fun CurtainHour(ctx: HomeContext, key: String, high: Dp, modifier: Modifier) {
    val large = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
    if (LocalWideHome.current) {
        // A low place on a phone on its side: the picture stands beside the words.
        Row(
            modifier.height(high).hourButton(ctx, key, CurtainGold, RoundedCornerShape(LayoutSpacing.Item)).padding(horizontal = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HourPane(key, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.size(tuneDp("wide.hourPicture", 34.dp)).clip(RoundedCornerShape(WholePictureCorner)))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow = false), CurtainThread, style)
                WholeWordsText(ctx.time(key), CurtainThread, style)
            }
        }
        return
    }
    val picture = (high - 42.dp * large - LayoutSpacing.Item).coerceAtMost(tuneDp("hour.picture", 48.dp))
    Column(
        modifier.height(high).hourButton(ctx, key, CurtainGold, RoundedCornerShape(LayoutSpacing.Item)).padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (picture >= tuneDp("hour.pictureMin", 24.dp)) {
            HourPane(key, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.size(picture).clip(RoundedCornerShape(WholePictureCorner)))
        }
        WholeWordsText(shortHourName(shortPrayerTitle(key), narrow = false), CurtainThread, style)
        WholeWordsText(ctx.time(key), CurtainThread, style)
    }
}

/** The curtain on a phone on its side, as high as the page: it opens on the picture alone, the words stand beside the curtain. */
@Composable
private fun WideCurtain(ctx: HomeContext, open: () -> Float, modifier: Modifier) {
    val hours = ctx.schedule.timeline
    val rows = ((hours.size + 1) / 2).coerceAtLeast(1)
    val rod = LayoutSpacing.Text
    val half = tuneDp("wide.halfWidth", 112.dp)
    val cross = tuneDp("cross.size", 40.dp)
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(LayoutSpacing.Item)).background(MaterialTheme.colorScheme.surface)) {
        val high = (maxHeight - rod - cross - LayoutSpacing.Text * 2) / rows - 2.dp
        val wide = maxWidth - half * 2 - LayoutSpacing.Text * 2
        val edge = LayoutSpacing.Text
        val title = prayerTitle(ctx.current)
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            CopticCrossMark(CurtainGold, Modifier.size(cross))
            Box(
                Modifier.size(wide, wide * 1.2f).clip(DoorShape).background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(tuneDp("now.borderWidth", 3.dp), CurtainGold, DoorShape).clickable { ctx.open() }.clearAndSetSemantics { contentDescription = title }
                    .padding(start = edge, end = edge, top = LayoutSpacing.Item, bottom = edge),
            ) {
                HourPane(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize().clip(RoundedCornerShape(topStartPercent = WholePictureCorner, topEndPercent = WholePictureCorner)))
            }
        }
        CurtainCloth(half, rod, open)
        listOf(hours.take(rows) to Alignment.TopStart, hours.drop(rows) to Alignment.TopEnd).forEach { (side, place) ->
            Column(
                Modifier.align(place).width(half).fillMaxHeight().padding(start = 3.dp, end = 3.dp, top = rod + 2.dp).semantics { isTraversalGroup = true },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CopticCrossMark(CurtainGold, Modifier.padding(vertical = 3.dp).size(cross))
                side.forEach { CurtainHour(ctx, it, high, Modifier.fillMaxWidth()) }
            }
        }
    }
}

/** What the curtain opens on: the picture of the current hour in the sanctuary's arch, over its name, time and button. */
@Composable
private fun CurtainOpening(ctx: HomeContext, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text, Alignment.CenterVertically)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f, fill = false), contentAlignment = Alignment.Center) {
            // Higher would cut the sides of the picture.
            val high = minOf(maxHeight, maxWidth * 1.2f)
            if (high >= tuneDp("picture.minHeight", 64.dp)) {
                val edge = LayoutSpacing.Text
                Box(
                    Modifier.size(minOf(maxWidth, high * 0.95f), high).clip(DoorShape).background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(tuneDp("now.borderWidth", 3.dp), CurtainGold, DoorShape).clearAndSetSemantics { }.clickable { ctx.open() }
                        .padding(start = edge, end = edge, top = LayoutSpacing.Item, bottom = edge),
                ) {
                    HourPane(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize().clip(RoundedCornerShape(topStartPercent = WholePictureCorner, topEndPercent = WholePictureCorner)))
                }
            }
        }
        WholeWordsText(prayerTitle(ctx.current), ink, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), Modifier.padding(top = LayoutSpacing.Text))
        WholeWordsText(hourTimeLabel(ctx, ctx.current), ink, MaterialTheme.typography.labelLarge)
        PrayNowButton(ctx)
    }
}

/** The sanctuary curtain: its two halves carry the hours, and open on the current one. */
@Composable
private fun SanctuaryCurtainHome(ctx: HomeContext, modifier: Modifier) {
    val open = remember { Animatable(if (ctx.preview) 1f else 0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, tween(1400)) }
    if (LocalWideHome.current) {
        // The curtain takes the whole height, the date and the current hour's words stand beside it.
        WideHome(
            modifier,
            textShare = tuneCount("wide.textPercent", 44, 35..55) / 100f,
            text = {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                NowPanel(ctx)
            },
            picture = { WideCurtain(ctx, { open.value }, Modifier.weight(1f)) },
        )
        return
    }
    val density = LocalDensity.current
    // Nothing scrolls: the curtain takes the height left by the date.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / 400.dp).coerceAtLeast(1f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(LayoutSpacing.Item)).background(MaterialTheme.colorScheme.surface).semantics { isTraversalGroup = true }) {
                    val hours = ctx.schedule.timeline
                    val rod = LayoutSpacing.Text
                    val hourWide = tuneDp("hour.width", 72.dp)
                    val middleWide = tuneDp("middle.minWidth", 124.dp)
                    // Very large text would leave no opening between the two halves.
                    val hourScale = minOf(pageScale, 1.3f, (maxWidth - LayoutSpacing.Item * 3) / (tuneDp("hour.words", 64.dp) * 2 + middleWide))
                    // As wide as its text asks, while the opening keeps its own width.
                    val spare = (maxWidth - LayoutSpacing.Item * 3 - middleWide * hourScale) / 2
                    val half = maxOf(hourWide, minOf(hourWide * hourScale, spare)) + LayoutSpacing.Text
                    val middle = maxWidth - half * 2 - LayoutSpacing.Item * 2
                    val rows = (hours.size + 1) / 2
                    val room = maxHeight - rod - LayoutSpacing.Text
                    val cross = tuneDp("cross.size", 40.dp)
                    val crossed = room - cross - LayoutSpacing.Text >= tuneDp("cross.minHour", 56.dp) * hourScale * rows
                    val high = ((room - if (crossed) cross + LayoutSpacing.Text else 0.dp) / rows - 2.dp).coerceAtMost(tuneDp("hour.maxHeight", 110.dp))
                    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(pageScale, middle / middleWide))) {
                        CurtainOpening(ctx, Modifier.align(Alignment.Center).width(middle).fillMaxHeight().padding(top = rod + LayoutSpacing.Item, bottom = LayoutSpacing.Item).semantics { isTraversalGroup = true; traversalIndex = -1f })
                    }
                    // Each half covers half the width when closed and folds to its side as it opens.
                    CurtainCloth(half, rod) { open.value }
                    CompositionLocalProvider(LocalDensity provides Density(density.density, hourScale)) {
                        listOf(hours.take(rows) to Alignment.TopStart, hours.drop(rows) to Alignment.TopEnd).forEach { (side, place) ->
                            Column(
                                Modifier.align(place).width(half).fillMaxHeight().padding(start = 3.dp, end = 3.dp, top = rod + 2.dp).semantics { isTraversalGroup = true },
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (crossed) CopticCrossMark(CurtainGold, Modifier.padding(vertical = 3.dp).size(cross))
                                side.forEach { CurtainHour(ctx, it, high, Modifier.fillMaxWidth()) }
                            }
                        }
                    }
                }
            }
        }
    }
}
