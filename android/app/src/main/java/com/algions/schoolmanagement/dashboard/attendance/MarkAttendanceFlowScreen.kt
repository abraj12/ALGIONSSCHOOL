package com.algions.schoolmanagement.dashboard.attendance

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.algions.schoolmanagement.dashboard.AssignedClass
import com.algions.schoolmanagement.dashboard.AttendanceSessionSummary
import com.algions.schoolmanagement.dashboard.ClassAttendanceStatus
import com.algions.schoolmanagement.dashboard.StudentAttendanceRecord
import com.algions.schoolmanagement.dashboard.StudentAttendanceStatus
import com.algions.schoolmanagement.dashboard.data.SyntheticDemoDashboardRepository
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
import com.algions.schoolmanagement.dashboard.scanner.QrScannerScreen
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsEmptyState
import com.algions.schoolmanagement.ui.components.AlgionsErrorBanner
import com.algions.schoolmanagement.ui.components.AlgionsLoadingState
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.components.AlgionsSecondaryButton
import com.algions.schoolmanagement.ui.components.AlgionsStatusTag
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsRadius
import com.algions.schoolmanagement.ui.theme.AlgionsSchoolManagementTheme
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing
import kotlinx.coroutines.launch

@Composable
fun MarkAttendanceFlowScreen(
    assignedClasses: List<AssignedClass>,
    initialClass: AssignedClass? = null,
    repository: TeacherDashboardRepository,
    onAuthExpired: () -> Unit = {},
    onDismiss: () -> Unit,
    onAttendanceSubmitted: (AttendanceSessionSummary) -> Unit,
) {
    val stateHolder = rememberMarkAttendanceStateHolder(
        assignedClasses = assignedClasses,
        initialClass = initialClass,
        repository = repository,
        onAuthExpired = onAuthExpired,
    )
    LaunchedEffect(assignedClasses) {
        stateHolder.updateAssignedClasses(assignedClasses)
    }

    val state = stateHolder.state
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun navigateBackOneStep() {
        when (state.currentStep) {
            MarkAttendanceStep.SELECT_CLASS -> onDismiss()
            MarkAttendanceStep.MARK_ROSTER -> {
                if (initialClass != null) onDismiss() else stateHolder.backToClassSelection()
            }
            MarkAttendanceStep.REVIEW_SUBMIT -> if (!state.isSubmitting) stateHolder.backToRoster()
            MarkAttendanceStep.SUBMISSION_SUCCESS -> onDismiss()
        }
    }

    BackHandler(enabled = true) { navigateBackOneStep() }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = AlgionsColors.Background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            MarkAttendanceFlowTopBar(
                currentStep = state.currentStep,
                selectedClass = state.selectedClass,
                canNavigateBack = state.currentStep != MarkAttendanceStep.SUBMISSION_SUCCESS && !state.isSubmitting,
                onBack = ::navigateBackOneStep,
                onClose = { if (!state.isSubmitting) onDismiss() },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                when (state.currentStep) {
                    MarkAttendanceStep.SELECT_CLASS -> {
                        ClassSelectionStepContent(
                            classes = state.assignedClasses,
                            onClassSelected = { stateHolder.selectClass(it) },
                        )
                    }

                    MarkAttendanceStep.MARK_ROSTER -> {
                        state.selectedClass?.let { cls ->
                            StudentRosterStepContent(
                                selectedClass = cls,
                                state = state,
                                onRetryLoad = { stateHolder.retryLoadRoster() },
                                onEntryModeChange = { stateHolder.setEntryMode(it) },
                                onQrCodeScanned = { code -> stateHolder.checkInByQrCode(code) },
                                onSearchQueryChange = { stateHolder.setSearchQuery(it) },
                                onStudentStatusChange = { id, status -> stateHolder.updateStudentStatus(id, status) },
                                onSelectAllPresent = {
                                    stateHolder.selectAllPresent()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("All students marked Present.")
                                    }
                                },
                                onUndoSelectAll = { stateHolder.undoSelectAll() },
                                onProceedToReview = { stateHolder.proceedToReview() },
                            )
                        }
                    }

                    MarkAttendanceStep.REVIEW_SUBMIT -> {
                        state.selectedClass?.let { cls ->
                            ReviewAttendanceStepContent(
                                selectedClass = cls,
                                state = state,
                                onBackToEdit = { stateHolder.backToRoster() },
                                onSubmit = {
                                    stateHolder.submitAttendance { summary ->
                                        onAttendanceSubmitted(summary)
                                    }
                                },
                            )
                        }
                    }

                    MarkAttendanceStep.SUBMISSION_SUCCESS -> {
                        state.submissionSummary?.let { summary ->
                            SubmissionSuccessContent(
                                summary = summary,
                                onDone = onDismiss,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkAttendanceFlowTopBar(
    currentStep: MarkAttendanceStep,
    selectedClass: AssignedClass?,
    canNavigateBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = AlgionsColors.Surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AlgionsSpacing.sm, vertical = AlgionsSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    if (canNavigateBack) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = AlgionsColors.TextPrimary,
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(AlgionsSpacing.md))
                    }
                    Column {
                        Text(
                            text = when (currentStep) {
                                MarkAttendanceStep.SELECT_CLASS -> "Select class"
                                MarkAttendanceStep.MARK_ROSTER -> "Roll-call"
                                MarkAttendanceStep.REVIEW_SUBMIT -> "Review & submit"
                                MarkAttendanceStep.SUBMISSION_SUCCESS -> "Attendance saved"
                            },
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        selectedClass?.let { cls ->
                            if (currentStep != MarkAttendanceStep.SELECT_CLASS) {
                                Text(
                                    text = "${cls.className} · ${cls.section} · ${cls.subject}",
                                    color = AlgionsColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onClose, enabled = canNavigateBack || currentStep == MarkAttendanceStep.SUBMISSION_SUCCESS) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = AlgionsColors.TextSecondary,
                    )
                }
            }

            if (currentStep != MarkAttendanceStep.SUBMISSION_SUCCESS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = AlgionsSpacing.lg, end = AlgionsSpacing.lg, bottom = AlgionsSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
                ) {
                    StepPill(
                        label = "1. Class",
                        isActive = currentStep == MarkAttendanceStep.SELECT_CLASS,
                        isCompleted = currentStep != MarkAttendanceStep.SELECT_CLASS,
                        modifier = Modifier.weight(1f),
                    )
                    StepPill(
                        label = "2. Roster",
                        isActive = currentStep == MarkAttendanceStep.MARK_ROSTER,
                        isCompleted = currentStep == MarkAttendanceStep.REVIEW_SUBMIT,
                        modifier = Modifier.weight(1f),
                    )
                    StepPill(
                        label = "3. Review",
                        isActive = currentStep == MarkAttendanceStep.REVIEW_SUBMIT,
                        isCompleted = false,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            HorizontalDivider(color = AlgionsColors.Outline, thickness = 1.dp)
        }
    }
}

@Composable
private fun StepPill(
    label: String,
    isActive: Boolean,
    isCompleted: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = when {
        isActive -> AlgionsColors.Primary
        isCompleted -> AlgionsColors.SuccessSoft
        else -> AlgionsColors.SurfaceSubtle
    }
    val fg = when {
        isActive -> AlgionsColors.OnPrimary
        isCompleted -> AlgionsColors.Success
        else -> AlgionsColors.TextSecondary
    }
    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(AlgionsRadius.sm))
            .padding(vertical = 6.dp, horizontal = AlgionsSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassSelectionStepContent(
    classes: List<AssignedClass>,
    onClassSelected: (AssignedClass) -> Unit,
) {
    if (classes.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(AlgionsSpacing.xl),
            contentAlignment = Alignment.Center,
        ) {
            AlgionsEmptyState(
                title = "No classes available",
                message = "Classes must be assigned to your account before taking attendance.",
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(AlgionsSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
    ) {
        items(classes, key = { it.id }) { assignedClass ->
            AlgionsCard(onClick = { onClassSelected(assignedClass) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${assignedClass.className} · ${assignedClass.section}",
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = assignedClass.subject,
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                    AlgionsStatusTag(
                        text = if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) "Pending" else "Marked",
                        contentColor = if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) AlgionsColors.Warning else AlgionsColors.Success,
                        backgroundColor = if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) AlgionsColors.WarningSoft else AlgionsColors.SuccessSoft,
                    )
                }
                Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xxs),
                ) {
                    SmallMeta(Icons.Outlined.Schedule, assignedClass.scheduleTime)
                    SmallMeta(Icons.Outlined.MeetingRoom, assignedClass.roomNumber)
                    SmallMeta(Icons.Outlined.Groups, "${assignedClass.studentCount} students")
                }
            }
        }
    }
}

@Composable
private fun SmallMeta(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = AlgionsColors.TextSecondary, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = text, color = AlgionsColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentRosterStepContent(
    selectedClass: AssignedClass,
    state: MarkAttendanceUiState,
    onRetryLoad: () -> Unit,
    onEntryModeChange: (AttendanceEntryMode) -> Unit,
    onQrCodeScanned: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onStudentStatusChange: (String, StudentAttendanceStatus) -> Unit,
    onSelectAllPresent: () -> Unit,
    onUndoSelectAll: () -> Unit,
    onProceedToReview: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = AlgionsColors.Surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
                ) {
                    SummaryCountChip("Total", state.totalStudents, AlgionsColors.TextPrimary, AlgionsColors.SurfaceSubtle, Modifier.weight(1f))
                    SummaryCountChip("Present", state.presentCount, AlgionsColors.Success, AlgionsColors.SuccessSoft, Modifier.weight(1f))
                    SummaryCountChip("Late", state.lateCount, AlgionsColors.Warning, AlgionsColors.WarningSoft, Modifier.weight(1f))
                    SummaryCountChip("Absent", state.absentCount, AlgionsColors.Error, AlgionsColors.ErrorSoft, Modifier.weight(1f))
                    SummaryCountChip("Left", state.unmarkedCount, if (state.unmarkedCount > 0) AlgionsColors.Warning else AlgionsColors.TextSecondary, AlgionsColors.SurfaceSubtle, Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlgionsColors.SurfaceSubtle, RoundedCornerShape(AlgionsRadius.md))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EntryModeButton(
                        label = "Manual",
                        selected = state.entryMode == AttendanceEntryMode.MANUAL,
                        modifier = Modifier.weight(1f),
                        onClick = { onEntryModeChange(AttendanceEntryMode.MANUAL) },
                    )
                    EntryModeButton(
                        label = "QR scan",
                        icon = Icons.Outlined.QrCodeScanner,
                        selected = state.entryMode == AttendanceEntryMode.QR_SCAN,
                        modifier = Modifier.weight(1f),
                        onClick = { onEntryModeChange(AttendanceEntryMode.QR_SCAN) },
                    )
                }

                if (state.entryMode == AttendanceEntryMode.MANUAL && !state.isLoadingRoster && state.roster.isNotEmpty()) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search name or roll number") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Search, contentDescription = null, tint = AlgionsColors.TextSecondary)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(imageVector = Icons.Outlined.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(AlgionsRadius.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AlgionsColors.Primary,
                            unfocusedBorderColor = AlgionsColors.Outline,
                        ),
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "${state.filteredRoster.size} students shown",
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs)) {
                            if (state.canUndoSelectAll) {
                                TextButton(
                                    onClick = onUndoSelectAll,
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                ) {
                                    Icon(imageVector = Icons.AutoMirrored.Outlined.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Undo")
                                }
                            }
                            TextButton(
                                onClick = onSelectAllPresent,
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                            ) {
                                Icon(imageVector = Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Select all present")
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = AlgionsColors.Outline)

        AnimatedVisibility(visible = state.validationErrorMessage != null) {
            state.validationErrorMessage?.let { err ->
                Box(modifier = Modifier.padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.xs)) {
                    AlgionsErrorBanner(message = err)
                }
            }
        }

        AnimatedVisibility(visible = state.networkErrorMessage != null && state.roster.isNotEmpty()) {
            state.networkErrorMessage?.let { err ->
                Box(modifier = Modifier.padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.xs)) {
                    AlgionsErrorBanner(
                        message = err,
                        actionLabel = "Retry",
                        onAction = onRetryLoad,
                        isWarning = true,
                    )
                }
            }
        }

        when {
            state.isLoadingRoster -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    AlgionsLoadingState(message = "Loading student roster...")
                }
            }

            state.networkErrorMessage != null && state.roster.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(AlgionsSpacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    com.algions.schoolmanagement.ui.components.AlgionsErrorState(
                        title = "Could not load roster",
                        message = state.networkErrorMessage,
                        onRetry = onRetryLoad,
                    )
                }
            }

            state.roster.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(AlgionsSpacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    AlgionsEmptyState(
                        title = "No students enrolled",
                        message = "This class does not have any active student records yet.",
                    )
                }
            }

            state.entryMode == AttendanceEntryMode.QR_SCAN -> {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    QrScannerScreen(
                        onCodeScanned = onQrCodeScanned,
                        statusMessage = state.lastQrScanMessage,
                        isErrorStatus = state.lastQrScanError,
                        onSwitchToManual = { onEntryModeChange(AttendanceEntryMode.MANUAL) },
                    )
                }
            }

            else -> {
                val filtered = state.filteredRoster
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(AlgionsSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            AlgionsEmptyState(
                                title = "No matching students",
                                message = "No students match \"${state.searchQuery.trim()}\".",
                                actionLabel = "Clear search",
                                onAction = { onSearchQueryChange("") },
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { student ->
                            StudentAttendanceItemRow(
                                student = student,
                                onStatusSelected = { onStudentStatusChange(student.id, it) },
                            )
                        }
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = AlgionsColors.Surface,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = AlgionsColors.Outline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                state.roster.isEmpty() -> "No roster to review"
                                state.unmarkedCount == 0 -> "All ${state.totalStudents} marked"
                                else -> "${state.unmarkedCount} unmarked"
                            },
                            color = if (state.isAllMarked) AlgionsColors.Success else AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "${selectedClass.className} · ${selectedClass.section}",
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(modifier = Modifier.width(AlgionsSpacing.md))
                    AlgionsPrimaryButton(
                        text = "Review",
                        onClick = onProceedToReview,
                        enabled = state.roster.isNotEmpty(),
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryModeButton(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 42.dp),
        shape = RoundedCornerShape(AlgionsRadius.sm),
        color = if (selected) AlgionsColors.Surface else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, AlgionsColors.Outline) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AlgionsSpacing.sm, vertical = AlgionsSpacing.xs),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) AlgionsColors.Primary else AlgionsColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = if (selected) AlgionsColors.Primary else AlgionsColors.TextSecondary,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SummaryCountChip(
    label: String,
    count: Int,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(bg, RoundedCornerShape(AlgionsRadius.sm))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = count.toString(),
            color = accent,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
        )
        Text(
            text = label,
            color = AlgionsColors.TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StudentAttendanceItemRow(
    student: StudentAttendanceRecord,
    onStatusSelected: (StudentAttendanceStatus) -> Unit,
) {
    val borderColor = when (student.status) {
        StudentAttendanceStatus.PRESENT -> AlgionsColors.Success.copy(alpha = 0.45f)
        StudentAttendanceStatus.ABSENT -> AlgionsColors.Error.copy(alpha = 0.45f)
        StudentAttendanceStatus.LATE -> AlgionsColors.Warning.copy(alpha = 0.45f)
        StudentAttendanceStatus.UNMARKED -> AlgionsColors.Outline
    }

    AlgionsCard(
        borderColor = borderColor,
        contentPadding = PaddingValues(AlgionsSpacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(AlgionsColors.PrimarySoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "#%02d".format(student.rollNumber),
                    color = AlgionsColors.Primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(modifier = Modifier.width(AlgionsSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.studentName,
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = student.shortId,
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(modifier = Modifier.height(AlgionsSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
        ) {
            AttendanceChoiceChip(
                label = "Present",
                isSelected = student.status == StudentAttendanceStatus.PRESENT,
                activeBg = AlgionsColors.Success,
                onClick = { onStatusSelected(StudentAttendanceStatus.PRESENT) },
                modifier = Modifier.weight(1f),
            )
            AttendanceChoiceChip(
                label = "Absent",
                isSelected = student.status == StudentAttendanceStatus.ABSENT,
                activeBg = AlgionsColors.Error,
                onClick = { onStatusSelected(StudentAttendanceStatus.ABSENT) },
                modifier = Modifier.weight(1f),
            )
            AttendanceChoiceChip(
                label = "Late",
                isSelected = student.status == StudentAttendanceStatus.LATE,
                activeBg = AlgionsColors.Warning,
                onClick = { onStatusSelected(StudentAttendanceStatus.LATE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AttendanceChoiceChip(
    label: String,
    isSelected: Boolean,
    activeBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (isSelected) activeBg else AlgionsColors.SurfaceSubtle
    val fg = if (isSelected) Color.White else AlgionsColors.TextPrimary
    val borderColor = if (isSelected) activeBg else AlgionsColors.Outline

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(RoundedCornerShape(AlgionsRadius.sm))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(AlgionsRadius.sm))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.RadioButton
                selected = isSelected
            }
            .padding(horizontal = AlgionsSpacing.xs, vertical = AlgionsSpacing.xs),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewAttendanceStepContent(
    selectedClass: AssignedClass,
    state: MarkAttendanceUiState,
    onBackToEdit: () -> Unit,
    onSubmit: () -> Unit,
) {
    val absentStudents = remember(state.roster) {
        state.roster.filter { it.status == StudentAttendanceStatus.ABSENT }
    }
    val lateStudents = remember(state.roster) {
        state.roster.filter { it.status == StudentAttendanceStatus.LATE }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AlgionsSpacing.lg)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
    ) {
        AlgionsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${selectedClass.className} · ${selectedClass.section}",
                        color = AlgionsColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = selectedClass.subject,
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = onBackToEdit, enabled = !state.isSubmitting) {
                    Icon(imageVector = Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
            }

            Spacer(modifier = Modifier.height(AlgionsSpacing.md))
            HorizontalDivider(color = AlgionsColors.Outline)
            Spacer(modifier = Modifier.height(AlgionsSpacing.md))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
            ) {
                ReviewMetric("Total", state.totalStudents.toString(), AlgionsColors.TextPrimary)
                ReviewMetric("Present", state.presentCount.toString(), AlgionsColors.Success)
                ReviewMetric("Late", state.lateCount.toString(), AlgionsColors.Warning)
                ReviewMetric("Absent", state.absentCount.toString(), AlgionsColors.Error)
            }
        }

        ReviewExceptionListCard(
            title = "Absent (${absentStudents.size})",
            emptyMessage = "No absent students.",
            students = absentStudents,
            tagColor = AlgionsColors.Error,
        )

        ReviewExceptionListCard(
            title = "Late (${lateStudents.size})",
            emptyMessage = "No late arrivals.",
            students = lateStudents,
            tagColor = AlgionsColors.Warning,
        )

        val err = state.validationErrorMessage ?: state.networkErrorMessage
        if (!err.isNullOrBlank()) {
            AlgionsErrorBanner(message = err)
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
        ) {
            AlgionsSecondaryButton(
                text = "Edit roster",
                onClick = onBackToEdit,
                enabled = !state.isSubmitting,
                modifier = Modifier.weight(1f),
            )
            AlgionsPrimaryButton(
                text = if (state.isSubmitting) "Submitting..." else "Submit attendance",
                onClick = onSubmit,
                enabled = !state.isSubmitting,
                isLoading = state.isSubmitting,
                icon = Icons.Outlined.CheckCircle,
                modifier = Modifier.weight(1.3f),
            )
        }
    }
}

@Composable
private fun ReviewMetric(label: String, value: String, color: Color) {
    Column {
        Text(text = value, color = color, style = MaterialTheme.typography.titleMedium)
        Text(text = label, color = AlgionsColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ReviewExceptionListCard(
    title: String,
    emptyMessage: String,
    students: List<StudentAttendanceRecord>,
    tagColor: Color,
) {
    AlgionsCard {
        Text(text = title, color = AlgionsColors.TextPrimary, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(AlgionsSpacing.xs))
        if (students.isEmpty()) {
            Text(text = emptyMessage, color = AlgionsColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs)) {
                students.forEach { student ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "#%02d  %s".format(student.rollNumber, student.studentName),
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = student.status.displayName,
                            color = tagColor,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubmissionSuccessContent(
    summary: AttendanceSessionSummary,
    onDone: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(AlgionsSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(AlgionsColors.SuccessSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = AlgionsColors.Success,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(modifier = Modifier.height(AlgionsSpacing.lg))
            Text(
                text = "Attendance recorded",
                color = AlgionsColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(AlgionsSpacing.xs))
            Text(
                text = "${summary.className} · ${summary.section} roll-call has been saved.",
                color = AlgionsColors.TextSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(AlgionsSpacing.xl))
            AlgionsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ReviewMetric("Present", summary.presentCount.toString(), AlgionsColors.Success)
                    ReviewMetric("Late", summary.lateCount.toString(), AlgionsColors.Warning)
                    ReviewMetric("Absent", summary.absentCount.toString(), AlgionsColors.Error)
                    ReviewMetric("Rate", "%.1f%%".format(summary.markedAttendancePercentage), AlgionsColors.Primary)
                }
            }
            Spacer(modifier = Modifier.height(AlgionsSpacing.xl))
            AlgionsPrimaryButton(
                text = "Done",
                onClick = onDone,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun MarkAttendanceFlowPreview() {
    val repository = remember { SyntheticDemoDashboardRepository() }
    val dashboardState = remember { repository.dashboardState.value }
    AlgionsSchoolManagementTheme {
        MarkAttendanceFlowScreen(
            assignedClasses = dashboardState.classes,
            initialClass = dashboardState.classes.firstOrNull(),
            repository = repository,
            onDismiss = {},
            onAttendanceSubmitted = {},
        )
    }
}
