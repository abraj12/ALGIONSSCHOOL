package com.algions.schoolmanagement.dashboard.attendance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.AttendanceSessionSummary
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
import com.algions.schoolmanagement.network.NetworkResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

enum class MarkAttendanceStep {
    SELECT_CLASS,
    MARK_ROSTER,
    REVIEW_SUBMIT,
    SUBMISSION_SUCCESS,
}

enum class AttendanceEntryMode {
    MANUAL,
    QR_SCAN,
}

data class MarkAttendanceUiState(
    val assignedClasses: List<AssignedClass> = emptyList(),
    val selectedClass: AssignedClass? = null,
    val roster: List<StudentAttendanceRecord> = emptyList(),
    val searchQuery: String = "",
    val currentStep: MarkAttendanceStep = MarkAttendanceStep.SELECT_CLASS,
    val entryMode: AttendanceEntryMode = AttendanceEntryMode.MANUAL,
    val isLoadingRoster: Boolean = false,
    val isSubmitting: Boolean = false,
    val isSubmittedLocally: Boolean = false,
    val canUndoSelectAll: Boolean = false,
    val validationErrorMessage: String? = null,
    val networkErrorMessage: String? = null,
    val lastQrScanMessage: String? = null,
    val lastQrScanError: Boolean = false,
    val submissionSummary: AttendanceSessionSummary? = null,
) {
    val totalStudents: Int
        get() = roster.size

    val presentCount: Int
        get() = roster.count { it.status == StudentAttendanceStatus.PRESENT }

    val absentCount: Int
        get() = roster.count { it.status == StudentAttendanceStatus.ABSENT }

    val lateCount: Int
        get() = roster.count { it.status == StudentAttendanceStatus.LATE }

    val unmarkedCount: Int
        get() = roster.count { it.status == StudentAttendanceStatus.UNMARKED }

    val isAllMarked: Boolean
        get() = roster.isNotEmpty() && unmarkedCount == 0

    val filteredRoster: List<StudentAttendanceRecord>
        get() {
            if (searchQuery.isBlank()) return roster
            val query = searchQuery.trim().lowercase(Locale.ROOT)
            return roster.filter { student ->
                student.studentName.lowercase(Locale.ROOT).contains(query) ||
                    student.rollNumber.toString().contains(query) ||
                    "#%02d".format(Locale.ROOT, student.rollNumber).contains(query) ||
                    student.id.lowercase(Locale.ROOT).contains(query)
            }
        }
}

internal fun isValidQrPayload(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.length > 128) return false
    return trimmed.none { ch -> ch.isISOControl() }
}

@Stable
class MarkAttendanceStateHolder(
    initialClasses: List<AssignedClass>,
    initialClass: AssignedClass? = null,
    private val repository: TeacherDashboardRepository,
    private val scope: CoroutineScope,
    private val onAuthExpired: () -> Unit = {},
) {
    var state by mutableStateOf(
        MarkAttendanceUiState(
            assignedClasses = initialClasses,
            selectedClass = initialClass,
            currentStep = if (initialClass != null) MarkAttendanceStep.MARK_ROSTER else MarkAttendanceStep.SELECT_CLASS,
        ),
    )
        private set

    private var preSelectAllSnapshot: List<StudentAttendanceRecord>? = null
    private val inFlightQrCodes = mutableSetOf<String>()

    init {
        initialClass?.let { cls -> loadClassRoster(cls) }
    }

    fun updateAssignedClasses(classes: List<AssignedClass>) {
        state = state.copy(assignedClasses = classes)
    }

    fun selectClass(cls: AssignedClass) {
        state = state.copy(
            selectedClass = cls,
            currentStep = MarkAttendanceStep.MARK_ROSTER,
            searchQuery = "",
            validationErrorMessage = null,
            networkErrorMessage = null,
            lastQrScanMessage = null,
            lastQrScanError = false,
            isSubmittedLocally = false,
        )
        loadClassRoster(cls)
    }

    private fun loadClassRoster(cls: AssignedClass, showLoading: Boolean = true) {
        if (showLoading) {
            state = state.copy(isLoadingRoster = true, networkErrorMessage = null)
        }
        scope.launch {
            when (val result = repository.getStudentAttendanceRecords(cls.id)) {
                is NetworkResult.Success -> {
                    state = state.copy(
                        roster = result.data.distinctBy { it.id },
                        canUndoSelectAll = false,
                        isLoadingRoster = false,
                        networkErrorMessage = null,
                    )
                    preSelectAllSnapshot = null
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isLoadingRoster = false,
                        networkErrorMessage = result.message,
                    )
                }
            }
        }
    }

    fun retryLoadRoster() {
        state.selectedClass?.let { loadClassRoster(it) }
    }

    fun setEntryMode(mode: AttendanceEntryMode) {
        state = state.copy(
            entryMode = mode,
            lastQrScanMessage = null,
            lastQrScanError = false,
        )
    }

    fun setSearchQuery(query: String) {
        state = state.copy(searchQuery = query)
    }

    fun updateStudentStatus(studentId: String, newStatus: StudentAttendanceStatus) {
        val updatedRoster = state.roster.map { student ->
            if (student.id == studentId) student.copy(status = newStatus) else student
        }
        state = state.copy(roster = updatedRoster, validationErrorMessage = null)
    }

    fun checkInByQrCode(qrCode: String) {
        val classId = state.selectedClass?.id ?: return
        val normalizedCode = qrCode.trim()
        if (normalizedCode.isEmpty() || state.isSubmitting) return

        if (!isValidQrPayload(normalizedCode)) {
            state = state.copy(
                lastQrScanMessage = "Invalid QR code format. Scan a student ID card QR code.",
                lastQrScanError = true,
            )
            return
        }

        if (!inFlightQrCodes.add(normalizedCode)) return

        scope.launch {
            try {
                when (val result = repository.checkInByQrCode(classId, normalizedCode)) {
                    is NetworkResult.Success -> {
                        val outcome = result.data
                        val message = if (outcome.alreadyMarked) {
                            "${outcome.studentName} was already marked present today."
                        } else {
                            "${outcome.studentName} marked present."
                        }
                        val updatedStudent = outcome.studentRecord
                        if (updatedStudent != null && state.roster.any { it.id == updatedStudent.id }) {
                            val updatedRoster = state.roster.map { existing ->
                                if (existing.id == updatedStudent.id) updatedStudent else existing
                            }
                            state = state.copy(
                                roster = updatedRoster,
                                lastQrScanMessage = message,
                                lastQrScanError = false,
                            )
                        } else {
                            state = state.copy(
                                lastQrScanMessage = message,
                                lastQrScanError = false,
                            )
                            state.selectedClass?.let { loadClassRoster(it, showLoading = false) }
                        }
                    }
                    is NetworkResult.Error -> {
                        if (result.isAuthExpired) {
                            onAuthExpired()
                            return@launch
                        }
                        state = state.copy(
                            lastQrScanMessage = result.message,
                            lastQrScanError = true,
                        )
                    }
                }
            } finally {
                inFlightQrCodes.remove(normalizedCode)
            }
        }
    }

    fun selectAllPresent() {
        if (state.roster.isEmpty()) return
        preSelectAllSnapshot = state.roster
        val updatedRoster = state.roster.map { it.copy(status = StudentAttendanceStatus.PRESENT) }
        state = state.copy(roster = updatedRoster, canUndoSelectAll = true, validationErrorMessage = null)
    }

    fun undoSelectAll() {
        preSelectAllSnapshot?.let { previous ->
            state = state.copy(roster = previous, canUndoSelectAll = false)
            preSelectAllSnapshot = null
        }
    }

    fun proceedToReview(): Boolean {
        if (state.roster.isEmpty()) {
            state = state.copy(validationErrorMessage = "No students enrolled in this class to mark.")
            return false
        }
        if (!state.isAllMarked) {
            val remaining = state.unmarkedCount
            state = state.copy(
                validationErrorMessage = "$remaining student(s) still unmarked. Mark every student Present, Absent, or Late before continuing.",
            )
            return false
        }
        state = state.copy(
            currentStep = MarkAttendanceStep.REVIEW_SUBMIT,
            validationErrorMessage = null,
            networkErrorMessage = null,
        )
        return true
    }

    fun backToRoster() {
        state = state.copy(
            currentStep = MarkAttendanceStep.MARK_ROSTER,
            validationErrorMessage = null,
            networkErrorMessage = null,
        )
    }

    fun backToClassSelection() {
        state = state.copy(
            currentStep = MarkAttendanceStep.SELECT_CLASS,
            validationErrorMessage = null,
            networkErrorMessage = null,
            lastQrScanMessage = null,
            lastQrScanError = false,
        )
    }

    fun submitAttendance(onCompleted: (AttendanceSessionSummary) -> Unit) {
        if (state.isSubmitting || state.isSubmittedLocally) return
        val currentClass = state.selectedClass ?: return

        if (!state.isAllMarked) {
            state = state.copy(validationErrorMessage = "Every student must be assigned a status before submitting.")
            return
        }

        state = state.copy(isSubmitting = true, networkErrorMessage = null, validationErrorMessage = null)

        scope.launch {
            when (
                val result = repository.submitIndividualClassAttendance(
                    classId = currentClass.id,
                    records = state.roster,
                )
            ) {
                is NetworkResult.Success -> {
                    state = state.copy(
                        isSubmitting = false,
                        isSubmittedLocally = true,
                        currentStep = MarkAttendanceStep.SUBMISSION_SUCCESS,
                        submissionSummary = result.data,
                    )
                    onCompleted(result.data)
                }
                is NetworkResult.Error -> {
                    if (result.isAuthExpired) {
                        onAuthExpired()
                        return@launch
                    }
                    state = state.copy(
                        isSubmitting = false,
                        networkErrorMessage = result.message,
                    )
                }
            }
        }
    }
}

@Composable
fun rememberMarkAttendanceStateHolder(
    assignedClasses: List<AssignedClass>,
    initialClass: AssignedClass? = null,
    repository: TeacherDashboardRepository,
    onAuthExpired: () -> Unit = {},
): MarkAttendanceStateHolder {
    val scope = rememberCoroutineScope()
    return remember(initialClass?.id, repository) {
        MarkAttendanceStateHolder(
            initialClasses = assignedClasses,
            initialClass = initialClass,
            repository = repository,
            scope = scope,
            onAuthExpired = onAuthExpired,
        )
    }
}
