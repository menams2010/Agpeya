package com.mina.agpeya.widget

import android.content.Context
import android.content.res.Configuration
import android.view.View
import com.mina.agpeya.R
import com.mina.agpeya.daySchedule
import com.mina.agpeya.data.PrayerCatalog
import com.mina.agpeya.data.PrayerSettingsRepository
import com.mina.agpeya.data.ThemeMode
import com.mina.agpeya.data.homePrayers
import com.mina.agpeya.data.isDarkColor
import com.mina.agpeya.data.localizedContext
import com.mina.agpeya.nextReminder
import com.mina.agpeya.prayerImage
import java.util.Calendar
import kotlinx.coroutines.flow.first

internal enum class HourState { DONE, NOW, LATER }

internal data class WidgetHour(
    val key: String,
    val title: String,
    val time: String,
    val image: Int,
    val state: HourState,
)

/** One snapshot of everything the home-screen widgets show, read from the saved settings. */
internal data class WidgetData(
    val background: Int,
    /** How opaque the widget backgrounds are, 1 = solid; set in Settings > Widgets. */
    val backgroundAlpha: Float = 1f,
    val text: Int,
    val accent: Int,
    val onAccent: Int,
    val current: WidgetHour,
    val next: WidgetHour,
    val hours: List<WidgetHour>,
    val reminder: WidgetHour?,
    val remindersOn: Boolean,
    val verse: String,
    val nowLabel: String,
    val nextLabel: String,
    val remindersOffLabel: String,
    val allRemindersLabel: String,
    val minutesUntilNext: Int,
    /** The app's language reads right to left. */
    val rtl: Boolean = false,
    /** The app and the launcher read in opposite directions, so rows and alignment are flipped by hand. */
    val mirror: Boolean = false,
) {
    companion object {
        /** How many hours the day widget shows, centered on the current one. */
        const val DAY_WINDOW = 7

        suspend fun load(context: Context, nowMinutes: Int = nowMinutes()): WidgetData {
            val repository = PrayerSettingsRepository(context)
            val prayers = repository.settings.first()
            val font = repository.readerFontSettings.first()
            val strings = localizedContext(context)
            val shown = font.homePrayers
            val times = shown.map { spec ->
                spec.key to (prayers.firstOrNull { it.key == spec.key }?.time ?: spec.defaultTime)
            }
            val schedule = daySchedule(times, nowMinutes)
            fun hour(key: String, state: HourState) = WidgetHour(
                key = key,
                title = PrayerCatalog.titleFor(key, strings),
                time = schedule.times[key] ?: prayers.firstOrNull { it.key == key }?.time.orEmpty(),
                image = prayerImage(key),
                state = state,
            )
            val hours = schedule.keys.map { key ->
                hour(
                    key,
                    when (key) {
                        schedule.currentKey -> HourState.NOW
                        in schedule.passedKeys -> HourState.DONE
                        else -> HourState.LATER
                    },
                )
            }
            val reminder = nextReminder(prayers, nowMinutes)?.let { preference ->
                WidgetHour(
                    key = preference.key,
                    title = PrayerCatalog.titleFor(preference.key, strings),
                    time = preference.time,
                    image = prayerImage(preference.key),
                    state = HourState.LATER,
                )
            }
            val systemDark = context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val dark = when (font.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.AUTO -> systemDark
            }
            val background = font.cardColor ?: font.surfaceColor ?: if (dark) DARK_BACKGROUND else LIGHT_BACKGROUND
            val backgroundAlpha = 1f - widgetTransparency(context)
            // A see-through card shows the wallpaper, so the text must read on that mix too.
            val text = readableText(
                text = font.uiTextColor ?: if (isDarkColor(background)) DARK_TEXT else LIGHT_TEXT,
                background = background,
                alpha = backgroundAlpha,
                wallpaper = if (backgroundAlpha < 1f) wallpaperColor(context) else null,
                light = DARK_TEXT,
                dark = LIGHT_TEXT,
            )
            val verses = strings.resources.getStringArray(R.array.widget_hour_verses)
            val canonicalIndex = PrayerCatalog.canonicalPrayers.indexOfFirst { it.key == schedule.currentKey }
            return WidgetData(
                background = background,
                backgroundAlpha = backgroundAlpha,
                text = text,
                accent = font.accentColor,
                onAccent = if (isDarkColor(font.accentColor)) DARK_TEXT else LIGHT_TEXT,
                current = hours[schedule.currentIndex],
                next = hours.first { it.key == schedule.nextKey },
                hours = window(hours, schedule.currentIndex),
                reminder = reminder,
                remindersOn = prayers.any { it.enabled },
                verse = verses.getOrElse(canonicalIndex) { verses.first() },
                nowLabel = strings.getString(R.string.ui_now),
                nextLabel = strings.getString(R.string.ui_next_prayer),
                remindersOffLabel = strings.getString(R.string.ui_reminders_all_off),
                allRemindersLabel = strings.getString(R.string.ui_all_reminders),
                minutesUntilNext = schedule.minutesUntilNext,
                rtl = strings.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL,
                mirror = strings.resources.configuration.layoutDirection !=
                    context.resources.configuration.layoutDirection,
            )
        }

        /** Up to [DAY_WINDOW] hours in prayer order, keeping the current one in view. */
        internal fun <T> window(items: List<T>, currentIndex: Int): List<T> {
            if (items.size <= DAY_WINDOW) return items
            val start = (currentIndex - DAY_WINDOW / 2).coerceIn(0, items.size - DAY_WINDOW)
            return items.subList(start, start + DAY_WINDOW)
        }

        private const val LIGHT_BACKGROUND = 0xFFF7F1E3.toInt()
        private const val DARK_BACKGROUND = 0xFF1E2A26.toInt()
        private const val LIGHT_TEXT = 0xFF2A1C12.toInt()
        private const val DARK_TEXT = 0xFFEDE6D6.toInt()
    }
}

internal fun nowMinutes(): Int = Calendar.getInstance().let {
    it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE)
}
