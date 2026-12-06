package com.algions.schoolmanagement.notifications

import com.algions.schoolmanagement.util.SchoolClock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class NotificationCategoryUi(val label: String) {
    ANNOUNCEMENT("Announcement"),
    ATTENDANCE("Attendance"),
    TIMETABLE("Timetable"),
    REMINDER("Reminder"),
    SYSTEM("System"),
    ;

    companion object {
        fun fromApi(raw: String?): NotificationCategoryUi =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class NotificationDeliveryStatusUi(val label: String) {
    NOT_CONFIGURED("Saved in inbox • Push not configured"),
    NO_REGISTERED_INSTALLATIONS("Saved in inbox • No registered device"),
    SUPPRESSED_BY_PREFERENCE("Saved in inbox • Push muted by preferences"),
    ACCEPTED_BY_FCM("Saved in inbox • Accepted by FCM"),
    PARTIALLY_ACCEPTED("Saved in inbox • Partially accepted by FCM"),
    FAILED("Saved in inbox • Push attempt failed"),
    UNKNOWN("Saved in inbox"),
    ;

    companion object {
        fun fromApi(raw: String?): NotificationDeliveryStatusUi =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: UNKNOWN
    }
}

enum class NotificationFilter(val apiValue: String, val label: String) {
    ALL("ALL", "All"),
    UNREAD("UNREAD", "Unread"),
}

data class NotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val category: NotificationCategoryUi,
    val isImportant: Boolean,
    val isRead: Boolean,
    val createdAtIso: String,
    val createdAtLabel: String,
    val readAtIso: String?,
    val referenceType: String?,
    val referenceId: String?,
    val deliveryStatus: NotificationDeliveryStatusUi,
)

data class NotificationPage(
    val items: List<NotificationItem>,
    val page: Int,
    val totalElements: Long,
    val totalPages: Int,
    val unreadCount: Long,
)

data class NotificationPreferences(
    val pushEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val attendanceEnabled: Boolean = true,
    val remindersEnabled: Boolean = true,
    val updatedAt: String? = null,
)

data class ShowcaseCapabilities(
    val showcaseMode: Boolean = false,
    val pushConfigured: Boolean = false,
    val hasRegisteredInstallation: Boolean = false,
)

object NotificationTimestampFormatter {
    fun formatInstant(isoString: String?, zoneId: ZoneId = SchoolClock.schoolZoneId): String {
        if (isoString.isNullOrBlank()) return "Recently"
        return runCatching {
            val formatter = DateTimeFormatter.ofPattern("MMM dd · hh:mm a", Locale.getDefault())
            Instant.parse(isoString).atZone(zoneId).format(formatter)
        }.getOrElse { isoString }
    }
}
