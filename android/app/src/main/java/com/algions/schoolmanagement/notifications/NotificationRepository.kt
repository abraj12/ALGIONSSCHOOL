package com.algions.schoolmanagement.notifications

import com.algions.schoolmanagement.network.CreateShowcaseNoticeRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.SchoolNoticeDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface NotificationRepository {
    suspend fun getNotifications(
        filter: NotificationFilter = NotificationFilter.ALL,
        page: Int = 0,
        size: Int = 20,
    ): NetworkResult<NotificationPage>

    suspend fun getUnreadCount(): NetworkResult<Long>

    suspend fun getNotification(notificationId: String): NetworkResult<NotificationItem>

    suspend fun markRead(notificationId: String): NetworkResult<NotificationItem>

    suspend fun markAllRead(): NetworkResult<Unit>

    suspend fun getPreferences(): NetworkResult<NotificationPreferences>

    suspend fun updatePreferences(preferences: NotificationPreferences): NetworkResult<NotificationPreferences>

    suspend fun getShowcaseCapabilities(): NetworkResult<ShowcaseCapabilities>

    suspend fun sendShowcaseTestPush(): NetworkResult<NotificationItem>

    suspend fun sendShowcaseDemoReminder(): NetworkResult<NotificationItem>

    suspend fun createShowcaseNotice(request: CreateShowcaseNoticeRequest): NetworkResult<SchoolNoticeDto>
}

/**
 * Preview-only notification repository with synthetic showcase fixtures.
 */
class SyntheticDemoNotificationRepository : NotificationRepository {
    private val items = MutableStateFlow(
        listOf(
            NotificationItem(
                id = "NOTIF-01",
                title = "New school announcement",
                body = "Quarterly Parent-Teacher Meeting sample notice is available.",
                category = NotificationCategoryUi.ANNOUNCEMENT,
                isImportant = true,
                isRead = false,
                createdAtIso = "2026-12-06T09:00:00Z",
                createdAtLabel = "Dec 06 • 09:00 AM",
                readAtIso = null,
                referenceType = "NOTICE",
                referenceId = "NTC-01",
                deliveryStatus = NotificationDeliveryStatusUi.NOT_CONFIGURED,
            ),
            NotificationItem(
                id = "NOTIF-02",
                title = "Attendance saved — Grade 10 Section A",
                body = "Advanced Mathematics: 16 present, 2 absent, 0 late.",
                category = NotificationCategoryUi.ATTENDANCE,
                isImportant = false,
                isRead = true,
                createdAtIso = "2026-12-06T08:30:00Z",
                createdAtLabel = "Dec 06 • 08:30 AM",
                readAtIso = "2026-12-06T08:35:00Z",
                referenceType = "ATTENDANCE",
                referenceId = "CLS-10A",
                deliveryStatus = NotificationDeliveryStatusUi.NO_REGISTERED_INSTALLATIONS,
            ),
        ),
    )
    private var prefs = NotificationPreferences()

    override suspend fun getNotifications(
        filter: NotificationFilter,
        page: Int,
        size: Int,
    ): NetworkResult<NotificationPage> {
        val current = items.value
        val filtered = if (filter == NotificationFilter.UNREAD) current.filter { !it.isRead } else current
        return NetworkResult.Success(
            NotificationPage(
                items = filtered,
                page = 0,
                totalElements = filtered.size.toLong(),
                totalPages = 1,
                unreadCount = current.count { !it.isRead }.toLong(),
            ),
        )
    }

    override suspend fun getUnreadCount(): NetworkResult<Long> =
        NetworkResult.Success(items.value.count { !it.isRead }.toLong())

    override suspend fun getNotification(notificationId: String): NetworkResult<NotificationItem> =
        items.value.firstOrNull { it.id == notificationId }
            ?.let { NetworkResult.Success(it) }
            ?: NetworkResult.Error("Notification not found")

    override suspend fun markRead(notificationId: String): NetworkResult<NotificationItem> {
        var found: NotificationItem? = null
        items.value = items.value.map {
            if (it.id == notificationId) {
                it.copy(isRead = true).also { updated -> found = updated }
            } else {
                it
            }
        }
        return found?.let { NetworkResult.Success(it) } ?: NetworkResult.Error("Notification not found")
    }

    override suspend fun markAllRead(): NetworkResult<Unit> {
        items.value = items.value.map { it.copy(isRead = true) }
        return NetworkResult.Success(Unit)
    }

    override suspend fun getPreferences(): NetworkResult<NotificationPreferences> = NetworkResult.Success(prefs)

    override suspend fun updatePreferences(preferences: NotificationPreferences): NetworkResult<NotificationPreferences> {
        prefs = preferences
        return NetworkResult.Success(prefs)
    }

    override suspend fun getShowcaseCapabilities(): NetworkResult<ShowcaseCapabilities> =
        NetworkResult.Success(ShowcaseCapabilities(showcaseMode = true, pushConfigured = false, hasRegisteredInstallation = false))

    override suspend fun sendShowcaseTestPush(): NetworkResult<NotificationItem> {
        val created = NotificationItem(
            id = "NOTIF-TEST-${items.value.size + 1}",
            title = "ALGIONS Showcase Test Push",
            body = "Preview test notification.",
            category = NotificationCategoryUi.SYSTEM,
            isImportant = false,
            isRead = false,
            createdAtIso = "2026-12-06T09:15:00Z",
            createdAtLabel = "Just now",
            readAtIso = null,
            referenceType = null,
            referenceId = null,
            deliveryStatus = NotificationDeliveryStatusUi.NOT_CONFIGURED,
        )
        items.value = listOf(created) + items.value
        return NetworkResult.Success(created)
    }

    override suspend fun sendShowcaseDemoReminder(): NetworkResult<NotificationItem> = sendShowcaseTestPush()

    override suspend fun createShowcaseNotice(request: CreateShowcaseNoticeRequest): NetworkResult<SchoolNoticeDto> =
        NetworkResult.Success(
            SchoolNoticeDto(
                id = "NTC-PREVIEW",
                title = request.title,
                summary = request.summary,
                message = request.message,
                category = request.category,
                important = request.important,
                publishedAt = "2026-12-06T09:15:00Z",
                expiresAt = null,
                sourceLabel = "Showcase Announcement",
                notificationDeliveryStatus = "NOT_CONFIGURED",
            ),
        )
}
