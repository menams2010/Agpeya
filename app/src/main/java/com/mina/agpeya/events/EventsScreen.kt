package com.mina.agpeya.events

import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.R
import com.mina.agpeya.MessageDialog
import com.mina.agpeya.AppButton
import com.mina.agpeya.LayoutSpacing
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.readableHeadingSurface
import com.mina.agpeya.readerTextShadow
import com.mina.agpeya.readerTextStyle
import java.text.DateFormat
import java.util.Calendar
import java.util.TimeZone

@Composable
fun EventsScreen(
    viewModel: EventsViewModel,
    onOpenPrayer: (String) -> Unit,
    fontSettings: ReaderFontSettings,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val events by viewModel.events.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val uid by viewModel.userId.collectAsState()
    val limits = remember(viewModel) { viewModel.limits }
    var editing by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var joining by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var cancelId by rememberSaveable { mutableStateOf<String?>(null) }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }
    var notificationsAllowed by remember { mutableStateOf(true) }
    var exactAllowed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycle) {
        fun updatePermissions() {
            notificationsAllowed = EventAlerts.notificationsEnabled(context)
            exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        }
        updatePermissions()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) updatePermissions()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = editing && !busy) { editing = false }
    if (editing) {
        val previous = events.firstOrNull { it.event.id == editingId }?.event
        EventEditor(
            previous = previous,
            busy = busy,
            fontSettings = fontSettings,
            onCancel = { editing = false },
            onSave = { draft -> viewModel.save(draft, previous) { editing = false } },
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            EventReadingText(stringResource(R.string.events_title), fontSettings, heading = true)
            EventReadingText(stringResource(R.string.events_intro), fontSettings)
            EventReadingText(stringResource(R.string.events_sync_info), fontSettings)
            EventReadingText(
                stringResource(
                    R.string.events_quota_info,
                    pluralStringResource(
                        R.plurals.events_minutes, limits.automaticRefreshMinutes, limits.automaticRefreshMinutes,
                    ),
                    pluralStringResource(
                        R.plurals.events_seconds, limits.manualRefreshSeconds, limits.manualRefreshSeconds,
                    ),
                ),
                fontSettings,
            )
        }
        if (!viewModel.configured) item {
            EventReadingText(stringResource(R.string.events_setup_info), fontSettings)
        }
        if (viewModel.paused) item {
            EventReadingText(stringResource(R.string.events_paused), fontSettings)
        }
        if (!notificationsAllowed) item { EventActionCard {
            EventReadingText(stringResource(R.string.events_notifications_disabled), fontSettings, onCard = true)
            OutlinedButton(onClick = {
                context.startActivity(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    } else {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                    },
                )
            }) { Text(stringResource(R.string.events_notification_settings)) }
        } }
        if (!exactAllowed) item { EventActionCard {
            EventReadingText(stringResource(R.string.events_exact_alarm_warning), fontSettings, onCard = true)
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.fromParts("package", context.packageName, null)))
                }
            }) { Text(stringResource(R.string.events_allow_exact_alarms)) }
        } }
        item { EventActionCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                AppButton(
                    enabled = viewModel.available && !busy,
                    onClick = { editingId = null; editing = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("+  " + stringResource(R.string.events_create), maxLines = 1) }
                OutlinedButton(
                    enabled = viewModel.available && !busy,
                    onClick = { joining = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text("#  " + stringResource(R.string.events_join_by_code), maxLines = 1) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(
                        enabled = viewModel.available,
                        onClick = { viewModel.refresh(force = true) },
                    ) { Text("↻  " + stringResource(R.string.events_refresh)) }
                }
            }
        } }
        if (events.isEmpty()) item { EventReadingText(stringResource(R.string.events_empty), fontSettings) }
        items(events, key = { it.event.id }) { joined ->
            val event = joined.event
            val host = uid == event.hostId
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EventReadingText(event.title, fontSettings, heading = true, onCard = true)
                    EventReadingText(formatEventTime(event.startsAt, context), fontSettings, onCard = true)
                    EventReadingText(TimeZone.getDefault().id, fontSettings, onCard = true)
                    EventReadingText(when {
                        event.cancelled -> stringResource(R.string.events_status_cancelled)
                        event.endsAt < System.currentTimeMillis() -> stringResource(R.string.events_status_ended)
                        host -> stringResource(R.string.events_status_host)
                        else -> stringResource(R.string.events_status_joined)
                    }, fontSettings, onCard = true)
                    EventReadingText(
                        if (event.eventReminderMinutes < 0) stringResource(R.string.events_no_start_reminder)
                        else if (event.eventReminderMinutes == 0) stringResource(R.string.events_start_reminder_at_start)
                        else pluralStringResource(R.plurals.events_start_reminder_before, event.eventReminderMinutes, event.eventReminderMinutes),
                        fontSettings, onCard = true,
                    )
                    EventReadingText(stringResource(if (event.prayerReminders) R.string.events_prayer_reminders_on else R.string.events_prayer_reminders_off), fontSettings, onCard = true)
                    event.prayers.forEach { prayer ->
                        TextButton(onClick = { onOpenPrayer(prayer.key) }) {
                            Text(stringResource(R.string.events_prayer_time, PrayerCatalog.titleFor(prayer.key, context),
                                formatEventTime(event.startsAt + prayer.offsetMinutes * 60_000L, context)))
                        }
                    }
                    EventReadingText(stringResource(R.string.events_last_sync, formatEventTime(joined.syncedAt, context)), fontSettings, onCard = true)
                    if (!event.cancelled && event.endsAt > System.currentTimeMillis()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = joined.remindersEnabled,
                                enabled = !busy,
                                onCheckedChange = { viewModel.setReminders(joined, it) },
                            )
                            Text(stringResource(R.string.events_enable_device_reminders))
                        }
                        TextButton(onClick = {
                            context.startActivity(Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain")
                                    .putExtra(Intent.EXTRA_SUBJECT, event.title)
                                    .putExtra(
                                        Intent.EXTRA_TEXT,
                                        resources.getString(R.string.events_share_template, event.title,
                                            formatEventTime(event.startsAt, context), TimeZone.getDefault().id, event.id),
                                    ),
                                resources.getString(R.string.events_share_chooser),
                            ))
                        }) { Text(stringResource(R.string.events_share_code)) }
                        if (host) {
                            if (event.startsAt > System.currentTimeMillis()) TextButton(
                                enabled = !busy,
                                onClick = { editingId = event.id; editing = true },
                            ) { Text(stringResource(R.string.events_edit)) }
                            TextButton(enabled = !busy, onClick = { cancelId = event.id }) {
                                Text(stringResource(R.string.events_cancel_for_all))
                            }
                        }
                    }
                    TextButton(enabled = !busy, onClick = { removeId = event.id }) {
                        Text(stringResource(if (host) R.string.events_remove_device else R.string.events_leave))
                    }
                }
            }
        }
        item {
            EventReadingText(stringResource(R.string.events_identity_info), fontSettings)
        }
    }

    if (joining) MessageDialog(
        onDismissRequest = { if (!busy) joining = false },
        title = { Text(stringResource(R.string.events_join_title)) },
        text = {
            Column {
                Text(stringResource(R.string.events_join_info))
                OutlinedTextField(
                    value = code, onValueChange = { code = it }, singleLine = true,
                    enabled = !busy, label = { Text(stringResource(R.string.events_invitation_code)) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && code.isNotBlank(), onClick = {
                viewModel.join(code) { joining = false; code = "" }
            }) { Text(stringResource(R.string.events_join)) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { joining = false }) { Text(stringResource(R.string.events_back)) }
        },
    )
    val cancelling = events.firstOrNull { it.event.id == cancelId }
    if (cancelling != null) MessageDialog(
        onDismissRequest = { cancelId = null },
        title = { Text(stringResource(R.string.events_cancel_title)) },
        text = { Text(stringResource(R.string.events_cancel_info)) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { viewModel.cancel(cancelling); cancelId = null }) {
                Text(stringResource(R.string.events_cancel))
            }
        },
        dismissButton = { TextButton(onClick = { cancelId = null }) { Text(stringResource(R.string.events_back)) } },
    )
    val removing = events.firstOrNull { it.event.id == removeId }
    if (removing != null) MessageDialog(
        onDismissRequest = { removeId = null },
        title = { Text(stringResource(R.string.events_remove_title)) },
        text = { Text(stringResource(R.string.events_remove_info)) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = { viewModel.leave(removing); removeId = null }) {
                Text(stringResource(R.string.events_remove))
            }
        },
        dismissButton = { TextButton(onClick = { removeId = null }) { Text(stringResource(R.string.events_back)) } },
    )
}

@Composable
private fun EventActionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(LayoutSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            content = content,
        )
    }
}

@Composable
private fun EventReadingText(
    text: String,
    fontSettings: ReaderFontSettings,
    heading: Boolean = false,
    onCard: Boolean = false,
) {
    val color = Color(fontSettings.color)
    val shadow = readerTextShadow(color, fontSettings.shadowColor, fontSettings.shadowEnabled)
    val modifier = if (onCard) {
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .background(readableHeadingSurface(color, MaterialTheme.colorScheme.surfaceContainerLow))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    } else {
        Modifier
    }
    Text(
        text,
        modifier = modifier,
        style = readerTextStyle(
            if (heading) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            fontSettings,
            shadow,
            heading = heading,
        ),
    )
}

@Composable
private fun EventEditor(
    previous: PrayerEvent?,
    busy: Boolean,
    fontSettings: ReaderFontSettings,
    onCancel: () -> Unit,
    onSave: (EventDraft) -> Unit,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val catalog = PrayerCatalog.gatheringPrayers
    var title by rememberSaveable(previous?.id) { mutableStateOf(previous?.title ?: "") }
    var startsAt by rememberSaveable(previous?.id) {
        mutableStateOf(previous?.startsAt ?: Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis)
    }
    var keys by rememberSaveable(previous?.id) {
        mutableStateOf(previous?.prayers?.joinToString(",") { it.key } ?: catalog.first().key)
    }
    var offsets by rememberSaveable(previous?.id) {
        mutableStateOf(catalog.joinToString(",") { spec ->
            previous?.prayers?.firstOrNull { it.key == spec.key }?.offsetMinutes?.toString() ?: "0"
        })
    }
    var reminder by rememberSaveable(previous?.id) { mutableStateOf(previous?.eventReminderMinutes ?: 15) }
    var prayerAlerts by rememberSaveable(previous?.id) { mutableStateOf(previous?.prayerReminders ?: true) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { EventActionCard {
            EventReadingText(stringResource(if (previous == null) R.string.events_create_title else R.string.events_edit), fontSettings, heading = true, onCard = true)
            OutlinedTextField(
                value = title, onValueChange = { title = it }, enabled = !busy,
                label = { Text(stringResource(R.string.events_event_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                textStyle = MaterialTheme.typography.bodyLarge,
            )
            EventReadingText(stringResource(R.string.events_timezone_info, TimeZone.getDefault().id), fontSettings, onCard = true)
            OutlinedButton(enabled = !busy, onClick = {
                val calendar = Calendar.getInstance().apply { timeInMillis = startsAt }
                DatePickerDialog(context, { _, year, month, day ->
                    calendar.set(year, month, day)
                    startsAt = calendar.timeInMillis
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
            }) { Text(stringResource(R.string.events_date, DateFormat.getDateInstance(DateFormat.DEFAULT, locale).format(java.util.Date(startsAt)))) }
            OutlinedButton(enabled = !busy, onClick = {
                val calendar = Calendar.getInstance().apply { timeInMillis = startsAt }
                TimePickerDialog(context, { _, hour, minute ->
                    calendar.set(Calendar.HOUR_OF_DAY, hour)
                    calendar.set(Calendar.MINUTE, minute)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    startsAt = calendar.timeInMillis
                }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
            }) { Text(stringResource(R.string.events_time, DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(java.util.Date(startsAt)))) }
            EventReadingText(stringResource(R.string.events_prayer_selection_info), fontSettings, onCard = true)
        } }
        items(catalog, key = { it.key }) { prayer ->
            val selected = prayer.key in keys.split(",")
            val index = catalog.indexOf(prayer)
            EventActionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = selected, enabled = !busy, onCheckedChange = { checked ->
                        val selection = keys.split(",").filter(String::isNotBlank).toMutableSet()
                        if (checked) selection.add(prayer.key) else selection.remove(prayer.key)
                        keys = catalog.filter { it.key in selection }.joinToString(",") { it.key }
                    })
                    EventReadingText(PrayerCatalog.titleFor(prayer.key, context), fontSettings, onCard = true)
                }
                if (selected) OutlinedTextField(
                    value = offsets.split(",")[index],
                    onValueChange = { text ->
                        if (text.length <= 4 && text.all { it in '0'..'9' }) {
                            offsets = offsets.split(",").toMutableList().apply { this[index] = text }.joinToString(",")
                        }
                    },
                    enabled = !busy,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    label = { Text(stringResource(R.string.events_offset_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            }
        }
        item { EventActionCard {
            EventReadingText(stringResource(R.string.events_start_reminder), fontSettings, onCard = true)
            PrayerEvent.REMINDER_OPTIONS.chunked(3).forEach { choices ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { minutes ->
                        FilterChip(
                            selected = reminder == minutes, enabled = !busy,
                            onClick = { reminder = minutes },
                            label = { Text(when (minutes) {
                                -1 -> stringResource(R.string.events_none)
                                0 -> stringResource(R.string.events_at_start)
                                else -> pluralStringResource(R.plurals.events_minutes, minutes, minutes)
                            }) },
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = prayerAlerts, enabled = !busy, onCheckedChange = { prayerAlerts = it })
                EventReadingText(stringResource(R.string.events_prayer_reminders_on), fontSettings, onCard = true)
            }
            error?.let { EventReadingText(stringResource(it), fontSettings, onCard = true) }
            if (busy) CircularProgressIndicator()
            AppButton(enabled = !busy, onClick = {
                try {
                    val prayers = catalog.mapIndexedNotNull { index, prayer ->
                        if (prayer.key !in keys.split(",")) null
                        else EventPrayer(prayer.key, offsets.split(",")[index].toIntOrNull()
                            ?: throw EventValidationException(R.string.events_enter_prayer_time))
                    }
                    PrayerEvent(
                        PrayerEvent.newId(), "draft", title.trim(), startsAt, prayers, reminder, prayerAlerts,
                    ).validate()
                    if (startsAt <= System.currentTimeMillis()) throw EventValidationException(R.string.events_future_start)
                    error = null
                    onSave(EventDraft(title, startsAt, prayers, reminder, prayerAlerts))
                } catch (invalid: IllegalArgumentException) {
                    error = (invalid as? EventValidationException)?.stringId ?: R.string.events_invalid_data
                }
            }) { Text(stringResource(R.string.events_save)) }
            TextButton(enabled = !busy, onClick = onCancel) { Text(stringResource(R.string.events_back)) }
        } }
    }
}

private fun formatEventTime(time: Long, context: Context): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, context.resources.configuration.locales[0])
        .format(java.util.Date(time))
