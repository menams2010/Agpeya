package com.mina.agpeya.events

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mina.agpeya.AppButton
import com.mina.agpeya.HourArt
import com.mina.agpeya.LayoutSpacing
import com.mina.agpeya.R
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.prayerTitle

/** One gathering: its prayers, sharing and editing, this device's options, and leaving or cancelling last. */
@Composable
internal fun EventDetails(
    joined: JoinedEvent,
    host: Boolean,
    now: Long,
    busy: Boolean,
    fontSettings: ReaderFontSettings,
    onBack: () -> Unit,
    onOpenPrayer: (String) -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onReminders: (Boolean) -> Unit,
    onHidden: (Boolean) -> Unit,
    onCancelForAll: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    val event = joined.event
    val active = !event.cancelled && event.endsAt > now
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen),
        contentPadding = PaddingValues(vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        item {
            EventPageHeader(event.title, fontSettings, enabled = true, onBack = onBack) {
                EventBadge(
                    stringResource(when {
                        event.cancelled -> R.string.events_cancelled
                        !active -> R.string.events_ended
                        event.startsAt <= now -> R.string.events_live
                        host -> R.string.events_role_host
                        else -> R.string.events_role_joined
                    }),
                    filled = active && event.startsAt <= now,
                )
            }
        }
        item {
            EventReadingText(
                listOfNotNull(
                    formatEventDay(event.startsAt, context),
                    formatEventClock(event.startsAt, context),
                    eventStartsIn(event.startsAt, now).takeIf { active },
                ).joinToString(" · "),
                fontSettings,
            )
        }
        item { EventActionCard {
            event.prayers.forEach { prayer ->
                val at = event.startOf(prayer)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Button) { onOpenPrayer(prayer.key) },
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        EventReadingText(prayerTitle(prayer.key), fontSettings, onCard = true)
                        if (calendarDaysBetween(event.startsAt, at) > 0) EventReadingText(
                            formatEventDay(at, context, "EEEE"), fontSettings, onCard = true,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    EventReadingText(formatEventClock(at, context), fontSettings, heading = true, onCard = true)
                    HourArt(prayer.key, Modifier.size(40.dp), MaterialTheme.shapes.small)
                }
            }
        } }
        if (active) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    AppButton(onClick = onShare, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.events_share), maxLines = 1)
                    }
                    if (host && event.startsAt > now) EventOutlinedButton(
                        onClick = onEdit, enabled = !busy, modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.events_edit), maxLines = 1) }
                }
            }
            item { EventActionCard {
                EventSwitchRow(
                    stringResource(R.string.events_enable_device_reminders), joined.remindersEnabled, !busy, fontSettings, onReminders,
                )
                if (joined.remindersEnabled) Column {
                    EventReadingText(
                        when {
                            event.eventReminderMinutes < 0 -> stringResource(R.string.events_no_start_reminder)
                            event.eventReminderMinutes == 0 -> stringResource(R.string.events_start_reminder_at_start)
                            else -> pluralStringResource(
                                R.plurals.events_start_reminder_before, event.eventReminderMinutes, event.eventReminderMinutes,
                            )
                        },
                        fontSettings, onCard = true, style = MaterialTheme.typography.bodyMedium,
                    )
                    EventReadingText(
                        stringResource(if (event.prayerReminders) R.string.events_prayer_reminders_on else R.string.events_prayer_reminders_off),
                        fontSettings, onCard = true, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                EventSwitchRow(stringResource(R.string.events_hide_from_home), joined.hidden, !busy, fontSettings, onHidden)
            } }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.Text)) {
                    TextButton(enabled = !busy, onClick = onRemove, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(
                            stringResource(if (host) R.string.events_remove_device else R.string.events_leave),
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (host && active) TextButton(
                        enabled = !busy, onClick = onCancelForAll, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text(stringResource(R.string.events_cancel_for_all), textAlign = TextAlign.Center) }
                }
            }
        }
        item {
            EventReadingText(
                stringResource(R.string.events_last_sync, formatEventTime(joined.syncedAt, context)), fontSettings,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
