package com.algions.schoolmanagement.notifications

import android.annotation.SuppressLint
import com.algions.schoolmanagement.auth.TokenStore
import com.algions.schoolmanagement.network.ApiClient
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles Firebase Installation ID callbacks and foreground push delivery.
 * In background, FCM displays notification payloads directly via Android's
 * system tray so notifications never render twice.
 */
// Legacy Lint rule still checks for deprecated onNewToken(); FCM 26+ uses FID onRegistered().
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class AlgionsFirebaseMessagingService : FirebaseMessagingService() {

    override fun onRegistered(installationId: String) {
        val tokenStore = TokenStore(applicationContext)
        val api = ApiClient.create(tokenStore)
        val coordinator = FidRegistrationCoordinator(
            store = tokenStore,
            api = api,
            scheduleBackgroundSync = { FidRegistrationCoordinator.enqueueSyncWorker(applicationContext) },
        )
        coordinator.onFidReceived(installationId)
    }

    override fun onUnregistered(installationId: String) {
        TokenStore(applicationContext).clearFidSyncForLogout()
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val data = remoteMessage.data
        val notificationId = data["notificationId"]
        NotificationSignalBus.emitPushReceived(notificationId)

        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: "ALGIONS SCHOOL"
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: "You have a new school update."

        NotificationChannelManager.showForegroundNotification(
            context = applicationContext,
            title = title,
            body = body,
            notificationId = notificationId,
        )
    }

    override fun onDeletedMessages() {
        NotificationSignalBus.emitFullRefreshRequested()
    }
}
