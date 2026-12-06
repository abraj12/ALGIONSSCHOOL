package com.algions.schoolmanagement.notifications

import com.algions.schoolmanagement.network.AlgionsApi
import com.algions.schoolmanagement.network.CreateShowcaseNoticeRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.NotificationDto
import com.algions.schoolmanagement.network.SchoolNoticeDto
import com.algions.schoolmanagement.network.UpdateNotificationPreferencesRequest
import com.algions.schoolmanagement.network.safeApiCall

class RemoteNotificationRepository(
    private val api: AlgionsApi,
) : NotificationRepository {

    override suspend fun getNotifications(
        filter: NotificationFilter,
        page: Int,
        size: Int,
    ): NetworkResult<NotificationPage> =
        when (val result = safeApiCall { api.getNotifications(filter.apiValue, page, size) }) {
            is NetworkResult.Success -> {
                val dto = result.data
                NetworkResult.Success(
                    NotificationPage(
                        items = dto.items.map { it.toUiModel() },
                        page = dto.page,
                        totalElements = dto.totalElements,
                        totalPages = dto.totalPages,
                        unreadCount = dto.unreadCount,
                    ),
                )
            }
            is NetworkResult.Error -> result
        }

    override suspend fun getUnreadCount(): NetworkResult<Long> =
        when (val result = safeApiCall { api.getUnreadNotificationCount() }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.unreadCount)
            is NetworkResult.Error -> result
        }

    override suspend fun getNotification(notificationId: String): NetworkResult<NotificationItem> =
        when (val result = safeApiCall { api.getNotification(notificationId) }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.toUiModel())
            is NetworkResult.Error -> result
        }

    override suspend fun markRead(notificationId: String): NetworkResult<NotificationItem> =
        when (val result = safeApiCall { api.markNotificationRead(notificationId) }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.toUiModel())
            is NetworkResult.Error -> result
        }

    override suspend fun markAllRead(): NetworkResult<Unit> =
        when (val result = safeApiCall { api.markAllNotificationsRead() }) {
            is NetworkResult.Success -> NetworkResult.Success(Unit)
            is NetworkResult.Error -> result
        }

    override suspend fun getPreferences(): NetworkResult<NotificationPreferences> =
        when (val result = safeApiCall { api.getNotificationPreferences() }) {
            is NetworkResult.Success -> {
                val dto = result.data
                NetworkResult.Success(
                    NotificationPreferences(
                        pushEnabled = dto.pushEnabled,
                        announcementsEnabled = dto.announcementsEnabled,
                        attendanceEnabled = dto.attendanceEnabled,
                        remindersEnabled = dto.remindersEnabled,
                        updatedAt = dto.updatedAt,
                    ),
                )
            }
            is NetworkResult.Error -> result
        }

    override suspend fun updatePreferences(
        preferences: NotificationPreferences,
    ): NetworkResult<NotificationPreferences> =
        when (
            val result = safeApiCall {
                api.updateNotificationPreferences(
                    UpdateNotificationPreferencesRequest(
                        pushEnabled = preferences.pushEnabled,
                        announcementsEnabled = preferences.announcementsEnabled,
                        attendanceEnabled = preferences.attendanceEnabled,
                        remindersEnabled = preferences.remindersEnabled,
                    ),
                )
            }
        ) {
            is NetworkResult.Success -> {
                val dto = result.data
                NetworkResult.Success(
                    NotificationPreferences(
                        pushEnabled = dto.pushEnabled,
                        announcementsEnabled = dto.announcementsEnabled,
                        attendanceEnabled = dto.attendanceEnabled,
                        remindersEnabled = dto.remindersEnabled,
                        updatedAt = dto.updatedAt,
                    ),
                )
            }
            is NetworkResult.Error -> result
        }

    override suspend fun getShowcaseCapabilities(): NetworkResult<ShowcaseCapabilities> =
        when (val result = safeApiCall { api.getShowcaseNotificationCapabilities() }) {
            is NetworkResult.Success -> {
                val dto = result.data
                NetworkResult.Success(
                    ShowcaseCapabilities(
                        showcaseMode = dto.showcaseMode,
                        pushConfigured = dto.pushConfigured,
                        hasRegisteredInstallation = dto.hasRegisteredInstallation,
                    ),
                )
            }
            is NetworkResult.Error -> result
        }

    override suspend fun sendShowcaseTestPush(): NetworkResult<NotificationItem> =
        when (val result = safeApiCall { api.sendShowcaseTestPush() }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.toUiModel())
            is NetworkResult.Error -> result
        }

    override suspend fun sendShowcaseDemoReminder(): NetworkResult<NotificationItem> =
        when (val result = safeApiCall { api.sendShowcaseDemoReminder() }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.toUiModel())
            is NetworkResult.Error -> result
        }

    override suspend fun createShowcaseNotice(
        request: CreateShowcaseNoticeRequest,
    ): NetworkResult<SchoolNoticeDto> = safeApiCall { api.createShowcaseNotice(request) }

    companion object {
        fun NotificationDto.toUiModel(): NotificationItem = NotificationItem(
            id = id,
            title = title,
            body = body,
            category = NotificationCategoryUi.fromApi(category),
            isImportant = important,
            isRead = read,
            createdAtIso = createdAt,
            createdAtLabel = NotificationTimestampFormatter.formatInstant(createdAt),
            readAtIso = readAt,
            referenceType = referenceType,
            referenceId = referenceId,
            deliveryStatus = NotificationDeliveryStatusUi.fromApi(deliveryStatus),
        )
    }
}
