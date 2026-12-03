package com.mina.agpeya.data

import android.content.Context
import androidx.annotation.StringRes
import com.mina.agpeya.R

enum class BackupStatus(@param:StringRes val message: Int) {
    WAITING(R.string.backup_waiting),
    NEW_CHANGES(R.string.backup_new_changes),
    WAITING_NETWORK(R.string.backup_waiting_network),
    QUEUE_FAILED(R.string.backup_queue_failed),
    UPLOADING(R.string.backup_uploading),
    RECONNECT(R.string.backup_reconnect),
    COMPLETE(R.string.backup_complete),
    RETRY(R.string.backup_retry),
    FAILED(R.string.backup_failed);

    companion object {
        fun message(context: Context, stored: String, language: PrayerLanguage): String {
            val arabic = contextForLanguage(context, PrayerLanguage.ARABIC)
            val status = entries.firstOrNull { it.name == stored } ?: entries.firstOrNull { status ->
                // Older versions saved the Arabic message rather than a status code.
                arabic.getString(status.message) == stored
            } ?: run {
                android.util.Log.w("BackupStatus", "Unrecognized stored backup status")
                FAILED
            }
            return contextForLanguage(context, language).getString(status.message)
        }
    }
}
