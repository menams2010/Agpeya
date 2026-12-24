package com.mina.agpeya.events

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mina.agpeya.AppButton
import com.mina.agpeya.LayoutSpacing
import com.mina.agpeya.R
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.prayerTitle
import java.util.Calendar

private val prayersSaver = listSaver<List<EventPrayer>, String>(
    save = { prayers -> prayers.map { "${it.key}:${it.offsetMinutes}" } },
    restore = { saved -> saved.map { EventPrayer(it.substringBeforeLast(":"), it.substringAfterLast(":").toInt()) } },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EventEditor(
    previous: PrayerEvent?,
    busy: Boolean,
    fontSettings: ReaderFontSettings,
    onCancel: () -> Unit,
    onSave: (EventDraft) -> Unit,
) {
    val context = LocalContext.current
    var title by rememberSaveable(previous?.id) { mutableStateOf(previous?.title ?: "") }
    var startsAt by rememberSaveable(previous?.id) {
        mutableLongStateOf(previous?.startsAt ?: Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis)
    }
    var prayers by rememberSaveable(previous?.id, stateSaver = prayersSaver) {
        mutableStateOf(previous?.prayers ?: emptyList<EventPrayer>().adding(PrayerCatalog.gatheringPrayers.first().key))
    }
    var reminder by rememberSaveable(previous?.id) { mutableIntStateOf(previous?.eventReminderMinutes ?: 15) }
    var prayerAlerts by rememberSaveable(previous?.id) { mutableStateOf(previous?.prayerReminders ?: true) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf(false) }

    fun pickStart() = pickTime(context, startsAt) { hour, minute ->
        startsAt = Calendar.getInstance().apply {
            timeInMillis = startsAt
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        error = null
    }

    fun save() {
        try {
            PrayerEvent(PrayerEvent.newId(), "draft", title.trim(), startsAt, prayers, reminder, prayerAlerts).validate()
            if (startsAt <= System.currentTimeMillis()) throw EventValidationException(R.string.events_future_start)
            error = null
            onSave(EventDraft(title, startsAt, prayers, reminder, prayerAlerts))
        } catch (invalid: IllegalArgumentException) {
            error = (invalid as? EventValidationException)?.stringId ?: R.string.events_invalid_data
        }
    }

    val landscape = isLandscape()
    val inOrder = prayers.zipWithNext().all { (a, b) -> a.offsetMinutes <= b.offsetMinutes }
    val summary = @Composable { modifier: Modifier ->
        val problem = error ?: R.string.events_invalid_prayer_order.takeUnless { inOrder }
        val end = startsAt + (prayers.maxOf { it.offsetMinutes } + PrayerEvent.PRAYER_MINUTES) * 60_000L
        Text(
            problem?.let { stringResource(it) } ?: stringResource(
                R.string.events_summary,
                pluralStringResource(R.plurals.events_prayer_count, prayers.size, prayers.size),
                formatEventClock(startsAt, context), formatEventClockFrom(end, startsAt, context),
            ),
            modifier.semantics { if (problem != null) liveRegion = LiveRegionMode.Polite },
            color = if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    val saveButton = @Composable {
        AppButton(enabled = !busy && inOrder, onClick = ::save, modifier = Modifier.heightIn(min = 48.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(stringResource(R.string.events_save), maxLines = 1)
        }
    }
    val header = @Composable { end: @Composable () -> Unit ->
        EventPageHeader(
            stringResource(if (previous == null) R.string.events_create_title else R.string.events_edit),
            fontSettings, enabled = !busy, onBack = onCancel, end = end,
        )
    }

    Column(Modifier.fillMaxSize()) {
        // On its side the phone has no height for a bar at the bottom too, so saving joins the title.
        if (landscape) Box(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Text),
        ) {
            header {
                summary(Modifier.widthIn(max = 280.dp).padding(end = LayoutSpacing.Text))
                saveButton()
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = LayoutSpacing.Screen),
            contentPadding = PaddingValues(vertical = LayoutSpacing.Item),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
        ) {
            if (!landscape) item { header {} }
            item { EventActionCard {
                EventReadingText(stringResource(R.string.events_section_time), fontSettings, heading = true, onCard = true)
                OutlinedTextField(
                    value = title, onValueChange = { title = it; error = null }, enabled = !busy,
                    label = { Text(stringResource(R.string.events_event_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    val day = formatEventDay(startsAt, context)
                    val dayLabel = stringResource(R.string.events_choose_date, day)
                    EventOutlinedButton(
                        enabled = !busy,
                        modifier = Modifier.weight(1f).semantics { contentDescription = dayLabel },
                        onClick = {
                            val calendar = Calendar.getInstance().apply { timeInMillis = startsAt }
                            DatePickerDialog(context, { _, year, month, date ->
                                calendar.set(year, month, date)
                                startsAt = calendar.timeInMillis
                                error = null
                            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
                        },
                    ) { Text(day) }
                    TimeButton(stringResource(R.string.events_start_time), startsAt, !busy, ::pickStart)
                }
            } }
            item { EventActionCard {
                EventReadingText(stringResource(R.string.events_section_prayers), fontSettings, heading = true, onCard = true)
                prayers.forEachIndexed { index, prayer ->
                    val name = prayerTitle(prayer.key)
                    val at = startsAt + prayer.offsetMinutes * 60_000L
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = LayoutSpacing.Text)) {
                            EventReadingText(name, fontSettings, onCard = true)
                            if (calendarDaysBetween(startsAt, at) > 0) EventReadingText(
                                formatEventDay(at, context, "EEEE"), fontSettings, onCard = true,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        TimeButton(name, at, !busy) {
                            // The first prayer starts with the gathering, so its time moves the whole gathering.
                            if (index == 0) pickStart() else pickTime(context, at) { hour, minute ->
                                val offset = offsetUntil(startsAt, hour, minute)
                                prayers = prayers.map { if (it.key == prayer.key) it.copy(offsetMinutes = offset) else it }
                                error = null
                            }
                        }
                        IconButton(enabled = !busy && prayers.size > 1, onClick = {
                            val (left, shift) = prayers.removing(prayer.key)
                            prayers = left
                            startsAt += shift * 60_000L
                            error = null
                        }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.events_remove_prayer, name), Modifier.size(20.dp))
                        }
                    }
                }
                val remaining = PrayerCatalog.gatheringPrayers.filterNot { spec -> prayers.any { it.key == spec.key } }
                if (remaining.isNotEmpty()) Box {
                    EventOutlinedButton(enabled = !busy, onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(stringResource(R.string.events_add_prayer), Modifier.padding(start = LayoutSpacing.Text))
                    }
                    DropdownMenu(expanded = adding, onDismissRequest = { adding = false }) {
                        remaining.forEach { spec ->
                            DropdownMenuItem(
                                text = { Text(prayerTitle(spec.key)) },
                                onClick = {
                                    prayers = prayers.adding(spec.key)
                                    adding = false
                                    error = null
                                },
                            )
                        }
                    }
                }
            } }
            item { EventActionCard {
                EventReadingText(stringResource(R.string.events_section_reminder), fontSettings, heading = true, onCard = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    PrayerEvent.REMINDER_OPTIONS.forEach { minutes ->
                        FilterChip(
                            selected = reminder == minutes, enabled = !busy,
                            onClick = { reminder = minutes },
                            // The default selected fill is the card's own colour, so a choice would not show.
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            label = { Text(when (minutes) {
                                -1 -> stringResource(R.string.events_none)
                                0 -> stringResource(R.string.events_at_start)
                                else -> pluralStringResource(R.plurals.events_minutes, minutes, minutes)
                            }) },
                        )
                    }
                }
                EventSwitchRow(stringResource(R.string.events_prayer_reminders_on), prayerAlerts, !busy, fontSettings) { prayerAlerts = it }
            } }
        }
        if (!landscape) Row(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = LayoutSpacing.Screen, vertical = LayoutSpacing.Text),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            summary(Modifier.weight(1f))
            saveButton()
        }
    }
}

@Composable
private fun TimeButton(name: String, time: Long, enabled: Boolean, onClick: () -> Unit) {
    val clock = formatEventClock(time, LocalContext.current)
    val label = stringResource(R.string.events_choose_time, name, clock)
    EventOutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) { Text(clock) }
}

private fun pickTime(context: Context, time: Long, onPicked: (Int, Int) -> Unit) {
    val calendar = Calendar.getInstance().apply { timeInMillis = time }
    TimePickerDialog(
        context, { _, hour, minute -> onPicked(hour, minute) },
        calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true,
    ).show()
}
