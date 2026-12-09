package com.mina.agpeya.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.Switch
import androidx.glance.appwidget.SwitchDefaults
import androidx.glance.appwidget.action.ToggleableStateKey
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.mina.agpeya.MainActivity
import com.mina.agpeya.alarm.PrayerAlarmScheduler
import com.mina.agpeya.alarm.PrayerNotification
import com.mina.agpeya.data.PrayerSettingsRepository
import kotlinx.coroutines.flow.first

/** Bumped by [WidgetRefresh] so a running widget session reloads its data. */
internal val WidgetTickKey = longPreferencesKey("widget_tick")

/** Loads [WidgetData] once per refresh tick and hands it to [content]. */
internal abstract class AgpeyaWidget : GlanceAppWidget() {
    // Each widget lays out for its real size, so pictures can grow, shrink or hide with it.
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = WidgetData.load(context)
        provideContent {
            val tick = currentState<Preferences>()[WidgetTickKey] ?: 0L
            val data by produceState(initial, tick) { value = WidgetData.load(context) }
            Content(context, data)
        }
    }

    @Composable
    abstract fun Content(context: Context, data: WidgetData)
}

/** W1 — the current hour: picture, name and the hour after it. */
internal class CurrentHourWidget : AgpeyaWidget() {
    @Composable
    override fun Content(context: Context, data: WidgetData) = CurrentHourContent(context, data)
}

@Composable
private fun CurrentHourContent(context: Context, data: WidgetData) {
    Box(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background, data.backgroundAlpha))
            .clickable(openPrayer(context, data.current.key)),
    ) {
        Column(
            GlanceModifier.fillMaxSize().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The picture takes what the text leaves, up to a cap, and goes when that is too little.
            val size = LocalSize.current
            val picture = hourPictureSize(
                minOf(size.height - CURRENT_HOUR_TEXT_HEIGHT, size.width - 24.dp),
                CURRENT_HOUR_PICTURE_MAX,
            )
            if (picture != null) {
                Image(
                    provider = ImageProvider(data.current.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(picture).cornerRadius(14.dp),
                )
                Spacer(GlanceModifier.height(8.dp))
            }
            // A one-row widget has room for the title and the next prayer only.
            if (size.height >= CURRENT_HOUR_NOW_MIN_HEIGHT) Label(data, data.nowLabel, data.accent, 11.sp, bold = true, center = true)
            Label(data, data.current.title, data.text, 14.sp, bold = true, maxLines = 2, center = true)
            Label(data, "${data.nextLabel}: ${data.next.title} · ${data.next.time}", data.text, 11.sp, alpha = 0.7f, maxLines = 2, center = true)
        }
    }
}

/** Room the current hour's three lines of text and the padding need, below its picture. */
private val CURRENT_HOUR_TEXT_HEIGHT = 140.dp
private val CURRENT_HOUR_NOW_MIN_HEIGHT = 100.dp
// No cap of its own: the current hour picture takes all the room the widget leaves, bounded by its width.
private val CURRENT_HOUR_PICTURE_MAX = Dp.Infinity
private val ROW_PICTURE_MAX = 44.dp
private val PICTURE_MIN = 32.dp
private val ROW_PICTURE_MIN_WIDTH = 180.dp

/** The current hour's picture side for [room], at most [max]; null when below the minimum, so it is hidden. */
internal fun hourPictureSize(room: Dp, max: Dp): Dp? = if (room < PICTURE_MIN) null else minOf(room, max)

/** W2 — today's hours in a row: done, now, and the times still to come. */
internal class DayHoursWidget : AgpeyaWidget() {
    @Composable
    override fun Content(context: Context, data: WidgetData) = DayHoursContent(context, data)
}

@Composable
private fun DayHoursContent(context: Context, data: WidgetData) {
    Column(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background, data.backgroundAlpha)).padding(12.dp)
            .clickable(openPrayer(context, data.current.key)),
        horizontalAlignment = data.start,
    ) {
        val height = LocalSize.current.height
        Label(data, data.current.title, data.text, 15.sp, bold = true)
        if (height >= DAY_FULL_HEIGHT) {
            Label(data, "${data.nextLabel}: ${data.next.title} · ${data.next.time}", data.text, 12.sp, alpha = 0.7f)
            Spacer(GlanceModifier.defaultWeight())
            HoursRow(context, data)
        } else {
            // One row: the circles take what the title leaves, without the labels under them.
            Spacer(GlanceModifier.defaultWeight())
            HoursRow(context, data, maxRing = height - DAY_SHORT_TEXT_HEIGHT, labels = false)
        }
    }
}

/** Below this height today's hours drop the next prayer and the labels under the circles. */
private val DAY_FULL_HEIGHT = 120.dp
/** The padding and title of a one-row today's hours widget. */
private val DAY_SHORT_TEXT_HEIGHT = 50.dp
/** Narrower hour columns than this show the hour alone ("15") instead of "15:00". */
private val HOUR_COLUMN_FOR_MINUTES = 34.dp

/** Today's hours as circles: done, now, and the times still to come; each opens its hour. */
@Composable
private fun HoursRow(
    context: Context,
    data: WidgetData,
    scale: Float = 1f,
    maxRing: Dp = Dp.Infinity,
    labels: Boolean = true,
) {
    val column = (LocalSize.current.width - 24.dp) / 7
    // Every hour the same size, grown with [scale] but never wider than a seventh of the widget.
    val ring = minOf(40.dp * scale, column - 4.dp, maxRing).coerceAtLeast(20.dp)
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        data.inOrder(data.hours).forEach { hour ->
            Column(
                GlanceModifier.defaultWeight().clickable(openPrayer(context, hour.key)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Only the current hour has a ring; the others sit straight on the card, so a
                // see-through card shows no second layer around them.
                val ringModifier = GlanceModifier.size(ring).cornerRadius(ring / 2)
                Box(
                    if (hour.state == HourState.NOW) ringModifier.background(color(data.accent)) else ringModifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(hour.image),
                        contentDescription = hour.title,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.size(ring - 6.dp).cornerRadius((ring - 6.dp) / 2),
                    )
                }
                if (labels) {
                    Spacer(GlanceModifier.height(4.dp))
                    when (hour.state) {
                        HourState.DONE -> Label(data, "✓", data.accent, (12 * scale).sp, bold = true)
                        HourState.NOW -> Label(data, data.nowLabel, data.accent, (11 * scale).sp, bold = true)
                        HourState.LATER -> {
                            val time = if (column < HOUR_COLUMN_FOR_MINUTES) hour.time.removeSuffix(":00") else hour.time
                            Label(data, time, data.text, (11 * scale).sp, alpha = 0.7f)
                        }
                    }
                }
            }
        }
    }
}

/** W3 — the next reminder and one switch for all reminders. */
internal class NextReminderWidget : AgpeyaWidget() {
    @Composable
    override fun Content(context: Context, data: WidgetData) = NextReminderContent(context, data)
}

@Composable
private fun NextReminderContent(context: Context, data: WidgetData) {
    val size = LocalSize.current
    ReminderRow(
        context,
        data,
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background, data.backgroundAlpha))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        scale = minOf(size.height / REMINDER_NATURAL_HEIGHT, size.width / GROWTH_WIDTH).coerceIn(1f, MAX_STACK_SCALE),
    )
}

/** The height the next reminder needs at its natural size; taller widgets grow it. */
private val REMINDER_NATURAL_HEIGHT = 90.dp
private val REMINDER_PICTURE_MIN_WIDTH = 220.dp

/** The next reminder's picture, name and time, with the switch for all reminders. */
@Composable
private fun ReminderRow(context: Context, data: WidgetData, modifier: GlanceModifier, scale: Float = 1f) {
    val reminder = data.reminder
    Row(
        modifier.clickable(openPrayer(context, reminder?.key ?: data.current.key)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A narrow widget leaves the picture out, so the hour's name has room.
        val showPicture = reminder != null && LocalSize.current.width >= REMINDER_PICTURE_MIN_WIDTH
        val picture: @Composable () -> Unit = {
            if (reminder != null && showPicture) {
                Image(
                    provider = ImageProvider(reminder.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(44.dp * scale).cornerRadius(22.dp * scale),
                )
            }
        }
        val switch: @Composable () -> Unit = {
            Switch(
                checked = data.remindersOn,
                onCheckedChange = actionRunCallback<ToggleRemindersAction>(),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = color(data.onAccent),
                    uncheckedThumbColor = color(data.text),
                    checkedTrackColor = color(data.accent),
                    uncheckedTrackColor = color(data.text, 0.3f),
                ),
            )
        }
        if (data.mirror) switch() else picture()
        if (data.mirror || showPicture) Spacer(GlanceModifier.width(12.dp))
        Column(GlanceModifier.defaultWeight(), horizontalAlignment = data.start) {
            if (reminder != null) {
                Label(data, reminder.title, data.text, (14 * scale).sp, bold = true, maxLines = 2)
                Label(data, reminder.time, data.accent, (13 * scale).sp, bold = true)
            } else {
                Label(data, data.remindersOffLabel, data.text, (14 * scale).sp, bold = true, maxLines = 2)
            }
        }
        if (!data.mirror || showPicture) Spacer(GlanceModifier.width(12.dp))
        if (data.mirror) picture() else switch()
    }
}

/** W4 — a verse for the current hour over its picture. */
internal class HourVerseWidget : AgpeyaWidget() {
    @Composable
    override fun Content(context: Context, data: WidgetData) = HourVerseContent(context, data)
}

@Composable
private fun HourVerseContent(context: Context, data: WidgetData) {
    Box(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).clickable(openPrayer(context, data.current.key)),
        contentAlignment = Alignment.BottomStart,
    ) {
        // The picture is this widget's background, so it fades with the transparency setting; the
        // shade under the verse keeps some strength so the white text stays readable.
        Image(
            provider = ImageProvider(data.current.image),
            contentDescription = null,
            alpha = data.backgroundAlpha,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.fillMaxSize(),
        )
        Box(GlanceModifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * data.backgroundAlpha.coerceAtLeast(0.6f)))) {}
        Column(
            GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalAlignment = data.start,
        ) {
            val size = LocalSize.current
            val scale = minOf(size.width / GROWTH_WIDTH, size.height / VERSE_NATURAL_HEIGHT).coerceIn(1f, MAX_STACK_SCALE)
            val showTitle = size.height >= VERSE_TITLE_MIN_HEIGHT
            val room = size.height - 32.dp - if (showTitle) VERSE_TITLE_HEIGHT * scale else 0.dp
            val lines = (room / (VERSE_LINE_HEIGHT * scale)).toInt().coerceIn(1, 4)
            Label(data, data.verse, VERSE_TEXT, (15 * scale).sp, bold = true, maxLines = lines)
            if (showTitle) {
                Spacer(GlanceModifier.height(6.dp))
                Label(data, data.current.title, VERSE_TEXT, (12 * scale).sp, alpha = 0.8f)
            }
        }
    }
}

/** One line of the verse at 15sp, and the hour's name under it with its gap. */
private val VERSE_LINE_HEIGHT = 24.dp
private val VERSE_TITLE_HEIGHT = 24.dp
/** Below this the verse widget shows the verse alone. */
private val VERSE_TITLE_MIN_HEIGHT = 100.dp
/** The height at which the verse starts to grow. */
private val VERSE_NATURAL_HEIGHT = 200.dp

/** The parts the combined widget can show, top to bottom in this order. */
internal enum class WidgetItem(val height: Dp, val compactHeight: Dp) {
    // Compact: the hour without its picture, and the verse on two lines instead of three.
    // Measured on a device; the compact ones are a little tighter, as text and switch sit closer.
    HOUR(52.dp, 36.dp),
    DAY(70.dp, 64.dp),
    REMINDER(44.dp, 40.dp),
    VERSE(60.dp, 40.dp),
}

/** The combined widget's chosen [WidgetItem]s, kept in that widget's own state. */
internal val WidgetItemsKey = stringSetPreferencesKey("widget_items")

/** The saved items, or null when none were chosen yet. */
internal fun widgetItems(names: Set<String>?): Set<WidgetItem>? =
    names?.mapNotNull { name -> WidgetItem.entries.firstOrNull { it.name == name } }?.toSet()?.ifEmpty { null }

/** Shown, and ticked in the choice screen, until the person picks their own. */
internal val DEFAULT_WIDGET_ITEMS = setOf(WidgetItem.HOUR, WidgetItem.DAY)

private val STACK_PADDING = 12.dp
private val STACK_GAP = 8.dp

/** The chosen items in [WidgetItem] order, top to bottom. */
internal fun orderedItems(items: Set<WidgetItem>): List<WidgetItem> = WidgetItem.entries.filter { it in items }

/**
 * How the stacked items are drawn, never with a scroll bar: grown up to [MAX_STACK_SCALE] on a tall widget; compact
 * and shrunk down to [MIN_STACK_SCALE] on a short one; and only when even that is too tall, the items that fit at
 * that size from the top of the list, always at least the first.
 */
internal data class StackLayout(val shown: List<WidgetItem>, val scale: Float, val compact: Boolean)

internal fun stackLayout(items: List<WidgetItem>, size: DpSize): StackLayout {
    val room = size.height - STACK_PADDING * 2
    val natural = stackHeight(items)
    if (natural.value <= 0f) return StackLayout(items, 1f, false)
    // Growth is limited by the width too, so a tall, narrow widget doesn't grow text that no longer fits a line.
    val maxScale = (size.width / GROWTH_WIDTH).coerceIn(1f, MAX_STACK_SCALE)
    if (room >= natural) return StackLayout(items, (room / natural).coerceAtMost(maxScale), false)
    val compact = room / stackHeight(items, compact = true)
    if (compact >= MIN_STACK_SCALE) return StackLayout(items, compact, true)
    // The top of the list, up to the first item that no longer fits.
    val shown = items.take(1) + items.drop(1).withIndex()
        .takeWhile { (index, _) -> stackHeight(items.take(index + 2), compact = true) * MIN_STACK_SCALE <= room }
        .map { it.value }
    // The items kept are then sized for the room they have, so their text is as large as it can be.
    return if (shown.size < items.size) stackLayout(shown, size) else StackLayout(shown, MIN_STACK_SCALE, true)
}

/** The stacked [items] and the gaps between them, at scale 1. */
private fun stackHeight(items: List<WidgetItem>, compact: Boolean = false): Dp =
    items.fold(0.dp) { used, item -> used + if (compact) item.compactHeight else item.height } +
        STACK_GAP * (items.size - 1).coerceAtLeast(0)

/**
 * The side of the large, centred current-hour picture above a stack, from the room the scaled items leave in
 * [size]; null when that room is too small, and the hour keeps its small picture beside its name.
 */
internal fun stackPictureSize(items: List<WidgetItem>, size: DpSize, scale: Float): Dp? {
    if (WidgetItem.HOUR !in items) return null
    val room = size.height - STACK_PADDING * 2 - stackHeight(items) * scale - STACK_GAP * scale - 8.dp
    return hourPictureSize(minOf(room, size.width - STACK_PADDING * 2), CURRENT_HOUR_PICTURE_MAX)
        ?.takeIf { it >= LARGE_PICTURE_MIN }
}

/** Below this, a picture above the stack would look like a stray icon; the small one beside the name is used. */
private val LARGE_PICTURE_MIN = 56.dp

internal const val MAX_STACK_SCALE = 1.5f

/** Width at which the items may grow by the full [MAX_STACK_SCALE]: a 4-column widget on a phone. */
private val GROWTH_WIDTH = 240.dp

/** Below this the text would be too small to read; the stack scrolls instead. */
internal const val MIN_STACK_SCALE = 0.65f

/** One widget that shows the items chosen for it, when it is placed or later from settings. */
internal class CombinedWidget : AgpeyaWidget() {
    @Composable
    override fun Content(context: Context, data: WidgetData) {
        val items = orderedItems(widgetItems(currentState<Preferences>()[WidgetItemsKey]) ?: DEFAULT_WIDGET_ITEMS)
        // A single item gets its full layout; several share one card, stacked, and scroll when they don't fit.
        when (items.singleOrNull()) {
            WidgetItem.HOUR -> CurrentHourContent(context, data)
            WidgetItem.DAY -> DayHoursContent(context, data)
            WidgetItem.REMINDER -> NextReminderContent(context, data)
            WidgetItem.VERSE -> HourVerseContent(context, data)
            null -> {
                val size = LocalSize.current
                val layout = stackLayout(items, size)
                val picture = if (layout.compact) null else stackPictureSize(items, size, layout.scale)
                StackedContent(context, data, layout, picture)
            }
        }
    }
}

@Composable
private fun StackedContent(
    context: Context,
    data: WidgetData,
    layout: StackLayout,
    picture: Dp?,
) {
    val scale = layout.scale
    val items = layout.shown
    val card = GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background, data.backgroundAlpha))
    val item: @Composable (Int, WidgetItem) -> Unit = { index, item ->
        Column(GlanceModifier.fillMaxWidth(), horizontalAlignment = data.start) {
            if (index > 0) Spacer(GlanceModifier.height(STACK_GAP * scale))
            when (item) {
                // When room is short, the hour's picture goes first; with room to spare it is large and centred
                // above the stack instead.
                WidgetItem.HOUR -> HourRow(context, data, scale, showPicture = !layout.compact && picture == null, titleLines = if (scale > 1f) 2 else 1)
                WidgetItem.DAY -> HoursRow(context, data, scale)
                WidgetItem.REMINDER -> ReminderRow(context, data, GlanceModifier.fillMaxWidth(), scale)
                WidgetItem.VERSE -> Column(
                    GlanceModifier.fillMaxWidth().clickable(openPrayer(context, data.current.key)),
                    horizontalAlignment = data.start,
                ) { Label(data, data.verse, data.text, (13 * scale).sp, bold = true, maxLines = if (layout.compact) 2 else 3) }
            }
        }
    }
    // The items stay together; room they can't use by growing is left above and below them.
    Column(
        card.padding(STACK_PADDING).clickable(openPrayer(context, data.current.key)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = data.start,
    ) {
        if (picture != null) {
            Box(GlanceModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Image(
                    provider = ImageProvider(data.current.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(picture).cornerRadius(14.dp),
                )
            }
            Spacer(GlanceModifier.height(STACK_GAP * scale))
        }
        items.forEachIndexed { index, entry -> item(index, entry) }
    }
}

/** The current hour in one line: its picture, name and the hour after it. */
@Composable
private fun HourRow(context: Context, data: WidgetData, scale: Float, showPicture: Boolean, titleLines: Int) {
    // Grows with [scale]; none when room is short or the widget is too narrow to keep the name readable beside it.
    val side = if (!showPicture || LocalSize.current.width < ROW_PICTURE_MIN_WIDTH) null else ROW_PICTURE_MAX * scale
    val picture: @Composable () -> Unit = {
        if (side != null) {
            Image(
                provider = ImageProvider(data.current.image),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.size(side).cornerRadius(10.dp),
            )
        }
    }
    Row(
        GlanceModifier.fillMaxWidth().clickable(openPrayer(context, data.current.key)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!data.mirror && side != null) {
            picture()
            Spacer(GlanceModifier.width(12.dp))
        }
        Column(GlanceModifier.defaultWeight(), horizontalAlignment = data.start) {
            // A second line only when the items have grown into spare room, so it can't push the next line out.
            Label(data, "${data.nowLabel} · ${data.current.title}", data.text, (14 * scale).sp, bold = true, maxLines = titleLines)
            Label(data, "${data.nextLabel}: ${data.next.title} · ${data.next.time}", data.text, (11 * scale).sp, alpha = 0.7f)
        }
        if (data.mirror && side != null) {
            Spacer(GlanceModifier.width(12.dp))
            picture()
        }
    }
}

/** Turns every reminder on or off from the reminder widget, as the settings switch does. */
internal class ToggleRemindersAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repository = PrayerSettingsRepository(context)
        val prayers = repository.settings.first()
        val enabled = parameters[ToggleableStateKey] ?: prayers.none { it.enabled }
        val updated = prayers.map { it.copy(enabled = enabled) }
        repository.saveSettings(
            updated,
            repository.readerFontSettings.first(),
            repository.pagedReading.first(),
            repository.prayerLanguage.first(),
        )
        PrayerAlarmScheduler.scheduleAll(context, updated)
        WidgetRefresh.refreshAll(context)
    }
}

/** Arms the hour-change refresh when a widget is placed and drops it when the last one goes. */
abstract class AgpeyaWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetRefresh.scheduleNextAsync(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetRefresh.scheduleNextAsync(context)
    }
}

class CurrentHourWidgetReceiver : AgpeyaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CurrentHourWidget()
}

class DayHoursWidgetReceiver : AgpeyaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DayHoursWidget()
}

class NextReminderWidgetReceiver : AgpeyaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextReminderWidget()
}

class HourVerseWidgetReceiver : AgpeyaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HourVerseWidget()
}

class CombinedWidgetReceiver : AgpeyaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CombinedWidget()
}

private const val VERSE_TEXT = 0xFFFFFFFF.toInt()

private fun color(argb: Int, alpha: Float = 1f) = ColorProvider(Color(argb).let { it.copy(alpha = it.alpha * alpha) })

/** Opens the app straight on [prayerKey], replacing whatever screen it was on. */
private fun openPrayer(context: Context, prayerKey: String): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .putExtra(PrayerNotification.EXTRA_OPEN_PRAYER, prayerKey)
        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        // Distinct data keeps one pending intent per hour instead of reusing the first one.
        .setData("agpeya://prayer/$prayerKey".toUri()),
)

/** Where a line of text starts, in the launcher's own direction. */
private val WidgetData.start get() = if (mirror) Alignment.End else Alignment.Start

/** In the app's language order, whichever way the launcher lays rows out. */
private fun <T> WidgetData.inOrder(items: List<T>) = if (mirror) items.reversed() else items

@Composable
private fun Label(
    data: WidgetData,
    text: String,
    argb: Int,
    size: TextUnit,
    bold: Boolean = false,
    alpha: Float = 1f,
    maxLines: Int = 1,
    center: Boolean = false,
) {
    // A leading direction mark keeps text that opens with a quote or a digit in the app's direction.
    Text(
        text = (if (data.rtl) "\u200F" else "\u200E") + text,
        maxLines = maxLines,
        style = TextStyle(
            color = color(argb, alpha),
            fontSize = size,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = when {
                center -> TextAlign.Center
                data.mirror -> TextAlign.End
                else -> TextAlign.Start
            },
        ),
    )
}
