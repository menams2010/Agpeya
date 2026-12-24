package com.mina.agpeya

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.core.content.edit
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.tasks.await

/**
 * Shows Google Play's own "rate this app" sheet at a calm moment: right after a prayer is closed,
 * once the app has been used for a while.
 *
 * Asks only when at least [MIN_PRAYERS] prayers were closed since the last request, the app was
 * installed [MIN_DAYS] days ago or more, and the last request was [REPEAT_DAYS] days ago or more.
 * Play decides by itself whether the sheet actually appears and never says whether the person
 * rated, so the app never asks twice in a row and shows nothing of its own.
 */
class AppReview(private val activity: ComponentActivity) {
    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val manager = ReviewManagerFactory.create(activity)

    /** Counts a finished prayer and asks for a rating when the conditions are met. */
    suspend fun onPrayerClosed() {
        val prayers = prefs.getInt(KEY_PRAYERS, 0) + 1
        prefs.edit { putInt(KEY_PRAYERS, prayers) }
        val now = System.currentTimeMillis()
        val installedAt = runCatching {
            activity.packageManager.getPackageInfo(activity.packageName, 0).firstInstallTime
        }.getOrDefault(now)
        val askedAt = prefs.getLong(KEY_ASKED_AT, 0L)
        if (prayers < MIN_PRAYERS) return
        if (now - installedAt < MIN_DAYS * DAY_MILLIS) return
        if (askedAt != 0L && now - askedAt < REPEAT_DAYS * DAY_MILLIS) return
        prefs.edit {
            putLong(KEY_ASKED_AT, now)
            putInt(KEY_PRAYERS, 0)
        }
        val _ = runCatching {
            val request = manager.requestReviewFlow().await()
            manager.launchReviewFlow(activity, request).await()
        }
    }

    private companion object {
        const val PREFS = "app_review"
        const val KEY_PRAYERS = "prayers_closed"
        const val KEY_ASKED_AT = "asked_at"
        const val MIN_PRAYERS = 5
        const val MIN_DAYS = 3L
        const val REPEAT_DAYS = 120L
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
