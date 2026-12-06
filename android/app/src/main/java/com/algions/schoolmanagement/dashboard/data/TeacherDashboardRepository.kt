package com.algions.schoolmanagement.dashboard.data

import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.AttendanceHistoryRecord
import com.algions.schoolmanagement.dashboard.AttendanceSessionSummary
import com.algions.schoolmanagement.dashboard.AttendanceSummaryState
import com.algions.schoolmanagement.dashboard.ClassAttendanceStatus
import com.algions.schoolmanagement.dashboard.DashboardUiState
import com.algions.schoolmanagement.dashboard.SchoolNotice
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.StudentRosterItem
import com.algions.schoolmanagement.dashboard.TeacherOverviewState
import com.algions.schoolmanagement.dashboard.TeacherProfile
import com.algions.schoolmanagement.network.NetworkResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Result of a single QR scan check-in, carrying the updated student record when known. */
data class QrCheckInOutcome @JvmOverloads constructor(
    val studentName: String,
    val alreadyMarked: Boolean,
    val studentRecord: StudentAttendanceRecord? = null,
)

interface TeacherDashboardRepository {
    val dashboardState: StateFlow<DashboardUiState>

    suspend fun refresh(): NetworkResult<Unit>

    suspend fun refreshNotices(): NetworkResult<Unit> = refresh()

    suspend fun getStudentAttendanceRecords(classId: String): NetworkResult<List<StudentAttendanceRecord>>

    suspend fun submitIndividualClassAttendance(
        classId: String,
        records: List<StudentAttendanceRecord>,
    ): NetworkResult<AttendanceSessionSummary>

    suspend fun checkInByQrCode(
        classId: String,
        qrCode: String,
    ): NetworkResult<QrCheckInOutcome>

    fun getClassRoster(classId: String): List<StudentRosterItem>
}

/**
 * Preview- and test-only repository with deterministic synthetic fixtures.
 */
class SyntheticDemoDashboardRepository : TeacherDashboardRepository {

    private val initialProfile = TeacherProfile(
        id = "TCH-2026-DEMO",
        displayName = "Teacher",
        roleTitle = "TEACHER",
        schoolName = "ALGIONS SCHOOL",
        email = "teacher@algions.edu",
    )

    private val initialClasses = listOf(
        AssignedClass(
            id = "CLS-10A",
            className = "Grade 10",
            section = "Section A",
            subject = "Mathematics",
            studentCount = 18,
            scheduleTime = "Mon 08:30 - 09:45",
            roomNumber = "Room 204",
            attendanceStatus = ClassAttendanceStatus.MARKED,
            presentCount = 16,
            absentCount = 2,
            unmarkedCount = 0,
        ),
        AssignedClass(
            id = "CLS-09B",
            className = "Grade 9",
            section = "Section B",
            subject = "General Science",
            studentCount = 16,
            scheduleTime = "Mon 10:15 - 11:30",
            roomNumber = "Lab 2",
            attendanceStatus = ClassAttendanceStatus.PENDING,
            presentCount = 0,
            absentCount = 0,
            unmarkedCount = 16,
        ),
    )

    private val _dashboardState = MutableStateFlow(
        DashboardUiState(
            profile = initialProfile,
            overview = TeacherOverviewState(
                totalAssignedClasses = initialClasses.size,
                totalStudents = initialClasses.sumOf { it.studentCount },
                todayAttendancePercentage = 88.9f,
                unmarkedStudentsCount = 16,
            ),
            classes = initialClasses,
            attendance = AttendanceSummaryState(
                classesMarkedToday = 1,
                totalClassesToday = 2,
                presentCount = 16,
                absentCount = 2,
                unmarkedCount = 16,
                lastUpdatedTime = "Just now",
            ),
            notices = listOf(
                SchoolNotice(
                    id = "NTC-01",
                    title = "Quarterly Parent-Teacher Conference",
                    category = "Academic",
                    dateText = "Dec 06 • 10:00 AM",
                    summary = "Schedules for academic consultation slots have been shared.",
                    isImportant = true,
                ),
            ),
            history = emptyList<AttendanceHistoryRecord>(),
        ),
    )

    override val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val rosters = mutableMapOf<String, MutableList<StudentAttendanceRecord>>()

    private fun rosterFor(classId: String): MutableList<StudentAttendanceRecord> =
        rosters.getOrPut(classId) {
            val cls = _dashboardState.value.classes.find { it.id == classId }
            val total = cls?.studentCount ?: 0
            (1..total).map { i ->
                StudentAttendanceRecord(
                    id = "$classId-STD-%03d".format(i),
                    rollNumber = i,
                    studentName = "Student $i",
                    status = StudentAttendanceStatus.UNMARKED,
                )
            }.toMutableList()
        }

    override suspend fun refresh(): NetworkResult<Unit> = NetworkResult.Success(Unit)

    override suspend fun getStudentAttendanceRecords(classId: String) =
        NetworkResult.Success(rosterFor(classId).toList())

    override suspend fun submitIndividualClassAttendance(
        classId: String,
        records: List<StudentAttendanceRecord>,
    ): NetworkResult<AttendanceSessionSummary> {
        rosters[classId] = records.toMutableList()
        return NetworkResult.Success(summaryFor(classId, records))
    }

    override suspend fun checkInByQrCode(classId: String, qrCode: String): NetworkResult<QrCheckInOutcome> {
        val list = rosterFor(classId)
        val index = list.indexOfFirst { it.id == qrCode || "QR-${it.rollNumber}" == qrCode }
        if (index == -1) {
            return NetworkResult.Error("This QR code does not match any student in this class.")
        }
        val student = list[index]
        val alreadyPresent = student.status == StudentAttendanceStatus.PRESENT
        val updated = student.copy(status = StudentAttendanceStatus.PRESENT)
        list[index] = updated
        return NetworkResult.Success(
            QrCheckInOutcome(
                studentName = updated.studentName,
                alreadyMarked = alreadyPresent,
                studentRecord = updated,
            ),
        )
    }

    override fun getClassRoster(classId: String): List<StudentRosterItem> =
        rosterFor(classId).map {
            StudentRosterItem(it.rollNumber, it.studentName, it.status.displayName)
        }

    private fun summaryFor(classId: String, records: List<StudentAttendanceRecord>): AttendanceSessionSummary {
        val cls = _dashboardState.value.classes.find { it.id == classId }
        return AttendanceSessionSummary(
            classId = classId,
            className = cls?.className ?: "",
            section = cls?.section ?: "",
            subject = cls?.subject ?: "",
            totalStudents = records.size,
            presentCount = records.count { it.status == StudentAttendanceStatus.PRESENT },
            absentCount = records.count { it.status == StudentAttendanceStatus.ABSENT },
            lateCount = records.count { it.status == StudentAttendanceStatus.LATE },
            unmarkedCount = records.count { it.status == StudentAttendanceStatus.UNMARKED },
        )
    }
}
