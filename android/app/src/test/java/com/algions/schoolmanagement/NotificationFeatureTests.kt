package com.algions.schoolmanagement

import com.algions.schoolmanagement.auth.InstallationStateStore
import com.algions.schoolmanagement.auth.TeacherSession
import com.algions.schoolmanagement.dashboard.data.RemoteTeacherDashboardRepository
import com.algions.schoolmanagement.network.AlgionsApi
import com.algions.schoolmanagement.network.AttendanceHistoryItemDto
import com.algions.schoolmanagement.network.AttendanceSubmitRequest
import com.algions.schoolmanagement.network.AttendanceSummaryDto
import com.algions.schoolmanagement.network.ClassDto
import com.algions.schoolmanagement.network.CreateShowcaseNoticeRequest
import com.algions.schoolmanagement.network.DeviceRegistrationResponse
import com.algions.schoolmanagement.network.LoginRequest
import com.algions.schoolmanagement.network.LoginResponse
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.NotificationDto
import com.algions.schoolmanagement.network.NotificationPageDto
import com.algions.schoolmanagement.network.NotificationPreferencesDto
import com.algions.schoolmanagement.network.OperationStatusDto
import com.algions.schoolmanagement.network.QrCheckInRequest
import com.algions.schoolmanagement.network.QrCheckInResponseDto
import com.algions.schoolmanagement.network.RegisterInstallationRequest
import com.algions.schoolmanagement.network.SchoolNoticeDto
import com.algions.schoolmanagement.network.ShowcaseCapabilitiesDto
import com.algions.schoolmanagement.network.StudentAttendanceDto
import com.algions.schoolmanagement.network.UnregisterInstallationRequest
import com.algions.schoolmanagement.network.UnreadCountDto
import com.algions.schoolmanagement.network.UpdateNotificationPreferencesRequest
import com.algions.schoolmanagement.notifications.FidRegistrationCoordinator
import com.algions.schoolmanagement.notifications.FidSyncResult
import com.algions.schoolmanagement.notifications.NotificationCategoryUi
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationDeepLink
import com.algions.schoolmanagement.notifications.NotificationDeliveryStatusUi
import com.algions.schoolmanagement.notifications.NotificationFilter
import com.algions.schoolmanagement.notifications.NotificationItem
import com.algions.schoolmanagement.notifications.NotificationPage
import com.algions.schoolmanagement.notifications.NotificationPreferences
import com.algions.schoolmanagement.notifications.NotificationRepository
import com.algions.schoolmanagement.notifications.RemoteNotificationRepository
import com.algions.schoolmanagement.notifications.RemoteNotificationRepository.Companion.toUiModel
import com.algions.schoolmanagement.notifications.ShowcaseCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class NotificationFeatureTests {

    @Test
    fun pendingFidSavesBeforeLoginSyncsAfterLoginAndReRegistersOnRefreshOrAccountSwitch() = runBlocking {
        val store = InMemoryInstallationStore()
        val recordedRequests = mutableListOf<RegisterInstallationRequest>()
        var workerSchedules = 0

        val api = object : StubAlgionsApi() {
            override suspend fun registerInstallation(
                request: RegisterInstallationRequest,
            ): Response<DeviceRegistrationResponse> {
                recordedRequests += request
                return Response.success(
                    DeviceRegistrationResponse(
                        id = "dev-1",
                        maskedInstallationId = "fid_...1234",
                        platform = request.platform,
                        appVersion = request.appVersion,
                        active = true,
                        updatedAt = "2026-12-06T10:00:00Z",
                    ),
                )
            }

            override suspend fun unregisterInstallation(
                request: UnregisterInstallationRequest,
            ): Response<OperationStatusDto> =
                Response.success(OperationStatusDto(true, "unregistered"))
        }

        val coordinator = FidRegistrationCoordinator(
            store = store,
            api = api,
            scheduleBackgroundSync = { workerSchedules++ },
        )

        // FID arrives while logged out -> persisted locally without API call
        coordinator.onFidReceived("fid-device-abc1234")
        assertEquals("fid-device-abc1234", store.getPendingFid())
        assertEquals(0, recordedRequests.size)
        assertEquals(0, workerSchedules)
        assertEquals(FidSyncResult.SKIPPED_NO_SESSION, coordinator.syncPendingInstallation("1.0"))

        // Teacher 1 signs in -> syncPendingInstallation sends registration payload cleanly
        store.session = TeacherSession("jwt-1", "teacher-1", "Teacher One", "t1@algions.edu", "TEACHER")
        assertEquals(FidSyncResult.SYNCHRONIZED, coordinator.syncPendingInstallation("1.0"))
        assertEquals(1, recordedRequests.size)
        assertEquals("fid-device-abc1234", recordedRequests.first().installationId)
        assertEquals("ANDROID", recordedRequests.first().platform)
        assertEquals("1.0", recordedRequests.first().appVersion)
        assertNull(store.getPendingFid())

        // Refresh while logged in schedules sync cleanly
        coordinator.onFidReceived("fid-device-refreshed")
        assertEquals(1, workerSchedules)
        assertEquals(FidSyncResult.SYNCHRONIZED, coordinator.syncPendingInstallation("1.0"))

        // Logout keeps known FID pending so Teacher 2 inherits the installation cleanly on sign-in
        coordinator.unregisterBeforeLogoutOrClear(store)
        store.session = TeacherSession("jwt-2", "teacher-2", "Teacher Two", "t2@algions.edu", "TEACHER")
        assertEquals(FidSyncResult.SYNCHRONIZED, coordinator.syncPendingInstallation("1.0"))
        assertEquals("teacher-2", store.getSyncedTeacherId())
    }

    @Test
    fun notificationDtoMapsSafelyAndDeepLinkParsesForegroundAndFcmPayloads() {
        val dto = NotificationDto(
            id = "n-1",
            title = "Attendance saved",
            body = "Summary",
            category = "UNKNOWN_CAT",
            important = true,
            read = false,
            createdAt = "2026-12-06T09:00:00Z",
            readAt = null,
            referenceType = "ATTENDANCE",
            referenceId = "cls-1",
            deliveryStatus = "SOMETHING_NEW",
        )
        val ui = dto.toUiModel()
        assertEquals(NotificationCategoryUi.SYSTEM, ui.category)
        assertEquals(NotificationDeliveryStatusUi.UNKNOWN, ui.deliveryStatus)

        val foregroundTarget = NotificationDeepLink.fromMap(
            mapOf("extra_destination" to "notifications", "extra_notification_id" to "n-10"),
        )
        assertTrue(foregroundTarget?.openNotifications == true)
        assertEquals("n-10", foregroundTarget?.notificationId)

        val backgroundTarget = NotificationDeepLink.fromMap(
            mapOf("destination" to "notifications", "notificationId" to "n-20"),
        )
        assertTrue(backgroundTarget?.openNotifications == true)
        assertEquals("n-20", backgroundTarget?.notificationId)

        assertNull(NotificationDeepLink.fromMap(emptyMap()))
    }

    @Test
    fun inboxFiltersBadgeReadLifecycleMissingNotificationAndHonestShowcaseFeedbackWorkCorrectly() = runBlocking {
        val item1 = NotificationItem(
            id = "n-1",
            title = "New Notice",
            body = "Important update",
            category = NotificationCategoryUi.ANNOUNCEMENT,
            isImportant = true,
            isRead = false,
            createdAtIso = "2026-12-06T09:00:00Z",
            createdAtLabel = "Dec 06 • 09:00 AM",
            readAtIso = null,
            referenceType = "NOTICE",
            referenceId = "ntc-1",
            deliveryStatus = NotificationDeliveryStatusUi.NOT_CONFIGURED,
        )
        val item2 = item1.copy(id = "n-2", title = "Older Read", isRead = true)
        val notifications = mutableListOf(item1, item2)
        var noticeRefreshCalls = 0

        val repo = object : NotificationRepository {
            override suspend fun getNotifications(
                filter: NotificationFilter,
                page: Int,
                size: Int,
            ): NetworkResult<NotificationPage> {
                val filtered = if (filter == NotificationFilter.UNREAD) {
                    notifications.filter { !it.isRead }
                } else {
                    notifications.toList()
                }
                return NetworkResult.Success(
                    NotificationPage(
                        items = filtered,
                        page = page,
                        totalElements = filtered.size.toLong(),
                        totalPages = 1,
                        unreadCount = notifications.count { !it.isRead }.toLong(),
                    ),
                )
            }

            override suspend fun getUnreadCount() =
                NetworkResult.Success(notifications.count { !it.isRead }.toLong())

            override suspend fun getNotification(notificationId: String): NetworkResult<NotificationItem> =
                notifications.firstOrNull { it.id == notificationId }
                    ?.let { NetworkResult.Success(it) }
                    ?: NetworkResult.Error("This notification was removed.")

            override suspend fun markRead(notificationId: String): NetworkResult<NotificationItem> {
                val idx = notifications.indexOfFirst { it.id == notificationId }
                if (idx == -1) return NetworkResult.Error("Not found")
                val updated = notifications[idx].copy(isRead = true)
                notifications[idx] = updated
                return NetworkResult.Success(updated)
            }

            override suspend fun markAllRead(): NetworkResult<Unit> {
                for (i in notifications.indices) {
                    notifications[i] = notifications[i].copy(isRead = true)
                }
                return NetworkResult.Success(Unit)
            }

            override suspend fun getPreferences() = NetworkResult.Success(NotificationPreferences())
            override suspend fun updatePreferences(preferences: NotificationPreferences) =
                NetworkResult.Success(preferences)

            override suspend fun getShowcaseCapabilities() = NetworkResult.Success(
                ShowcaseCapabilities(showcaseMode = true, pushConfigured = false, hasRegisteredInstallation = false),
            )

            override suspend fun sendShowcaseTestPush(): NetworkResult<NotificationItem> {
                val created = item1.copy(
                    id = "n-test",
                    title = "Test Push",
                    deliveryStatus = NotificationDeliveryStatusUi.NOT_CONFIGURED,
                )
                notifications.add(0, created)
                return NetworkResult.Success(created)
            }

            override suspend fun sendShowcaseDemoReminder() = sendShowcaseTestPush()

            override suspend fun createShowcaseNotice(
                request: CreateShowcaseNoticeRequest,
            ): NetworkResult<SchoolNoticeDto> = NetworkResult.Success(
                SchoolNoticeDto(
                    id = "ntc-new",
                    title = request.title,
                    summary = request.summary,
                    message = request.message,
                    category = request.category,
                    important = request.important,
                    publishedAt = "2026-12-06T09:10:00Z",
                    expiresAt = null,
                    sourceLabel = "Showcase Announcement",
                    notificationDeliveryStatus = "ACCEPTED_BY_FCM",
                ),
            )
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val holder = NotificationCenterStateHolder(
            repository = repo,
            scope = scope,
            onNoticePublished = { noticeRefreshCalls++ },
        )

        holder.loadInbox()
        assertEquals(1L, holder.state.unreadCount)
        assertEquals(2, holder.state.items.size)

        holder.selectFilter(NotificationFilter.UNREAD)
        assertEquals(1, holder.state.items.size)

        holder.openNotification("n-1")
        assertEquals(0L, holder.state.unreadCount)
        assertEquals(0, holder.state.items.size)
        assertTrue(holder.state.selectedNotification?.isRead == true)

        // Missing/deleted notification displays calm fallback error
        holder.openNotification("missing-id")
        assertNull(holder.state.selectedNotification)
        assertEquals("This notification was removed.", holder.state.detailErrorMessage)

        // Honest showcase test push feedback
        holder.sendTestPush()
        assertEquals("Saved in inbox • Push not configured", holder.state.showcaseFeedbackMessage)
        assertEquals(1L, holder.state.unreadCount)

        holder.markAllAsRead()
        assertEquals(0L, holder.state.unreadCount)

        // Showcase notice distinguishes publish vs FCM acceptance and triggers home notice refresh
        var callbackResult = false
        holder.publishShowcaseAnnouncement("Title", "Summary", "Message", "Academic", true) {
            callbackResult = it
        }
        assertTrue(callbackResult)
        assertEquals(1, noticeRefreshCalls)
        assertTrue(holder.state.showcaseFeedbackMessage?.contains("Accepted by FCM") == true)
    }

    @Test
    fun noticesApiFailureDoesNotReplaceNoticesWithFakeLocalData() = runBlocking {
        var noticesShouldFail = true
        val api = object : StubAlgionsApi() {
            override suspend fun getMyClasses() = Response.success(emptyList<ClassDto>())
            override suspend fun getSchoolNotices(): Response<List<SchoolNoticeDto>> {
                return if (noticesShouldFail) {
                    Response.error(
                        503,
                        "{\"status\":503,\"message\":\"Notices unavailable\"}".toResponseBody("application/json".toMediaType()),
                    )
                } else {
                    Response.success(
                        listOf(
                            SchoolNoticeDto(
                                id = "ntc-live-1",
                                title = "Backend Notice",
                                summary = "Live summary",
                                message = "Live details",
                                category = "Academic",
                                important = false,
                                publishedAt = "2026-12-06T09:00:00Z",
                                expiresAt = null,
                                sourceLabel = "School Administration",
                            ),
                        ),
                    )
                }
            }
        }

        val session = TeacherSession("jwt", "t1", "Teacher", "t@algions.edu", "TEACHER")
        val repository = RemoteTeacherDashboardRepository(api) { session }

        val refreshResult = repository.refresh()
        assertTrue(refreshResult is NetworkResult.Success)
        assertTrue(repository.dashboardState.value.notices.isEmpty())
        assertEquals("Notices unavailable", repository.dashboardState.value.noticesErrorMessage)

        noticesShouldFail = false
        assertTrue(repository.refreshNotices() is NetworkResult.Success)
        assertEquals(1, repository.dashboardState.value.notices.size)
        assertEquals("Backend Notice", repository.dashboardState.value.notices.first().title)
        assertNull(repository.dashboardState.value.noticesErrorMessage)
    }

    private suspend fun FidRegistrationCoordinator.unregisterBeforeLogoutOrClear(store: InMemoryInstallationStore) {
        unregisterCurrentInstallationBestEffort()
        store.session = null
    }

    private class InMemoryInstallationStore : InstallationStateStore {
        var session: TeacherSession? = null
        private var pendingFid: String? = null
        private var knownFid: String? = null
        private var syncedTeacherId: String? = null

        override fun currentSession(): TeacherSession? = session

        override fun savePendingFid(fid: String) {
            knownFid = fid
            pendingFid = fid
            syncedTeacherId = null
        }

        override fun getPendingFid(): String? = pendingFid
        override fun getKnownFid(): String? = knownFid
        override fun getSyncedTeacherId(): String? = syncedTeacherId

        override fun markFidSynced(fid: String, teacherId: String) {
            knownFid = fid
            syncedTeacherId = teacherId
            pendingFid = null
        }

        override fun clearFidSyncForLogout() {
            syncedTeacherId = null
            if (!knownFid.isNullOrBlank()) {
                pendingFid = knownFid
            }
        }
    }

    private open class StubAlgionsApi : AlgionsApi {
        override suspend fun login(request: LoginRequest): Response<LoginResponse> = error("unused")
        override suspend fun getMyClasses(): Response<List<ClassDto>> = error("unused")
        override suspend fun getRoster(classId: String, date: String?): Response<List<StudentAttendanceDto>> = error("unused")
        override suspend fun submitAttendance(classId: String, request: AttendanceSubmitRequest): Response<AttendanceSummaryDto> = error("unused")
        override suspend fun qrCheckIn(classId: String, request: QrCheckInRequest): Response<QrCheckInResponseDto> = error("unused")
        override suspend fun getHistory(classId: String, days: Int): Response<List<AttendanceHistoryItemDto>> = error("unused")
        override suspend fun registerInstallation(request: RegisterInstallationRequest): Response<DeviceRegistrationResponse> = error("unused")
        override suspend fun unregisterInstallation(request: UnregisterInstallationRequest): Response<OperationStatusDto> = error("unused")
        override suspend fun getNotifications(filter: String, page: Int, size: Int): Response<NotificationPageDto> = error("unused")
        override suspend fun getUnreadNotificationCount(): Response<UnreadCountDto> = error("unused")
        override suspend fun getNotification(notificationId: String): Response<NotificationDto> = error("unused")
        override suspend fun markNotificationRead(notificationId: String): Response<NotificationDto> = error("unused")
        override suspend fun markAllNotificationsRead(): Response<OperationStatusDto> = error("unused")
        override suspend fun getSchoolNotices(): Response<List<SchoolNoticeDto>> = error("unused")
        override suspend fun getSchoolNotice(noticeId: String): Response<SchoolNoticeDto> = error("unused")
        override suspend fun getNotificationPreferences(): Response<NotificationPreferencesDto> = error("unused")
        override suspend fun updateNotificationPreferences(request: UpdateNotificationPreferencesRequest): Response<NotificationPreferencesDto> = error("unused")
        override suspend fun getShowcaseNotificationCapabilities(): Response<ShowcaseCapabilitiesDto> = error("unused")
        override suspend fun sendShowcaseTestPush(): Response<NotificationDto> = error("unused")
        override suspend fun sendShowcaseDemoReminder(): Response<NotificationDto> = error("unused")
        override suspend fun createShowcaseNotice(request: CreateShowcaseNoticeRequest): Response<SchoolNoticeDto> = error("unused")
    }
}
