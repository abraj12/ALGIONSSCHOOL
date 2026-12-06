package com.algions.schoolmanagement.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.algions.schoolmanagement.BuildConfig
import com.algions.schoolmanagement.auth.TokenStore
import com.algions.schoolmanagement.network.ApiClient

class FidRegistrationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val tokenStore = TokenStore(applicationContext)
        val api = ApiClient.create(tokenStore)
        val coordinator = FidRegistrationCoordinator(store = tokenStore, api = api)

        return when (coordinator.syncPendingInstallation(BuildConfig.VERSION_NAME)) {
            FidSyncResult.DEFERRED_RETRY -> Result.retry()
            FidSyncResult.SYNCHRONIZED,
            FidSyncResult.ALREADY_SYNCED,
            FidSyncResult.SKIPPED_NO_SESSION,
            FidSyncResult.SKIPPED_NO_FID,
            FidSyncResult.AUTH_EXPIRED -> Result.success()
        }
    }
}
