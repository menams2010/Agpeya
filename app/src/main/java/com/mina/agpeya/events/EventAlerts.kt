package com.mina.agpeya.events

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mina.agpeya.MainActivity
import com.mina.agpeya.R
import com.mina.agpeya.alarm.PrayerNotification
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.localizedContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object EventAlerts {
    const val EXTRA_OPEN_EVENTS = "open_events"
    private const val CHANNEL = "prayer_event_reminders"

    fun cancel(context: Context, event: PrayerEvent) {
        val manager = context.getSystemService(AlarmManager::class.java)
        // Include disabled reminders so changing host settings also removes older alarms.
        event.copy(cancelled = false, eventReminderMinutes = 0, prayerReminders = true)
            .reminders().forEach {
                manager.cancel(pendingIntent(context, it))
                context.getSystemService(NotificationManager::class.java).cancel("${event.id}:${it.key}", 1)
            }
    }

    fun schedule(context: Context, joined: JoinedEvent) {
        if (!joined.remindersEnabled) return
        val manager = context.getSystemService(AlarmManager::class.java)
        joined.event.reminders().filter { it.at > System.currentTimeMillis() }.forEach { reminder ->
            val pending = pendingIntent(context, reminder)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pending)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.at, pending)
            }
        }
    }

    suspend fun restore(context: Context) {
        EventStore(context).current().forEach {
            schedule(context, it)
        }
    }

    private fun pendingIntent(context: Context, reminder: EventReminder): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, EventAlertReceiver::class.java)
                .setData(Uri.Builder().scheme("agpeya-event").authority(reminder.eventId)
                    .appendPath(reminder.key).build())
                .putExtra("eventId", reminder.eventId)
                .putExtra("reminderKey", reminder.key)
                .putExtra("scheduledAt", reminder.at),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    fun notificationsEnabled(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun notify(context: Context, joined: JoinedEvent, reminder: EventReminder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w("EventAlerts", "Event notification permission is denied")
            return
        }
        val localized = localizedContext(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, localized.getString(R.string.events_notification_channel), NotificationManager.IMPORTANCE_HIGH),
            )
        }
        val open = Intent(context, MainActivity::class.java)
            .setData(Uri.Builder().scheme("agpeya-event").authority(joined.event.id)
                .appendPath(reminder.key).build())
            .putExtra(EXTRA_OPEN_EVENTS, true)
        reminder.prayerKey?.let { open.putExtra(PrayerNotification.EXTRA_OPEN_PRAYER, it) }
        val pending = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            "${joined.event.id}:${reminder.key}", 1,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(joined.event.title)
                .setContentText(reminder.prayerKey?.let {
                    localized.getString(R.string.events_notification_prayer, PrayerCatalog.titleFor(it, localized))
                } ?: localized.getString(R.string.events_notification_event))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build(),
        )
    }
}

class EventAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (intent.action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED) {
                    EventAlerts.restore(context)
                } else {
                    val id = intent.getStringExtra("eventId") ?: error("Missing event ID")
                    val key = intent.getStringExtra("reminderKey") ?: error("Missing reminder key")
                    val at = intent.getLongExtra("scheduledAt", -1)
                    val joined = EventStore(context).current().firstOrNull { it.event.id == id }
                    val reminder = joined?.event?.reminders()?.firstOrNull { it.key == key && it.at == at }
                    if (joined != null && joined.remindersEnabled && reminder != null &&
                        at <= System.currentTimeMillis() && System.currentTimeMillis() - at < 3_600_000L
                    ) {
                        EventAlerts.notify(context, joined, reminder)
                    }
                }
            } catch (error: Exception) {
                Log.e("EventAlertReceiver", "Unable to deliver event reminder", error)
            } finally {
                result.finish()
            }
        }
    }
}
