package com.mina.agpeya

import android.app.Activity
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.mina.agpeya.data.AgpeyaRemoteConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/** What the update prompt should show right now. */
sealed interface AppUpdateState {
    data object None : AppUpdateState

    /** A newer version is on Google Play; [required] hides "Later". */
    data class Available(val required: Boolean) : AppUpdateState

    /** A flexible update finished downloading and waits for a restart. */
    data object ReadyToInstall : AppUpdateState
}

/**
 * Asks Google Play whether a newer version exists and offers it to the user.
 *
 * A normal update downloads in the background while the app stays usable, then asks for a
 * restart. When Remote Config `min_version_code` is above the installed version code the
 * update is required and runs full screen. "Later" hides the prompt for the same Play version
 * for [SNOOZE_MILLIS]. Installs that did not come from Google Play never see a prompt.
 */
class AppUpdates(private val activity: ComponentActivity) {
    private val manager: AppUpdateManager = AppUpdateManagerFactory.create(activity)
    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.None)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()
    private var info: AppUpdateInfo? = null

    private val launcher: ActivityResultLauncher<IntentSenderRequest> =
        activity.registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            // Cancelled or failed: keep a required update on screen, drop an optional one.
            if (result.resultCode != Activity.RESULT_OK) {
                val current = _state.value
                if (current !is AppUpdateState.Available || !current.required) _state.value = AppUpdateState.None
            }
        }

    private val listener = InstallStateUpdatedListener { install ->
        if (install.installStatus() == InstallStatus.DOWNLOADED) _state.value = AppUpdateState.ReadyToInstall
    }

    init {
        manager.registerListener(listener)
    }

    /** Called on start: looks for a new version and decides whether to prompt. */
    suspend fun check() {
        val found = runCatching { manager.appUpdateInfo.await() }.getOrNull() ?: return
        info = found
        if (found.installStatus() == InstallStatus.DOWNLOADED) {
            _state.value = AppUpdateState.ReadyToInstall
            return
        }
        if (found.updateAvailability() != UpdateAvailability.UPDATE_AVAILABLE) return
        val required = installedVersionCode() < requiredVersionCode()
        if (required && found.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
            _state.value = AppUpdateState.Available(required = true)
            return
        }
        if (!found.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)) return
        val snoozedVersion = prefs.getInt(KEY_SNOOZED_VERSION, -1)
        val snoozedAt = prefs.getLong(KEY_SNOOZED_AT, 0L)
        val snoozed = snoozedVersion == found.availableVersionCode() &&
            System.currentTimeMillis() - snoozedAt < SNOOZE_MILLIS
        if (!snoozed) _state.value = AppUpdateState.Available(required = false)
    }

    /** Called on resume: brings back a required update that was left mid-way, or a finished download. */
    suspend fun resume() {
        val found = runCatching { manager.appUpdateInfo.await() }.getOrNull() ?: return
        info = found
        when {
            found.installStatus() == InstallStatus.DOWNLOADED -> _state.value = AppUpdateState.ReadyToInstall
            found.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS ->
                start(AppUpdateType.IMMEDIATE)
        }
    }

    fun update() {
        val current = _state.value as? AppUpdateState.Available ?: return
        if (!current.required) _state.value = AppUpdateState.None
        start(if (current.required) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE)
    }

    fun later() {
        val available = info?.availableVersionCode() ?: return
        prefs.edit {
            putInt(KEY_SNOOZED_VERSION, available)
            putLong(KEY_SNOOZED_AT, System.currentTimeMillis())
        }
        _state.value = AppUpdateState.None
    }

    fun restart() {
        _state.value = AppUpdateState.None
        manager.completeUpdate()
    }

    fun close() = manager.unregisterListener(listener)

    private fun start(type: Int) {
        val found = info ?: return
        val _ = runCatching {
            manager.startUpdateFlowForResult(found, launcher, AppUpdateOptions.newBuilder(type).build())
        }
    }

    private fun installedVersionCode(): Long = runCatching {
        val packageInfo = activity.packageManager.getPackageInfo(activity.packageName, 0)
        androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(packageInfo)
    }.getOrDefault(Long.MAX_VALUE)

    private suspend fun requiredVersionCode(): Long {
        val _ = runCatching { AgpeyaRemoteConfig.fetch(activity) }
        return AgpeyaRemoteConfig.long(activity, AgpeyaRemoteConfig.MIN_VERSION_CODE, 0L).coerceAtLeast(0L)
    }

    private companion object {
        const val PREFS = "app_updates"
        const val KEY_SNOOZED_VERSION = "snoozed_version"
        const val KEY_SNOOZED_AT = "snoozed_at"
        const val SNOOZE_MILLIS = 3L * 24 * 60 * 60 * 1000
    }
}

/** The update dialog, and the "restart to finish" message once a download is ready. */
@Composable
fun AppUpdatePrompt(updates: AppUpdates) {
    val state by updates.state.collectAsState()
    val resources = LocalResources.current
    val snackbars = remember { SnackbarHostState() }
    val available = state as? AppUpdateState.Available
    if (available != null) {
        MessageDialog(
            onDismissRequest = { if (!available.required) updates.later() },
            title = { Text(stringResource(R.string.ui_update_title)) },
            text = {
                Text(stringResource(if (available.required) R.string.ui_update_required else R.string.ui_update_body))
            },
            confirmButton = { TextButton(onClick = updates::update) { Text(stringResource(R.string.ui_update_now)) } },
            dismissButton = {
                if (!available.required) {
                    TextButton(onClick = updates::later) { Text(stringResource(R.string.ui_update_later)) }
                }
            },
        )
    }
    LaunchedEffect(state) {
        if (state == AppUpdateState.ReadyToInstall) {
            val result = snackbars.showSnackbar(
                message = resources.getString(R.string.ui_update_ready),
                actionLabel = resources.getString(R.string.ui_update_restart),
                duration = SnackbarDuration.Indefinite,
            )
            if (result == SnackbarResult.ActionPerformed) updates.restart()
        }
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 88.dp), contentAlignment = Alignment.BottomCenter) {
        MessageTheme { SnackbarHost(snackbars) }
    }
}
