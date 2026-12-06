package com.algions.schoolmanagement.network

data class RegisterInstallationRequest(
    val installationId: String,
    val platform: String = "ANDROID",
    val appVersion: String? = null,
)

data class UnregisterInstallationRequest(
    val installationId: String,
)

data class DeviceRegistrationResponse(
    val id: String,
    val maskedInstallationId: String,
    val platform: String,
    val appVersion: String?,
    val active: Boolean,
    val updatedAt: String?,
)

data class OperationStatusDto(
    val success: Boolean,
    val message: String,
)

data class NotificationDto(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val important: Boolean,
    val read: Boolean,
    val createdAt: String,
    val readAt: String?,
    val referenceType: String?,
    val referenceId: String?,
    val deliveryStatus: String?,
)

data class NotificationPageDto(
    val items: List<NotificationDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0L,
    val totalPages: Int = 0,
    val unreadCount: Long = 0L,
)

data class UnreadCountDto(
    val unreadCount: Long = 0L,
)

data class NotificationPreferencesDto(
    val pushEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val attendanceEnabled: Boolean = true,
    val remindersEnabled: Boolean = true,
    val updatedAt: String? = null,
)

data class UpdateNotificationPreferencesRequest(
    val pushEnabled: Boolean,
    val announcementsEnabled: Boolean,
    val attendanceEnabled: Boolean,
    val remindersEnabled: Boolean,
)

data class SchoolNoticeDto(
    val id: String,
    val title: String,
    val summary: String,
    val message: String,
    val category: String,
    val important: Boolean,
    val publishedAt: String,
    val expiresAt: String?,
    val sourceLabel: String?,
    val notificationDeliveryStatus: String? = null,
)

data class CreateShowcaseNoticeRequest(
    val title: String,
    val summary: String,
    val message: String,
    val category: String,
    val important: Boolean,
)

data class ShowcaseCapabilitiesDto(
    val showcaseMode: Boolean = false,
    val pushConfigured: Boolean = false,
    val hasRegisteredInstallation: Boolean = false,
)
