package com.mina.agpeya.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.os.Build
import androidx.core.app.ServiceCompat
import com.mina.agpeya.R

internal fun alarmSoundUri(context: Context, soundUri: String?): Uri =
    soundUri?.let(Uri::parse) ?: Uri.Builder()
        .scheme("android.resource")
        .authority(context.packageName)
        .appendPath(R.raw.praying_alarm.toString())
        .build()

class PrayerAudioService : Service() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var prayerKey: String? = null
    private var timedOut = false
    private val stopAfterLimit = Runnable {
        timedOut = true
        stopSelf()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prayerKey = intent?.getStringExtra(PrayerAlarmReceiver.EXTRA_PRAYER_KEY)
        if (prayerKey == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        this.prayerKey = prayerKey
        timedOut = false
        val volume = intent.getFloatExtra(EXTRA_VOLUME, 0.7f).coerceIn(0f, 1f)
        val soundUri = intent.getStringExtra(EXTRA_SOUND_URI)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                PrayerNotification.NOTIFICATION_ID,
                PrayerNotification.build(this, prayerKey),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            ServiceCompat.startForeground(
                this,
                PrayerNotification.NOTIFICATION_ID,
                PrayerNotification.build(this, prayerKey),
                0,
            )
        }
        startAudio(volume, soundUri)
        // The sound loops, so it must never outlive the reminder: stop on our own if nobody does.
        handler.removeCallbacks(stopAfterLimit)
        handler.postDelayed(stopAfterLimit, MAX_PLAYBACK_MS)
        return START_NOT_STICKY
    }

    private fun startAudio(volume: Float, soundUri: String?) {
        player?.release()
        player = null
        if (soundUri != null && play(alarmSoundUri(this, soundUri), volume)) return
        // A picked ringtone can be deleted or become unreadable; never let that make the alarm silent.
        if (!play(alarmSoundUri(this, null), volume)) stopSelf()
    }

    private fun play(alarmUri: Uri, volume: Float): Boolean {
        val candidate = MediaPlayer()
        return try {
            candidate.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(this@PrayerAudioService, alarmUri)
                isLooping = true
                setVolume(volume, volume)
                prepare()
                start()
            }
            player = candidate
            true
        } catch (error: Exception) {
            Log.e(TAG, "Unable to play alarm sound $alarmUri", error)
            candidate.release()
            false
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(stopAfterLimit)
        player?.release()
        player = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(android.app.NotificationManager::class.java)
            .cancel(PrayerNotification.NOTIFICATION_ID)
        // Silenced by the time limit, not by the user: keep the reminder, now dismissible.
        if (timedOut) prayerKey?.let { PrayerNotification.show(this, it, ongoing = false) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_PRAYER_KEY = "prayer_key"
        const val EXTRA_VOLUME = "volume"
        const val EXTRA_SOUND_URI = "sound_uri"
        private const val TAG = "PrayerAudioService"
        internal const val MAX_PLAYBACK_MS = 5 * 60 * 1000L
    }
}

class StopPrayerAudioReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent?) {
        context.stopService(Intent(context, PrayerAudioService::class.java))
        context.getSystemService(android.app.NotificationManager::class.java)
            .cancel(PrayerNotification.NOTIFICATION_ID)
    }
}
