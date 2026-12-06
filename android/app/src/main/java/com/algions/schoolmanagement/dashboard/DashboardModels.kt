package com.algions.schoolmanagement.dashboard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Class
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.algions.schoolmanagement.util.SchoolClock
import java.time.DayOfWeek
import java.time.LocalTime

data class TeacherProfile(
    val id: String,
    val displayName: String,
    val roleTitle: String,
    val schoolName: String,
    val email: String = "",
)

data class TeacherOverviewState(
    val totalAssignedClasses: Int,
    val totalStudents: Int,
    val todayAttendancePercentage: Float,
    val unmarkedStudentsCount: Int = 0,
)

enum class ClassAttendanceStatus {
    MARKED,
    PENDING,
}

data class ScheduleSlot(
    val dayOfWeek: DayOfWeek,
    val startTime: LocalTime,
    val endTime: LocalTime,
)

enum class ClassTimeStatus {
    ONGOING,
    UPCOMING,
    MISSED,
    NONE,
}

data class AssignedClass(
    val id: String,
    val className: String,
    val section: String,
    val subject: String,
    val studentCount: Int,
    val scheduleTime: String,
    val roomNumber: String,
    val attendanceStatus: ClassAttendanceStatus = ClassAttendanceStatus.MARKED,
    val presentCount: Int = 0,
    val absentCount: Int = 0,
    val lateCount: Int = 0,
    val unmarkedCount: Int = 0,
    val schedules: List<ScheduleSlot> = emptyList(),
) {
    /**
     * Time-based indicator applies only while today's attendance has not yet
     * been completed for all enrolled students.
     */
    fun computeTimeStatus(
        today: DayOfWeek = SchoolClock.todayDayOfWeek(),
        now: LocalTime = SchoolClock.nowTime(),
    ): ClassTimeStatus {
        if (attendanceStatus == ClassAttendanceStatus.MARKED) return ClassTimeStatus.NONE

        val todaysSlots = schedules.filter { it.dayOfWeek == today }
        if (todaysSlots.isEmpty()) return ClassTimeStatus.NONE

        if (todaysSlots.any { !now.isBefore(it.startTime) && !now.isAfter(it.endTime) }) {
            return ClassTimeStatus.ONGOING
        }
        if (todaysSlots.any { now.isBefore(it.startTime) }) {
            return ClassTimeStatus.UPCOMING
        }
        return ClassTimeStatus.MISSED
    }

    fun weeklyTimetable(): Map<DayOfWeek, List<ScheduleSlot>> =
        DayOfWeek.entries.associateWith { day -> schedules.filter { it.dayOfWeek == day } }
}

enum class StudentAttendanceStatus(val displayName: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    LATE("Late"),
    UNMARKED("Unmarked"),
}

data class StudentAttendanceRecord(
    val id: String,
    val rollNumber: Int,
    val studentName: String,
    val status: StudentAttendanceStatus = StudentAttendanceStatus.UNMARKED,
) {
    val shortId: String
        get() = "STU-" + id.replace("-", "").take(6).uppercase()
}

data class AttendanceSessionSummary(
    val classId: String,
    val className: String,
    val section: String,
    val subject: String,
    val totalStudents: Int,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val unmarkedCount: Int,
) {
    val isComplete: Boolean
        get() = unmarkedCount == 0

    val markedStudentsCount: Int
        get() = presentCount + absentCount + lateCount

    val markedAttendancePercentage: Float
        get() = if (markedStudentsCount > 0) {
            (presentCount.toFloat() / markedStudentsCount.toFloat()) * 100f
        } else {
            0f
        }
}

data class AttendanceSummaryState(
    val classesMarkedToday: Int,
    val totalClassesToday: Int,
    val presentCount: Int,
    val absentCount: Int,
    val unmarkedCount: Int,
    val lastUpdatedTime: String,
    val lateCount: Int = 0,
) {
    val totalMarkedStudents: Int
        get() = presentCount + absentCount + lateCount

    val totalStudents: Int
        get() = presentCount + absentCount + lateCount + unmarkedCount

    val markedAttendancePercentage: Float
        get() = if (totalMarkedStudents > 0) {
            (presentCount.toFloat() / totalMarkedStudents.toFloat()) * 100f
        } else {
            0f
        }

    val isAllMarked: Boolean
        get() = (totalClassesToday > 0) && (unmarkedCount == 0) && (classesMarkedToday == totalClassesToday)
}

data class SchoolNotice(
    val id: String,
    val title: String,
    val category: String,
    val dateText: String,
    val summary: String,
    val isImportant: Boolean = false,
    val fullMessage: String = summary,
    val sourceLabel: String = "School Administration",
)

data class AttendanceHistoryRecord(
    val dateText: String,
    val dayName: String,
    val presentCount: Int,
    val totalStudents: Int,
    val percentage: Float,
    val classesCount: Int = 1,
    val absentCount: Int = 0,
    val lateCount: Int = 0,
    val unmarkedCount: Int = 0,
) {
    val markedStudentsCount: Int
        get() = presentCount + absentCount + lateCount
}

data class StudentRosterItem(
    val rollNumber: Int,
    val studentName: String,
    val status: String,
)

enum class DashboardTab(
    val title: String,
    val icon: ImageVector,
) {
    HOME("Home", Icons.Outlined.Home),
    CLASSES("Classes", Icons.Outlined.Class),
    ATTENDANCE("Attendance", Icons.Outlined.CalendarMonth),
    PROFILE("Profile", Icons.Outlined.Person),
}

data class DashboardUiState(
    val profile: TeacherProfile,
    val overview: TeacherOverviewState,
    val classes: List<AssignedClass>,
    val attendance: AttendanceSummaryState,
    val notices: List<SchoolNotice>,
    val history: List<AttendanceHistoryRecord> = emptyList(),
    val noticesErrorMessage: String? = null,
    val historyErrorMessage: String? = null,
)
