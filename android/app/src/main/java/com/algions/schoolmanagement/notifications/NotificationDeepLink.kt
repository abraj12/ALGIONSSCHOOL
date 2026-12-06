package com.algions.schoolmanagement.notifications

import android.content.Intent

data class NotificationDeepLinkTarget(
    val openNotifications: Boolean,
    val notificationId: String?,
)

/**
 * Extracts notification deep-link parameters safely whether the app was
 * opened from a foreground local notification or an OS system-tray FCM push.
 */
object NotificationDeepLink {
    const val DESTINATION_NOTIFICATIONS = "notifications"
    const val EXTRA_DESTINATION = "extra_destination"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    private const val FCM_DATA_DESTINATION = "destination"
    private const val FCM_DATA_NOTIFICATION_ID = "notificationId"

    fun parse(intent: Intent?): NotificationDeepLinkTarget? {
        if (intent == null) return null
        return fromMap(
            mapOf(
                EXTRA_DESTINATION to intent.getStringExtra(EXTRA_DESTINATION),
                FCM_DATA_DESTINATION to intent.getStringExtra(FCM_DATA_DESTINATION),
                EXTRA_NOTIFICATION_ID to intent.getStringExtra(EXTRA_NOTIFICATION_ID),
                FCM_DATA_NOTIFICATION_ID to intent.getStringExtra(FCM_DATA_NOTIFICATION_ID),
            ),
        )
    }

    fun fromMap(extras: Map<String, String?>): NotificationDeepLinkTarget? {
        val destination = extras[EXTRA_DESTINATION]
            ?.takeIf { it.isNotBlank() }
            ?: extras[FCM_DATA_DESTINATION]?.takeIf { it.isNotBlank() }
        val notificationId = extras[EXTRA_NOTIFICATION_ID]
            ?.takeIf { it.isNotBlank() }
            ?: extras[FCM_DATA_NOTIFICATION_ID]?.takeIf { it.isNotBlank() }

        val opensNotifications = DESTINATION_NOTIFICATIONS.equals(destination, ignoreCase = true) ||
            notificationId != null
        if (!opensNotifications) return null

        return NotificationDeepLinkTarget(
            openNotifications = true,
            notificationId = notificationId?.trim(),
        )
    }
}
