package com.algions.schoolmanagement

import com.algions.schoolmanagement.auth.TeacherSession
import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.AttendanceSessionSummary
import com.algions.schoolmanagement.dashboard.AttendanceSummaryState
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceStateHolder
import com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceStep
import com.algions.schoolmanagement.dashboard.data.QrCheckInOutcome
import com.algions.schoolmanagement.dashboard.data.RemoteTeacherDashboardRepository
import com.algions.schoolmanagement.dashboard.data.SyntheticDemoDashboardRepository
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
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
import com.algions.schoolmanagement.network.ScheduleSlotDto
import com.algions.schoolmanagement.network.SchoolNoticeDto
import com.algions.schoolmanagement.network.ShowcaseCapabilitiesDto
import com.algions.schoolmanagement.network.StudentAttendanceDto
import com.algions.schoolmanagement.network.UnregisterInstallationRequest
import com.algions.schoolmanagement.network.UnreadCountDto
import com.algions.schoolmanagement.network.UpdateNotificationPreferencesRequest
import com.algions.schoolmanagement.network.safeApiCall
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.net.SocketTimeoutException

class DashboardAndAttendanceTests {

    @Test
    fun attendanceSummaryStateIncludesLateInTotalsAndRate() {
        val summary = AttendanceSummaryState(
            classesMarkedToday = 1,
            totalClassesToday = 1,
            presentCount = 5,
            absentCount = 0,
            lateCount = 5,
            unmarkedCount = 2,
            lastUpdatedTime = "Just now",
        )

        assertEquals(10, summary.totalMarkedStudents)
        assertEquals(12, summary.totalStudents)
        assertEquals(50.0f, summary.markedAttendancePercentage, 0.01f)
    }

    @Test
    fun syntheticDemoRejectsUnknownQrCode() = runBlocking {
        val repo = SyntheticDemoDashboardRepository()
        val result = repo.checkInByQrCode("CLS-10A", "UNKNOWN-QR-CODE")
        assertTrue(result is NetworkResult.Error)
    }

    @Test
    fun qrCheckInDoesNotShowRosterLoadingSpinnerAndUpdatesRecord() = runBlocking {
        val student1 = StudentAttendanceRecord("s1", 1, "Aarav", StudentAttendanceStatus.UNMARKED)
        var loadingTriggeredDuringScan = false
        var scanPhase = false

        val fakeRepo = object : TeacherDashboardRepository {
            override val dashboardState: StateFlow<com.algions.schoolmanagement.dashboard.DashboardUiState> =
                MutableStateFlow(SyntheticDemoDashboardRepository().dashboardState.value)

            var records = mutableListOf(student1)

            override suspend fun refresh(): NetworkResult<Unit> = NetworkResult.Success(Unit)

            override suspend fun getStudentAttendanceRecords(classId: String): NetworkResult<List<StudentAttendanceRecord>> =
                NetworkResult.Success(records.toList())

            override suspend fun submitIndividualClassAttendance(
                classId: String,
                records: List<StudentAttendanceRecord>,
            ): NetworkResult<com.algions.schoolmanagement.dashboard.AttendanceSessionSummary> =
                NetworkResult.Error("Not used")

            override suspend fun checkInByQrCode(classId: String, qrCode: String): NetworkResult<QrCheckInOutcome> {
                records[0] = records[0].copy(status = StudentAttendanceStatus.PRESENT)
                return NetworkResult.Success(QrCheckInOutcome("Aarav", alreadyMarked = false))
            }

            override fun getClassRoster(classId: String) = emptyList<com.algions.schoolmanagement.dashboard.StudentRosterItem>()
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val cls = AssignedClass("c1", "Grade 10", "A", "Math", 1, "", "204")
        val holder = MarkAttendanceStateHolder(listOf(cls), cls, fakeRepo, scope)

        assertFalse(holder.state.isLoadingRoster)
        scanPhase = true
        holder.checkInByQrCode("QR-1")
        if (scanPhase && holder.state.isLoadingRoster) loadingTriggeredDuringScan = true

        assertFalse(loadingTriggeredDuringScan)
        assertFalse(holder.state.isLoadingRoster)
        assertEquals(StudentAttendanceStatus.PRESENT, holder.state.roster.first().status)
        assertEquals("Aarav marked present.", holder.state.lastQrScanMessage)
    }

    @Test
    fun authExpiredTriggersCallbackInStateHolder() = runBlocking {
        var expiredCalled = false
        val expiredRepo = object : TeacherDashboardRepository {
            override val dashboardState: StateFlow<com.algions.schoolmanagement.dashboard.DashboardUiState> =
                MutableStateFlow(SyntheticDemoDashboardRepository().dashboardState.value)

            override suspend fun refresh(): NetworkResult<Unit> = NetworkResult.Success(Unit)
            override suspend fun getStudentAttendanceRecords(classId: String): NetworkResult<List<StudentAttendanceRecord>> =
                NetworkResult.Error("Expired", isAuthExpired = true)
            override suspend fun submitIndividualClassAttendance(
                classId: String,
                records: List<StudentAttendanceRecord>,
            ): NetworkResult<com.algions.schoolmanagement.dashboard.AttendanceSessionSummary> =
                NetworkResult.Error("Expired", isAuthExpired = true)
            override suspend fun checkInByQrCode(classId: String, qrCode: String): NetworkResult<QrCheckInOutcome> =
                NetworkResult.Error("Expired", isAuthExpired = true)
            override fun getClassRoster(classId: String) = emptyList<com.algions.schoolmanagement.dashboard.StudentRosterItem>()
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val cls = AssignedClass("c1", "Grade 10", "A", "Math", 1, "", "204")
        MarkAttendanceStateHolder(
            initialClasses = listOf(cls),
            initialClass = cls,
            repository = expiredRepo,
            scope = scope,
            onAuthExpired = { expiredCalled = true },
        )
        assertTrue(expiredCalled)
    }

    @Test
    fun remoteRepositorySurfacesRosterErrorsAndMapsScheduleHistoryAndStatuses() = runBlocking {
        val failingApi = object : FakeAlgionsApi() {
            override suspend fun getMyClasses(): Response<List<ClassDto>> = Response.success(
                listOf(ClassDto("c1", "Grade 10", "A", "Math", "204", 2))
            )
            override suspend fun getRoster(classId: String, date: String?): Response<List<StudentAttendanceDto>> =
                Response.error(500, "{\"status\":500,\"message\":\"Database error\"}".toResponseBody("application/json".toMediaType()))
        }

        val repoFail = RemoteTeacherDashboardRepository(
            api = failingApi,
            sessionProvider = { TeacherSession("tok", "t1", "Teacher", "teacher@algions.edu", "TEACHER") },
        )
        val failResult = repoFail.refresh()
        assertTrue(failResult is NetworkResult.Error)

        val okApi = object : FakeAlgionsApi() {
            override suspend fun getMyClasses(): Response<List<ClassDto>> = Response.success(
                listOf(
                    ClassDto(
                        id = "c1",
                        grade = "Grade 10",
                        section = "A",
                        subject = "Math",
                        room = "204",
                        studentCount = 2,
                        schedules = listOf(ScheduleSlotDto("MONDAY", "09:00", "10:00")),
                    )
                )
            )
            override suspend fun getRoster(classId: String, date: String?): Response<List<StudentAttendanceDto>> =
                Response.success(
                    listOf(
                        StudentAttendanceDto("s1", "Aarav", "01", true, "PRESENT"),
                        StudentAttendanceDto("s2", "Diya", "02", true, "LATE"),
                    )
                )
            override suspend fun getHistory(classId: String, days: Int): Response<List<AttendanceHistoryItemDto>> =
                Response.success(
                    listOf(AttendanceHistoryItemDto("2026-12-05", 2, 1, 0, 1, 0))
                )
        }

        val repoOk = RemoteTeacherDashboardRepository(
            api = okApi,
            sessionProvider = { TeacherSession("tok", "t1", "Teacher", "teacher@algions.edu", "TEACHER") },
        )
        val okResult = repoOk.refresh()
        assertTrue(okResult is NetworkResult.Success)
        val state = repoOk.dashboardState.value
        assertTrue(state.classes.first().scheduleTime.isNotBlank())
        assertEquals("Present", repoOk.getClassRoster("c1")[0].status)
        assertEquals("Late", repoOk.getClassRoster("c1")[1].status)
        assertEquals(1, state.history.size)
        assertEquals(50.0f, state.attendance.markedAttendancePercentage, 0.01f)
    }

    @Test
    fun safeApiCallHandles401ExpiryAndTimeouts() = runBlocking {
        val expiredResult = safeApiCall<List<ClassDto>> {
            Response.error(
                401,
                "{\"status\":401,\"message\":\"Session expired\"}".toResponseBody("application/json".toMediaType()),
            )
        }
        assertTrue(expiredResult is NetworkResult.Error)
        assertTrue((expiredResult as NetworkResult.Error).isAuthExpired)
        assertEquals("Session expired", expiredResult.message)

        val timeoutResult = safeApiCall<List<ClassDto>> {
            throw SocketTimeoutException("timeout")
        }
        assertTrue(timeoutResult is NetworkResult.Error)
        assertFalse((timeoutResult as NetworkResult.Error).isAuthExpired)
    }

    @Test
    fun duplicateInFlightQrScanIsIgnoredAndManualSubmissionReachesSuccessStep() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var qrCalls = 0
        var submitCalls = 0
        val student = StudentAttendanceRecord("s1", 1, "Aarav", StudentAttendanceStatus.UNMARKED)

        val repo = object : TeacherDashboardRepository {
            override val dashboardState = MutableStateFlow(SyntheticDemoDashboardRepository().dashboardState.value)
            override suspend fun refresh(): NetworkResult<Unit> = NetworkResult.Success(Unit)
            override suspend fun getStudentAttendanceRecords(classId: String) =
                NetworkResult.Success(listOf(student))
            override suspend fun submitIndividualClassAttendance(
                classId: String,
                records: List<StudentAttendanceRecord>,
            ): NetworkResult<AttendanceSessionSummary> {
                submitCalls++
                return NetworkResult.Success(
                    AttendanceSessionSummary(classId, "Grade 10", "A", "Math", 1, 1, 0, 0, 0)
                )
            }
            override suspend fun checkInByQrCode(classId: String, qrCode: String): NetworkResult<QrCheckInOutcome> {
                qrCalls++
                gate.await()
                return NetworkResult.Success(QrCheckInOutcome("Aarav", alreadyMarked = false))
            }
            override fun getClassRoster(classId: String) = emptyList<com.algions.schoolmanagement.dashboard.StudentRosterItem>()
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val cls = AssignedClass("c1", "Grade 10", "A", "Math", 1, "", "204")
        val holder = MarkAttendanceStateHolder(listOf(cls), cls, repo, scope)

        holder.checkInByQrCode("QR-1")
        holder.checkInByQrCode("QR-1") // In-flight duplicate must be ignored
        assertEquals(1, qrCalls)
        gate.complete(Unit)

        holder.updateStudentStatus("s1", StudentAttendanceStatus.PRESENT)
        assertTrue(holder.proceedToReview())
        holder.submitAttendance {}
        holder.submitAttendance {} // Duplicate tap after submission must be ignored

        assertEquals(1, submitCalls)
        assertEquals(MarkAttendanceStep.SUBMISSION_SUCCESS, holder.state.currentStep)
        assertTrue(holder.state.isSubmittedLocally)
    }

    private open class FakeAlgionsApi : AlgionsApi {
        override suspend fun login(request: LoginRequest): Response<LoginResponse> = error("unused")
        override suspend fun getMyClasses(): Response<List<ClassDto>> = Response.success(emptyList())
        override suspend fun getRoster(classId: String, date: String?): Response<List<StudentAttendanceDto>> =
            Response.success(emptyList())
        override suspend fun submitAttendance(classId: String, request: AttendanceSubmitRequest): Response<AttendanceSummaryDto> =
            error("unused")
        override suspend fun qrCheckIn(classId: String, request: QrCheckInRequest): Response<QrCheckInResponseDto> =
            error("unused")
        override suspend fun getHistory(classId: String, days: Int): Response<List<AttendanceHistoryItemDto>> =
            Response.success(emptyList())
        override suspend fun registerInstallation(request: RegisterInstallationRequest): Response<DeviceRegistrationResponse> =
            error("unused")
        override suspend fun unregisterInstallation(request: UnregisterInstallationRequest): Response<OperationStatusDto> =
            error("unused")
        override suspend fun getNotifications(filter: String, page: Int, size: Int): Response<NotificationPageDto> =
            error("unused")
        override suspend fun getUnreadNotificationCount(): Response<UnreadCountDto> =
            error("unused")
        override suspend fun getNotification(notificationId: String): Response<NotificationDto> =
            error("unused")
        override suspend fun markNotificationRead(notificationId: String): Response<NotificationDto> =
            error("unused")
        override suspend fun markAllNotificationsRead(): Response<OperationStatusDto> =
            error("unused")
        override suspend fun getSchoolNotices(): Response<List<SchoolNoticeDto>> =
            Response.success(emptyList())
        override suspend fun getSchoolNotice(noticeId: String): Response<SchoolNoticeDto> =
            error("unused")
        override suspend fun getNotificationPreferences(): Response<NotificationPreferencesDto> =
            error("unused")
        override suspend fun updateNotificationPreferences(request: UpdateNotificationPreferencesRequest): Response<NotificationPreferencesDto> =
            error("unused")
        override suspend fun getShowcaseNotificationCapabilities(): Response<ShowcaseCapabilitiesDto> =
            error("unused")
        override suspend fun sendShowcaseTestPush(): Response<NotificationDto> =
            error("unused")
        override suspend fun sendShowcaseDemoReminder(): Response<NotificationDto> =
            error("unused")
        override suspend fun createShowcaseNotice(request: CreateShowcaseNoticeRequest): Response<SchoolNoticeDto> =
            error("unused")
    }
}
