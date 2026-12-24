package com.mina.agpeya.events

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.mina.agpeya.LayoutSpacing
import com.mina.agpeya.prayerTitle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.ui.geometry.Offset
import com.mina.agpeya.R
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.readerTextShadow
import com.mina.agpeya.readerTextStyle
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.delay

/** The clock, for «now» and «in 2 hours» to stay right while the page is open. */
@Composable
internal fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    return now
}

/** The phone on its side: little height, so parts go beside each other. The keyboard does not change it. */
@Composable
internal fun isLandscape(): Boolean = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

@Composable
internal fun EventActionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            content = content,
        )
    }
}

/** Text in the chosen reading font: in the reading colour on the page, in the card's own colour [onCard]. */
@Composable
internal fun EventReadingText(
    text: String,
    fontSettings: ReaderFontSettings,
    modifier: Modifier = Modifier,
    heading: Boolean = false,
    onCard: Boolean = false,
    style: TextStyle = if (heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
) {
    val color = Color(fontSettings.color)
    val shadow = if (onCard) null else readerTextShadow(color, fontSettings.shadowColor, fontSettings.shadowEnabled)
    val reading = readerTextStyle(style, fontSettings, shadow, heading = heading)
    Text(
        text,
        modifier = if (heading) modifier.semantics { heading() } else modifier,
        style = if (onCard) reading.copy(color = MaterialTheme.colorScheme.onSurface) else reading,
    )
}

/** A small label such as «organizer»; filled for the gathering that is on now. */
@Composable
internal fun EventBadge(text: String, filled: Boolean = false) {
    val shape = RoundedCornerShape(50)
    val colors = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (filled) colors.onPrimary else colors.onSurface,
        modifier = Modifier.clip(shape)
            .then(if (filled) Modifier.background(colors.primary) else Modifier.background(colors.surface).border(1.dp, colors.outlineVariant, shape))
            .padding(horizontal = LayoutSpacing.Item, vertical = 4.dp),
    )
}

/** The outlined button with a fill, so it stays readable over the page's picture. */
@Composable
internal fun EventOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = 48.dp),
    enabled = enabled,
    colors = ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ),
    content = content,
)

/** The one step that matters most on a page, in the accent colour. */
@Composable
internal fun EventPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = Button(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), enabled = enabled, content = content)

/** The prayers in order, each with its time and a dot, joined by a line. */
@Composable
internal fun EventPrayerSteps(event: PrayerEvent, prayers: List<EventPrayer>, fontSettings: ReaderFontSettings, context: Context) {
    val color = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth()) {
        prayers.forEachIndexed { index, prayer ->
            val at = event.startOf(prayer)
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EventReadingText(
                    formatEventClock(at, context), fontSettings, heading = true, onCard = true,
                    style = MaterialTheme.typography.titleSmall,
                )
                Canvas(Modifier.width(10.dp).fillMaxHeight()) {
                    val middle = Offset(size.width / 2, size.height / 2)
                    if (index > 0) drawLine(color, Offset(middle.x, 0f), middle, 2.dp.toPx())
                    if (index < prayers.lastIndex) drawLine(color, middle, Offset(middle.x, size.height), 2.dp.toPx())
                    drawCircle(color, size.width / 2, middle)
                }
                Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                    EventReadingText(prayerTitle(prayer.key), fontSettings, onCard = true)
                    if (calendarDaysBetween(event.startsAt, at) > 0) EventReadingText(
                        formatEventDay(at, context, "EEEE"), fontSettings, onCard = true,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
internal fun EventSwitchRow(text: String, checked: Boolean, enabled: Boolean, fontSettings: ReaderFontSettings, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EventReadingText(text, fontSettings, Modifier.weight(1f), onCard = true)
        Switch(checked = checked, enabled = enabled, onCheckedChange = null)
    }
}

/** The top of the details and editing pages: back, title, and room for a badge. */
@Composable
internal fun EventPageHeader(title: String, fontSettings: ReaderFontSettings, enabled: Boolean, onBack: () -> Unit, end: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, enabled = enabled) {
            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.events_back))
        }
        EventReadingText(title, fontSettings, Modifier.weight(1f), heading = true, style = MaterialTheme.typography.titleLarge)
        end()
    }
}

internal fun formatEventTime(time: Long, context: Context): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM, context.resources.configuration.locales[0]).format(Date(time)) +
        " " + formatEventClock(time, context)

/** The hour alone, on the same 24-hour clock as the rest of the app. */
internal fun formatEventClock(time: Long, context: Context): String =
    SimpleDateFormat("HH:mm", context.resources.configuration.locales[0]).format(Date(time))

/** The hour, with the day's name before it when it is not on the same day as [reference]. */
internal fun formatEventClockFrom(time: Long, reference: Long, context: Context): String =
    if (calendarDaysBetween(reference, time) == 0) formatEventClock(time, context)
    else formatEventDay(time, context, "EEEE") + " " + formatEventClock(time, context)

internal fun formatEventDay(time: Long, context: Context, skeleton: String = "EEEEdMMMM"): String {
    val locale = context.resources.configuration.locales[0]
    return SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(Date(time))
}

/** Calendar days from [from] to [to]: 0 on the same day, 1 for the day after. */
internal fun calendarDaysBetween(from: Long, to: Long): Int {
    fun noon(time: Long) = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return Math.round((noon(to) - noon(from)) / 86_400_000.0).toInt()
}

@Composable
internal fun eventDayText(time: Long, now: Long, otherDays: String = "EEEEdMMMM"): String = when (calendarDaysBetween(now, time)) {
    0 -> stringResource(R.string.events_today)
    1 -> stringResource(R.string.events_tomorrow)
    else -> formatEventDay(time, LocalContext.current, otherDays)
}

/** «Today · 21:00 – 22:00». */
@Composable
internal fun eventRangeText(event: PrayerEvent, now: Long): String {
    val context = LocalContext.current
    return eventDayText(event.startsAt, now) + " · " + stringResource(
        R.string.events_time_range, formatEventClock(event.startsAt, context), formatEventClockFrom(event.endsAt, event.startsAt, context),
    )
}

/** «in 2 hours», or null once it has started. */
@Composable
internal fun eventStartsIn(startsAt: Long, now: Long): String? {
    val minutes = ((startsAt - now + 59_999) / 60_000).toInt()
    return when {
        startsAt <= now -> null
        minutes < 60 -> pluralStringResource(R.plurals.events_in_minutes, minutes, minutes)
        minutes < 24 * 60 -> (minutes / 60).let { pluralStringResource(R.plurals.events_in_hours, it, it) }
        else -> calendarDaysBetween(now, startsAt).let { pluralStringResource(R.plurals.events_in_days, it, it) }
    }
}
