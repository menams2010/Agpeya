package com.mina.agpeya.events

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.mina.agpeya.R
import com.mina.agpeya.data.AgpeyaFirebase
import com.mina.agpeya.data.AgpeyaRemoteConfig
import com.mina.agpeya.data.PrayerCatalog
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.io.InputStream
import java.net.URI
import kotlinx.coroutines.Dispatchers

class EventApiException(val status: Int, val code: String, message: String) :
    IOException(message)

class EventCloud(context: Context) {
    private val appContext = context.applicationContext
    private val usage = EventUsageGuard(context)
    private val app: FirebaseApp? = AgpeyaFirebase.app(context)
    private val backendUrl: String? =
        httpsOrigin(AgpeyaRemoteConfig.string(context, AgpeyaRemoteConfig.EVENTS_BACKEND_URL))
            ?: httpsOrigin(context.getString(R.string.events_backend_url))

    val configured: Boolean get() = app != null && backendUrl != null
    val enabled: Boolean get() = AgpeyaRemoteConfig.boolean(appContext, AgpeyaRemoteConfig.EVENTS_ENABLED, true)
    val currentUserId: String? get() = app?.let { FirebaseAuth.getInstance(it).currentUser?.uid }

    private fun requireEnabled() {
        if (!enabled) throw EventStateException(R.string.events_paused)
    }

    suspend fun authenticate(): String {
        requireEnabled()
        val auth = FirebaseAuth.getInstance(app ?: throw EventStateException(R.string.events_service_unconfigured))
        val user = auth.currentUser ?: checkNotNull(auth.signInAnonymously().await().user)
        return user.uid
    }

    private suspend fun authorizedRequest(path: String, method: String, body: JSONObject? = null): String? {
        requireEnabled()
        val auth = FirebaseAuth.getInstance(app ?: throw EventStateException(R.string.events_service_unconfigured))
        val user = auth.currentUser ?: checkNotNull(auth.signInAnonymously().await().user)
        val token = user.getIdToken(false).await().token
            ?: throw EventStateException(R.string.events_auth_token_error)
        return withContext(Dispatchers.IO) {
            val connection = URL("${requireNotNull(backendUrl)}/v1/events/$path")
                .openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("Accept", "application/json")
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Cache-Control", "no-store")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { output ->
                        output.write(body.toString().toByteArray(Charsets.UTF_8))
                    }
                }
                val status = connection.responseCode
                val input = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = readBounded(input, MAX_RESPONSE_BYTES)
                if (status !in 200..299) {
                    val json = runCatching { JSONObject(response) }.getOrNull()
                    val code = json?.optString("error")?.takeIf(String::isNotBlank) ?: "request_failed"
                    throw EventApiException(
                        status,
                        code,
                        "Event service request failed (HTTP $status)",
                    )
                }
                response
            } catch (error: EventApiException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "Event backend request failed", error)
                throw IOException("Event service request failed", error)
            } finally {
                connection.disconnect()
            }
        }
    }

    suspend fun fetch(id: String): PrayerEvent? {
        val code = PrayerEvent.invitationCode(id)
        usage.reserve(reads = 1)
        val response = try {
            authorizedRequest(code, "GET")
        } catch (missing: EventApiException) {
            if (missing.status == 404 && missing.code == "not_found") return null
            throw missing
        } ?: return null
        val json = JSONObject(response)
        if (json.optBoolean("missing")) return null
        return prayerEventFromCloudFields(code, json.getJSONObject("event").toMap())
    }

    suspend fun publish(event: PrayerEvent, expected: PrayerEvent?) {
        event.validate()
        usage.reserve(reads = 0, writes = 1)
        val body = JSONObject()
            .put("event", JSONObject(event.toCloudFields()))
            .put("expected", expected?.let { JSONObject(it.toCloudFields()) } ?: JSONObject.NULL)
        authorizedRequest("${PrayerEvent.invitationCode(event.id)}", "PUT", body)
    }

    companion object {
        private const val TAG = "EventCloud"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MAX_RESPONSE_BYTES = 16_384
    }
}

internal fun httpsOrigin(value: String?): String? {
    val candidate = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val uri = runCatching { URI(candidate) }.getOrNull() ?: return null
    val valid = uri.scheme == "https" && !uri.host.isNullOrEmpty() && uri.rawUserInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null && uri.rawPath.orEmpty().trimEnd('/').isEmpty()
    return candidate.trimEnd('/').takeIf { valid }
}

internal fun PrayerEvent.toCloudFields(): Map<String, Any> = mapOf(
    "hostId" to hostId,
    "title" to title,
    "startsAt" to startsAt,
    "prayers" to prayers.associate { it.key to it.offsetMinutes.toLong() },
    "eventReminderMinutes" to eventReminderMinutes.toLong(),
    "prayerReminders" to prayerReminders,
    "cancelled" to cancelled,
)

internal fun prayerEventFromCloudFields(id: String, fields: Map<String, Any?>): PrayerEvent {
    val rawPrayers = fields["prayers"] as? Map<*, *>
        ?: throw EventValidationException(R.string.events_invalid_prayer_data)
    if (!rawPrayers.keys.all { it is String && PrayerCatalog.isGatheringPrayer(it) })
        throw EventValidationException(R.string.events_invalid_prayer_data)
    return PrayerEvent(
        id = id,
        hostId = checkNotNull(fields["hostId"] as? String),
        title = checkNotNull(fields["title"] as? String),
        startsAt = checkNotNull(fields["startsAt"].asExactLong()),
        prayers = PrayerCatalog.gatheringPrayers.mapNotNull { prayer ->
            if (!rawPrayers.containsKey(prayer.key)) return@mapNotNull null
            val offset = rawPrayers[prayer.key].asExactLong()
                ?: throw EventValidationException(R.string.events_invalid_offset)
            if (offset !in 0..1440) throw EventValidationException(R.string.events_invalid_offset)
            EventPrayer(prayer.key, offset.toInt())
        }.sortedBy { it.offsetMinutes },
        eventReminderMinutes = checkNotNull(fields["eventReminderMinutes"].asExactLong()).also {
            if (it !in -1..60) throw EventValidationException(R.string.events_invalid_reminder)
        }.toInt(),
        prayerReminders = checkNotNull(fields["prayerReminders"] as? Boolean),
        cancelled = checkNotNull(fields["cancelled"] as? Boolean),
    ).validate()
}

private fun readBounded(input: InputStream?, maxBytes: Int): String {
    if (input == null) return ""
    input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IOException("The event service returned an oversized response")
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }
}

private fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWith { key ->
    when (val value = get(key)) {
        is JSONObject -> value.toMap()
        is Number -> value.toLong()
        JSONObject.NULL -> null
        else -> value
    }
}

private fun Any?.asExactLong(): Long? {
    val number = this as? Number ?: return null
    val long = number.toLong()
    return long.takeIf { number.toDouble() == it.toDouble() }
}
