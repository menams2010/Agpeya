package com.mina.agpeya

import android.accounts.Account
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Operation
import androidx.work.await
import androidx.work.workDataOf
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.tasks.Tasks
import com.mina.agpeya.data.DriveSettingsBackup
import com.mina.agpeya.data.DriveHttpException
import com.mina.agpeya.data.PrayerSettingsRepository
import com.mina.agpeya.data.SettingsBackup
import com.mina.agpeya.data.BackupStatus
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Keep
class DriveBackupWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (inputData.getBoolean("recovery", false)) {
            return withContext(Dispatchers.IO) {
                enqueue(applicationContext).await()
                Result.success()
            }
        }
        val repository = PrayerSettingsRepository(applicationContext)
        var account: String? = null
        try {
            val snapshot = repository.backupSnapshot()
            account = snapshot.account ?: return Result.success()
            if (snapshot.revision == snapshot.uploadedRevision) return Result.success()
            repository.recordBackupStatus(account, BackupStatus.UPLOADING)
            val authorization = withContext(Dispatchers.IO) {
                Tasks.await(
                    Identity.getAuthorizationClient(applicationContext).authorize(
                        AuthorizationRequest.builder()
                            .setAccount(Account(account, "com.google"))
                            .setRequestedScopes(listOf(Scope(DriveSettingsBackup.SCOPE)))
                            .build(),
                    ),
                    30, TimeUnit.SECONDS,
                )
            }
            val token = authorization.accessToken
            if (authorization.hasResolution() || token.isNullOrBlank()) {
                repository.recordBackupStatus(account, BackupStatus.RECONNECT)
                return Result.failure()
            }
            if (repository.backupSnapshot().account != account) return Result.success()
            DriveSettingsBackup().upload(token, SettingsBackup.encode(snapshot.settings))
            repository.recordBackupStatus(account, BackupStatus.COMPLETE, snapshot.revision)
            return Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e("DriveBackupWorker", "Automatic settings backup failed", error)
            val cause = if (error is java.util.concurrent.ExecutionException) error.cause ?: error else error
            val retry = (cause is IOException && (cause !is DriveHttpException ||
                cause.status == 429 || cause.status >= 500)) ||
                cause is java.util.concurrent.TimeoutException ||
                (cause is ApiException && cause.statusCode in setOf(
                    CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT, CommonStatusCodes.INTERNAL_ERROR,
                ))
            account?.let {
                repository.recordBackupStatus(it, if (retry) {
                    BackupStatus.RETRY
                } else {
                    BackupStatus.FAILED
                })
            }
            return if (retry) {
                Result.retry()
            } else Result.failure()
        }
    }

    companion object {
        private const val IMMEDIATE = "drive-settings-backup"
        private const val RECOVERY = "drive-settings-backup-recovery"
        private const val RECOVERY_INTERVAL_HOURS = 6L
        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED).build()

        suspend fun schedule(context: Context): Unit = withContext(Dispatchers.IO) {
            val manager = WorkManager.getInstance(context)
            // Only a safety net for a lost immediate upload (every Save enqueues one), so it runs
            // rarely. UPDATE moves installs that still hold the old 15-minute job to this interval.
            manager.enqueueUniquePeriodicWork(
                RECOVERY, ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<DriveBackupWorker>(RECOVERY_INTERVAL_HOURS, TimeUnit.HOURS)
                    .setInputData(workDataOf("recovery" to true))
                    .setConstraints(constraints).build(),
            ).await()
            enqueue(context).await()
        }

        private fun enqueue(context: Context): Operation =
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                OneTimeWorkRequestBuilder<DriveBackupWorker>()
                    .setConstraints(constraints)
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build(),
            )

        suspend fun cancel(context: Context): Unit = withContext(Dispatchers.IO) {
            val manager = WorkManager.getInstance(context)
            manager.cancelUniqueWork(IMMEDIATE).await()
            manager.cancelUniqueWork(RECOVERY).await()
        }
    }
}
