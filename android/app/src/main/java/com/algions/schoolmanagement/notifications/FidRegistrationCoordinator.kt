package com.algions.schoolmanagement.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.algions.schoolmanagement.BuildConfig
import com.algions.schoolmanagement.auth.InstallationStateStore
import com.algions.schoolmanagement.network.AlgionsApi
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.RegisterInstallationRequest
import com.algions.schoolmanagement.network.UnregisterInstallationRequest
import com.algions.schoolmanagement.network.safeApiCall
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import java.util.concurrent.TimeUnit

enum class FidSyncResult {
    SYNCHRONIZED,
    SKIPPED_NO_SESSION,
    SKIPPED_NO_FID,
    ALREADY_SYNCED,
    DEFERRED_RETRY,
    AUTH_EXPIRED,
}

/**
 * Coordinates Firebase Installation ID persistence and authenticated backend
 * registration across pre-login FID arrival, login completion, refresh, and
 * teacher account switching. Never logs FIDs or JWTs.
 */
class FidRegistrationCoordinator(
    private val store: InstallationStateStore,
    private val api: AlgionsApi,
    private val scheduleBackgroundSync: () -> Unit = {},
) {

    fun onFidReceived(fid: String) {
        val normalized = fid.trim()
        if (normalized.isEmpty()) return
        store.savePendingFid(normalized)
        if (store.currentSession() != null) {
            scheduleBackgroundSync()
        }
    }

    suspend fun syncPendingInstallation(appVersion: String = BuildConfig.VERSION_NAME): FidSyncResult {
        val session = store.currentSession() ?: return FidSyncResult.SKIPPED_NO_SESSION

        val fidToSync = store.getPendingFid()
            ?: store.getKnownFid()?.takeIf { store.getSyncedTeacherId() != session.teacherId }
            ?: return if (store.getKnownFid() != null) {
                FidSyncResult.ALREADY_SYNCED
            } else {
                FidSyncResult.SKIPPED_NO_FID
            }

        val result = safeApiCall {
            api.registerInstallation(
                RegisterInstallationRequest(
                    installationId = fidToSync,
                    platform = "ANDROID",
                    appVersion = appVersion,
                ),
            )
        }

        return when (result) {
            is NetworkResult.Success -> {
                store.markFidSynced(fidToSync, session.teacherId)
                FidSyncResult.SYNCHRONIZED
            }
            is NetworkResult.Error -> {
                if (result.isAuthExpired) {
                    FidSyncResult.AUTH_EXPIRED
                } else {
                    store.savePendingFid(fidToSync)
                    scheduleBackgroundSync()
                    FidSyncResult.DEFERRED_RETRY
                }
            }
        }
    }

    suspend fun unregisterCurrentInstallationBestEffort() {
        val session = store.currentSession()
        val fid = store.getKnownFid()
        if (session != null && !fid.isNullOrBlank()) {
            safeApiCall {
                api.unregisterInstallation(UnregisterInstallationRequest(installationId = fid))
            }
        }
        store.clearFidSyncForLogout()
    }

    companion object {
        private const val WORK_NAME = "algions_fid_registration"

        fun isFirebaseClientConfigured(context: Context): Boolean {
            if (!BuildConfig.FCM_CONFIGURED) return false
            return runCatching {
                FirebaseApp.getApps(context.applicationContext).isNotEmpty()
            }.getOrDefault(false)
        }

        fun requestFcmRegistrationIfConfigured(context: Context) {
            if (!isFirebaseClientConfigured(context)) return
            runCatching {
                FirebaseMessaging.getInstance().register()
            }
        }

        fun enqueueSyncWorker(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val workRequest = OneTimeWorkRequestBuilder<FidRegistrationWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()

            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, workRequest)
            }
        }
    }
}
