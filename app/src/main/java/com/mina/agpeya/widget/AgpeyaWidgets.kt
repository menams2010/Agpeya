package com.mina.agpeya.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background))
            .clickable(openPrayer(context, data.current.key)),
    ) {
        Column(GlanceModifier.fillMaxSize().padding(12.dp), horizontalAlignment = data.start) {
            Image(
                provider = ImageProvider(data.current.image),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight().cornerRadius(14.dp),
            )
            Spacer(GlanceModifier.height(8.dp))
            Label(data, data.nowLabel, data.accent, 11.sp, bold = true)
            Label(data, data.current.title, data.text, 14.sp, bold = true, maxLines = 2)
            Label(data, "${data.nextLabel}: ${data.next.title} · ${data.next.time}", data.text, 11.sp, alpha = 0.7f, maxLines = 2)
        }
    }
}

/** W2 — today's hours in a row: done, now, and the times still to come. */
internal class DayHoursWidget : AgpeyaWidget() {
    @Composable
    override fun Content(context: Context, data: WidgetData) = DayHoursContent(context, data)
}

@Composable
private fun DayHoursContent(context: Context, data: WidgetData) {
    Column(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background)).padding(12.dp)
            .clickable(openPrayer(context, data.current.key)),
        horizontalAlignment = data.start,
    ) {
        Label(data, data.current.title, data.text, 15.sp, bold = true)
        Label(data, "${data.nextLabel}: ${data.next.title} · ${data.next.time}", data.text, 12.sp, alpha = 0.7f)
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            data.inOrder(data.hours).forEach { hour ->
                Column(
                    GlanceModifier.defaultWeight().clickable(openPrayer(context, hour.key)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val ring = if (hour.state == HourState.NOW) 44.dp else 36.dp
                    Box(
                        GlanceModifier.size(ring).cornerRadius(ring / 2)
                            .background(color(if (hour.state == HourState.NOW) data.accent else data.background)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            provider = ImageProvider(hour.image),
                            contentDescription = hour.title,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.size(ring - 6.dp).cornerRadius((ring - 6.dp) / 2),
                        )
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    when (hour.state) {
                        HourState.DONE -> Label(data, "✓", data.accent, 12.sp, bold = true)
                        HourState.NOW -> Label(data, data.nowLabel, data.accent, 11.sp, bold = true)
                        HourState.LATER -> Label(data, hour.time, data.text, 11.sp, alpha = 0.7f)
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
    val reminder = data.reminder
    Row(
        GlanceModifier.fillMaxSize().cornerRadius(20.dp).background(color(data.background))
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clickable(openPrayer(context, reminder?.key ?: data.current.key)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val picture: @Composable () -> Unit = {
            if (reminder != null) {
                Image(
                    provider = ImageProvider(reminder.image),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.size(44.dp).cornerRadius(22.dp),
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
        Spacer(GlanceModifier.width(12.dp))
        Column(GlanceModifier.defaultWeight(), horizontalAlignment = data.start) {
            if (reminder != null) {
                Label(data, reminder.title, data.text, 14.sp, bold = true)
                Label(data, reminder.time, data.accent, 13.sp, bold = true)
            } else {
                Label(data, data.remindersOffLabel, data.text, 14.sp, bold = true)
            }
        }
        Spacer(GlanceModifier.width(12.dp))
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
        Image(
            provider = ImageProvider(data.current.image),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = GlanceModifier.fillMaxSize(),
        )
        Box(GlanceModifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {}
        Column(
            GlanceModifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalAlignment = data.start,
        ) {
            Label(data, data.verse, VERSE_TEXT, 15.sp, bold = true, maxLines = 4)
            Spacer(GlanceModifier.height(6.dp))
            Label(data, data.current.title, VERSE_TEXT, 12.sp, alpha = 0.8f)
        }
    }
}

/** What the combined widget shows; [AUTO] picks by the widget's size. */
internal enum class WidgetStyle { AUTO, HOUR, DAY, REMINDER, VERSE }

/** The combined widget's chosen [WidgetStyle], kept in that widget's own state. */
internal val WidgetStyleKey = stringPreferencesKey("widget_style")

internal fun widgetStyle(name: String?): WidgetStyle =
    WidgetStyle.entries.firstOrNull { it.name == name } ?: WidgetStyle.AUTO

/** A short strip shows the reminder, a narrow square the current hour, anything wider today's hours. */
internal fun WidgetStyle.resolve(size: DpSize): WidgetStyle = when {
    this != WidgetStyle.AUTO -> this
    size.height < 100.dp -> WidgetStyle.REMINDER
    size.width < 200.dp -> WidgetStyle.HOUR
    else -> WidgetStyle.DAY
}

/** One widget that shows any of the four, chosen when it is placed and changeable later. */
internal class CombinedWidget : AgpeyaWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    @Composable
    override fun Content(context: Context, data: WidgetData) {
        val style = widgetStyle(currentState<Preferences>()[WidgetStyleKey])
        when (style.resolve(LocalSize.current)) {
            WidgetStyle.HOUR -> CurrentHourContent(context, data)
            WidgetStyle.REMINDER -> NextReminderContent(context, data)
            WidgetStyle.VERSE -> HourVerseContent(context, data)
            WidgetStyle.DAY, WidgetStyle.AUTO -> DayHoursContent(context, data)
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

private fun color(argb: Int, alpha: Float = 1f) = ColorProvider(Color(argb).copy(alpha = alpha))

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
) {
    // A leading direction mark keeps text that opens with a quote or a digit in the app's direction.
    Text(
        text = (if (data.rtl) "\u200F" else "\u200E") + text,
        maxLines = maxLines,
        style = TextStyle(
            color = color(argb, alpha),
            fontSize = size,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            textAlign = if (data.mirror) TextAlign.End else TextAlign.Start,
        ),
    )
}
