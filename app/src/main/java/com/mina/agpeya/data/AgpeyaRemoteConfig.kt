package com.mina.agpeya.data

import android.content.Context
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.tasks.await

/**
 * Operational switches that can change without an app release.
 *
 * Remote Config values are public to anyone holding the app's API key, so only non-secret
 * settings belong here. Every value has a bundled default and is range-checked by its caller;
 * a missing or malformed parameter always falls back to that default.
 */
object AgpeyaRemoteConfig {
    const val EVENTS_ENABLED = "events_enabled"
    const val EVENTS_BACKEND_URL = "events_backend_url"
    const val EVENTS_DAILY_READS = "events_daily_reads"
    const val EVENTS_DAILY_WRITES = "events_daily_writes"
    const val EVENTS_AUTO_REFRESH_MINUTES = "events_auto_refresh_minutes"
    const val EVENTS_MANUAL_REFRESH_SECONDS = "events_manual_refresh_seconds"
    const val CONTENT_SYNC_ENABLED = "content_sync_enabled"
    /** Installs below this Android version code must update before using the app. */
    const val MIN_VERSION_CODE = "min_version_code"
    private const val FETCH_INTERVAL_SECONDS = 3_600L

    private fun instance(context: Context): FirebaseRemoteConfig? =
        AgpeyaFirebase.app(context)?.let { runCatching { FirebaseRemoteConfig.getInstance(it) }.getOrNull() }

    /** Fetches and activates the latest values; returns null when Firebase is not configured. */
    suspend fun fetch(context: Context): FirebaseRemoteConfig? {
        val config = instance(context) ?: return null
        config.setConfigSettingsAsync(
            FirebaseRemoteConfigSettings.Builder().setMinimumFetchIntervalInSeconds(FETCH_INTERVAL_SECONDS).build(),
        ).await()
        config.fetchAndActivate().await()
        return config
    }

    // getAll() avoids the SDK's per-read warning for parameters that are not published.
    private fun remote(context: Context, key: String): String? = instance(context)?.all?.get(key)
        ?.takeIf { it.source == FirebaseRemoteConfig.VALUE_SOURCE_REMOTE }
        ?.asString()?.trim()?.takeIf(String::isNotEmpty)

    fun boolean(context: Context, key: String, default: Boolean): Boolean =
        when (remote(context, key)?.lowercase()) {
            "true", "1", "yes", "on" -> true
            "false", "0", "no", "off" -> false
            else -> default
        }

    fun long(context: Context, key: String, default: Long): Long =
        remote(context, key)?.toLongOrNull() ?: default

    fun string(context: Context, key: String): String? = remote(context, key)
}
