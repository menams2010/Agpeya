package com.mina.agpeya

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.zIndex
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleStartEffect
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.dayKey
import com.mina.agpeya.domain.ChurchDay
import com.mina.agpeya.domain.ChurchSeason
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

@Composable
internal fun WinterHome(layout: AppLayoutStyle, ctx: HomeContext, modifier: Modifier) {
    CompositionLocalProvider(LocalDarkLook provides (MaterialTheme.colorScheme.onSurface.luminance() > 0.5f)) {
        when (layout) {
            AppLayoutStyle.BETHLEHEM_CAVE -> BethlehemCaveHome(ctx, modifier)
            AppLayoutStyle.KIAHK_NIGHTS -> KiahkNightsHome(ctx, modifier)
            AppLayoutStyle.CHRISTMAS_TREE -> ChristmasTreeHome(ctx, modifier)
            AppLayoutStyle.SNOW_GLOBE -> SnowGlobeHome(ctx, modifier)
            AppLayoutStyle.FROSTED_WINDOW -> FrostedWindowHome(ctx, modifier)
            AppLayoutStyle.SNOW_MODE -> SnowModeHome(ctx, modifier)
            AppLayoutStyle.BETHLEHEM_VILLAGE -> BethlehemVillageHome(ctx, modifier)
            AppLayoutStyle.GREETING_CARD -> GreetingCardHome(ctx, modifier)
            AppLayoutStyle.SNOW_STEPS -> SnowStepsHome(ctx, modifier)
            else -> SnowflakeHome(ctx, modifier)
        }
    }
}

private val Gold = Color(0xFFE9C46A)

private val Snow = Color(0xFFF4F7FB)

/** Snow under the moon: what is white by day is this in the dark look, so it doesn't dazzle. */
private val MoonSnow = Color(0xFFC2D2EA)

/** Whether the app is in its dark look; inside [NightColours] the colours no longer tell. */
private val LocalDarkLook = staticCompositionLocalOf { false }

/** Falling snow over the whole area, or beside the part [clear] of its width in the middle; a recent shake (milliseconds) makes it fall thicker and faster for a few seconds. */
@Composable
internal fun SnowFall(modifier: Modifier = Modifier, count: Int = 70, color: Color = Color.White, shakenAt: Long = 0L, flake: Float = 1f, clear: Float = 0f) {
    val flakes = remember(count) {
        val random = Random(7)
        List(count * 2) { floatArrayOf(random.nextFloat(), random.nextFloat(), 0.5f + random.nextFloat(), 1f + random.nextFloat() * 2.5f) }
    }
    val time by rememberInfiniteTransition(label = "snow").animateFloat(
        0f, 1f, infiniteRepeatable(tween(20_000, easing = LinearEasing)), label = "snowTime",
    )
    // Its own layer: what lies under the snow is not drawn again for every step of a flake.
    Canvas(modifier.graphicsLayer(clip = true)) {
        // Read while drawing, so the snow calms down again by itself.
        val burst = shakenAt > 0 && System.currentTimeMillis() - shakenAt < 4_000
        val shown = if (burst) flakes else flakes.take(count)
        shown.forEach { (x, y, speed, radius) ->
            val fall = (y + time * speed * (if (burst) 6f else 2f)) % 1f
            val drift = sin((fall * 6f + x * 10f).toDouble()).toFloat() * 8f
            drawCircle(color.copy(alpha = 0.85f), radius * flake * density, Offset((x * (1f - clear) + if (x < 0.5f) 0f else clear) * size.width + drift, fall * size.height))
        }
    }
}

/** When the phone was last shaken, in milliseconds, or 0. */
@Composable
internal fun rememberShake(enabled: Boolean): Long {
    val context = LocalContext.current
    var shakenAt by remember { mutableLongStateOf(0L) }
    LifecycleStartEffect(enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (!enabled || manager == null || sensor == null) return@LifecycleStartEffect onStopOrDispose { }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                val force = sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (force > 12f && now - shakenAt > 1_000) shakenAt = now
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onStopOrDispose { manager.unregisterListener(listener) }
    }
    return shakenAt
}

private val Night = Brush.verticalGradient(listOf(Color(0xFF0E1A3A), Color(0xFF1B2A55)))

/** Text on the night sky stays light in both looks. */
private val NightInk = Color(0xFFF1E9D8)

/** A home page that is night in both looks: its cards, words and buttons take the colours of the night sky. */
@Composable
private fun NightColours(content: @Composable () -> Unit) {
    val night = MaterialTheme.colorScheme.copy(
        surface = Color(0xD9223468),
        surfaceBright = Color(0xFF223468),
        onSurface = NightInk,
        surfaceVariant = Color(0xFF6B4A2E),
        onSurfaceVariant = NightInk,
        primary = Gold,
        onPrimary = CaveGround,
        outline = Gold,
        outlineVariant = Gold,
    )
    MaterialTheme(colorScheme = night, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalContentColor provides NightInk, content = content)
    }
}

private val CaveGround = Color(0xFF2A1B0F)

/** The star of Bethlehem: four rays of [arm] from its [middle], the upright ones longer. */
private fun nativityStar(middle: Offset, arm: Float) = Path().apply {
    moveTo(middle.x, middle.y - arm * 1.6f); lineTo(middle.x + arm * 0.2f, middle.y - arm * 0.2f)
    lineTo(middle.x + arm, middle.y); lineTo(middle.x + arm * 0.2f, middle.y + arm * 0.2f)
    lineTo(middle.x, middle.y + arm * 1.6f); lineTo(middle.x - arm * 0.2f, middle.y + arm * 0.2f)
    lineTo(middle.x - arm, middle.y); lineTo(middle.x - arm * 0.2f, middle.y - arm * 0.2f); close()
}

/** The star of Bethlehem in polished silver: each ray has a bright side and a shaded one. */
private fun DrawScope.silverStar(middle: Offset, arm: Float) {
    // A dark edge keeps the star clear of a light photo.
    drawPath(nativityStar(middle, arm), Color(0xFF46505C), style = Stroke(minOf(3.dp.toPx(), arm * 0.18f), join = StrokeJoin.Round))
    val long = arm * 1.6f
    val waist = arm * 0.2f
    val tips = listOf(Offset(0f, -long), Offset(arm, 0f), Offset(0f, long), Offset(-arm, 0f))
    val waists = listOf(Offset(waist, -waist), Offset(waist, waist), Offset(-waist, waist), Offset(-waist, -waist))
    tips.forEachIndexed { i, tip ->
        listOf(waists[(i + 3) % 4] to Color.White, waists[i] to Color(0xFFA3AFBD)).forEach { (side, shade) ->
            drawPath(
                Path().apply {
                    moveTo(middle.x, middle.y); lineTo(middle.x + side.x, middle.y + side.y)
                    lineTo(middle.x + tip.x, middle.y + tip.y); close()
                },
                shade,
            )
        }
    }
}

/** The star over the cave of Bethlehem, its light falling on the picture of the current hour. */
@Composable
private fun CaveScene(ctx: HomeContext, modifier: Modifier) {
    val wide = LocalWideHome.current
    BoxWithConstraints(modifier, contentAlignment = Alignment.BottomCenter) {
        // Too low for a picture that says anything: the star stands alone in the sky.
        val pictured = maxHeight >= tuneDp("scene.pictured", 100.dp)
        val high = maxHeight * (tuneCount("image.heightPercent", 68, 50..80) / 100f)
        val broad = minOf(high * 1.1f, maxWidth * 0.6f)
        val round = tuneCount("image.roundPercent", 26, 20..50)
        val shape = RoundedCornerShape(topStartPercent = round, topEndPercent = round, bottomStartPercent = 0, bottomEndPercent = 0)
        Canvas(Modifier.matchParentSize()) {
            val middle = size.width / 2
            val arm = minOf(15.dp.toPx(), size.height * 0.1f)
            val star = Offset(middle, arm * 1.7f)
            if (pictured) {
                val picture = Size(broad.toPx(), high.toPx())
                val cave = Size(minOf(picture.width * 1.6f, size.width * 0.96f), picture.height * 1.15f)
                val beam = Path().apply {
                    moveTo(middle - 4.dp.toPx(), star.y)
                    lineTo(middle + 4.dp.toPx(), star.y)
                    lineTo(middle + picture.width * 0.45f, size.height)
                    lineTo(middle - picture.width * 0.45f, size.height)
                    close()
                }
                drawPath(beam, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.05f)), star.y, size.height * 0.6f))
                // The rock of the cave, a dark dome over the ground.
                if (!wide) drawRect(Color(0xFF3A2716), Offset(0f, size.height * 0.75f), Size(size.width, size.height * 0.25f))
                drawArc(Color(0xFF120C07), 180f, 180f, true, Offset(middle - cave.width / 2, size.height - cave.height), Size(cave.width, cave.height * 2))
            }
            drawPath(nativityStar(star, arm), Color.White)
        }
        if (pictured) {
            HourPane(
                ctx.current,
                tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                Modifier.size(broad, high).clip(shape).border(tuneDp("image.borderWidth", 3.dp), Gold, shape)
                    .clearAndSetSemantics {}.clickable { ctx.open() },
            )
        }
    }
}

/** The words of a winter design on a phone on its side: the date with the days to Christmas, over the current hour and its button. */
@Composable
private fun WideWinterWords(ctx: HomeContext, accent: Color = Gold, button: @Composable () -> Unit = { PrayNowButton(ctx) }) {
    val type = MaterialTheme.typography
    ReadablePanel {
        TodayDateLine()
        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
        NativityCount()
    }
    ReadablePanel {
        FittedText(prayerTitle(ctx.current), type.titleLarge, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(hourTimeLabel(ctx, ctx.current), color = accent, style = type.labelLarge)
            button()
        }
    }
}

/** The cave on a phone on its side, beside the date and the current hour; all the hours stand in one row in the ground under them. */
@Composable
private fun WideCave(ctx: HomeContext, modifier: Modifier) {
    // The row of the hours with the edges round it.
    val ground = 12.dp + 38.dp * LocalDensity.current.fontScale.coerceAtMost(1.3f) + LayoutSpacing.Item * 2
    Box(modifier.fillMaxSize().wideNight(MaterialTheme.colorScheme.solidSurface, Night, CaveGround, ground)) {
        SnowFall(Modifier.matchParentSize().padding(bottom = ground), count = 30, color = NightInk.copy(alpha = 0.5f))
        NightColours {
            WideHome(
                Modifier,
                text = { WideWinterWords(ctx) },
                picture = { CaveScene(ctx, Modifier.fillMaxWidth().weight(1f)) },
                below = { HourPanels(ctx, ctx.schedule.timeline, pictures = false, low = false, cell = Color(0xFF4A3322), modifier = Modifier.fillMaxWidth(), ink = NightInk, outline = Gold, raised = true, across = 10) },
            )
        }
    }
}

@Composable
private fun BethlehemCaveHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        WideCave(ctx, modifier)
        return
    }
    val density = LocalDensity.current
    val dayHours = ctx.schedule.timeline
    // Nothing scrolls: the cave takes the height left by the date and the hours.
    BoxWithConstraints(modifier.fillMaxSize().background(Night)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        SnowFall(Modifier.matchParentSize(), count = 30, color = NightInk.copy(alpha = 0.5f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            NightColours {
                Column(Modifier.fillMaxSize()) {
                    ReadablePanel(Modifier.padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Item)) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                        if (page >= tuneDp("count.minPage", 490.dp)) NativityCount()
                    }
                    CaveScene(ctx, Modifier.fillMaxWidth().weight(1f).padding(top = LayoutSpacing.Text))
                    Column(
                        Modifier.fillMaxWidth().background(CaveGround).padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(prayerTitle(ctx.current), style = if (low) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(hourTimeLabel(ctx, ctx.current), color = Gold, style = MaterialTheme.typography.labelLarge)
                            }
                            PrayNowButton(ctx)
                        }
                        HourPanels(ctx, dayHours, pictures = false, low = low, cell = Color(0xFF4A3322), modifier = Modifier.fillMaxWidth(), ink = NightInk, outline = Gold, raised = true)
                    }
                }
            }
        }
    }
}

/** Sundays of Koiak that have begun, 0–4, counting today if it is one; none outside the month. */
private fun koiakSundays(day: ChurchDay): Int {
    if (day.coptic.month != 4) return 0
    val weekday = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) // 1 = Sunday
    val daysSinceSunday = (weekday - 1)
    val lastSunday = day.coptic.day - daysSinceSunday
    return if (lastSunday < 1) 0 else ((lastSunday - 1) / 7 + 1).coerceAtMost(4)
}

/** Days until the next 1 Koiak, the first day of the fourth month; the year ends with a short month of 5 or 6 days. */
private fun daysToKoiak(day: ChurchDay): Int {
    val date = day.coptic
    val shortMonth = if (date.year % 4 == 3) 6 else 5
    return when {
        date.month < 4 -> (4 - date.month) * 30 - date.day + 1
        date.month == 13 -> shortMonth - date.day + 1 + 90
        else -> (13 - date.month) * 30 - date.day + 1 + shortMonth + 90
    }
}

/** The four candles of the Sundays of Koiak, [lit] of them burning, the first where the reading starts. */
@Composable
private fun KoiakCandles(lit: Int, modifier: Modifier) {
    // Nothing moves while no candle burns.
    val flicker = if (lit == 0) null else rememberInfiniteTransition(label = "flame").animateFloat(0.8f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "flicker")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier) {
        val flame = flicker?.value ?: 1f
        val place = size.width / 4
        val wide = place * 0.5f
        val fire = Size(wide * 0.7f, minOf(wide * 1.3f, size.height * 0.3f))
        repeat(4) { i ->
            val middle = place * ((if (rtl) 3 - i else i) + 0.5f)
            val top = fire.height * 1.1f + (size.height - fire.height * 1.1f) * (if (i % 2 == 0) 0.2f else 0f)
            val burning = i < lit
            drawRoundRect(
                Color(0xFFF3E6C8).copy(alpha = if (burning) 1f else 0.35f),
                Offset(middle - wide / 2, top), Size(wide, size.height - top), CornerRadius(3.dp.toPx()),
            )
            if (burning) {
                val foot = top - fire.height * 0.08f
                drawCircle(
                    Brush.radialGradient(listOf(Color(0xFFFFC94D).copy(alpha = 0.45f * flame), Color.Transparent), Offset(middle, foot - fire.height / 2), fire.height),
                    fire.height, Offset(middle, foot - fire.height / 2),
                )
                val tall = fire.height * flame
                drawPath(
                    Path().apply {
                        moveTo(middle, foot - tall)
                        cubicTo(middle + fire.width * 0.2f, foot - tall * 0.65f, middle + fire.width * 0.75f, foot, middle, foot)
                        cubicTo(middle - fire.width * 0.75f, foot, middle - fire.width * 0.2f, foot - tall * 0.65f, middle, foot - tall)
                    },
                    Color(0xFFFFC94D),
                )
            }
        }
    }
}

/** The night of Koiak and its candles. A low space keeps the night and the candles only. */
@Composable
private fun KoiakCard(modifier: Modifier) {
    val day = rememberChurchDay()
    val candles = koiakSundays(day)
    val night = if (day.coptic.month == 4) stringResource(R.string.ui_kiahk_night, day.coptic.day) else stringResource(R.string.ui_kiahk_starts, daysToKoiak(day))
    BoxWithConstraints(
        modifier.clip(MaterialTheme.shapes.large).background(Brush.linearGradient(listOf(Color(0xFF3B1E54), Color(0xFF1E2550)))),
    ) {
        val textScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val slim = maxHeight < tuneDp("koiak.titled", 84.dp) * textScale
        val hailed = maxHeight >= tuneDp("koiak.hailed", 124.dp) * textScale
        Row(
            Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.CardPadding, vertical = if (slim) LayoutSpacing.Text else LayoutSpacing.Item),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                Text(night, color = NightInk, style = MaterialTheme.typography.labelLarge)
                if (!slim) Text(stringResource(R.string.ui_kiahk_title), color = NightInk, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (hailed) {
                    val style = MaterialTheme.typography.labelLarge
                    Text(
                        stringResource(R.string.ui_kiahk_hail), color = Gold, style = style, maxLines = 1,
                        autoSize = TextAutoSize.StepBased(minFontSize = style.fontSize * 0.6f, maxFontSize = style.fontSize),
                    )
                }
            }
            val said = stringResource(R.string.ui_kiahk_candles, candles)
            Column(
                Modifier.width(if (slim) 64.dp else tuneDp("candles.width", 120.dp)).fillMaxHeight().clearAndSetSemantics { contentDescription = said },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
            ) {
                KoiakCandles(candles, Modifier.fillMaxWidth().weight(1f))
                if (hailed) Text(said, color = NightInk, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The current hour: its picture beside its name and button; a low card leaves the picture out. */
@Composable
private fun KiahkHour(ctx: HomeContext, low: Boolean, modifier: Modifier) {
    @Composable
    fun Words(modifier: Modifier) = Column(modifier) {
        Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Text(prayerTitle(ctx.current), style = if (low) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
    BoxWithConstraints(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.Item)) {
        val pictured = maxHeight >= tuneDp("hour.pictured", 132.dp) * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val side = minOf(maxHeight, maxWidth * (if (LocalWideHome.current) tuneCount("wide.imagePercent", 59, 30..70) else tuneCount("image.widthPercent", 46, 30..60)) / 100f)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
            if (pictured) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    Words(Modifier)
                    PrayNowButton(ctx)
                }
                HourPane(
                    ctx.current,
                    tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                    Modifier.size(side).clip(RoundedCornerShape(WholePictureCorner)).clearAndSetSemantics {}.clickable { ctx.open() },
                )
            } else {
                Words(Modifier.weight(1f))
                PrayNowButton(ctx)
            }
        }
    }
}

/** The nights of Koiak on a phone on its side: the date over the night's card, beside the current hour, and all the hours in one row under them. */
@Composable
private fun WideKiahk(ctx: HomeContext, modifier: Modifier) {
    val colours = MaterialTheme.colorScheme
    WideHome(
        modifier,
        textShare = tuneCount("wide.textPercent", 45, 44..60) / 100f,
        text = {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
            }
            KoiakCard(Modifier.fillMaxWidth().weight(1f))
        },
        picture = { KiahkHour(ctx, low = false, Modifier.fillMaxWidth().weight(1f)) },
        below = { HourPanels(ctx, ctx.schedule.timeline, pictures = false, low = false, cell = colours.solidSurface, modifier = Modifier.fillMaxWidth(), ink = colours.onSurface, outline = colours.primary, raised = true, across = 10) },
    )
}

@Composable
private fun KiahkNightsHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        WideKiahk(ctx, modifier)
        return
    }
    val density = LocalDensity.current
    val monthHours = ctx.schedule.timeline
    // Nothing scrolls: the night's card and the current hour share the height left by the date and the hours.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                }
                if (page >= tuneDp("koiak.wholePage", 595.dp)) {
                    KoiakCard(Modifier.fillMaxWidth().weight(tuneCount("koiak.sharePercent", 80, 50..120) / 100f))
                } else if (page >= tuneDp("koiak.minPage", 480.dp)) {
                    KoiakCard(Modifier.fillMaxWidth().height(tuneDp("koiak.slimHeight", 48.dp) * pageScale.coerceAtLeast(1f)))
                }
                KiahkHour(ctx, low, Modifier.fillMaxWidth().weight(1f))
                HourPanels(
                    ctx, monthHours, pictures = false, low = low, cell = MaterialTheme.colorScheme.solidSurface, modifier = Modifier.fillMaxWidth(),
                    ink = MaterialTheme.colorScheme.onSurface, outline = MaterialTheme.colorScheme.primary, raised = true,
                )
            }
        }
    }
}

/** The Christmas countdown as a line of the date card. */
@Composable
private fun NativityCount() {
    val days = rememberChurchDay().daysToNativity
    Text(
        if (days == 0) stringResource(R.string.ui_merry_christmas) else pluralStringResource(R.plurals.ui_days_to_nativity, days, days),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
    )
}

/** How many of [hours] hours hang in each row of the tree, from the top: never fewer in a row than in the one over it. */
internal fun treeRows(hours: Int): List<Int> = when (hours) {
    4 -> listOf(1, 3)
    7 -> listOf(1, 2, 4)
    8 -> listOf(1, 3, 4)
    else -> {
        val rows = mutableListOf<Int>()
        while (rows.sum() < hours) rows += rows.size + 1
        // What is too much comes off the longest rows, the upper ones first.
        while (rows.sum() > hours) rows[rows.indexOf(rows.max())]--
        rows
    }
}

/** The tree: one hour hangs in its first row, two in the second and so on, each with its name and time under its picture. */
@Composable
private fun HourTree(ctx: HomeContext, hours: List<String>, modifier: Modifier) {
    val density = LocalDensity.current
    val wanted = density.fontScale.coerceAtMost(1.3f)
    val rows = buildList {
        var from = 0
        treeRows(hours.size).forEach { add(hours.subList(from, from + it)); from += it }
    }
    val zoom = tuneCount("image.zoomPercent", 112, 100..150) / 100f
    BoxWithConstraints(modifier) {
        val small = maxHeight < tuneDp("tree.small", 262.dp)
        // On a phone on its side the star and the trunk leave the height to the pictures.
        val wideHome = LocalWideHome.current
        val star = if (small) 22.dp else if (wideHome) tuneDp("wide.starHeight", 36.dp) else tuneDp("star.height", 56.dp)
        val trunk = if (small) 6.dp else if (wideHome) 8.dp else 14.dp
        val high = (maxHeight - star - trunk) / rows.size
        val wide = minOf(maxWidth / maxOf(rows.size, rows.last().size, 2), 132.dp)
        // On a very low page the letters get smaller rather than lose the foot of the time.
        val textScale = minOf(wanted, (high - 8.dp) / 34.dp).coerceAtLeast(0.7f)
        val label = minOf(high - 4.dp, 34.dp * textScale + 4.dp)
        val picture = minOf(high - label - 8.dp, wide - LayoutSpacing.Item, tuneDp("image.maxSize", 96.dp))
        val pictured = picture >= tuneDp("image.minSize", 24.dp)
        Canvas(Modifier.matchParentSize()) {
            val middle = size.width / 2
            val foot = size.height - trunk.toPx()
            val sky = Offset(middle, star.toPx() * 0.5f)
            val tiers = rows.indices.map { row ->
                val half = minOf(wide.toPx() * maxOf(row + 1, rows[row].size) / 2 + 10.dp.toPx(), middle)
                val bottom = star.toPx() + high.toPx() * (row + 1)
                val top = if (row == 0) star.toPx() * 0.7f else star.toPx() + high.toPx() * (row - 0.35f)
                // The branches start wide enough for the hours of their row.
                val shoulder = if (row == 0) 0f else half * 0.35f
                Path().apply {
                    moveTo(middle - shoulder, top); lineTo(middle + shoulder, top); lineTo(middle + half, bottom)
                    lineTo(middle - half, bottom); close()
                }
            }
            // Behind the tree: rays from the star down its sides, clear of the date above, and a light around the branches that fades outwards.
            val reach = (foot - sky.y) * 1.05f
            val beam = Brush.radialGradient(listOf(Color.White, Color(0xB3FFFFFF), Color(0x00FFFFFF)), sky, reach)
            for (ray in 0..12) {
                val angle = ray * (2 * PI / 24)
                val spread = 0.055
                drawPath(
                    Path().apply {
                        moveTo(sky.x, sky.y)
                        lineTo(sky.x + reach * cos(angle - spread).toFloat(), sky.y + reach * sin(angle - spread).toFloat())
                        lineTo(sky.x + reach * cos(angle + spread).toFloat(), sky.y + reach * sin(angle + spread).toFloat())
                        close()
                    },
                    beam, alpha = 0.6f,
                )
            }
            listOf(46 to Color(0x1AA9C4E8), 38 to Color(0x26B5CDEC), 30 to Color(0x33C9DBF2), 22 to Color(0x4DDCE8FA), 14 to Color(0x66F0F6FF), 7 to Color(0xA6FFFFFF)).forEach { (width, light) ->
                tiers.forEach { drawPath(it, light, style = Stroke(width.dp.toPx(), join = StrokeJoin.Round)) }
            }
            drawRect(Color(0xFF6B4423), Offset(middle - 18.dp.toPx(), foot - 1f), Size(36.dp.toPx(), trunk.toPx() + 1f))
            // From the lowest branches up, each tier over the one below it.
            for (row in rows.indices.reversed()) drawPath(tiers[row], if (row % 2 == 0) Color(0xFF2E6B45) else Color(0xFF27603C))
            // A faint triangle of the same light falls over the branches.
            drawPath(
                Path().apply {
                    moveTo(middle - 5.dp.toPx(), sky.y); lineTo(middle + 5.dp.toPx(), sky.y)
                    lineTo(size.width + 12.dp.toPx(), foot); lineTo(-12.dp.toPx(), foot); close()
                },
                Brush.verticalGradient(listOf(Color(0x80FFFFFF), Color(0x26FFFFFF), Color(0x0DFFFFFF)), sky.y, foot),
            )
            val glow = star.toPx() * 1.1f
            drawCircle(Brush.radialGradient(listOf(Color.White, Color(0x99C3D3E8), Color(0x00C3D3E8)), sky, glow), glow, sky)
            silverStar(sky, star.toPx() * 0.3f)
        }
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(Modifier.fillMaxWidth().padding(top = star), horizontalAlignment = Alignment.CenterHorizontally) {
                rows.forEach { row ->
                    Row(Modifier.height(high)) {
                        row.forEach { key ->
                            val now = key == ctx.current
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (now) FontWeight.Bold else null)
                            val chip = RoundedCornerShape(LayoutSpacing.Text)
                            Column(
                                // The outline goes on the picture and the label, not around the whole button.
                                Modifier.width(wide).fillMaxHeight().hourButton(ctx, key, outline = Color.Transparent, shape = chip).padding(start = 2.dp, end = 2.dp, bottom = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                if (pictured) {
                                    HourPane(
                                        key, zoom,
                                        Modifier.size(if (now) picture else maxOf(picture * 0.86f, tuneDp("image.minSize", 24.dp))).clip(CircleShape)
                                            // A light line parts the red ring from the green.
                                            .then(if (now) Modifier.border(1.5.dp, Color.White, CircleShape).padding(1.5.dp).clip(CircleShape) else Modifier)
                                            .border(if (now) tuneDp("now.borderWidth", 3.dp) else 2.dp, if (now) TreeRed else Gold, CircleShape),
                                    )
                                }
                                Column(
                                    Modifier.widthIn(max = tuneDp("label.maxWidth", 74.dp) * textScale.coerceAtLeast(1f)).fillMaxWidth().height(label).clip(chip).background(MaterialTheme.colorScheme.solidSurface)
                                        .then(if (now) Modifier.border(tuneDp("now.borderWidth", 3.dp), TreeRed, chip) else Modifier).padding(horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val ink = MaterialTheme.colorScheme.onSurface
                                    WholeWordsText(shortHourName(shortPrayerTitle(key), false), ink, style)
                                    WholeWordsText(ctx.time(key), ink, style)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The red of the current ornament, clear on light labels and on dark ones; on the green tree it needs a light line around it. */
private val TreeRed = Color(0xFFE5483A)

/** The tree on a phone on its side, as high as the screen beside the date and the current hour with its picture. */
@Composable
private fun WideTree(ctx: HomeContext, modifier: Modifier) {
    val textShare = tuneCount("wide.textPercent", 45, 44..60) / 100f
    Row(
        modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
    ) {
        Column(Modifier.weight(textShare).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            ReadablePanel {
                TodayDateLine()
                LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                NativityCount()
            }
            KiahkHour(ctx, low = false, Modifier.fillMaxWidth().weight(1f))
        }
        // The light spreads past the tree, but behind the cards.
        HourTree(ctx, ctx.schedule.timeline, Modifier.weight(1f - textShare).fillMaxHeight().zIndex(-1f))
    }
}

@Composable
private fun ChristmasTreeHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        WideTree(ctx, modifier)
        return
    }
    val density = LocalDensity.current
    val treeHours = ctx.schedule.timeline
    // Nothing scrolls: the tree takes the height left by the date and the current hour.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the tree's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(if (page < tuneDp("title.onePage", 520.dp)) LayoutSpacing.Text else LayoutSpacing.Item),
            ) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                    if (page >= tuneDp("count.minPage", 580.dp)) NativityCount()
                }
                // The light spreads past the tree, but behind the cards.
                HourTree(ctx, treeHours, Modifier.fillMaxWidth().weight(1f).zIndex(-1f))
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    PrayNowButton(ctx)
                }
            }
        }
    }
}

/** The glass globe on its wooden neck: the whole picture of the current hour stands in the snow inside it. */
@Composable
private fun SnowGlobe(ctx: HomeContext, shakenAt: Long, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.BottomCenter) {
        val neck = tuneDp("globe.neck", 16.dp)
        val globe = minOf(maxHeight - neck, maxWidth * (tuneCount("globe.widthPercent", 84, 50..100) / 100f))
        // Too low for a picture that says anything.
        if (globe < tuneDp("scene.pictured", 48.dp)) return@BoxWithConstraints
        val rim = 4.dp
        Canvas(Modifier.size(globe, neck * 2)) {
            drawPath(
                Path().apply {
                    moveTo(size.width * 0.2f, 0f); lineTo(size.width * 0.8f, 0f)
                    lineTo(size.width * 0.88f, size.height); lineTo(size.width * 0.12f, size.height); close()
                },
                Brush.verticalGradient(listOf(Color(0xFF5A3A17), Color(0xFF9A6A2C), GlobeWood)),
            )
        }
        Box(Modifier.padding(bottom = neck).size(globe).clip(CircleShape).clearAndSetSemantics {}.clickable { ctx.open(ctx.current) }) {
            BlurredHourArt(ctx.current, 0.25f, Modifier.fillMaxSize())
            // Measured from the clear glass inside the rim, so the round glass leaves the crosses in the picture's corners whole.
            HourPane(
                ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f,
                Modifier.align(Alignment.Center).size((globe - rim * 2) * (tuneCount("image.sizePercent", 79, 50..80) / 100f)).clip(RoundedCornerShape(26)),
            )
            Canvas(Modifier.fillMaxSize()) {
                val ground = size.height * 0.87f
                drawPath(
                    Path().apply {
                        moveTo(0f, ground); quadraticTo(size.width * 0.3f, ground - size.height * 0.05f, size.width * 0.55f, ground)
                        quadraticTo(size.width * 0.8f, ground + size.height * 0.03f, size.width, ground - size.height * 0.02f)
                        lineTo(size.width, size.height); lineTo(0f, size.height); close()
                    },
                    Snow,
                )
            }
            // A small globe holds fewer and smaller flakes, so the picture stays clear.
            SnowFall(Modifier.fillMaxSize(), count = (globe.value / 7).toInt().coerceIn(6, 40), shakenAt = shakenAt, flake = (globe / 200.dp).coerceIn(0.4f, 1f))
            // The glass: a pale rim, and light on its left, beside the picture.
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(0.86f to Color.Transparent, 1f to Color(0x66DCE8FA)))
                drawCircle(Color(0xFFB8C6E0), size.minDimension / 2 - rim.toPx() / 2, style = Stroke(rim.toPx()))
                val inset = size.width * 0.045f
                drawArc(
                    Color(0xB3FFFFFF), 160f, 42f, false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2),
                    style = Stroke(size.width * 0.018f, cap = StrokeCap.Round),
                )
            }
        }
    }
}

/** The wood of the globe's base; light words read well on it. */
private val GlobeWood = Color(0xFF7A521A)

private val GlobeBase = Brush.verticalGradient(listOf(GlobeWood, Color(0xFF54360F)))

/** The snow globe on a phone on its side: it stands beside the words, on a base as wide as the page that holds the hours in one row. */
@Composable
private fun WideSnowGlobe(ctx: HomeContext, shakenAt: Long, modifier: Modifier) {
    Box(modifier.fillMaxSize().wideNight(MaterialTheme.colorScheme.solidSurface, Night)) {
        SnowFall(Modifier.matchParentSize(), count = 25, color = NightInk.copy(alpha = 0.6f))
        NightColours {
            Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item)) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section)) {
                    Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = LayoutSpacing.Item), verticalArrangement = SpreadAtLeast(LayoutSpacing.Item)) { WideWinterWords(ctx) }
                    SnowGlobe(ctx, shakenAt, Modifier.weight(1f).fillMaxHeight())
                }
                HourPanels(
                    ctx, ctx.schedule.timeline, pictures = false, low = false, cell = Color(0xFF3F280B),
                    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(GlobeBase).padding(horizontal = LayoutSpacing.Item, vertical = LayoutSpacing.Text), ink = NightInk, outline = Gold, raised = true, across = 10,
                )
            }
        }
    }
}

/** The snow globe: the current hour inside the glass, and all the hours on its wooden base. */
@Composable
private fun SnowGlobeHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val shakenAt = rememberShake(!ctx.preview)
    if (LocalWideHome.current) {
        WideSnowGlobe(ctx, shakenAt, modifier)
        return
    }
    val globeHours = ctx.schedule.timeline
    // Nothing scrolls: the globe takes the height left by the date and the base.
    BoxWithConstraints(modifier.fillMaxSize().background(Night)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        SnowFall(Modifier.matchParentSize(), count = 25, color = NightInk.copy(alpha = 0.6f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            NightColours {
                Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item)) {
                    ReadablePanel {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                        if (page >= tuneDp("count.minPage", 560.dp)) NativityCount()
                    }
                    SnowGlobe(ctx, shakenAt, Modifier.fillMaxWidth().weight(1f).padding(top = LayoutSpacing.Text))
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(GlobeBase)
                            .padding(horizontal = LayoutSpacing.Item, vertical = if (low) LayoutSpacing.Text else LayoutSpacing.Item),
                        verticalArrangement = Arrangement.spacedBy(if (low) LayoutSpacing.Text else LayoutSpacing.Item),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(hourTimeLabel(ctx, ctx.current), color = Color(0xFFFFE3A0), style = MaterialTheme.typography.labelLarge)
                            }
                            PrayNowButton(ctx)
                        }
                        HourPanels(ctx, globeHours, pictures = false, low = low, cell = Color(0xFF3F280B), modifier = Modifier.fillMaxWidth(), ink = NightInk, outline = Gold, raised = true)
                        if (page >= tuneDp("hint.minPage", 640.dp)) {
                            Text(stringResource(R.string.ui_shake_snow), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

private val WindowWood = Color(0xFF6B4423)

/** Frosted glass; dark words read well on it in both looks. */
private val Ice = Color(0xFFE6EEF8)

/** The wooden window: the whole picture of the current hour behind the large pane, and every hour a block of snow under it. */
@Composable
private fun FrostedWindow(ctx: HomeContext, hours: List<String>, low: Boolean, modifier: Modifier) {
    val dark = LocalDarkLook.current
    val ice = if (dark) Color(0xFF516CA0) else Ice
    val sky = if (dark) Color(0xFF263B6B) else Color(0xFFB4CBE8)
    val frost = if (dark) listOf(Color(0x99C2D2EA), Color(0x4DC2D2EA), Color(0x00C2D2EA)) else listOf(Color(0xE6FFFFFF), Color(0x80EAF2FC), Color(0x00EAF2FC))
    val arch = if (low) 0.dp else if (LocalWideHome.current) tuneDp("wide.arch", 28.dp) else tuneDp("window.arch", 40.dp)
    val frame = if (low) LayoutSpacing.Text else 10.dp
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = LayoutSpacing.Text).drawBehind {
                // The top of the frame is a low arch, or straight on a low page.
                val rise = if (arch > 0.dp) (arch + frame).toPx() else 0f
                drawPath(
                    Path().apply {
                        moveTo(0f, rise); quadraticTo(size.width / 2, -rise, size.width, rise)
                        lineTo(size.width, size.height); lineTo(0f, size.height); close()
                    },
                    WindowWood,
                )
            }.padding(start = frame, end = frame, top = frame, bottom = frame),
        ) {
            if (arch > 0.dp) {
                Canvas(Modifier.fillMaxWidth().height(arch)) {
                    val glass = Path().apply { moveTo(0f, size.height); quadraticTo(size.width / 2, -size.height, size.width, size.height); close() }
                    drawPath(glass, Brush.verticalGradient(listOf(sky, ice)))
                    clipPath(glass) {
                        val foot = Offset(size.width / 2, size.height)
                        for (bar in 1..5) {
                            val x = size.width * bar / 6f
                            drawLine(WindowWood, foot, Offset(foot.x + (x - foot.x) * 1.4f, 0f), 5.dp.toPx())
                        }
                        drawCircle(WindowWood, size.height * 0.35f, foot)
                    }
                }
                Spacer(Modifier.height(LayoutSpacing.Text))
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).background(ice).clipToBounds()) {
                if (maxHeight < tuneDp("scene.pictured", 56.dp)) {
                    // Too low for a picture that says anything: a row of plain panes.
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.verticalGradient(listOf(sky, ice)))
                        for (bar in 1..4) drawLine(WindowWood, Offset(size.width * bar / 5, 0f), Offset(size.width * bar / 5, size.height), 5.dp.toPx())
                    }
                    return@BoxWithConstraints
                }
                Box(Modifier.fillMaxSize().clearAndSetSemantics {}.clickable { ctx.open() }) {
                    WholeHourPicture(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize())
                    // Frost gathers in the corners of the glass, as far as the picture in the middle leaves room.
                    Canvas(Modifier.fillMaxSize()) {
                        val room = if (size.width > size.height * 1.15f) (size.width - size.height) / 2 else 0f
                        val reach = minOf(size.width * 0.3f, size.height * 0.8f, room * 1.2f).coerceAtLeast(16.dp.toPx())
                        listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height)).forEach { corner ->
                            drawCircle(Brush.radialGradient(frost, corner, reach), reach, corner)
                        }
                    }
                    SnowFall(Modifier.fillMaxSize(), count = if (low) 15 else 30, color = if (dark) MoonSnow else Color.White, flake = if (low) 0.7f else 1f)
                }
            }
            Spacer(Modifier.height(LayoutSpacing.Text))
            HourPanels(
                ctx, hours, pictures = false, low = low, cell = Color.Transparent, modifier = Modifier.fillMaxWidth(),
                ink = if (dark) Color.White else SnowInk, outline = if (dark) Gold else SnowOutline, top = Modifier.snowBlock(LayoutSpacing.Text, 4.dp, dark), rowGap = LayoutSpacing.Item,
            )
        }
        // The sill, with snow lying on it.
        Canvas(Modifier.fillMaxWidth().height(if (low) 12.dp else LayoutSpacing.Section)) {
            drawRoundRect(WindowWood, Offset(0f, size.height * 0.3f), Size(size.width, size.height * 0.7f), CornerRadius(4.dp.toPx()))
            val step = size.width / 6
            drawPath(
                Path().apply {
                    moveTo(LayoutSpacing.Text.toPx(), size.height * 0.55f)
                    for (k in 0 until 6) {
                        val end = if (k == 5) size.width - LayoutSpacing.Text.toPx() else step * (k + 1)
                        quadraticTo(step * (k + 0.5f), if (k % 2 == 0) -size.height * 0.35f else size.height * 0.05f, end, size.height * (if (k == 5) 0.55f else 0.3f))
                    }
                    close()
                },
                if (dark) MoonSnow else Snow,
            )
        }
    }
}

@Composable
private fun FrostedWindowHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        // On a phone on its side the window is as high as the screen, beside the words.
        WideHome(
            modifier,
            textShare = tuneCount("wide.textPercent", 45, 44..60) / 100f,
            text = { WideWinterWords(ctx, MaterialTheme.colorScheme.primary) { SnowPrayButton(ctx) } },
            picture = { FrostedWindow(ctx, ctx.schedule.timeline, low = false, Modifier.fillMaxWidth().weight(1f)) },
        )
        return
    }
    val density = LocalDensity.current
    val windowHours = ctx.schedule.timeline
    // Nothing scrolls: the window takes the height left by the date and the current hour.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(if (low) LayoutSpacing.Text else LayoutSpacing.Item),
            ) {
                ReadablePanel {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                    if (page >= tuneDp("count.minPage", 580.dp)) NativityCount()
                }
                FrostedWindow(ctx, windowHours, low, Modifier.fillMaxWidth().weight(1f))
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    SnowPrayButton(ctx)
                }
            }
        }
    }
}

private const val HOME_PREFS = "agpeya_home"
private const val SNOW_ALWAYS = "snow_always"

private val SnowSeasons = setOf(ChurchSeason.NATIVITY_FAST, ChurchSeason.KIAHK, ChurchSeason.NATIVITY)

/** Snow lying on top of a card whose corners have the radius [corner]: it rises above the edge, so nothing in the card is covered. At [night] it is as blue as snow under the moon. */
private fun Modifier.snowOnTop(corner: Dp, depth: Dp, night: Boolean = false) = drawBehind {
    val from = corner.toPx() * 0.55f
    val wide = size.width - from * 2
    if (wide <= 0f) return@drawBehind
    val high = depth.toPx()
    val edge = corner.toPx() * 0.1f
    val heaps = (wide / (high * 7)).toInt().coerceIn(2, 9)
    val step = wide / heaps
    val snow = Path().apply {
        moveTo(from, edge)
        for (heap in 0 until heaps) {
            val top = if (heap % 3 == 1) -high * 1.5f else -high * 1.1f
            val end = if (heap == heaps - 1) edge else -high * 0.5f
            quadraticTo(from + step * (heap + 0.45f), top, from + step * (heap + 1), end)
        }
        lineTo(from + wide - edge * 2, 0f); lineTo(from + edge * 2, 0f); close()
    }
    // A fine blue edge keeps white snow in sight on a light photo.
    drawPath(snow, Color(0x808FA9CC), style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
    val fall = if (night) listOf(Color(0xFFDCE7F7), Color(0xFFC2D2EA), Color(0xFF8FA8CE)) else listOf(Color.White, Color.White, Color(0xFFC3D4EA))
    drawPath(snow, Brush.verticalGradient(fall, -high, edge.coerceAtLeast(1f)))
}

/** Dark words and the outline of the current hour on a white block of snow. */
private val SnowInk = Color(0xFF1F2A44)
private val SnowOutline = Color(0xFF1746A2)

/** The blue shade of snow, dark enough for the lines of a switch. */
private val SnowShade = Color(0xFF5F7DAE)

/** A button cut from a block of snow: a white front, blue in its shade, on a thicker foot, with loose snow [depth] high on top. At [night] the front lies in blue shadow. */
private fun Modifier.snowBlock(corner: Dp, depth: Dp, night: Boolean) = snowOnTop(corner, depth, night).drawBehind {
    // Drawn over the foot of the loose snow, so the two are one piece.
    val round = CornerRadius(corner.toPx())
    val front = if (night) listOf(Color(0xFF6480B4), Color(0xFF516CA0), Color(0xFF425C90)) else listOf(Color.White, Color(0xFFF1F6FC), Color(0xFFD3E0F1))
    drawRoundRect(if (night) Color(0xFF1B2D57) else Color(0xFF8AA2C6), Offset(0f, 3.dp.toPx()), size, round)
    drawRoundRect(Brush.verticalGradient(front), cornerRadius = round)
}

/** The button of the current hour, a block of snow like the hours. */
@Composable
private fun SnowPrayButton(ctx: HomeContext) {
    val night = LocalDarkLook.current
    Box(
        Modifier.snowBlock(LayoutSpacing.Item, 4.dp, night).clip(RoundedCornerShape(LayoutSpacing.Item)).clickable(role = Role.Button) { ctx.open() }
            .heightIn(min = 48.dp).padding(horizontal = LayoutSpacing.CardPadding),
        contentAlignment = Alignment.Center,
    ) { Text(stringResource(R.string.ui_pray_now), color = if (night) Color.White else SnowInk, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SnowModeHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE) }
    var always by remember { mutableStateOf(prefs.getBoolean(SNOW_ALWAYS, false)) }
    var used by remember { mutableStateOf(false) }
    val snowing = always || rememberChurchDay().season in SnowSeasons
    val snowHours = ctx.schedule.timeline
    // Behind the cards and well apart from the words, which are light in the dark look.
    val night = LocalDarkLook.current
    val flakes = if (night) Color(0xFF5E76A6) else Color(0xFFB8C6E0)

    // The cards let the photo through less than elsewhere, so they stand up beside the blocks of snow.
    val frost = if (night) Color(0xFF7C9CD6).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.5f)
    val ink = if (night) Color.White else SnowInk
    val line = if (night) Gold else SnowOutline
    val cards = MaterialTheme.shapes.large

    @Composable
    fun Picture(cap: Modifier, low: Boolean) {
        Box(cap.fillMaxSize().clip(RoundedCornerShape(28.dp)).clearAndSetSemantics {}.clickable { ctx.open() }) {
            WholeHourPicture(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize())
            // Few flakes, at the sides, so none lies on a face.
            if (snowing) SnowFall(Modifier.fillMaxSize(), count = if (low) 8 else 14, flake = if (low) 0.7f else 1f, clear = 0.7f, color = if (night) MoonSnow else Color.White)
        }
    }

    @Composable
    fun Now(cap: Modifier) {
        Row(
            cap.fillMaxWidth().clip(cards).background(frost).background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            SnowPrayButton(ctx)
        }
    }

    @Composable
    fun Hours(low: Boolean, across: Int) {
        HourPanels(
            ctx, snowHours, pictures = false, low = low, cell = Color.Transparent, modifier = Modifier.fillMaxWidth(),
            ink = ink, outline = line, top = Modifier.snowBlock(LayoutSpacing.Text, 4.dp, night), rowGap = LayoutSpacing.Item, across = across,
        )
    }

    @Composable
    fun Always(cap: Modifier) {
        Row(
            cap.fillMaxWidth().clip(cards).background(frost).background(MaterialTheme.colorScheme.surface)
                .toggleable(always, enabled = !ctx.preview, role = Role.Switch) {
                    always = it
                    used = true
                    prefs.edit { putBoolean(SNOW_ALWAYS, it) }
                }.heightIn(min = 48.dp).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("❄ " + stringResource(R.string.ui_snow_always), style = MaterialTheme.typography.labelLarge)
            }
            Switch(
                checked = always, onCheckedChange = null, enabled = !ctx.preview,
                colors = if (night) SwitchDefaults.colors(
                    checkedThumbColor = SnowInk, checkedTrackColor = Color(0xFFC2D2EA), checkedBorderColor = Color(0xFFC2D2EA),
                    uncheckedThumbColor = Color(0xFFA9BFE2), uncheckedTrackColor = Color(0xFF1B2D57), uncheckedBorderColor = Color(0xFFA9BFE2),
                ) else SwitchDefaults.colors(
                    checkedThumbColor = Color.White, checkedTrackColor = SnowOutline, checkedBorderColor = SnowOutline,
                    uncheckedThumbColor = SnowShade, uncheckedTrackColor = Color.White, uncheckedBorderColor = SnowShade,
                ),
            )
        }
    }

    if (LocalWideHome.current) {
        // The snow lies in the gap over a card; lower snow leaves the cards apart.
        val cap = Modifier.snowOnTop(28.dp, 5.dp, night)
        Box(modifier.fillMaxSize()) {
            if (snowing) SnowFall(Modifier.matchParentSize(), count = 50, color = flakes)
            WideHome(
                Modifier,
                text = {
                    ReadablePanel(cap.background(frost, cards)) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                        NativityCount()
                    }
                    Now(cap)
                    Always(cap)
                },
                picture = { Box(Modifier.fillMaxWidth().weight(1f)) { Picture(cap, low = false) } },
                below = { Hours(low = false, across = 10) },
            )
        }
        return
    }
    // Nothing scrolls: the picture takes the height left by the cards.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        val cap = Modifier.snowOnTop(28.dp, if (low) 4.dp else 9.dp, night)
        if (snowing) SnowFall(Modifier.matchParentSize(), count = 50, color = flakes)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(if (low) LayoutSpacing.Item else LayoutSpacing.Section),
            ) {
                ReadablePanel(cap.background(frost, cards)) {
                    TodayDateLine()
                    LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                    if (page >= tuneDp("count.minPage", 640.dp)) NativityCount()
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    // Too low for a picture that says anything.
                    if (maxHeight < tuneDp("scene.pictured", 56.dp)) return@BoxWithConstraints
                    Picture(cap, low)
                }
                Now(cap)
                Hours(low, across = 5)
                // While it is on, or was just turned off, it always shows, so the snow can be stopped on any page.
                if (always || used || page >= tuneDp("switch.minPage", 490.dp)) {
                    Always(cap)
                }
            }
        }
    }
}

private val VillageWood = Color(0xFF5C3A22)
private val VillageLight = Color(0xFFFFD166)

/** The front of a house: walls under a gable [roof] pixels high. */
private fun houseShape(roof: Float) = GenericShape { size, _ ->
    moveTo(size.width / 2, 0f); lineTo(size.width, roof); lineTo(size.width, size.height); lineTo(0f, size.height); lineTo(0f, roof); close()
}

/** Snow on both slopes of a gable [roof] pixels high. */
private fun DrawScope.gableSnow(roof: Float, depth: Float, white: Color) {
    val snow = Path().apply {
        moveTo(0f, roof); lineTo(size.width / 2, 0f); lineTo(size.width, roof)
        lineTo(size.width, roof + depth); lineTo(size.width / 2, depth * 1.4f); lineTo(0f, roof + depth); close()
    }
    drawPath(snow, white)
    // A blue edge keeps a white roof clear of the white ground.
    drawPath(snow, Color(0xFF8FA9CC), style = Stroke(1.5.dp.toPx(), join = StrokeJoin.Round))
}

/** The village: a house for each hour, [across] in a row. Only the current hour's loft window is lit; the hours prayed today carry a check mark. */
@Composable
private fun VillageHouses(ctx: HomeContext, hours: List<String>, low: Boolean, modifier: Modifier, across: Int = 5) {
    val density = LocalDensity.current
    val prayed = rememberHistory(ctx.preview).prayedOn(dayKey())
    val prayedText = stringResource(R.string.ui_prayed)
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val rows = hours.chunked(across)
    val white = if (LocalDarkLook.current) MoonSnow else Color.White
    val roof = if (low) 16.dp else tuneDp("house.roof", 26.dp)
    val shape = remember(density.density, roof) { houseShape(roof.value * density.density) }
    val edge = if (low) 3.dp else LayoutSpacing.Text
    BoxWithConstraints(modifier) {
        val columns = rows.first().size
        val wide = (maxWidth - LayoutSpacing.Text * (columns - 1)) / columns
        // On a narrow house the longest names take two lines rather than small letters.
        val narrow = across <= 5 && wide < tuneDp("panel.minWidth", 66.dp) * textScale.coerceAtLeast(1f)
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(verticalArrangement = Arrangement.spacedBy(if (low) 4.dp else LayoutSpacing.Text)) {
                rows.forEach { row ->
                    val lines = if (narrow && row.any { ' ' in shortPrayerTitle(it) }) 3 else 2
                    Row(Modifier.fillMaxWidth().height(roof + edge * 2 + 19.dp * textScale * lines), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                        // A row of fewer hours stands in the middle, as wide as the others.
                        val beside = (columns - row.size) / 2f
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                        row.forEach { key ->
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                            Column(
                                Modifier.weight(1f).fillMaxHeight().background(VillageWood, shape).drawBehind {
                                    val eaves = roof.toPx()
                                    gableSnow(eaves, eaves * 0.28f, white)
                                    drawCircle(if (key == ctx.current) VillageLight else Color(0xFF23140A), eaves * 0.2f, Offset(size.width / 2, eaves * 0.8f))
                                }.hourButton(ctx, key, Gold, shape, if (key in prayed) prayedText else null).padding(top = roof + edge, bottom = edge, start = if (key == ctx.current) 6.dp else 4.dp, end = if (key == ctx.current) 6.dp else 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), NightInk, style)
                                WholeWordsText(if (key in prayed) "✓\u00A0" + ctx.time(key) else ctx.time(key), NightInk, style)
                            }
                        }
                        if (beside > 0f) Spacer(Modifier.weight(beside))
                    }
                }
            }
        }
    }
}

/** The church of the village under the star, the whole picture of the current hour between its walls. */
@Composable
private fun VillageChurch(ctx: HomeContext, modifier: Modifier) {
    val white = if (LocalDarkLook.current) MoonSnow else Color.White
    BoxWithConstraints(modifier, contentAlignment = Alignment.BottomCenter) {
        val tall = maxHeight >= tuneDp("star.minHeight", 240.dp)
        val least = tuneDp("scene.pictured", 48.dp)
        // On the lowest pages the church is only a roof over the picture.
        val tiny = maxHeight < least + 90.dp
        val star = if (tall) 34.dp else 0.dp
        val cross = if (tiny) 0.dp else if (tall) 22.dp else 18.dp
        val roof = if (tiny) 14.dp else if (tall) 28.dp else 22.dp
        val wall = if (tiny) 4.dp else 5.dp
        // The snow of the ground covers the foot of the walls, never the picture.
        val foot = wall + if (tiny) 10.dp else LayoutSpacing.Item
        val pane = maxHeight - star - cross - roof - wall - foot
        val pictured = pane >= least
        // Too low even for the star.
        if (maxHeight < 40.dp) return@BoxWithConstraints
        Canvas(Modifier.matchParentSize()) {
            val arm = if (tall) 9.dp.toPx() else 8.dp.toPx()
            // Above the cross, or beside the church where there is no height for both.
            val middle = Offset(if (tall || !pictured) size.width / 2 else size.width * 0.12f, arm * 1.8f)
            drawCircle(Brush.radialGradient(listOf(VillageLight.copy(alpha = 0.55f), Color.Transparent), middle, arm * 3.2f), arm * 3.2f, middle)
            drawPath(nativityStar(middle, arm), VillageLight)
        }
        if (!pictured) return@BoxWithConstraints
        val wide = minOf(pane * 1.12f, maxWidth - wall * 2 - LayoutSpacing.Section * 2)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (!tiny) CopticCrossMark(NightInk, Modifier.size(cross))
            Box(
                Modifier.size(wide + wall * 2, roof + pane + wall + foot).drawBehind {
                    val eaves = roof.toPx()
                    drawPath(
                        Path().apply {
                            moveTo(size.width / 2, 0f); lineTo(size.width, eaves); lineTo(size.width, size.height); lineTo(0f, size.height); lineTo(0f, eaves); close()
                        },
                        VillageWood,
                    )
                    gableSnow(eaves, eaves * 0.24f, white)
                    drawCircle(VillageLight, eaves * 0.15f, Offset(size.width / 2, eaves * 0.72f))
                },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(Modifier.padding(bottom = foot).size(wide, pane).clip(RoundedCornerShape(LayoutSpacing.Text)).clearAndSetSemantics {}.clickable { ctx.open() }) {
                    WholeHourPicture(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** The snow the village stands on, in the colours [ground], rising a little above its place. */
private fun Modifier.villageGround(ground: List<Color>) = drawBehind {
    val rise = 22.dp.toPx()
    drawPath(
        Path().apply {
            moveTo(0f, 0f); quadraticTo(size.width * 0.25f, -rise, size.width * 0.55f, 0f)
            quadraticTo(size.width * 0.8f, -rise * 0.8f, size.width, -rise * 0.2f)
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        },
        Brush.verticalGradient(ground, -rise, size.height),
    )
}

/** The current hour of the village and its button. */
@Composable
private fun VillageNow(ctx: HomeContext) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceBright)
            .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        PrayNowButton(ctx)
    }
}

/** The village on a phone on its side: the words and the church stand over all the houses in one row. */
@Composable
private fun WideVillage(ctx: HomeContext, ground: List<Color>, modifier: Modifier) {
    Box(modifier.fillMaxSize().wideNight(MaterialTheme.colorScheme.solidSurface, Night, ground.last(), 1.dp)) {
        SnowFall(Modifier.matchParentSize(), count = 40)
        NightColours {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.weight(1f).padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Item),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
                ) {
                    Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = LayoutSpacing.Section), verticalArrangement = SpreadAtLeast(LayoutSpacing.Item)) {
                        ReadablePanel {
                            TodayDateLine()
                            LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true)
                            NativityCount()
                        }
                        VillageNow(ctx)
                    }
                    VillageChurch(ctx, Modifier.weight(1f).fillMaxHeight())
                }
                // The snow covers the foot of the church.
                VillageHouses(
                    ctx, ctx.schedule.timeline, low = false, across = 10,
                    modifier = Modifier.fillMaxWidth().villageGround(ground).padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Text, bottom = LayoutSpacing.Item),
                )
            }
        }
    }
}

/** The village of Bethlehem on a snowy night: its church under the star, and a house for every hour. */
@Composable
private fun BethlehemVillageHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val villageHours = ctx.schedule.timeline
    val ground = if (LocalDarkLook.current) listOf(Color(0xFF7E99C8), Color(0xFF3A5384)) else listOf(Snow, Color(0xFFBCCCE2))
    if (LocalWideHome.current) {
        WideVillage(ctx, ground, modifier)
        return
    }
    // Nothing scrolls: the church takes the height left by the cards and the houses.
    BoxWithConstraints(modifier.fillMaxSize().background(Night)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        SnowFall(Modifier.matchParentSize(), count = 40)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            NightColours {
                Column(Modifier.fillMaxSize()) {
                    ReadablePanel(Modifier.padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Item)) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                        if (page >= tuneDp("count.minPage", 580.dp)) NativityCount()
                    }
                    VillageChurch(ctx, Modifier.fillMaxWidth().weight(1f).padding(top = LayoutSpacing.Text))
                    // The snow the village stands on, rising behind the foot of the church.
                    Column(
                        Modifier.fillMaxWidth().villageGround(ground).padding(start = LayoutSpacing.Screen, end = LayoutSpacing.Screen, top = LayoutSpacing.Text, bottom = LayoutSpacing.Item),
                        verticalArrangement = Arrangement.spacedBy(if (low) LayoutSpacing.Text else LayoutSpacing.Item),
                    ) {
                        VillageHouses(ctx, villageHours, low, Modifier.fillMaxWidth())
                        VillageNow(ctx)
                    }
                }
            }
        }
    }
}

private val CardPaper = Color(0xFFFBF5E8)
private val CardRed = Color(0xFF8E1B1B)
private val CardNight = Color(0xFF2B1416)
private val CardInk = Color(0xFF2B2118)

/** The greeting card keeps its own colours: red ink on pale paper, or in the dark look gold on wine-dark paper. */
@Composable
private fun CardColours(content: @Composable () -> Unit) {
    val dark = LocalDarkLook.current
    val paper = if (dark) MaterialTheme.colorScheme.copy(
        surface = CardNight,
        surfaceBright = CardNight,
        onSurface = NightInk,
        surfaceVariant = CardNight,
        onSurfaceVariant = Gold,
        primary = Gold,
        onPrimary = CardNight,
        outline = Gold,
        outlineVariant = Gold,
    ) else MaterialTheme.colorScheme.copy(
        surface = CardPaper,
        surfaceBright = CardPaper,
        onSurface = CardInk,
        surfaceVariant = CardPaper,
        onSurfaceVariant = CardRed,
        primary = CardRed,
        onPrimary = CardPaper,
        outline = Gold,
        outlineVariant = Gold,
    )
    MaterialTheme(colorScheme = paper, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalContentColor provides if (dark) NightInk else CardInk, content = content)
    }
}

/** The paper of the card inside its stitched frame. */
@Composable
private fun Modifier.stitchedCard() = clip(RoundedCornerShape(LayoutSpacing.Text)).background(MaterialTheme.colorScheme.surface).padding(LayoutSpacing.Text)
    .drawBehind {
        val stitch = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
        drawRoundRect(Gold, style = Stroke(2.dp.toPx(), pathEffect = stitch))
    }

@Composable
private fun MerryChristmas() {
    Text(
        stringResource(R.string.ui_merry_christmas), Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
    )
}

@Composable
private fun GreetingHour(ctx: HomeContext) {
    Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item), verticalAlignment = Alignment.CenterVertically) {
        Text(prayerTitle(ctx.current), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun GreetingHours(ctx: HomeContext, low: Boolean, across: Int) {
    val dark = LocalDarkLook.current
    HourPanels(
        ctx, ctx.schedule.timeline, pictures = false, low = low, cell = if (dark) Color(0xFF4A2426) else Color(0xFFF0E4CC), modifier = Modifier.fillMaxWidth(),
        ink = if (dark) NightInk else CardInk, outline = MaterialTheme.colorScheme.primary, done = rememberHistory(ctx.preview).prayedOn(dayKey()), across = across, raised = true,
    )
}

/** A button of the card, standing a little out of the paper with a gold rim. */
@Composable
private fun CardButton(text: String, color: Color, ink: Color, modifier: Modifier, onClick: () -> Unit) {
    RaisedButton(onClick, modifier, color, ink, Gold) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
private fun SendGreetingButton(ctx: HomeContext, modifier: Modifier) {
    val context = LocalContext.current
    val greeting = stringResource(R.string.ui_merry_christmas) + "\n" + stringResource(R.string.ui_greeting_text)
    CardButton(stringResource(R.string.ui_send_greeting), Color(0xFF1F5A3A), Color.White, modifier) { if (!ctx.preview) shareText(context, greeting) }
}

/** The card on a phone on its side lies open: the picture on one half, the greeting on the other, and all the hours in one row under them. */
@Composable
private fun WideGreetingCard(ctx: HomeContext, modifier: Modifier) {
    val red = if (LocalDarkLook.current) Color(0xFF651519) else CardRed
    Box(modifier.fillMaxSize().wideNight(MaterialTheme.colorScheme.solidSurface, SolidColor(red))) {
        SnowFall(Modifier.matchParentSize(), count = 35)
        CardColours {
            Column(
                Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Item).stitchedCard().padding(LayoutSpacing.Item),
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = 1)
                        MerryChristmas()
                        // On the feast itself the greeting says it already.
                        if (rememberChurchDay().daysToNativity > 0) NativityCount()
                        GreetingHour(ctx)
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                            // On the paper itself the button takes the red of the ink.
                            CardButton(stringResource(R.string.ui_pray_now), red, Color.White, Modifier.weight(1f).fillMaxHeight()) { ctx.open() }
                            SendGreetingButton(ctx, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(LayoutSpacing.Text)).clearAndSetSemantics {}.clickable { ctx.open() }) {
                        WholeHourPicture(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize())
                    }
                }
                GreetingHours(ctx, low = false, across = 10)
            }
        }
    }
}

/** A Christmas card on red paper: the date, the whole picture, the greeting and all the hours inside one stitched frame. */
@Composable
private fun GreetingCardHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        WideGreetingCard(ctx, modifier)
        return
    }
    val density = LocalDensity.current
    val dark = LocalDarkLook.current
    // Nothing scrolls: the picture takes the height left on the card.
    BoxWithConstraints(modifier.fillMaxSize().background(if (dark) Color(0xFF651519) else CardRed)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        val gap = if (low) LayoutSpacing.Text else LayoutSpacing.Item
        SnowFall(Modifier.matchParentSize(), count = 35)
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            CardColours {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = gap),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    Column(
                        Modifier.fillMaxWidth().weight(1f).stitchedCard().padding(horizontal = gap, vertical = gap),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                    ) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                            // Too low for a picture that says anything.
                            if (maxHeight < tuneDp("scene.pictured", 48.dp)) return@BoxWithConstraints
                            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(LayoutSpacing.Text)).clearAndSetSemantics {}.clickable { ctx.open() }) {
                                WholeHourPicture(ctx.current, tuneCount("image.zoomPercent", 112, 100..150) / 100f, Modifier.fillMaxSize())
                            }
                        }
                        val days = rememberChurchDay().daysToNativity
                        // On the feast itself every page says it.
                        if (days == 0 || page >= tuneDp("greeting.minPage", 490.dp)) {
                            MerryChristmas()
                        }
                        // On the feast itself the greeting says it already.
                        if (page >= tuneDp("count.minPage", 620.dp) && days > 0) NativityCount()
                        GreetingHour(ctx)
                        GreetingHours(ctx, low, across = 5)
                    }
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                        CardButton(stringResource(R.string.ui_pray_now), MaterialTheme.colorScheme.surface, LocalContentColor.current, Modifier.weight(1f).fillMaxHeight()) { ctx.open() }
                        SendGreetingButton(ctx, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

private val StepInk = Color(0xFF2B2118)

/** The [hours] in rows of three or four, the middle row the longest. */
private fun stepRows(hours: List<String>): List<List<String>> {
    val rows = ((hours.size + 3) / 4).coerceAtLeast(1)
    val sizes = IntArray(rows) { hours.size / rows }
    repeat(hours.size % rows) { sizes[(rows / 2 + it) % rows]++ }
    var from = 0
    return sizes.map { size -> hours.subList(from, from + size).also { from += size } }
}

/** Footprints along [track], one foot after the other. */
private fun DrawScope.footprints(track: Path, color: Color) {
    val measure = PathMeasure().apply { setPath(track, false) }
    val step = 9.dp.toPx()
    val foot = Size(8.dp.toPx(), 4.5.dp.toPx())
    var at = step / 2
    var side = 1f
    while (at < measure.length) {
        val way = measure.getTangent(at)
        val middle = measure.getPosition(at) + Offset(-way.y, way.x) * (side * 3.5.dp.toPx())
        rotate(Math.toDegrees(atan2(way.y, way.x).toDouble()).toFloat(), middle) {
            drawOval(color, Offset(middle.x - foot.width / 2, middle.y - foot.height / 2), foot)
            drawCircle(color, 1.6.dp.toPx(), Offset(middle.x - foot.width * 0.85f, middle.y))
        }
        at += step
        side = -side
    }
}

/**
 * The way to the cave: it winds up through all the hours, and the footprints are dark up to each hour prayed today.
 * [beside]: the cave stands beside the way, at the end side, not over it, and the way fills its height.
 */
@Composable
private fun SnowPath(ctx: HomeContext, hours: List<String>, prayed: Set<String>, low: Boolean, modifier: Modifier, beside: Boolean = false) {
    val dark = LocalDarkLook.current
    val walked = if (dark) Color(0xFF14224A) else Color(0xFF1F3F78)
    val ahead = if (dark) Color(0xFF8FA8CE) else Color(0xFF6482B0)
    val stopInk = if (dark) NightInk else StepInk
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val prayedText = stringResource(R.string.ui_prayed)
    val textScale = density.fontScale.coerceAtMost(1.3f)
    val rows = stepRows(hours)
    val gap = if (low) 14.dp else tuneDp("path.gap", 24.dp)
    val edge = if (low) 3.dp else LayoutSpacing.Text
    val shape = RoundedCornerShape(LayoutSpacing.Item)
    // The way turns back at the end of each row; beside the cave its last row ends at the cave.
    fun onward(row: Int) = (if (beside) rows.lastIndex - row else row) % 2 == 0
    BoxWithConstraints(modifier) {
        val least = tuneDp("panel.minWidth", 74.dp) * textScale.coerceAtLeast(1f)
        // On narrow stops the longest names take two lines rather than small letters.
        val narrow = rows.map { (maxWidth - gap * (it.size - 1)) / it.size < least }
        val heights = rows.mapIndexed { i, row -> edge * 2 + 19.dp * textScale * if (narrow[i] && row.any { ' ' in shortPrayerTitle(it) }) 3 else 2 }
        val stones = heights.fold(0.dp) { sum, it -> sum + it }
        val rise = when {
            beside -> ((maxHeight - stones) / (rows.size - 1).coerceAtLeast(1)).coerceIn(LayoutSpacing.Text, tuneDp("wide.maxRise", 40.dp))
            low -> LayoutSpacing.Item
            else -> tuneDp("path.rise", 24.dp)
        }
        val high = stones + rise * if (beside) rows.size - 1 else rows.size
        val full = maxWidth
        val caveReach = tuneDp("wide.caveReach", 64.dp)
        Canvas(Modifier.fillMaxWidth().height(high)) {
            // The middle of every stop, from the foot of the way up.
            var below = size.height
            val stops = rows.flatMapIndexed { i, row ->
                val y = below - heights[i].toPx() / 2
                below -= (heights[i] + rise).toPx()
                val room = (full + gap).toPx() / row.size
                row.indices.map { stop ->
                    val along = room * (stop + 0.5f) - gap.toPx() / 2
                    // In Arabic it sets out from the right.
                    Offset(if (onward(i) == rtl) size.width - along else along, y)
                }
            }
            hours.forEachIndexed { i, key ->
                val from = if (i == 0) return@forEachIndexed else stops[i - 1]
                footprints(stepTo(from, stops[i]), if (key in prayed) walked else ahead)
            }
            val home = if (hours.all { it in prayed }) walked else ahead
            if (beside) {
                // On to the foot of the cave, which hides the end of the way.
                val last = stops.last()
                val out = (caveReach).toPx()
                footprints(stepTo(last, Offset(if (rtl) -out else size.width + out, last.y)), home)
                return@Canvas
            }
            val door = Offset(size.width / 2, 5.dp.toPx())
            // From the upper edge of the last stop, clear of the footprints beside it.
            footprints(stepTo(stops.last().let { Offset(it.x, it.y - heights.last().toPx() / 2) }, door), home)
        }
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            Column(Modifier.height(high).semantics { isTraversalGroup = true }) {
                rows.indices.reversed().forEach { i ->
                    if (!beside || i < rows.lastIndex) Spacer(Modifier.height(rise))
                    Row(Modifier.fillMaxWidth().height(heights[i]), horizontalArrangement = Arrangement.spacedBy(gap)) {
                        (if (onward(i)) rows[i] else rows[i].reversed()).forEach { key ->
                            val now = key == ctx.current
                            val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (now) FontWeight.Bold else null)
                            // Read out in the order of the day, not from the top of the page.
                            Box(Modifier.weight(1f).fillMaxHeight().semantics { isTraversalGroup = true; traversalIndex = hours.indexOf(key).toFloat() }) {
                                Column(
                                    Modifier.fillMaxSize().background(if (dark) Color(0xFF223468) else Color.White, shape).border(1.dp, if (dark) Color(0xFF8FA8CE) else Color(0xFF9DB2D3), shape)
                                        .hourButton(ctx, key, if (dark) Gold else Color(0xFFC0392B), shape, if (key in prayed) prayedText else null)
                                        .padding(horizontal = if (now) 5.dp else 4.dp, vertical = edge),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    WholeWordsText(shortHourName(shortPrayerTitle(key), narrow[i]), stopInk, style)
                                    WholeWordsText(if (key in prayed) "✓\u00A0" + ctx.time(key) else ctx.time(key), stopInk, style)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The way from one stop to the next: straight along a row, winding up to the next one. */
private fun stepTo(from: Offset, to: Offset) = Path().apply {
    val middle = (from.y + to.y) / 2
    moveTo(from.x, from.y)
    if (from.y == to.y) lineTo(to.x, to.y) else cubicTo(from.x, middle, to.x, middle, to.x, to.y)
}

/** The cave at the end of the way, snow on its rock and the whole picture of the current hour inside. */
@Composable
private fun SnowCave(ctx: HomeContext, modifier: Modifier) {
    val cap = if (LocalDarkLook.current) MoonSnow else Color.White
    BoxWithConstraints(modifier, contentAlignment = Alignment.BottomCenter) {
        val snow = minOf(14.dp, maxHeight * 0.08f)
        val rock = minOf(18.dp, maxHeight * 0.1f)
        val high = maxHeight - snow - rock
        // Too low for a picture that says anything.
        if (high < tuneDp("scene.pictured", 40.dp)) return@BoxWithConstraints
        val wide = minOf(high * 1.1f, maxWidth - rock * 4)
        val round = tuneCount("image.roundPercent", 26, 20..50)
        val shape = RoundedCornerShape(topStartPercent = round, topEndPercent = round, bottomStartPercent = 12, bottomEndPercent = 12)
        Canvas(Modifier.size(wide + rock * 4, maxHeight)) {
            // A hill of rock, wider at its foot, under a cap of snow.
            fun hill(top: Float, inset: Float) = Path().apply {
                val foot = size.height
                moveTo(inset, foot)
                cubicTo(inset + rock.toPx() * 0.6f, foot * 0.35f, inset + rock.toPx(), top, size.width * 0.32f, top)
                lineTo(size.width * 0.68f, top)
                cubicTo(size.width - inset - rock.toPx(), top, size.width - inset - rock.toPx() * 0.6f, foot * 0.35f, size.width - inset, foot)
                close()
            }
            val white = hill(0f, 0f)
            drawPath(white, Color(0xFF8FA9CC), style = Stroke(3.dp.toPx()))
            drawPath(white, cap)
            drawPath(hill(snow.toPx(), rock.toPx() * 0.5f), Color(0xFF5A4030))
        }
        HourPane(
            ctx.current,
            tuneCount("image.zoomPercent", 105, 100..150) / 100f,
            // The picture starts inside the frame, which so covers no cross.
            Modifier.size(wide, high).clip(shape).background(Gold).clearAndSetSemantics {}.clickable { ctx.open() }
                .padding(tuneDp("image.borderWidth", 3.dp)).clip(shape),
        )
    }
}

/** The current hour, how many steps are [left] to the cave, and the button. */
@Composable
private fun StepsNow(ctx: HomeContext, left: Int, counted: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceBright).padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (counted) {
                Text(
                    if (left == 0) stringResource(R.string.ui_steps_arrived) else pluralStringResource(R.plurals.ui_steps_to_cave, left, left),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        PrayNowButton(ctx)
    }
}

/** The way on a phone on its side: it winds up under the date to the foot of the cave, which stands beside it over the current hour. */
@Composable
private fun WideSnowSteps(ctx: HomeContext, hours: List<String>, prayed: Set<String>, sky: Brush, modifier: Modifier) {
    val large = LocalDensity.current.fontScale > 1.15f
    Box(modifier.fillMaxSize().wideNight(MaterialTheme.colorScheme.solidSurface, sky)) {
        SnowFall(Modifier.matchParentSize(), count = 40, color = FlakeIce)
        NightColours {
            WideHome(
                Modifier,
                textShare = tuneCount("wide.wayPercent", 54, 50..65) / 100f,
                text = {
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceBright)
                            .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                    ) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = 1)
                        if (!large) NativityCount()
                    }
                    SnowPath(ctx, hours, prayed, low = true, Modifier.fillMaxWidth().weight(1f), beside = true)
                },
                picture = {
                    SnowCave(ctx, Modifier.fillMaxWidth().weight(1f))
                    StepsNow(ctx, hours.count { it !in prayed }, counted = !large)
                },
            )
        }
    }
}

/** Steps in the snow: the hours lie on a way that winds up to the cave of Bethlehem. */
@Composable
private fun SnowStepsHome(ctx: HomeContext, modifier: Modifier) {
    val density = LocalDensity.current
    val stepHours = ctx.schedule.timeline
    val prayed = rememberHistory(ctx.preview).prayedOn(dayKey())
    val left = stepHours.count { it !in prayed }
    val sky = Brush.verticalGradient(if (LocalDarkLook.current) listOf(Color(0xFF2E4576), Color(0xFF516CA0)) else listOf(Color(0xFFD5E2F1), Snow))
    if (LocalWideHome.current) {
        WideSnowSteps(ctx, stepHours, prayed, sky, modifier)
        return
    }
    // Nothing scrolls: the cave takes the height left by the cards and the way.
    BoxWithConstraints(modifier.fillMaxSize().background(sky)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        SnowFall(Modifier.matchParentSize(), count = 40, color = Color(0xFFB8C6E0))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            NightColours {
                Column(Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = if (low) LayoutSpacing.Text else LayoutSpacing.Item)) {
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceBright)
                            .padding(horizontal = LayoutSpacing.CardPadding, vertical = if (low) LayoutSpacing.Item else LayoutSpacing.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                    ) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                        if (page >= tuneDp("count.minPage", 600.dp)) NativityCount()
                    }
                    SnowCave(ctx, Modifier.fillMaxWidth().weight(1f).padding(top = LayoutSpacing.Text))
                    SnowPath(ctx, stepHours, prayed, low, Modifier.fillMaxWidth())
                    StepsNow(ctx, left, counted = page >= tuneDp("steps.minPage", 560.dp), Modifier.padding(top = if (low) LayoutSpacing.Text else LayoutSpacing.Item))
                }
            }
        }
    }
}

private val FlakeIce = Color(0xFFB8C6E0)

/** The ice: an arm to each of the [tips], measured from the middle, with its branches and the body between them. */
private fun DrawScope.snowflake(tips: List<Pair<Dp, Dp>>) {
    val middle = center
    val body = Path()
    tips.forEachIndexed { arm, (x, y) ->
        val tip = Offset(x.toPx(), y.toPx())
        val long = tip.getDistance()
        val way = tip / long
        val side = Offset(-way.y, way.x)
        drawLine(FlakeIce, middle, middle + tip, 3.dp.toPx(), StrokeCap.Round)
        // Pairs of branches, longer towards the middle, as ice grows.
        listOf(0.5f to 0.17f, 0.66f to 0.13f, 0.8f to 0.09f).forEach { (at, size) ->
            val knot = middle + tip * at
            listOf(side, -side).forEach { drawLine(FlakeIce, knot, knot + (way + it) * (long * size * 0.75f), 2.dp.toPx(), StrokeCap.Round) }
        }
        // The body of the flake: a point on each arm, a hollow between them.
        val point = middle + tip * 0.78f
        val (nextX, nextY) = tips[(arm + 1) % tips.size]
        val hollow = middle + (tip + Offset(nextX.toPx(), nextY.toPx())) * 0.33f
        if (arm == 0) body.moveTo(point.x, point.y) else body.lineTo(point.x, point.y)
        body.lineTo(hollow.x, hollow.y)
    }
    body.close()
    drawPath(body, FlakeIce.copy(alpha = 0.22f))
    drawPath(body, FlakeIce.copy(alpha = 0.5f), style = Stroke(1.dp.toPx(), join = StrokeJoin.Round))
}

@Composable
private fun FlakePicture(ctx: HomeContext, size: Dp, modifier: Modifier) {
    val frame = RoundedCornerShape(percent = WholePictureCorner)
    Box(
        modifier.size(size).clip(frame).background(Color.White).clearAndSetSemantics {}.clickable { ctx.open() }
            .padding(tuneDp("image.borderWidth", 3.dp)).clip(frame),
    ) {
        HourPane(ctx.current, tuneCount("image.zoomPercent", 108, 100..150) / 100f, Modifier.fillMaxSize())
    }
}

/** The snowflake where the page is too low for names around it: a small one with the picture, and the hours in panels under it. */
@Composable
private fun LowSnowflake(ctx: HomeContext, hours: List<String>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val reach = minOf(maxWidth, maxHeight) / 2
            val tips = List(6) { arm -> (PI * arm / 3 - PI / 2).let { reach * cos(it).toFloat() to reach * sin(it).toFloat() } }
            Canvas(Modifier.matchParentSize()) { snowflake(tips) }
            val side = reach * 1.24f
            if (side >= tuneDp("scene.pictured", 40.dp)) FlakePicture(ctx, side, Modifier)
        }
        HourPanels(ctx, hours, pictures = false, low = true, cell = MaterialTheme.colorScheme.surfaceBright, modifier = Modifier.fillMaxWidth(), ink = NightInk, outline = Gold)
    }
}

/** How many arms the snowflake of [hours] hours has: always an even number, as ice grows, and six at least. */
internal fun flakeArms(hours: Int): Int = maxOf(6, hours + hours % 2)

/** The arms, counted clockwise from the top, that carry [hours] hours: the same on the right and the left, whatever hours are hidden. */
internal fun flakeSeats(hours: Int): List<Int> = when (hours) {
    1 -> listOf(0)
    2 -> listOf(0, 3)
    3 -> listOf(0, 2, 4)
    4 -> listOf(1, 2, 4, 5)
    // With one hour too few it is the lowest arm that stays bare.
    else -> flakeArms(hours).let { arms -> (0 until arms).filter { hours == arms || it != arms / 2 } }
}

/** The snowflake: the whole picture of the current hour in its middle, and the hours at the tips of its arms, clockwise from the top. */
@Composable
private fun HourSnowflake(ctx: HomeContext, hours: List<String>, low: Boolean, modifier: Modifier) {
    val density = LocalDensity.current
    val edge = if (low) 3.dp else LayoutSpacing.Text
    val chip = RoundedCornerShape(LayoutSpacing.Item)
    // Read out clockwise, by time.
    BoxWithConstraints(modifier.semantics { isTraversalGroup = true }) {
        // Below this height the names around the flake would meet each other.
        if (hours.size > 8 && maxHeight < tuneDp("flake.minHeight", 240.dp)) {
            LowSnowflake(ctx, hours, Modifier.fillMaxSize())
            return@BoxWithConstraints
        }
        val arms = flakeArms(hours.size)
        val seats = flakeSeats(hours.size)
        // The widest label that leaves a gap between the two topmost ones when there are ten.
        val wide = minOf((maxWidth * 0.294f - 4.dp) / 1.294f, tuneDp("hour.maxWidth", 84.dp))
        // Large letters only as far as the longest name still fits on one line, or on two in a narrow label.
        val narrow = wide < tuneDp("panel.minWidth", 74.dp)
        val lines = if (narrow && hours.any { ' ' in shortPrayerTitle(it) }) 3 else 2
        val room = (maxHeight / 4 - 2.dp) / 1.25f - edge * 2
        val textScale = minOf(density.fontScale, 1.3f, maxOf(1f, (wide - 10.dp) / 62.dp)).coerceAtMost(room / (19.dp * lines)).coerceAtLeast(0.7f)
        val high = edge * 2 + 19.dp * textScale * lines
        val across = (maxWidth - wide) / 2
        val down = (maxHeight - high) / 2
        val tips = List(arms) { arm ->
            val angle = 2 * PI * arm / arms - PI / 2
            across * cos(angle).toFloat() to down * sin(angle).toFloat()
        }
        // The largest square in the middle that touches no label, and on a tall page a little less, so more of the ice shows.
        val free = tips.minOf { (x, y) -> maxOf(maxOf(x, -x) - wide / 2, maxOf(y, -y) - high / 2) } - LayoutSpacing.Text
        val half = if (low) free else free * (tuneCount("image.sizePercent", 86, 60..100) / 100f)
        val pictured = half * 2 >= tuneDp("scene.pictured", 40.dp)
        Canvas(Modifier.matchParentSize()) { snowflake(tips) }
        if (pictured) FlakePicture(ctx, half * 2, Modifier.align(Alignment.Center))
        CompositionLocalProvider(LocalDensity provides Density(density.density, textScale)) {
            hours.forEachIndexed { i, key ->
                val style = MaterialTheme.typography.labelMedium.copy(lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = if (key == ctx.current) FontWeight.Bold else null)
                Column(
                    Modifier.align(Alignment.Center).absoluteOffset(tips[seats[i]].first, tips[seats[i]].second).size(wide, high)
                        .semantics { traversalIndex = i.toFloat() }
                        .background(MaterialTheme.colorScheme.surfaceBright, chip).border(1.dp, FlakeIce, chip)
                        .hourButton(ctx, key, Gold, chip).padding(horizontal = if (key == ctx.current) 5.dp else 3.dp, vertical = edge),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    WholeWordsText(shortHourName(shortPrayerTitle(key), narrow), NightInk, style)
                    WholeWordsText(ctx.time(key), NightInk, style)
                }
            }
        }
    }
}

/** The snowflake on a phone on its side: as high as the page, beside the date and the current hour. */
@Composable
private fun WideSnowflake(ctx: HomeContext, modifier: Modifier) {
    Box(modifier.fillMaxSize().wideNight(MaterialTheme.colorScheme.solidSurface, Night)) {
        SnowFall(Modifier.matchParentSize(), count = 40, color = NightInk.copy(alpha = 0.6f))
        NightColours {
            WideHome(
                Modifier,
                textShare = 1f - tuneCount("wide.flakePercent", 54, 45..65) / 100f,
                text = { WideWinterWords(ctx) },
                picture = { HourSnowflake(ctx, ctx.schedule.timeline, low = false, Modifier.fillMaxWidth().weight(1f)) },
            )
        }
    }
}

/** The snowflake in the night sky, between the date and the current hour. */
@Composable
private fun SnowflakeHome(ctx: HomeContext, modifier: Modifier) {
    if (LocalWideHome.current) {
        WideSnowflake(ctx, modifier)
        return
    }
    val density = LocalDensity.current
    val flakeHours = ctx.schedule.timeline
    // Nothing scrolls: the snowflake takes the height left by the cards.
    BoxWithConstraints(modifier.fillMaxSize().background(Night)) {
        val pageScale = density.fontScale.coerceAtMost((maxHeight / tuneDp("page.normal", 500.dp)).coerceAtLeast(1f))
        val page = maxHeight / pageScale.coerceAtLeast(1f)
        // A long gathering title is shortened before it can take the picture's place.
        val lines = if (page < tuneDp("title.onePage", 520.dp)) 1 else if (page < tuneDp("title.twoPage", 620.dp)) 2 else Int.MAX_VALUE
        val low = page < tuneDp("panel.lowPage", 600.dp)
        val gap = if (low) LayoutSpacing.Text else LayoutSpacing.Item
        SnowFall(Modifier.matchParentSize(), count = 40, color = NightInk.copy(alpha = 0.6f))
        CompositionLocalProvider(LocalDensity provides Density(density.density, pageScale)) {
            NightColours {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen, vertical = gap),
                    verticalArrangement = Arrangement.spacedBy(gap),
                ) {
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceBright)
                            .padding(horizontal = LayoutSpacing.CardPadding, vertical = if (low) LayoutSpacing.Text else LayoutSpacing.CardPadding),
                        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
                    ) {
                        TodayDateLine()
                        LiveEventCard(ctx.events, ctx.schedule, ctx.onOpenEvents, showNext = true, flat = true, showEmpty = true, maxLines = lines)
                        if (page >= tuneDp("count.minPage", 580.dp)) NativityCount()
                    }
                    HourSnowflake(ctx, flakeHours, low, Modifier.fillMaxWidth().weight(1f))
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceBright)
                            .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Text),
                        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(hourTimeLabel(ctx, ctx.current), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            Text(prayerTitle(ctx.current), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        PrayNowButton(ctx)
                    }
                }
            }
        }
    }
}
