package com.mina.agpeya.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerSettingsRepository
import com.mina.agpeya.data.localizedContext
import com.mina.agpeya.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prayerKey = intent.getStringExtra(EXTRA_PRAYER_KEY) ?: return
        if (intent.action == ACTION_SILENCE) {
            PrayerNotification.silenceIfStillSounding(context, prayerKey)
            return
        }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val preference = PrayerSettingsRepository(context).settings.first()
                    .firstOrNull { it.key == prayerKey }
                    ?: return@launch
                if (!preference.enabled) return@launch

                // Schedule tomorrow first so a failure below can't stop future reminders.
                PrayerAlarmScheduler.scheduleNext(context, preference)
                if (PrayerNotification.systemPlaysSound) {
                    // Android 17 mutes audio an app starts from the background, alarms included,
                    // so the notification itself carries the looping sound and the system plays it.
                    PrayerNotification.showSounding(context, prayerKey, preference.soundUri)
                    return@launch
                }
                PrayerNotification.show(context, prayerKey)
                try {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, PrayerAudioService::class.java)
                            .putExtra(PrayerAudioService.EXTRA_PRAYER_KEY, prayerKey)
                            .putExtra(PrayerAudioService.EXTRA_VOLUME, preference.volume)
                            .putExtra(PrayerAudioService.EXTRA_SOUND_URI, preference.soundUri),
                    )
                } catch (error: Exception) {
                    // Background service starts can be refused (e.g. inexact alarms on Android 12+);
                    // keep the reminder visible but let the user dismiss it.
                    Log.w(TAG, "Unable to start prayer audio for $prayerKey", error)
                    PrayerNotification.show(context, prayerKey, ongoing = false)
                }
            } catch (error: Exception) {
                Log.e(TAG, "Unable to deliver prayer reminder for $prayerKey", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_PRAYER_KEY = "prayer_key"
        const val ACTION_SILENCE = "com.mina.agpeya.alarm.SILENCE"
        private const val TAG = "PrayerAlarmReceiver"
    }
}

object PrayerNotification {
    const val CHANNEL_ID = "prayer_reminders"
    const val NOTIFICATION_ID = 7001

    fun show(context: Context, prayerKey: String, ongoing: Boolean = true) {
        val strings = localizedContext(context)
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                android.app.NotificationChannel(
                    CHANNEL_ID,
                    strings.getString(R.string.core_channel_prayers),
                    android.app.NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    setSound(null, null)
                    enableVibration(false)
                },
            )
        }
        manager.notify(NOTIFICATION_ID, build(context, prayerKey, ongoing))
    }

    /** Android 17 (API 37) mutes playback an app starts in the background, so the system must play it. */
    @get:androidx.annotation.ChecksSdkIntAtLeast(api = 37)
    val systemPlaysSound: Boolean
        get() = android.os.Build.VERSION.SDK_INT >= 37

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.O)
    /** Posts the reminder on a channel that carries [soundUri], repeating until it's opened or stopped. */
    fun showSounding(context: Context, prayerKey: String, soundUri: String?) {
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        val channelId = soundChannel(context, manager, readableSound(context, soundUri))
        val notification = build(context, prayerKey, ongoing = true, channelId = channelId).apply {
            flags = flags or android.app.Notification.FLAG_INSISTENT
        }
        manager.notify(NOTIFICATION_ID, notification)
        scheduleSilence(context, prayerKey)
    }

    /** The sound must never outlive the reminder: after the limit, keep it but silent and dismissible. */
    fun silenceIfStillSounding(context: Context, prayerKey: String) {
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        if (!systemPlaysSound) return
        val sounding = manager.activeNotifications.any {
            it.id == NOTIFICATION_ID && it.notification.channelId?.startsWith(SOUND_CHANNEL_PREFIX) == true
        }
        if (!sounding) return
        manager.cancel(NOTIFICATION_ID)
        show(context, prayerKey, ongoing = false)
    }

    // A picked ringtone can be deleted or become unreadable; never let that make the alarm silent.
    private fun readableSound(context: Context, soundUri: String?): android.net.Uri {
        val picked = soundUri?.let { alarmSoundUri(context, it) } ?: return alarmSoundUri(context, null)
        return try {
            context.contentResolver.openAssetFileDescriptor(picked, "r")?.use { picked }
                ?: alarmSoundUri(context, null)
        } catch (error: Exception) {
            alarmSoundUri(context, null)
        }
    }

    @androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.O)
    // A channel's sound can't change once created, so each sound gets its own channel; unused ones are removed.
    private fun soundChannel(
        context: Context,
        manager: android.app.NotificationManager,
        sound: android.net.Uri,
    ): String {
        val id = SOUND_CHANNEL_PREFIX + Integer.toHexString(sound.toString().hashCode())
        manager.notificationChannels
            .filter { it.id.startsWith(SOUND_CHANNEL_PREFIX) && it.id != id }
            .forEach { manager.deleteNotificationChannel(it.id) }
        manager.createNotificationChannel(
            android.app.NotificationChannel(
                id,
                localizedContext(context).getString(R.string.core_channel_prayer_sound),
                android.app.NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setSound(
                    sound,
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                enableVibration(false)
            },
        )
        return id
    }

    private fun scheduleSilence(context: Context, prayerKey: String) {
        val alarmManager = context.getSystemService(android.app.AlarmManager::class.java)
        val operation = android.app.PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID + 1,
            Intent(context, PrayerAlarmReceiver::class.java)
                .setAction(PrayerAlarmReceiver.ACTION_SILENCE)
                .putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY, prayerKey),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = android.os.SystemClock.elapsedRealtime() + PrayerAudioService.MAX_PLAYBACK_MS
        val exact = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        if (exact) {
            alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, operation)
        } else {
            alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, operation)
        }
    }

    fun build(
        context: Context,
        prayerKey: String,
        ongoing: Boolean = true,
        channelId: String = CHANNEL_ID,
    ): android.app.Notification {
        val sounding = channelId != CHANNEL_ID
        val strings = localizedContext(context)
        val openIntent = android.app.PendingIntent.getActivity(
            context,
            prayerKey.hashCode(),
            Intent(context, com.mina.agpeya.MainActivity::class.java)
                .putExtra(EXTRA_OPEN_PRAYER, prayerKey),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = android.app.PendingIntent.getBroadcast(
            context,
            NOTIFICATION_ID,
            Intent(context, StopPrayerAudioReceiver::class.java),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = androidx.core.app.NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(PrayerCatalog.titleFor(prayerKey, strings))
            .setContentText(strings.getString(R.string.core_prayer_due))
            .setContentIntent(openIntent)
            .setCategory(androidx.core.app.NotificationCompat.CATEGORY_ALARM)
            .setPriority(
                if (sounding) androidx.core.app.NotificationCompat.PRIORITY_HIGH
                else androidx.core.app.NotificationCompat.PRIORITY_LOW,
            )
            .setSilent(!sounding)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
        if (ongoing) {
            builder.addAction(android.R.drawable.ic_media_pause, strings.getString(R.string.core_stop_audio), stopIntent)
        }
        return builder.build()
    }

    const val EXTRA_OPEN_PRAYER = "open_prayer"
    private const val SOUND_CHANNEL_PREFIX = "prayer_sound_"
}
