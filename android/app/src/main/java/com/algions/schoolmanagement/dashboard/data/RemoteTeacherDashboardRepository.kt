package com.algions.schoolmanagement.dashboard.data

import com.algions.schoolmanagement.auth.TeacherSession
import com.algions.schoolmanagement.auth.TokenStore
import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.AttendanceHistoryRecord
import com.algions.schoolmanagement.dashboard.AttendanceSessionSummary
import com.algions.schoolmanagement.dashboard.AttendanceSummaryState
import com.algions.schoolmanagement.dashboard.ClassAttendanceStatus
import com.algions.schoolmanagement.dashboard.DashboardUiState
import com.algions.schoolmanagement.dashboard.ScheduleSlot
import com.algions.schoolmanagement.dashboard.SchoolNotice
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.StudentRosterItem
import com.algions.schoolmanagement.dashboard.TeacherOverviewState
import com.algions.schoolmanagement.dashboard.TeacherProfile
import com.algions.schoolmanagement.network.AlgionsApi
import com.algions.schoolmanagement.network.AttendanceHistoryItemDto
import com.algions.schoolmanagement.network.AttendanceRecordInput
import com.algions.schoolmanagement.network.AttendanceSubmitRequest
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.network.QrCheckInRequest
import com.algions.schoolmanagement.network.ScheduleSlotDto
import com.algions.schoolmanagement.network.SchoolNoticeDto
import com.algions.schoolmanagement.network.StudentAttendanceDto
import com.algions.schoolmanagement.network.safeApiCall
import com.algions.schoolmanagement.notifications.NotificationTimestampFormatter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real, backend-backed implementation. Every class's "today" roster is
 * fetched to build the dashboard's attendance summary, so what the teacher
 * sees on Home always matches what the server actually has recorded --
 * never a locally-invented success state.
 */
class RemoteTeacherDashboardRepository(
    private val api: AlgionsApi,
    private val sessionProvider: () -> TeacherSession?,
) : TeacherDashboardRepository {

    constructor(api: AlgionsApi, tokenStore: TokenStore) : this(api, { tokenStore.load() })

    private val _dashboardState = MutableStateFlow(emptyDashboardState())
    override val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    @Volatile
    private var rosterCache: Map<String, List<StudentRosterItem>> = emptyMap()

    override suspend fun refresh(): NetworkResult<Unit> {
        val session = sessionProvider()
            ?: return NetworkResult.Error("You're signed out. Please sign in again.", isAuthExpired = true)

        val classesResult = safeApiCall { api.getMyClasses() }
        val classDtos = when (classesResult) {
            is NetworkResult.Success -> classesResult.data
            is NetworkResult.Error -> return NetworkResult.Error(classesResult.message, classesResult.isAuthExpired)
        }

        val todayDate = LocalDate.now()
        val todayParam = todayDate.toString()
        val assignedClasses = mutableListOf<AssignedClass>()
        val newRosterCache = mutableMapOf<String, List<StudentRosterItem>>()
        val historyByDate = mutableMapOf<String, MutableList<AttendanceHistoryItemDto>>()

        for (dto in classDtos) {
            val roster = when (val rosterResult = safeApiCall { api.getRoster(dto.id, todayParam) }) {
                is NetworkResult.Success -> rosterResult.data
                is NetworkResult.Error -> return NetworkResult.Error(rosterResult.message, rosterResult.isAuthExpired)
            }

            newRosterCache[dto.id] = roster.map {
                StudentRosterItem(
                    rollNumber = it.rollNumber.toIntOrNull() ?: 0,
                    studentName = it.name,
                    status = it.status.toDisplayStatus(),
                )
            }

            val historyResult = safeApiCall { api.getHistory(dto.id, days = 7) }
            if (historyResult is NetworkResult.Success) {
                historyResult.data.forEach { item ->
                    historyByDate.getOrPut(item.date) { mutableListOf() }.add(item)
                }
            } else if (historyResult is NetworkResult.Error && historyResult.isAuthExpired) {
                return NetworkResult.Error(historyResult.message, isAuthExpired = true)
            }

            val present = roster.count { it.status == "PRESENT" }
            val absent = roster.count { it.status == "ABSENT" }
            val late = roster.count { it.status == "LATE" }
            val unmarked = roster.size - present - absent - late
            val slots = dto.schedules.mapNotNull { it.toScheduleSlot() }

            assignedClasses += AssignedClass(
                id = dto.id,
                className = dto.grade,
                section = dto.section,
                subject = dto.subject,
                studentCount = dto.studentCount.toInt(),
                scheduleTime = slots.formatSummary(todayDate.dayOfWeek),
                roomNumber = dto.room ?: "Not assigned",
                attendanceStatus = if (roster.isNotEmpty() && unmarked == 0) {
                    ClassAttendanceStatus.MARKED
                } else {
                    ClassAttendanceStatus.PENDING
                },
                presentCount = present,
                absentCount = absent,
                lateCount = late,
                unmarkedCount = unmarked,
                schedules = slots,
            )
        }

        val historyRecords = historyByDate.entries
            .sortedByDescending { it.key }
            .mapNotNull { (dateStr, items) ->
                val marked = items.sumOf { it.present + it.absent + it.late }
                if (marked == 0) return@mapNotNull null
                val present = items.sumOf { it.present }
                val total = items.sumOf { it.total }
                val parsed = runCatching { LocalDate.parse(dateStr) }.getOrNull()
                val dateText = parsed?.format(DateTimeFormatter.ofPattern("MMM dd", Locale.getDefault())) ?: dateStr
                val dayName = parsed?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault()) ?: ""
                AttendanceHistoryRecord(
                    dateText = dateText,
                    dayName = dayName,
                    presentCount = present,
                    totalStudents = total,
                    percentage = (present.toFloat() / marked.toFloat()) * 100f,
                    classesCount = items.size,
                )
            }

        val totalStudents = assignedClasses.sumOf { it.studentCount }
        val totalPresent = assignedClasses.sumOf { it.presentCount }
        val totalAbsent = assignedClasses.sumOf { it.absentCount }
        val totalLate = assignedClasses.sumOf { it.lateCount }
        val totalUnmarked = assignedClasses.sumOf { it.unmarkedCount }
        val totalMarked = totalPresent + totalAbsent + totalLate
        val percentage = if (totalMarked > 0) (totalPresent.toFloat() / totalMarked) * 100f else 0f

        var notices = emptyList<SchoolNotice>()
        var noticesError: String? = null
        when (val noticesResult = safeApiCall { api.getSchoolNotices() }) {
            is NetworkResult.Success -> notices = noticesResult.data.map { it.toUiModel() }
            is NetworkResult.Error -> {
                if (noticesResult.isAuthExpired) {
                    return NetworkResult.Error(noticesResult.message, isAuthExpired = true)
                }
                noticesError = noticesResult.message
            }
        }

        rosterCache = newRosterCache
        _dashboardState.value = DashboardUiState(
            profile = TeacherProfile(
                id = session.teacherId,
                displayName = session.fullName,
                roleTitle = "Teacher",
                department = "School Management",
                schoolName = "Algions AI Labs Pvt Ltd School",
                email = session.email,
            ),
            overview = TeacherOverviewState(
                totalAssignedClasses = assignedClasses.size,
                totalStudents = totalStudents,
                todayAttendancePercentage = percentage,
                unmarkedStudentsCount = totalUnmarked,
            ),
            classes = assignedClasses,
            attendance = AttendanceSummaryState(
                classesMarkedToday = assignedClasses.count { it.attendanceStatus == ClassAttendanceStatus.MARKED },
                totalClassesToday = assignedClasses.size,
                presentCount = totalPresent,
                absentCount = totalAbsent,
                lateCount = totalLate,
                unmarkedCount = totalUnmarked,
                lastUpdatedTime = "Just now",
            ),
            notices = notices,
            history = historyRecords,
            noticesErrorMessage = noticesError,
        )

        return NetworkResult.Success(Unit)
    }

    override suspend fun refreshNotices(): NetworkResult<Unit> {
        return when (val noticesResult = safeApiCall { api.getSchoolNotices() }) {
            is NetworkResult.Success -> {
                _dashboardState.value = _dashboardState.value.copy(
                    notices = noticesResult.data.map { it.toUiModel() },
                    noticesErrorMessage = null,
                )
                NetworkResult.Success(Unit)
            }
            is NetworkResult.Error -> {
                if (noticesResult.isAuthExpired) {
                    return NetworkResult.Error(noticesResult.message, isAuthExpired = true)
                }
                _dashboardState.value = _dashboardState.value.copy(
                    notices = emptyList(),
                    noticesErrorMessage = noticesResult.message,
                )
                NetworkResult.Error(noticesResult.message, isAuthExpired = false)
            }
        }
    }

    override suspend fun getStudentAttendanceRecords(classId: String): NetworkResult<List<StudentAttendanceRecord>> {
        val todayParam = LocalDate.now().toString()
        return when (val result = safeApiCall { api.getRoster(classId, todayParam) }) {
            is NetworkResult.Success -> NetworkResult.Success(result.data.map { it.toRecord() })
            is NetworkResult.Error -> result
        }
    }

    override suspend fun submitIndividualClassAttendance(
        classId: String,
        records: List<StudentAttendanceRecord>,
    ): NetworkResult<AttendanceSessionSummary> {
        val request = AttendanceSubmitRequest(
            date = LocalDate.now().toString(),
            records = records
                .filter { it.status != StudentAttendanceStatus.UNMARKED }
                .map { AttendanceRecordInput(it.id, it.status.name) },
        )

        return when (val result = safeApiCall { api.submitAttendance(classId, request) }) {
            is NetworkResult.Success -> {
                val dto = result.data
                val cls = _dashboardState.value.classes.find { it.id == classId }
                NetworkResult.Success(
                    AttendanceSessionSummary(
                        classId = dto.classId,
                        className = cls?.className ?: "",
                        section = cls?.section ?: "",
                        subject = cls?.subject ?: "",
                        totalStudents = dto.total,
                        presentCount = dto.present,
                        absentCount = dto.absent,
                        lateCount = dto.late,
                        unmarkedCount = dto.unmarked,
                    ),
                )
            }
            is NetworkResult.Error -> result
        }
    }

    override suspend fun checkInByQrCode(classId: String, qrCode: String): NetworkResult<QrCheckInOutcome> {
        val todayParam = LocalDate.now().toString()
        return when (val result = safeApiCall { api.qrCheckIn(classId, QrCheckInRequest(qrCode, todayParam)) }) {
            is NetworkResult.Success -> NetworkResult.Success(
                QrCheckInOutcome(
                    studentName = result.data.student.name,
                    alreadyMarked = result.data.alreadyMarked,
                ),
            )
            is NetworkResult.Error -> result
        }
    }

    override fun getClassRoster(classId: String): List<StudentRosterItem> =
        rosterCache[classId].orEmpty()

    private fun String?.toDisplayStatus(): String = when (this) {
        "PRESENT" -> "Present"
        "ABSENT" -> "Absent"
        "LATE" -> "Late"
        else -> "Unmarked"
    }

    private fun List<ScheduleSlot>.formatSummary(today: DayOfWeek): String {
        val slot = firstOrNull { it.dayOfWeek == today } ?: firstOrNull() ?: return "No schedule"
        val dayShort = slot.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
        return "%s %02d:%02d - %02d:%02d".format(
            dayShort,
            slot.startTime.hour,
            slot.startTime.minute,
            slot.endTime.hour,
            slot.endTime.minute,
        )
    }

    private fun ScheduleSlotDto.toScheduleSlot(): ScheduleSlot? {
        return try {
            ScheduleSlot(
                dayOfWeek = DayOfWeek.valueOf(dayOfWeek),
                startTime = LocalTime.parse(startTime),
                endTime = LocalTime.parse(endTime),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun StudentAttendanceDto.toRecord(): StudentAttendanceRecord {
        val status = when (this.status) {
            "PRESENT" -> StudentAttendanceStatus.PRESENT
            "ABSENT" -> StudentAttendanceStatus.ABSENT
            "LATE" -> StudentAttendanceStatus.LATE
            else -> StudentAttendanceStatus.UNMARKED
        }
        return StudentAttendanceRecord(
            id = this.studentId,
            rollNumber = this.rollNumber.toIntOrNull() ?: 0,
            studentName = this.name,
            status = status,
        )
    }

    private fun SchoolNoticeDto.toUiModel(): SchoolNotice = SchoolNotice(
        id = id,
        title = title,
        category = category,
        dateText = NotificationTimestampFormatter.formatInstant(publishedAt),
        summary = summary,
        isImportant = important,
        fullMessage = message,
        sourceLabel = sourceLabel ?: "School Administration",
    )
}

private fun emptyDashboardState(): DashboardUiState = DashboardUiState(
    profile = TeacherProfile(
        id = "", displayName = "Teacher", roleTitle = "Teacher",
        department = "", schoolName = "Algions AI Labs Pvt Ltd School", email = "",
    ),
    overview = TeacherOverviewState(0, 0, 0f, 0),
    classes = emptyList(),
    attendance = AttendanceSummaryState(0, 0, 0, 0, 0, "Never"),
    notices = emptyList(),
    history = emptyList(),
)
