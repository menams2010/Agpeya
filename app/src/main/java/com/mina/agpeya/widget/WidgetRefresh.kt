package com.mina.agpeya.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Keeps the home-screen widgets current: on every hour change and whenever settings change. */
object WidgetRefresh {
    private const val TAG = "WidgetRefresh"
    private const val REQUEST_CODE = 0x57_49_44

    private val widgets: List<Pair<Class<*>, () -> GlanceAppWidget>> = listOf(
        CurrentHourWidgetReceiver::class.java to { CurrentHourWidget() },
        DayHoursWidgetReceiver::class.java to { DayHoursWidget() },
        NextReminderWidgetReceiver::class.java to { NextReminderWidget() },
        HourVerseWidgetReceiver::class.java to { HourVerseWidget() },
        CombinedWidgetReceiver::class.java to { CombinedWidget() },
    )

    /** Redraws every placed widget and always arms the alarm for the next hour change. */
    suspend fun refreshAll(context: Context) {
        val app = context.applicationContext
        val manager = GlanceAppWidgetManager(app)
        val time = System.currentTimeMillis()
        try {
            widgets.forEach { (_, create) ->
                val widget = create()
                manager.getGlanceIds(widget.javaClass).forEach { id ->
                    updateAppWidgetState(app, id) { it[WidgetTickKey] = time }
                    widget.update(app, id)
                }
            }
        } finally {
            // A failed redraw must not break the chain of hour-change alarms.
            scheduleNext(app)
        }
    }

    /** Fire-and-forget form for callers outside a coroutine. */
    fun refreshAllAsync(context: Context) = launch(context) { refreshAll(it) }

    /** Arms or cancels the hour-change alarm after widgets are placed or removed. */
    internal fun scheduleNextAsync(context: Context) = launch(context) { scheduleNext(it) }

    private fun launch(context: Context, block: suspend (Context) -> Unit) {
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                block(app)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to refresh widgets", error)
            }
        }
    }

    internal fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return widgets.any { (receiver, _) ->
            manager.getAppWidgetIds(ComponentName(context, receiver)).isNotEmpty()
        }
    }

    /**
     * The next hour change, as a non-waking alarm: the widgets only need to be right when the
     * screen is on, so a sleeping phone is not woken for them and no exact-alarm access is needed.
     */
    internal suspend fun scheduleNext(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, WidgetRefreshReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!hasWidgets(context)) {
            alarmManager.cancel(pendingIntent)
            return
        }
        val minutes = WidgetData.load(context).minutesUntilNext.coerceAtLeast(1)
        val calendar = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.MINUTE, minutes)
        }
        alarmManager.setWindow(AlarmManager.RTC, calendar.timeInMillis, WINDOW_MILLIS, pendingIntent)
    }

    private const val WINDOW_MILLIS = 60_000L
}

/** Woken at each hour change while widgets are placed. */
class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                WidgetRefresh.refreshAll(context)
            } catch (error: Exception) {
                Log.e("WidgetRefresh", "Unable to refresh widgets on the hour", error)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
