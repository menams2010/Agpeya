package com.mina.agpeya.events

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mina.agpeya.AppButton
import com.mina.agpeya.HourArt
import com.mina.agpeya.LayoutSpacing
import com.mina.agpeya.MessageDialog
import com.mina.agpeya.R
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.prayerTitle
import java.util.TimeZone

@Composable
fun EventsScreen(
    viewModel: EventsViewModel,
    onOpenPrayer: (String) -> Unit,
    fontSettings: ReaderFontSettings,
) {
    val context = LocalContext.current
    val events by viewModel.events.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val uid by viewModel.userId.collectAsState()
    val join by viewModel.join.collectAsState()
    val found by viewModel.found.collectAsState()
    val now = rememberNow()
    var editing by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var inviteId by rememberSaveable { mutableStateOf<String?>(null) }
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var cancelId by rememberSaveable { mutableStateOf<String?>(null) }
    var removeId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(found) {
        found?.let {
            editing = false
            openId = it
            viewModel.clearFound()
        }
    }

    // Kept here so the list comes back as it was left after a gathering or the form is closed.
    val listState = rememberLazyListState()
    var pastOpen by rememberSaveable { mutableStateOf(false) }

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

    val opened = events.firstOrNull { it.event.id == openId }
    BackHandler(enabled = opened != null) { openId = null }
    if (opened != null) {
        EventDetails(
            joined = opened,
            host = uid == opened.event.hostId,
            now = now,
            busy = busy,
            fontSettings = fontSettings,
            onBack = { openId = null },
            onOpenPrayer = onOpenPrayer,
            onShare = { inviteId = opened.event.id },
            onEdit = { editingId = opened.event.id; editing = true },
            onReminders = { viewModel.setReminders(opened, it) },
            onHidden = { viewModel.setHidden(opened, it) },
            onCancelForAll = { cancelId = opened.event.id },
            onRemove = { removeId = opened.event.id },
        )
    } else {
        EventList(
            viewModel = viewModel,
            events = events,
            uid = uid,
            now = now,
            busy = busy,
            fontSettings = fontSettings,
            listState = listState,
            pastOpen = pastOpen,
            onPastOpen = { pastOpen = it },
            onCreate = { editingId = null; editing = true },
            onJoin = viewModel::startJoin,
            onAbout = { aboutOpen = true },
            onOpen = { openId = it.event.id },
            onOpenPrayer = onOpenPrayer,
            onShare = { inviteId = it.id },
        )
    }

    if (aboutOpen) AboutGatheringsDialog(viewModel) { aboutOpen = false }
    join?.let { JoinInvitation(it, now, busy, fontSettings, viewModel) }
    events.firstOrNull { it.event.id == inviteId }?.let { InviteSheet(it.event, now, fontSettings) { inviteId = null } }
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
private fun EventList(
    viewModel: EventsViewModel,
    events: List<JoinedEvent>,
    uid: String?,
    now: Long,
    busy: Boolean,
    fontSettings: ReaderFontSettings,
    listState: LazyListState,
    pastOpen: Boolean,
    onPastOpen: (Boolean) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onAbout: () -> Unit,
    onOpen: (JoinedEvent) -> Unit,
    onOpenPrayer: (String) -> Unit,
    onShare: (PrayerEvent) -> Unit,
) {
    val (coming, past) = remember(events, now) {
        events.sortedBy { it.event.startsAt }.partition { !it.event.cancelled && it.event.endsAt > now }
    }
    val (notificationsAllowed, exactAllowed) = rememberReminderPermissions()
    val createLabel = @Composable {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.events_create), Modifier.padding(start = LayoutSpacing.Text), maxLines = 1)
    }
    val joinButton = @Composable { modifier: Modifier ->
        EventOutlinedButton(enabled = viewModel.available && !busy, onClick = onJoin, modifier = modifier) {
            Text(stringResource(R.string.events_join_by_invitation), maxLines = 1)
        }
    }
    val actions = @Composable {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            AppButton(
                enabled = viewModel.available && !busy,
                onClick = onCreate,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { createLabel() }
            joinButton(Modifier.weight(1f))
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = LayoutSpacing.Screen),
        contentPadding = PaddingValues(vertical = LayoutSpacing.Item),
        verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                EventReadingText(
                    stringResource(R.string.events_title), fontSettings, Modifier.weight(1f),
                    heading = true, style = MaterialTheme.typography.titleLarge,
                )
                if (busy) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else IconButton(enabled = viewModel.available, onClick = { viewModel.refresh(force = true) }) {
                    Icon(painterResource(R.drawable.ic_refresh), contentDescription = stringResource(R.string.events_refresh))
                }
                IconButton(onClick = onAbout) {
                    Icon(painterResource(R.drawable.ic_info), contentDescription = stringResource(R.string.events_about))
                }
            }
        }
        if (!viewModel.configured) item { EventActionCard {
            EventReadingText(stringResource(R.string.events_setup_info), fontSettings, onCard = true)
        } }
        if (viewModel.paused) item { EventActionCard {
            EventReadingText(stringResource(R.string.events_paused), fontSettings, onCard = true)
        } }
        if (!notificationsAllowed || !exactAllowed) item { EventPermissionCards(notificationsAllowed, exactAllowed, fontSettings) }
        if (coming.isEmpty()) item {
            // On its side the phone has little height: the buttons stand beside each other so both are seen without scrolling.
            val onSide = isLandscape()
            Column(
                Modifier.fillMaxWidth().padding(vertical = if (onSide) 0.dp else LayoutSpacing.Bottom),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                Icon(
                    painterResource(R.drawable.ic_event), contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(if (onSide) 48.dp else 64.dp),
                )
                EventReadingText(
                    stringResource(R.string.events_empty), fontSettings, heading = true,
                    style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                )
                EventReadingText(
                    stringResource(R.string.events_empty_info), fontSettings,
                    style = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
                )
                val createButton = @Composable { modifier: Modifier ->
                    EventPrimaryButton(enabled = viewModel.available && !busy, onClick = onCreate, modifier = modifier) { createLabel() }
                }
                if (onSide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    createButton(Modifier.weight(1f))
                    joinButton(Modifier.weight(1f))
                } else {
                    createButton(Modifier.fillMaxWidth())
                    joinButton(Modifier.fillMaxWidth())
                }
            }
        } else {
            // A gathering that is on now comes before everything else.
            val live = coming.first().event.startsAt <= now
            if (!live) item(key = "actions") { actions() }
            item(key = coming.first().event.id) {
                FeaturedEvent(coming.first(), uid == coming.first().event.hostId, now, fontSettings, onOpen, onOpenPrayer, onShare)
            }
            if (live) item(key = "actions") { actions() }
            items(coming.drop(1), key = { it.event.id }) { EventRow(it, uid == it.event.hostId, now, fontSettings, onOpen) }
        }
        if (past.isNotEmpty()) {
            item {
                Card(onClick = { onPastOpen(!pastOpen) }, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = LayoutSpacing.CardPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EventReadingText(stringResource(R.string.events_past, past.size), fontSettings, Modifier.weight(1f), onCard = true)
                        Icon(
                            painterResource(R.drawable.ic_expand),
                            contentDescription = stringResource(if (pastOpen) R.string.events_hide_past else R.string.events_show_past),
                            modifier = Modifier.rotate(if (pastOpen) 180f else 0f),
                        )
                    }
                }
            }
            if (pastOpen) items(past.asReversed(), key = { it.event.id }) {
                EventRow(it, uid == it.event.hostId, now, fontSettings, onOpen)
            }
        }
    }
}

/** The gathering that is on now, or the nearest one. */
@Composable
private fun FeaturedEvent(
    joined: JoinedEvent,
    host: Boolean,
    now: Long,
    fontSettings: ReaderFontSettings,
    onOpen: (JoinedEvent) -> Unit,
    onOpenPrayer: (String) -> Unit,
    onShare: (PrayerEvent) -> Unit,
) {
    val context = LocalContext.current
    val event = joined.event
    val live = event.startsAt <= now
    val prayer = event.prayerAt(now)
    val about = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
            EventBadge(eventStartsIn(event.startsAt, now) ?: stringResource(R.string.events_live), filled = live)
            EventReadingText(event.title, fontSettings, heading = true, onCard = true, style = MaterialTheme.typography.titleLarge)
            EventReadingText(eventRangeText(event, now), fontSettings, onCard = true)
            EventReadingText(
                stringResource(if (host) R.string.events_status_host else R.string.events_status_joined),
                fontSettings, onCard = true, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    val prayers = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            if (live) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    event.progressAt(now).forEach { passed ->
                        Box(
                            Modifier.weight(1f).height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant),
                        ) { Box(Modifier.fillMaxWidth(passed).fillMaxHeight().background(MaterialTheme.colorScheme.primary)) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        EventReadingText(prayerTitle(prayer.key), fontSettings, heading = true, onCard = true)
                        event.prayerAfter(now)?.let {
                            EventReadingText(
                                stringResource(R.string.events_next_prayer, prayerTitle(it.key), formatEventClockFrom(event.startOf(it), now, context)),
                                fontSettings, onCard = true, style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    EventPrimaryButton(onClick = { onOpenPrayer(prayer.key) }) {
                        Text(stringResource(R.string.ui_pray_now), maxLines = 1)
                    }
                }
            } else {
                EventPrayerSteps(event, event.prayers.take(SHOWN_PRAYERS), fontSettings, context)
                val more = event.prayers.size - SHOWN_PRAYERS
                if (more > 0) EventReadingText(
                    pluralStringResource(R.plurals.events_more_prayers, more, more), fontSettings, onCard = true,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                    EventPrimaryButton(onClick = { onShare(event) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.events_invite), maxLines = 1)
                    }
                    EventOutlinedButton(onClick = { onOpen(joined) }) {
                        Text(stringResource(R.string.events_details), maxLines = 1)
                    }
                }
            }
        }
    }
    val art = @Composable { HourArt(prayer.key, Modifier.size(96.dp), MaterialTheme.shapes.medium) }
    Card(
        onClick = { onOpen(joined) },
        modifier = Modifier.fillMaxWidth(),
        border = if (live) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        // On its side the phone shows the prayers beside the gathering, so «Pray now» needs no scrolling.
        if (isLandscape()) Row(
            Modifier.fillMaxWidth().padding(LayoutSpacing.CardPadding),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            about(Modifier.weight(1f))
            prayers(Modifier.weight(1f))
            art()
        } else Column(Modifier.padding(LayoutSpacing.CardPadding), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                about(Modifier.weight(1f))
                art()
            }
            prayers(Modifier.fillMaxWidth())
        }
    }
}

/** How many prayers the nearest gathering lists before the rest are left to its own page. */
private const val SHOWN_PRAYERS = 3

@Composable
private fun EventRow(joined: JoinedEvent, host: Boolean, now: Long, fontSettings: ReaderFontSettings, onOpen: (JoinedEvent) -> Unit) {
    val event = joined.event
    val context = LocalContext.current
    val count = pluralStringResource(R.plurals.events_prayer_count, event.prayers.size, event.prayers.size)
    Card(onClick = { onOpen(joined) }, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                .padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.widthIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                EventReadingText(
                    formatEventDay(event.startsAt, context, "d"), fontSettings, heading = true, onCard = true,
                    style = MaterialTheme.typography.titleLarge,
                )
                EventReadingText(
                    formatEventDay(event.startsAt, context, "MMMM"), fontSettings, onCard = true,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EventReadingText(event.title, fontSettings, heading = true, onCard = true)
                EventReadingText(
                    listOf(eventDayText(event.startsAt, now, "EEEE"), formatEventClock(event.startsAt, context), count).joinToString(" · "),
                    fontSettings, onCard = true, style = MaterialTheme.typography.bodyMedium,
                )
                EventBadge(stringResource(when {
                    event.cancelled -> R.string.events_cancelled
                    event.endsAt <= now -> R.string.events_ended
                    event.startsAt <= now -> R.string.events_live
                    host -> R.string.events_role_host
                    else -> R.string.events_role_joined
                }), filled = !event.cancelled && event.startsAt <= now && now < event.endsAt)
            }
            HourArt(event.prayers.first().key, Modifier.size(56.dp), MaterialTheme.shapes.small)
        }
    }
}

/** Whether notifications and exact alarms are allowed, checked again on every return to the app. */
@Composable
private fun rememberReminderPermissions(): Pair<Boolean, Boolean> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var notificationsAllowed by remember { mutableStateOf(EventAlerts.notificationsEnabled(context)) }
    var exactAllowed by remember { mutableStateOf(exactAlarmsAllowed(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = EventAlerts.notificationsEnabled(context)
                exactAllowed = exactAlarmsAllowed(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    return notificationsAllowed to exactAllowed
}

/** Asks for the permissions reminders need. */
@Composable
private fun EventPermissionCards(notificationsAllowed: Boolean, exactAllowed: Boolean, fontSettings: ReaderFontSettings) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
        if (!notificationsAllowed) EventActionCard {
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
        }
        if (!exactAllowed) EventActionCard {
            EventReadingText(stringResource(R.string.events_exact_alarm_warning), fontSettings, onCard = true)
            OutlinedButton(onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.fromParts("package", context.packageName, null)))
                }
            }) { Text(stringResource(R.string.events_allow_exact_alarms)) }
        }
    }
}

private fun exactAlarmsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

@Composable
private fun AboutGatheringsDialog(viewModel: EventsViewModel, onClose: () -> Unit) {
    val limits = remember(viewModel) { viewModel.limits }
    MessageDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.events_about)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                Text(stringResource(R.string.events_intro))
                Text(stringResource(R.string.events_sync_info))
                Text(stringResource(R.string.events_timezone_info, TimeZone.getDefault().id))
                Text(stringResource(R.string.events_identity_info))
                Text(stringResource(
                    R.string.events_quota_info,
                    pluralStringResource(R.plurals.events_minutes, limits.automaticRefreshMinutes, limits.automaticRefreshMinutes),
                    pluralStringResource(R.plurals.events_seconds, limits.manualRefreshSeconds, limits.manualRefreshSeconds),
                ))
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.events_back)) } },
        dismissButton = {},
    )
}
