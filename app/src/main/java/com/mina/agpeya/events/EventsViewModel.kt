package com.mina.agpeya.events

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.mina.agpeya.R
import com.mina.agpeya.data.localizedContext
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EventDraft(
    val title: String,
    val startsAt: Long,
    val prayers: List<EventPrayer>,
    val eventReminderMinutes: Int,
    val prayerReminders: Boolean,
)

/** An invitation on its way in: what was pasted or opened, then the gathering it leads to. */
data class JoinState(
    val text: String = "",
    val event: PrayerEvent? = null,
    val syncedAt: Long = 0,
    val error: String? = null,
)

class EventsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = EventStore(application)
    private val cloud = EventCloud(application)
    private val usage = EventUsageGuard(application)
    val configured = cloud.configured
    /** Gathering sharing switched off remotely; saved reminders keep working offline. */
    val paused: Boolean get() = configured && !cloud.enabled
    val available: Boolean get() = configured && !paused
    internal val limits: EventLimits get() = EventLimits.current(getApplication())
    private val _events = MutableStateFlow<List<JoinedEvent>>(emptyList())
    val events = _events.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _userId = MutableStateFlow(cloud.currentUserId)
    val userId = _userId.asStateFlow()
    private val _join = MutableStateFlow<JoinState?>(null)
    /** Null while no invitation is being joined. */
    val join = _join.asStateFlow()
    private val _found = MutableStateFlow<String?>(null)
    /** A gathering to show because the invitation led to one that is already joined. */
    val found = _found.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                store.events.collect { _events.value = it.sortedBy { joined -> joined.event.startsAt } }
            } catch (error: Exception) {
                report(error)
            }
        }
    }

    fun clearMessage() { _message.value = null }

    private fun text(id: Int, vararg args: Any): String =
        localizedContext(getApplication<Application>()).getString(id, *args)

    private fun refreshWaitText(): String {
        val context = localizedContext(getApplication<Application>())
        val seconds = limits.manualRefreshSeconds
        return context.getString(
            R.string.events_refresh_wait,
            context.resources.getQuantityString(R.plurals.events_seconds, seconds, seconds),
        )
    }

    private fun action(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (error: Exception) {
                report(error)
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun report(error: Exception) { _message.value = describe(error) }

    private suspend fun describe(error: Exception): String {
        if (error is CancellationException) throw error
        Log.e("PrayerEvents", "Prayer event operation failed", error)
        return when (error) {
            is FirebaseNetworkException -> text(R.string.events_network_error)
            is EventApiException -> when (error.status) {
                401 -> text(R.string.events_auth_error)
                403 -> text(R.string.events_forbidden)
                404 -> text(R.string.events_not_found)
                409 -> text(R.string.events_conflict)
                413, 507 -> text(R.string.events_storage_full)
                429 -> {
                    usage.pauseForQuota()
                    text(R.string.events_shared_quota)
                }
                else -> text(R.string.events_sync_error)
            }
            is EventValidationException -> text(error.stringId)
            is EventStateException ->
                if (error.stringId == R.string.events_refresh_wait) refreshWaitText() else text(error.stringId)
            is IOException -> text(R.string.events_network_error)
            is IllegalArgumentException, is IllegalStateException -> text(R.string.events_invalid_data)
            else -> text(R.string.events_save_load_error)
        }
    }

    private suspend fun saveLocal(joined: JoinedEvent) {
        val previous = store.current().firstOrNull { it.event.id == joined.event.id }
        store.save(joined)
        if (previous?.event != joined.event || previous.remindersEnabled != joined.remindersEnabled) {
            previous?.let { EventAlerts.cancel(getApplication(), it.event) }
            EventAlerts.schedule(getApplication(), joined)
        }
    }

    fun refresh(force: Boolean = false) {
        action {
            EventAlerts.restore(getApplication())
            val local = store.current()
            if (!available || local.isEmpty()) return@action
            val now = System.currentTimeMillis()
            val upcoming = local.filter { !it.event.cancelled && it.event.endsAt >= now }
                .sortedBy { it.syncedAt }
            if (upcoming.isEmpty()) {
                if (force) _message.value = text(R.string.events_no_refresh_needed)
                return@action
            }
            if (!usage.beginRefresh(manual = force)) return@action
            _userId.value = cloud.authenticate()
            upcoming.forEach { joined ->
                val latest = cloud.fetch(joined.event.id)
                saveLocal(joined.copy(
                    event = latest ?: joined.event.copy(cancelled = true),
                    syncedAt = System.currentTimeMillis(),
                ))
            }
            if (force) _message.value = text(R.string.events_refreshed)
        }
    }

    fun save(draft: EventDraft, previous: PrayerEvent?, onSaved: () -> Unit) = action {
        if (draft.startsAt <= System.currentTimeMillis()) throw EventValidationException(R.string.events_future_start)
        val local = store.current()
        if (previous == null && local.activeCount() >= MAX_EVENTS) throw EventValidationException(R.string.events_max_events)
        val uid = cloud.authenticate()
        _userId.value = uid
        if (previous != null && previous.hostId != uid) throw EventValidationException(R.string.events_host_edit_only)
        val event = PrayerEvent(
            previous?.id ?: PrayerEvent.newId(), uid, draft.title.trim(), draft.startsAt,
            draft.prayers, draft.eventReminderMinutes, draft.prayerReminders,
        ).validate()
        cloud.publish(event, expected = previous)
        val saved = local.firstOrNull { it.event.id == event.id }
        saveLocal(JoinedEvent(
            event,
            saved?.remindersEnabled ?: true,
            System.currentTimeMillis(),
            saved?.hidden ?: false,
        ))
        _message.value = text(R.string.events_saved)
        onSaved()
    }

    fun startJoin() { _join.value = JoinState() }
    fun closeJoin() { _join.value = null }
    fun editInvitation(text: String) { _join.value = JoinState(text) }
    fun clearFound() { _found.value = null }

    /** An invitation link opened the app. */
    fun openInvitation(text: String) {
        _join.value = JoinState(text)
        findInvitation()
    }

    /** Errors stay beside the invitation, which is kept for another try. */
    private fun joinAction(block: suspend (JoinState) -> Unit) = action {
        val state = _join.value ?: return@action
        try {
            block(state)
        } catch (error: Exception) {
            val message = describe(error)
            _join.value = _join.value?.copy(error = message)
        }
    }

    private suspend fun requireRoom(): List<JoinedEvent> = store.current().also {
        if (it.activeCount() >= MAX_EVENTS) throw EventValidationException(R.string.events_max_events)
    }

    private fun PrayerEvent.requireJoinable() {
        if (cancelled || endsAt <= System.currentTimeMillis()) throw EventValidationException(R.string.events_ended_or_cancelled)
    }

    fun findInvitation() = joinAction { state ->
        val id = invitationCodeIn(state.text)
        if (store.current().any { it.event.id == id }) {
            _message.value = text(R.string.events_already_joined)
            _found.value = id
            _join.value = null
            return@joinAction
        }
        requireRoom()
        _userId.value = cloud.authenticate()
        val event = cloud.fetch(id) ?: throw EventStateException(R.string.events_not_found)
        event.requireJoinable()
        _join.value = JoinState(state.text, event, System.currentTimeMillis())
    }

    fun joinFound() = joinAction { state ->
        val event = state.event ?: return@joinAction
        event.requireJoinable()
        requireRoom()
        saveLocal(JoinedEvent(event, syncedAt = state.syncedAt))
        _join.value = null
        _message.value = text(R.string.events_joined)
    }

    fun setReminders(joined: JoinedEvent, enabled: Boolean) = action {
        saveLocal(joined.copy(remindersEnabled = enabled))
    }

    fun setHidden(joined: JoinedEvent, hidden: Boolean) = action {
        saveLocal(joined.copy(hidden = hidden))
    }

    fun leave(joined: JoinedEvent) = action {
        store.remove(joined.event.id)
        EventAlerts.cancel(getApplication(), joined.event)
    }

    fun cancel(joined: JoinedEvent) = action {
        val uid = cloud.authenticate()
        if (joined.event.hostId != uid) throw EventValidationException(R.string.events_host_cancel_only)
        val cancelled = joined.event.copy(cancelled = true)
        cloud.publish(cancelled, expected = joined.event)
        saveLocal(joined.copy(event = cancelled, syncedAt = System.currentTimeMillis()))
        _message.value = text(R.string.events_cancelled_message)
    }

    companion object {
        private const val MAX_EVENTS = 20

        /** Ended and cancelled events do not count toward the limit. */
        private fun List<JoinedEvent>.activeCount(): Int {
            val now = System.currentTimeMillis()
            return count { !it.event.cancelled && it.event.endsAt >= now }
        }
    }
}
