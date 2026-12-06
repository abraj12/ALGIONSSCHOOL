package com.algions.schoolmanagement

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.algions.schoolmanagement.auth.LoginScreenContent
import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.AttendanceSessionSummary
import com.algions.schoolmanagement.dashboard.AttendanceSummaryState
import com.algions.schoolmanagement.dashboard.ClassAttendanceStatus
import com.algions.schoolmanagement.dashboard.DashboardUiState
import com.algions.schoolmanagement.dashboard.SchoolNotice
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.StudentRosterItem
import com.algions.schoolmanagement.dashboard.TeacherDashboardScreen
import com.algions.schoolmanagement.dashboard.TeacherOverviewState
import com.algions.schoolmanagement.dashboard.TeacherProfile
import com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceFlowScreen
import com.algions.schoolmanagement.dashboard.data.QrCheckInOutcome
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
import com.algions.schoolmanagement.dashboard.scanner.QrScannerScreen
import com.algions.schoolmanagement.network.CreateShowcaseNoticeRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.SchoolNoticeDto
import com.algions.schoolmanagement.notifications.NotificationCenterScreen
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationFilter
import com.algions.schoolmanagement.notifications.NotificationPage
import com.algions.schoolmanagement.notifications.NotificationPreferences
import com.algions.schoolmanagement.notifications.NotificationRepository
import com.algions.schoolmanagement.notifications.ShowcaseCapabilities
import com.algions.schoolmanagement.ui.theme.AlgionsSchoolManagementTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiFlowInstrumentedTests {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreenValidatesShowsPasswordToggleAndHandlesLoadingState() {
        var submittedEmail: String? = null
        var loading = false

        composeRule.setContent {
            AlgionsSchoolManagementTheme {
                LoginScreenContent(
                    isLoading = loading,
                    serverError = null,
                    sessionNotice = "Your session expired. Please sign in again.",
                    onSubmit = { email, _ -> submittedEmail = email },
                )
            }
        }

        composeRule.onNodeWithText("Teacher sign in").assertIsDisplayed()
        composeRule.onNodeWithText("Your session expired. Please sign in again.").assertIsDisplayed()

        // Blank submit triggers field validation
        composeRule.onNodeWithText("Sign in").performClick()
        composeRule.onNodeWithText("Enter your school email address.").assertIsDisplayed()
        composeRule.onNodeWithText("Enter your password.").assertIsDisplayed()

        // Valid input + visibility toggle submits cleanly
        composeRule.onNodeWithText("Email address").performTextInput("faculty@school.edu")
        composeRule.onNodeWithText("Password").performTextInput("Secret@2026")
        composeRule.onNodeWithContentDescription("Show password").performClick()
        composeRule.onNodeWithContentDescription("Hide password").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in").assertIsEnabled().performClick()

        assertEquals("faculty@school.edu", submittedEmail)
    }

    @Test
    fun loginScreenDisablesSubmitWhileLoading() {
        composeRule.setContent {
            AlgionsSchoolManagementTheme {
                LoginScreenContent(
                    isLoading = true,
                    serverError = null,
                    onSubmit = { _, _ -> },
                )
            }
        }

        composeRule.onNodeWithText("Signing in...").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun dashboardRetriesOnInitialFailureAndNavigatesAcrossTabs() {
        var shouldFail = true
        val sampleClass = AssignedClass(
            id = "c1",
            className = "Grade 10",
            section = "Section A",
            subject = "Mathematics",
            studentCount = 1,
            scheduleTime = "Mon 09:00 - 10:00",
            roomNumber = "Room 101",
            attendanceStatus = ClassAttendanceStatus.PENDING,
            unmarkedCount = 1,
        )
        val populatedState = DashboardUiState(
            profile = TeacherProfile("t1", "Asha Sharma", "Teacher", "ALGIONS SCHOOL", "asha@school.edu"),
            overview = TeacherOverviewState(1, 1, 0f, 1),
            classes = listOf(sampleClass),
            attendance = AttendanceSummaryState(0, 1, 0, 0, 1, "09:00 AM"),
            notices = listOf(SchoolNotice("n1", "Staff Briefing", "Academic", "Dec 06", "Agenda ready.")),
        )

        val repo = object : TeacherDashboardRepository {
            private val _state = MutableStateFlow(populatedState.copy(classes = emptyList(), notices = emptyList()))
            override val dashboardState: StateFlow<DashboardUiState> = _state

            override suspend fun refresh(): NetworkResult<Unit> {
                return if (shouldFail) {
                    NetworkResult.Error("Server warming up")
                } else {
                    _state.value = populatedState
                    NetworkResult.Success(Unit)
                }
            }

            override suspend fun getStudentAttendanceRecords(classId: String) =
                NetworkResult.Success(listOf(StudentAttendanceRecord("s1", 1, "Aarav", StudentAttendanceStatus.UNMARKED)))

            override suspend fun submitIndividualClassAttendance(classId: String, records: List<StudentAttendanceRecord>) =
                NetworkResult.Success(AttendanceSessionSummary(classId, "Grade 10", "Section A", "Mathematics", 1, 1, 0, 0, 0))

            override suspend fun checkInByQrCode(classId: String, qrCode: String) =
                NetworkResult.Error("Not used")

            override fun getClassRoster(classId: String) = listOf(StudentRosterItem(1, "Aarav", "Unmarked"))
        }

        composeRule.setContent {
            AlgionsSchoolManagementTheme {
                TeacherDashboardScreen(repository = repo)
            }
        }

        composeRule.onNodeWithText("Unable to load school data").assertIsDisplayed()
        shouldFail = false
        composeRule.onNodeWithText("Retry").performClick()

        composeRule.onNodeWithText("Grade 10 · Section A").assertIsDisplayed()
        composeRule.onNodeWithText("Staff Briefing").assertIsDisplayed()

        composeRule.onNodeWithText("Profile").performClick()
        composeRule.onNodeWithText("Asha Sharma").assertIsDisplayed()
        composeRule.onNodeWithText("Sign out").performClick()
        composeRule.onNodeWithText("Sign out?").assertIsDisplayed()
    }

    @Test
    fun markAttendanceFlowHandlesSelectionReviewAndQrFallback() {
        var switchedToManual = false
        val cls = AssignedClass("c1", "Grade 10", "Section A", "Mathematics", 1, "Mon 09:00", "204")
        val repo = object : TeacherDashboardRepository {
            override val dashboardState = MutableStateFlow(
                DashboardUiState(
                    profile = TeacherProfile("t1", "Teacher", "Teacher", "ALGIONS SCHOOL"),
                    overview = TeacherOverviewState(1, 1, 0f, 1),
                    classes = listOf(cls),
                    attendance = AttendanceSummaryState(0, 1, 0, 0, 1, ""),
                    notices = emptyList(),
                ),
            )
            override suspend fun refresh() = NetworkResult.Success(Unit)
            override suspend fun getStudentAttendanceRecords(classId: String) =
                NetworkResult.Success(listOf(StudentAttendanceRecord("s1", 1, "Aarav", StudentAttendanceStatus.UNMARKED)))

            override suspend fun submitIndividualClassAttendance(classId: String, records: List<StudentAttendanceRecord>) =
                NetworkResult.Success(AttendanceSessionSummary(classId, "Grade 10", "Section A", "Mathematics", 1, 1, 0, 0, 0))

            override suspend fun checkInByQrCode(classId: String, qrCode: String) =
                NetworkResult.Success(QrCheckInOutcome("Aarav", alreadyMarked = false))

            override fun getClassRoster(classId: String) = emptyList<StudentRosterItem>()
        }

        composeRule.setContent {
            AlgionsSchoolManagementTheme {
                MarkAttendanceFlowScreen(
                    assignedClasses = listOf(cls),
                    initialClass = cls,
                    repository = repo,
                    onDismiss = {},
                    onAttendanceSubmitted = {},
                )
            }
        }

        composeRule.onNodeWithText("Aarav").assertIsDisplayed()
        composeRule.onNodeWithText("Present").performClick()
        composeRule.onNodeWithText("Review").performClick()
        composeRule.onNodeWithText("Submit attendance").performClick()
        composeRule.onNodeWithText("Attendance recorded").assertIsDisplayed()

        // Verify fallback action when QR scanner camera permission is unavailable in UI
        composeRule.setContent {
            AlgionsSchoolManagementTheme {
                QrScannerScreen(
                    onCodeScanned = {},
                    statusMessage = null,
                    onSwitchToManual = { switchedToManual = true },
                )
            }
        }
        composeRule.onNodeWithText("Switch to manual roll-call").assertIsDisplayed().performClick()
        assertTrue(switchedToManual)
    }

    @Test
    fun notificationCenterRendersEmptyAndFilters() {
        val repo = object : NotificationRepository {
            override suspend fun getNotifications(filter: NotificationFilter, page: Int, size: Int) =
                NetworkResult.Success(NotificationPage(emptyList(), 0, 0L, 1, 0L))

            override suspend fun getUnreadCount() = NetworkResult.Success(0L)
            override suspend fun getNotification(notificationId: String) = NetworkResult.Error("Missing")
            override suspend fun markRead(notificationId: String) = NetworkResult.Error("Missing")
            override suspend fun markAllRead() = NetworkResult.Success(Unit)
            override suspend fun getPreferences() = NetworkResult.Success(NotificationPreferences())
            override suspend fun updatePreferences(preferences: NotificationPreferences) = NetworkResult.Success(preferences)
            override suspend fun getShowcaseCapabilities() = NetworkResult.Success(ShowcaseCapabilities())
            override suspend fun sendShowcaseTestPush() = NetworkResult.Error("Disabled")
            override suspend fun sendShowcaseDemoReminder() = NetworkResult.Error("Disabled")
            override suspend fun createShowcaseNotice(request: CreateShowcaseNoticeRequest) = NetworkResult.Error("Disabled")
        }
        val holder = NotificationCenterStateHolder(repo, CoroutineScope(SupervisorJob() + Dispatchers.Main))

        composeRule.setContent {
            AlgionsSchoolManagementTheme {
                NotificationCenterScreen(
                    stateHolder = holder,
                    hasNotificationPermission = true,
                    isFcmClientConfigured = true,
                    onOpenSettings = {},
                    onRequestPermissionOrSettings = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("No notifications").assertIsDisplayed()
        composeRule.onNodeWithText("Unread").performClick()
        composeRule.onNodeWithText("No unread notifications").assertIsDisplayed()
    }
}
