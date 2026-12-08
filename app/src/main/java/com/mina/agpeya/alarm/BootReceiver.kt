package com.mina.agpeya.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.mina.agpeya.data.PrayerSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Alarms are absolute times: re-arm them whenever the wall clock, the zone, or exact-alarm
        // access changes, not only after a reboot or update.
        if (intent.action !in RESCHEDULE_ACTIONS) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                PrayerAlarmScheduler.scheduleAll(
                    context,
                    PrayerSettingsRepository(context).settings.first(),
                )
            } catch (error: Exception) {
                Log.e(TAG, "Unable to restore prayer reminders after ${intent.action}", error)
            }
            try {
                com.mina.agpeya.widget.WidgetRefresh.refreshAll(context)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to refresh widgets after ${intent.action}", error)
            }
            try {
                com.mina.agpeya.events.EventAlerts.restore(context)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to restore event reminders after ${intent.action}", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
        // The exact-alarm action is an inlined string, so it is safe below API 31 (it is never sent there).
        @SuppressLint("InlinedApi")
        private val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
