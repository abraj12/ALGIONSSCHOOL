package com.algions.schoolmanagement

import com.algions.schoolmanagement.auth.validateLoginFields
import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.ClassAttendanceStatus
import com.algions.schoolmanagement.dashboard.ClassTimeStatus
import com.algions.schoolmanagement.dashboard.ScheduleSlot
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceStateHolder
import com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceStep
import com.algions.schoolmanagement.dashboard.attendance.isValidQrPayload
import com.algions.schoolmanagement.dashboard.data.QrCheckInOutcome
import com.algions.schoolmanagement.dashboard.data.SyntheticDemoDashboardRepository
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
import com.algions.schoolmanagement.dashboard.scanner.QrScanCooldownTracker
import com.algions.schoolmanagement.network.ClassDto
import com.algions.schoolmanagement.network.CreateShowcaseNoticeRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.SchoolNoticeDto
import com.algions.schoolmanagement.network.safeApiCall
import com.algions.schoolmanagement.network.toApiErrorMessage
import com.algions.schoolmanagement.notifications.NotificationCategoryUi
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationDeliveryStatusUi
import com.algions.schoolmanagement.notifications.NotificationFilter
import com.algions.schoolmanagement.notifications.NotificationItem
import com.algions.schoolmanagement.notifications.NotificationPage
import com.algions.schoolmanagement.notifications.NotificationPreferences
import com.algions.schoolmanagement.notifications.NotificationRepository
import com.algions.schoolmanagement.notifications.ShowcaseCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.time.DayOfWeek
import java.time.LocalTime

class AppAuditAndRegressionTests {

    @Test
    fun loginValidationRejectsInvalidInputsAndAcceptsValidCredentials() {
        val blank = validateLoginFields("", "")
        assertTrue(blank.hasErrors)
        assertEquals("Enter your school email address.", blank.emailError)
        assertEquals("Enter your password.", blank.passwordError)

        val badEmail = validateLoginFields("not-an-email", "1234")
        assertTrue(badEmail.hasErrors)
        assertEquals("Enter a valid email address.", badEmail.emailError)
        assertEquals("Password must be at least 8 characters.", badEmail.passwordError)

        val valid = validateLoginFields(" teacher@algions.edu ", "ValidPass@123")
        assertFalse(valid.hasErrors)
        assertNull(valid.emailError)
        assertNull(valid.passwordError)
    }

    @Test
    fun toApiErrorMessageHandlesJsonHtmlBlankAndInternalExceptionsSafely() {
        val jsonMsg = "{\"status\":400,\"message\":\"Student is inactive\"}".toResponseBody("application/json".toMediaType())
        assertEquals("Student is inactive", jsonMsg.toApiErrorMessage("Fallback"))

        val springErr = "{\"error\":\"Forbidden\"}".toResponseBody("application/json".toMediaType())
        assertEquals("Forbidden", springErr.toApiErrorMessage("Fallback"))

        val html502 = "<html><body><h1>502 Bad Gateway</h1></body></html>".toResponseBody("text/html".toMediaType())
        assertEquals("Fallback", html502.toApiErrorMessage("Fallback"))

        val leakedException = "{\"message\":\"NullPointerException at http://internal\"}".toResponseBody("application/json".toMediaType())
        assertEquals("Fallback", leakedException.toApiErrorMessage("Fallback"))
    }

    @Test
    fun safeApiCallRethrowsCancellationAndMaps502Calmly() = runBlocking {
        var rethrown = false
        try {
            safeApiCall<List<ClassDto>> { throw CancellationException("cancelled") }
        } catch (_: CancellationException) {
            rethrown = true
        }
        assertTrue(rethrown)

        val coldStart502 = safeApiCall<List<ClassDto>> {
            Response.error(502, "<html>502</html>".toResponseBody("text/html".toMediaType()))
        }
        assertTrue(coldStart502 is NetworkResult.Error)
        assertFalse((coldStart502 as NetworkResult.Error).isAuthExpired)
        assertTrue(coldStart502.message.contains("starting up", ignoreCase = true))
    }

    @Test
    fun assignedClassComputeTimeStatusCoversAllScheduleBoundaries() {
        val mondaySlot = ScheduleSlot(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(10, 0))
        val pendingClass = AssignedClass(
            id = "c1",
            className = "Grade 10",
            section = "A",
            subject = "Math",
            studentCount = 10,
            scheduleTime = "Mon 09:00 - 10:00",
            roomNumber = "204",
            attendanceStatus = ClassAttendanceStatus.PENDING,
            schedules = listOf(mondaySlot),
        )

        assertEquals(ClassTimeStatus.UPCOMING, pendingClass.computeTimeStatus(DayOfWeek.MONDAY, LocalTime.of(8, 59)))
        assertEquals(ClassTimeStatus.ONGOING, pendingClass.computeTimeStatus(DayOfWeek.MONDAY, LocalTime.of(9, 0)))
        assertEquals(ClassTimeStatus.ONGOING, pendingClass.computeTimeStatus(DayOfWeek.MONDAY, LocalTime.of(10, 0)))
        assertEquals(ClassTimeStatus.MISSED, pendingClass.computeTimeStatus(DayOfWeek.MONDAY, LocalTime.of(10, 1)))
        assertEquals(ClassTimeStatus.NONE, pendingClass.computeTimeStatus(DayOfWeek.TUESDAY, LocalTime.of(9, 30)))

        val markedClass = pendingClass.copy(attendanceStatus = ClassAttendanceStatus.MARKED)
        assertEquals(ClassTimeStatus.NONE, markedClass.computeTimeStatus(DayOfWeek.MONDAY, LocalTime.of(9, 30)))
    }

    @Test
    fun qrPayloadValidationAndCooldownTrackerWorkAsExpected() {
        assertFalse(isValidQrPayload(""))
        assertFalse(isValidQrPayload("   "))
        assertFalse(isValidQrPayload("LINE1\nLINE2"))
        assertFalse(isValidQrPayload("A".repeat(129)))
        assertTrue(isValidQrPayload("QR-STU-101"))

        var fakeClock = 10_000L
        val tracker = QrScanCooldownTracker(cooldownMillis = 2500L, clock = { fakeClock })
        assertTrue(tracker.shouldProcess("QR-1"))
        fakeClock += 1000L
        assertFalse(tracker.shouldProcess("QR-1"))
        assertTrue(tracker.shouldProcess("QR-2"))
        fakeClock += 2600L
        assertTrue(tracker.shouldProcess("QR-1"))
    }

    @Test
    fun qrCheckInUpdatesScannedStudentWithoutOverwritingManualEditsAndRetainsOnSubmitError() = runBlocking {
        val s1 = StudentAttendanceRecord("s1", 1, "Aarav", StudentAttendanceStatus.UNMARKED)
        val s2 = StudentAttendanceRecord("s2", 2, "Diya", StudentAttendanceStatus.UNMARKED)
        var shouldFailSubmit = true

        val repo = object : TeacherDashboardRepository {
            override val dashboardState = MutableStateFlow(SyntheticDemoDashboardRepository().dashboardState.value)
            override suspend fun refresh() = NetworkResult.Success(Unit)
            override suspend fun getStudentAttendanceRecords(classId: String) =
                NetworkResult.Success(listOf(s1, s2))

            override suspend fun submitIndividualClassAttendance(
                classId: String,
                records: List<StudentAttendanceRecord>,
            ) = if (shouldFailSubmit) {
                NetworkResult.Error("Server timeout")
            } else {
                NetworkResult.Success(
                    com.algions.schoolmanagement.dashboard.AttendanceSessionSummary(
                        classId, "Grade 10", "A", "Math", 2, 1, 1, 0, 0,
                    ),
                )
            }

            override suspend fun checkInByQrCode(classId: String, qrCode: String): NetworkResult<QrCheckInOutcome> {
                val updated = s2.copy(status = StudentAttendanceStatus.PRESENT)
                return NetworkResult.Success(
                    QrCheckInOutcome(studentName = updated.studentName, alreadyMarked = false, studentRecord = updated),
                )
            }

            override fun getClassRoster(classId: String) = emptyList<com.algions.schoolmanagement.dashboard.StudentRosterItem>()
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val cls = AssignedClass("c1", "Grade 10", "A", "Math", 2, "", "204")
        val holder = MarkAttendanceStateHolder(listOf(cls), cls, repo, scope)

        // Manual edit to s1 BEFORE scanning s2 via QR must be preserved atomically.
        holder.updateStudentStatus("s1", StudentAttendanceStatus.ABSENT)
        holder.checkInByQrCode("QR-S2")

        assertEquals(StudentAttendanceStatus.ABSENT, holder.state.roster.first { it.id == "s1" }.status)
        assertEquals(StudentAttendanceStatus.PRESENT, holder.state.roster.first { it.id == "s2" }.status)
        assertFalse(holder.state.lastQrScanError)

        // Proceed to review and fail first submission -> stays on review with records preserved.
        assertTrue(holder.proceedToReview())
        holder.submitAttendance {}
        assertEquals(MarkAttendanceStep.REVIEW_SUBMIT, holder.state.currentStep)
        assertEquals("Server timeout", holder.state.networkErrorMessage)
        assertFalse(holder.state.isSubmittedLocally)

        // Retry succeeds.
        shouldFailSubmit = false
        holder.submitAttendance {}
        assertEquals(MarkAttendanceStep.SUBMISSION_SUCCESS, holder.state.currentStep)
        assertTrue(holder.state.isSubmittedLocally)
    }

    @Test
    fun notificationPaginationAndPreferencesRollbackWorkCleanly() = runBlocking {
        val page1Item = NotificationItem(
            id = "n-1",
            title = "First",
            body = "Body 1",
            category = NotificationCategoryUi.ANNOUNCEMENT,
            isImportant = false,
            isRead = false,
            createdAtIso = "2026-12-06T10:00:00Z",
            createdAtLabel = "Dec 06 · 10:00 AM",
            readAtIso = null,
            referenceType = null,
            referenceId = null,
            deliveryStatus = NotificationDeliveryStatusUi.ACCEPTED_BY_FCM,
        )
        val page2Item = page1Item.copy(id = "n-2", title = "Second", isRead = true)
        var failPrefUpdate = true

        val repo = object : NotificationRepository {
            override suspend fun getNotifications(filter: NotificationFilter, page: Int, size: Int): NetworkResult<NotificationPage> =
                NetworkResult.Success(
                    NotificationPage(
                        items = if (page == 0) listOf(page1Item) else listOf(page2Item),
                        page = page,
                        totalElements = 2L,
                        totalPages = 2,
                        unreadCount = 1L,
                    ),
                )

            override suspend fun getUnreadCount() = NetworkResult.Success(1L)
            override suspend fun getNotification(notificationId: String) = NetworkResult.Error("unused")
            override suspend fun markRead(notificationId: String) = NetworkResult.Error("unused")
            override suspend fun markAllRead() = NetworkResult.Error("Server error")
            override suspend fun getPreferences() = NetworkResult.Success(NotificationPreferences())
            override suspend fun updatePreferences(preferences: NotificationPreferences) =
                if (failPrefUpdate) NetworkResult.Error("Save failed") else NetworkResult.Success(preferences)

            override suspend fun getShowcaseCapabilities() = NetworkResult.Success(ShowcaseCapabilities())
            override suspend fun sendShowcaseTestPush() = NetworkResult.Error("unused")
            override suspend fun sendShowcaseDemoReminder() = NetworkResult.Error("unused")
            override suspend fun createShowcaseNotice(request: CreateShowcaseNoticeRequest) = NetworkResult.Error("unused")
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val holder = NotificationCenterStateHolder(repo, scope)

        holder.loadInbox()
        assertEquals(1, holder.state.items.size)
        assertTrue(holder.state.hasMorePages)

        holder.loadMore()
        assertEquals(2, holder.state.items.size)
        assertFalse(holder.state.hasMorePages)

        // Failed mark-all-read retains errorMessage even with non-empty items
        holder.markAllAsRead()
        assertEquals("Server error", holder.state.errorMessage)

        // Failed preference update restores previous preferences and flags preferencesIsError
        holder.updatePreferences(NotificationPreferences(pushEnabled = false))
        assertTrue(holder.state.preferences.pushEnabled)
        assertTrue(holder.state.preferencesIsError)
        assertEquals("Save failed", holder.state.preferencesMessage)
    }
}
