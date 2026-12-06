package com.algions.schoolmanagement.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceFlowScreen
import com.algions.schoolmanagement.dashboard.data.SyntheticDemoDashboardRepository
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
import com.algions.schoolmanagement.network.NetworkResult
import com.algions.schoolmanagement.notifications.NotificationCenterScreen
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationPreferencesScreen
import com.algions.schoolmanagement.notifications.SyntheticDemoNotificationRepository
import com.algions.schoolmanagement.ui.components.AlgionsBrandMark
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsEmptyState
import com.algions.schoolmanagement.ui.components.AlgionsErrorBanner
import com.algions.schoolmanagement.ui.components.AlgionsErrorState
import com.algions.schoolmanagement.ui.components.AlgionsLoadingState
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.components.AlgionsSecondaryButton
import com.algions.schoolmanagement.ui.components.AlgionsSectionHeader
import com.algions.schoolmanagement.ui.components.AlgionsStatusTag
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsRadius
import com.algions.schoolmanagement.ui.theme.AlgionsSchoolManagementTheme
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing
import com.algions.schoolmanagement.util.SchoolClock
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherDashboardScreen(
    repository: TeacherDashboardRepository,
    notificationStateHolder: NotificationCenterStateHolder? = null,
    hasNotificationPermission: Boolean = true,
    isFcmClientConfigured: Boolean = false,
    isSigningOut: Boolean = false,
    pendingDeepLinkOpenNotifications: Boolean = false,
    pendingDeepLinkNotificationId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onRequestPermissionOrSettings: () -> Unit = {},
    onAuthExpired: () -> Unit = onLogoutClick@{ },
    onLogoutClick: () -> Unit = {},
) {
    val state by repository.dashboardState.collectAsState()
    var selectedTab by rememberSaveable { mutableStateOf(DashboardTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val activeNotificationHolder = notificationStateHolder ?: remember(coroutineScope) {
        NotificationCenterStateHolder(
            repository = SyntheticDemoNotificationRepository(),
            scope = coroutineScope,
            onAuthExpired = onAuthExpired,
        )
    }
    val notificationState = activeNotificationHolder.state

    var selectedClassForDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedNoticeForDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var showMarkAttendanceFlow by rememberSaveable { mutableStateOf(false) }
    var markAttendanceInitialClassId by rememberSaveable { mutableStateOf<String?>(null) }
    var isAttendanceHistoryDialogOpen by rememberSaveable { mutableStateOf(false) }
    var showNotificationCenter by rememberSaveable { mutableStateOf(false) }
    var showNotificationSettings by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val selectedClassForDetails = selectedClassForDetailsId?.let { id -> state.classes.find { it.id == id } }
    val selectedNoticeForDetails = selectedNoticeForDetailsId?.let { id -> state.notices.find { it.id == id } }
    val markAttendanceInitialClass = markAttendanceInitialClassId?.let { id -> state.classes.find { it.id == id } }

    var isRefreshing by remember { mutableStateOf(true) }
    var hasLoadedOnce by remember { mutableStateOf(false) }
    var refreshError by remember { mutableStateOf<String?>(null) }

    suspend fun refreshDashboard() {
        isRefreshing = true
        when (val result = repository.refresh()) {
            is NetworkResult.Success -> {
                refreshError = null
                hasLoadedOnce = true
            }
            is NetworkResult.Error -> {
                if (result.isAuthExpired) {
                    isRefreshing = false
                    onAuthExpired()
                    return
                }
                refreshError = result.message
            }
        }
        activeNotificationHolder.refreshUnreadCount()
        isRefreshing = false
    }

    LaunchedEffect(repository) {
        refreshDashboard()
        activeNotificationHolder.loadCapabilitiesAndPreferences()
    }

    LaunchedEffect(pendingDeepLinkOpenNotifications, pendingDeepLinkNotificationId) {
        if (pendingDeepLinkOpenNotifications || !pendingDeepLinkNotificationId.isNullOrBlank()) {
            showMarkAttendanceFlow = false
            showNotificationSettings = false
            showNotificationCenter = true
            if (!pendingDeepLinkNotificationId.isNullOrBlank()) {
                activeNotificationHolder.openNotification(pendingDeepLinkNotificationId)
            } else {
                activeNotificationHolder.loadInbox(showLoading = true)
            }
            onDeepLinkConsumed()
        }
    }

    fun openMarkAttendance(initialClass: AssignedClass?) {
        markAttendanceInitialClassId = initialClass?.id
        showMarkAttendanceFlow = true
    }

    if (showMarkAttendanceFlow) {
        MarkAttendanceFlowScreen(
            assignedClasses = state.classes,
            initialClass = markAttendanceInitialClass,
            repository = repository,
            onAuthExpired = onAuthExpired,
            onDismiss = {
                showMarkAttendanceFlow = false
                coroutineScope.launch { refreshDashboard() }
            },
            onAttendanceSubmitted = {
                coroutineScope.launch { refreshDashboard() }
            },
        )
        return
    }

    if (showNotificationSettings) {
        NotificationPreferencesScreen(
            stateHolder = activeNotificationHolder,
            hasNotificationPermission = hasNotificationPermission,
            isFcmClientConfigured = isFcmClientConfigured,
            onOpenSystemSettings = onRequestPermissionOrSettings,
            onBack = { showNotificationSettings = false },
        )
        return
    }

    if (showNotificationCenter) {
        NotificationCenterScreen(
            stateHolder = activeNotificationHolder,
            hasNotificationPermission = hasNotificationPermission,
            isFcmClientConfigured = isFcmClientConfigured,
            onOpenSettings = { showNotificationSettings = true },
            onRequestPermissionOrSettings = onRequestPermissionOrSettings,
            onBack = {
                showNotificationCenter = false
                activeNotificationHolder.refreshUnreadCount()
            },
        )
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AlgionsColors.Background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            DashboardTopBar(
                selectedTab = selectedTab,
                teacherName = state.profile.displayName,
                unreadNotificationCount = notificationState.unreadCount,
                isRefreshing = isRefreshing,
                onRefreshClick = {
                    if (!isRefreshing) {
                        coroutineScope.launch { refreshDashboard() }
                    }
                },
                onNotificationClick = { showNotificationCenter = true },
            )
        },
        bottomBar = {
            DashboardBottomNavigation(
                selectedTab = selectedTab,
                onTabSelected = { selectedTab = it },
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
                when {
                    isRefreshing && !hasLoadedOnce -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            AlgionsLoadingState(message = "Loading classes and attendance...")
                        }
                    }

                    !hasLoadedOnce && refreshError != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(AlgionsSpacing.xl),
                            contentAlignment = Alignment.Center,
                        ) {
                            AlgionsErrorState(
                                title = "Unable to load school data",
                                message = refreshError ?: "Something went wrong.",
                                onRetry = { coroutineScope.launch { refreshDashboard() } },
                            )
                        }
                    }

                    else -> {
                        PullToRefreshBox(
                            isRefreshing = isRefreshing,
                            onRefresh = { coroutineScope.launch { refreshDashboard() } },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            when (selectedTab) {
                                DashboardTab.HOME -> {
                                    DashboardHomeContent(
                                        state = state,
                                        refreshError = refreshError,
                                        onRetryRefresh = { coroutineScope.launch { refreshDashboard() } },
                                        onViewClass = { selectedClassForDetailsId = it.id },
                                        onMarkAttendance = { openMarkAttendance(null) },
                                        onAttendanceHistory = { isAttendanceHistoryDialogOpen = true },
                                        onNoticeClick = { selectedNoticeForDetailsId = it.id },
                                        onRetryNotices = {
                                            coroutineScope.launch {
                                                val res = repository.refreshNotices()
                                                if (res is NetworkResult.Error && res.isAuthExpired) {
                                                    onAuthExpired()
                                                }
                                            }
                                        },
                                    )
                                }

                                DashboardTab.CLASSES -> {
                                    ClassesTabContent(
                                        classes = state.classes,
                                        refreshError = refreshError,
                                        onRetryRefresh = { coroutineScope.launch { refreshDashboard() } },
                                        onViewClass = { selectedClassForDetailsId = it.id },
                                        onTakeAttendance = { openMarkAttendance(it) },
                                    )
                                }

                                DashboardTab.ATTENDANCE -> {
                                    AttendanceTabContent(
                                        attendance = state.attendance,
                                        classes = state.classes,
                                        refreshError = refreshError,
                                        onRetryRefresh = { coroutineScope.launch { refreshDashboard() } },
                                        onMarkAttendanceClick = { openMarkAttendance(null) },
                                        onHistoryClick = { isAttendanceHistoryDialogOpen = true },
                                        onClassActionClick = { openMarkAttendance(it) },
                                        onClassViewClick = { selectedClassForDetailsId = it.id },
                                    )
                                }

                                DashboardTab.PROFILE -> {
                                    ProfileTabContent(
                                        profile = state.profile,
                                        unreadCount = notificationState.unreadCount,
                                        pushEnabled = notificationState.preferences.pushEnabled && hasNotificationPermission,
                                        isSigningOut = isSigningOut,
                                        onOpenNotificationSettings = { showNotificationSettings = true },
                                        onOpenNotificationsInbox = { showNotificationCenter = true },
                                        onLogoutClick = { showLogoutConfirmDialog = true },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedClassForDetails?.let { assignedClass ->
        val roster = repository.getClassRoster(assignedClass.id)
        ClassDetailsDialog(
            assignedClass = assignedClass,
            roster = roster,
            onDismiss = { selectedClassForDetailsId = null },
            onMarkAttendanceClick = {
                selectedClassForDetailsId = null
                openMarkAttendance(assignedClass)
            },
        )
    }

    if (isAttendanceHistoryDialogOpen) {
        AttendanceHistoryDialog(
            history = state.history,
            historyError = state.historyErrorMessage,
            currentRate = state.attendance.markedAttendancePercentage,
            hasMarkedToday = state.attendance.totalMarkedStudents > 0,
            onRetry = { coroutineScope.launch { refreshDashboard() } },
            onDismiss = { isAttendanceHistoryDialogOpen = false },
        )
    }

    selectedNoticeForDetails?.let { notice ->
        SchoolNoticeDetailDialog(
            notice = notice,
            onDismiss = { selectedNoticeForDetailsId = null },
        )
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSigningOut) showLogoutConfirmDialog = false },
            containerColor = AlgionsColors.Surface,
            title = {
                Text(
                    text = "Sign out?",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Text(
                    text = "You will need to sign in again to access classes, roll-call, and notifications on this device.",
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !isSigningOut,
                    onClick = { showLogoutConfirmDialog = false },
                ) {
                    Text("Cancel", color = AlgionsColors.TextSecondary)
                }
            },
            confirmButton = {
                AlgionsPrimaryButton(
                    text = if (isSigningOut) "Signing out..." else "Sign out",
                    onClick = {
                        showLogoutConfirmDialog = false
                        onLogoutClick()
                    },
                    isLoading = isSigningOut,
                )
            },
        )
    }
}

@Composable
private fun DashboardTopBar(
    selectedTab: DashboardTab,
    teacherName: String,
    unreadNotificationCount: Long,
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit,
    onNotificationClick: () -> Unit,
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
                    .padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    AlgionsBrandMark(size = 34.dp)
                    Spacer(modifier = Modifier.width(AlgionsSpacing.md))
                    Column {
                        Text(
                            text = when (selectedTab) {
                                DashboardTab.HOME -> "ALGIONS SCHOOL"
                                DashboardTab.CLASSES -> "Classes"
                                DashboardTab.ATTENDANCE -> "Attendance"
                                DashboardTab.PROFILE -> "Account"
                            },
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        val subtitle = when (selectedTab) {
                            DashboardTab.HOME -> teacherName.ifBlank { "Teacher" }
                            DashboardTab.CLASSES -> "Assigned classes & weekly schedule"
                            DashboardTab.ATTENDANCE -> "Today's roll-call status"
                            DashboardTab.PROFILE -> "Profile & notification settings"
                        }
                        Text(
                            text = subtitle,
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshClick,
                        enabled = !isRefreshing,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh dashboard",
                            tint = AlgionsColors.TextPrimary,
                        )
                    }
                    IconButton(onClick = onNotificationClick) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0L) {
                                    Badge(
                                        containerColor = AlgionsColors.Error,
                                        contentColor = AlgionsColors.OnPrimary,
                                    ) {
                                        Text(
                                            text = if (unreadNotificationCount > 99L) "99+" else unreadNotificationCount.toString(),
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = AlgionsColors.TextPrimary,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = AlgionsColors.Outline, thickness = 1.dp)
        }
    }
}

@Composable
private fun DashboardHomeContent(
    state: DashboardUiState,
    refreshError: String?,
    onRetryRefresh: () -> Unit,
    onViewClass: (AssignedClass) -> Unit,
    onMarkAttendance: () -> Unit,
    onAttendanceHistory: () -> Unit,
    onNoticeClick: (SchoolNotice) -> Unit,
    onRetryNotices: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.lg),
    ) {
        if (!refreshError.isNullOrBlank()) {
            item {
                AlgionsErrorBanner(
                    message = refreshError,
                    actionLabel = "Retry",
                    onAction = onRetryRefresh,
                )
            }
        }

        item {
            AttendanceSummaryCard(
                totalClasses = state.overview.totalAssignedClasses,
                totalStudents = state.overview.totalStudents,
                summary = state.attendance,
                canMarkAttendance = state.classes.isNotEmpty(),
                onMarkAttendance = onMarkAttendance,
                onAttendanceHistory = onAttendanceHistory,
            )
        }

        item {
            AlgionsSectionHeader(
                title = "Classes",
                trailing = if (state.classes.isEmpty()) null else "${state.classes.size} assigned",
            )
        }

        if (state.classes.isEmpty()) {
            item {
                AlgionsEmptyState(
                    title = "No classes assigned",
                    message = "When classes are assigned to your faculty account, they will appear here.",
                    icon = Icons.Outlined.School,
                )
            }
        } else {
            items(state.classes, key = { it.id }) { assignedClass ->
                ClassCardItem(
                    assignedClass = assignedClass,
                    onClick = { onViewClass(assignedClass) },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(AlgionsSpacing.xxs))
            AlgionsSectionHeader(title = "Notices")
        }

        item {
            SchoolNoticesCard(
                notices = state.notices,
                errorMessage = state.noticesErrorMessage,
                onNoticeClick = onNoticeClick,
                onRetry = onRetryNotices,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceSummaryCard(
    totalClasses: Int,
    totalStudents: Int,
    summary: AttendanceSummaryState,
    canMarkAttendance: Boolean,
    onMarkAttendance: () -> Unit,
    onAttendanceHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlgionsCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Today's attendance",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (summary.lastUpdatedTime.isNotBlank()) {
                    Text(
                        text = "Updated ${summary.lastUpdatedTime}",
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (summary.totalClassesToday > 0) {
                AlgionsStatusTag(
                    text = "${summary.classesMarkedToday}/${summary.totalClassesToday} marked",
                    contentColor = if (summary.isAllMarked) AlgionsColors.Success else AlgionsColors.Warning,
                    backgroundColor = if (summary.isAllMarked) AlgionsColors.SuccessSoft else AlgionsColors.WarningSoft,
                )
            }
        }

        Spacer(modifier = Modifier.height(AlgionsSpacing.md))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AlgionsColors.SurfaceSubtle, RoundedCornerShape(AlgionsRadius.md))
                .padding(horizontal = AlgionsSpacing.md, vertical = AlgionsSpacing.md),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SummaryMetric(
                label = "Classes",
                value = totalClasses.toString(),
                modifier = Modifier.weight(1f),
            )
            SummaryMetric(
                label = "Students",
                value = totalStudents.toString(),
                modifier = Modifier.weight(1f),
            )
            val rateText = if (summary.totalMarkedStudents > 0) {
                "%.1f%%".format(summary.markedAttendancePercentage)
            } else {
                "--"
            }
            SummaryMetric(
                label = "Present rate",
                value = rateText,
                modifier = Modifier.weight(1f),
            )
        }

        if (summary.totalClassesToday > 0) {
            Spacer(modifier = Modifier.height(AlgionsSpacing.md))
            val fraction = summary.classesMarkedToday.toFloat() / summary.totalClassesToday.coerceAtLeast(1)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = AlgionsColors.Primary,
                trackColor = AlgionsColors.SurfaceSubtle,
                strokeCap = StrokeCap.Round,
            )
            Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xxs),
            ) {
                BreakdownLabel("${summary.presentCount} present", AlgionsColors.Success)
                BreakdownLabel("${summary.lateCount} late", AlgionsColors.Warning)
                BreakdownLabel("${summary.absentCount} absent", AlgionsColors.Error)
                BreakdownLabel("${summary.unmarkedCount} unmarked", AlgionsColors.TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(AlgionsSpacing.lg))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
        ) {
            AlgionsPrimaryButton(
                text = "Mark attendance",
                onClick = onMarkAttendance,
                enabled = canMarkAttendance,
                icon = Icons.Outlined.HowToReg,
                modifier = Modifier.weight(1.3f),
            )
            AlgionsSecondaryButton(
                text = "History",
                onClick = onAttendanceHistory,
                icon = Icons.Outlined.History,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = value,
            color = AlgionsColors.TextPrimary,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
        )
        Text(
            text = label,
            color = AlgionsColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BreakdownLabel(text: String, dotColor: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(dotColor, CircleShape),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            color = AlgionsColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
fun ClassStatusBadge(assignedClass: AssignedClass) {
    if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
        AlgionsStatusTag("Marked", AlgionsColors.Success, AlgionsColors.SuccessSoft)
        return
    }
    when (assignedClass.computeTimeStatus()) {
        ClassTimeStatus.ONGOING -> AlgionsStatusTag("Ongoing", AlgionsColors.Primary, AlgionsColors.PrimarySoft)
        ClassTimeStatus.UPCOMING -> AlgionsStatusTag("Upcoming", AlgionsColors.TextSecondary, AlgionsColors.SurfaceSubtle)
        ClassTimeStatus.MISSED -> AlgionsStatusTag("Missed", AlgionsColors.Error, AlgionsColors.ErrorSoft)
        ClassTimeStatus.NONE -> AlgionsStatusTag("Pending", AlgionsColors.Warning, AlgionsColors.WarningSoft)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassCardItem(
    assignedClass: AssignedClass,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlgionsCard(
        modifier = modifier,
        onClick = onClick,
    ) {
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
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = assignedClass.subject,
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
            ClassStatusBadge(assignedClass = assignedClass)
        }

        Spacer(modifier = Modifier.height(AlgionsSpacing.md))
        HorizontalDivider(color = AlgionsColors.Outline, thickness = 1.dp)
        Spacer(modifier = Modifier.height(AlgionsSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xxs),
            ) {
                MetadataItem(Icons.Outlined.Schedule, assignedClass.scheduleTime)
                MetadataItem(Icons.Outlined.MeetingRoom, assignedClass.roomNumber)
                MetadataItem(Icons.Outlined.Groups, "${assignedClass.studentCount} students")
            }
            Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Open ${assignedClass.className} ${assignedClass.section}",
                tint = AlgionsColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun MetadataItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AlgionsColors.TextSecondary,
            modifier = Modifier.size(15.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = AlgionsColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SchoolNoticesCard(
    notices: List<SchoolNotice>,
    errorMessage: String?,
    onNoticeClick: (SchoolNotice) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        errorMessage != null && notices.isEmpty() -> {
            AlgionsErrorBanner(
                message = errorMessage,
                actionLabel = "Retry",
                onAction = onRetry,
            )
        }

        notices.isEmpty() -> {
            AlgionsEmptyState(
                title = "No school notices",
                message = "Announcements published for your account will appear here.",
            )
        }

        else -> {
            AlgionsCard(contentPadding = PaddingValues(0.dp)) {
                if (errorMessage != null) {
                    AlgionsErrorBanner(
                        message = errorMessage,
                        actionLabel = "Retry",
                        onAction = onRetry,
                        modifier = Modifier.padding(AlgionsSpacing.md),
                    )
                }
                notices.forEachIndexed { index, notice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onNoticeClick(notice) }
                            .padding(AlgionsSpacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                            ) {
                                AlgionsStatusTag(
                                    text = notice.category,
                                    contentColor = if (notice.isImportant) AlgionsColors.Error else AlgionsColors.Primary,
                                    backgroundColor = if (notice.isImportant) AlgionsColors.ErrorSoft else AlgionsColors.PrimarySoft,
                                )
                                Text(
                                    text = notice.dateText,
                                    color = AlgionsColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Spacer(modifier = Modifier.height(AlgionsSpacing.xs))
                            Text(
                                text = notice.title,
                                color = AlgionsColors.TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = notice.summary,
                                color = AlgionsColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "Open notice",
                            tint = AlgionsColors.TextSecondary,
                        )
                    }
                    if (index < notices.lastIndex) {
                        HorizontalDivider(
                            color = AlgionsColors.Outline,
                            modifier = Modifier.padding(horizontal = AlgionsSpacing.lg),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardBottomNavigation(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
) {
    Surface(color = AlgionsColors.Surface) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(color = AlgionsColors.Outline, thickness = 1.dp)
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                containerColor = AlgionsColors.Surface,
                tonalElevation = 0.dp,
            ) {
                DashboardTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = { onTabSelected(tab) },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                            )
                        },
                        label = {
                            Text(
                                text = tab.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AlgionsColors.Primary,
                            selectedTextColor = AlgionsColors.Primary,
                            unselectedIconColor = AlgionsColors.TextSecondary,
                            unselectedTextColor = AlgionsColors.TextSecondary,
                            indicatorColor = AlgionsColors.PrimarySoft,
                        ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassesTabContent(
    classes: List<AssignedClass>,
    refreshError: String?,
    onRetryRefresh: () -> Unit,
    onViewClass: (AssignedClass) -> Unit,
    onTakeAttendance: (AssignedClass) -> Unit,
) {
    var selectedFilter by rememberSaveable { mutableStateOf("All") }

    val filteredClasses = remember(classes, selectedFilter) {
        when (selectedFilter) {
            "Marked" -> classes.filter { it.attendanceStatus == ClassAttendanceStatus.MARKED }
            "Pending" -> classes.filter { it.attendanceStatus == ClassAttendanceStatus.PENDING }
            else -> classes
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
    ) {
        if (!refreshError.isNullOrBlank()) {
            item {
                AlgionsErrorBanner(
                    message = refreshError,
                    actionLabel = "Retry",
                    onAction = onRetryRefresh,
                )
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
            ) {
                listOf("All", "Pending", "Marked").forEach { filter ->
                    val isSelected = selectedFilter == filter
                    val count = when (filter) {
                        "Marked" -> classes.count { it.attendanceStatus == ClassAttendanceStatus.MARKED }
                        "Pending" -> classes.count { it.attendanceStatus == ClassAttendanceStatus.PENDING }
                        else -> classes.size
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = filter },
                        label = { Text("$filter ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AlgionsColors.Primary,
                            selectedLabelColor = AlgionsColors.OnPrimary,
                            containerColor = AlgionsColors.Surface,
                            labelColor = AlgionsColors.TextPrimary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = AlgionsColors.Outline,
                            selectedBorderColor = AlgionsColors.Primary,
                        ),
                    )
                }
            }
        }

        if (filteredClasses.isEmpty()) {
            item {
                AlgionsEmptyState(
                    title = if (classes.isEmpty()) "No classes assigned" else "No $selectedFilter classes",
                    message = if (classes.isEmpty()) {
                        "Classes assigned to your account will appear here."
                    } else {
                        "Try selecting another filter above."
                    },
                    icon = Icons.Outlined.School,
                )
            }
        } else {
            items(filteredClasses, key = { it.id }) { assignedClass ->
                AlgionsCard(onClick = { onViewClass(assignedClass) }) {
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
                        ClassStatusBadge(assignedClass = assignedClass)
                    }
                    Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xxs),
                    ) {
                        MetadataItem(Icons.Outlined.Schedule, assignedClass.scheduleTime)
                        MetadataItem(Icons.Outlined.MeetingRoom, assignedClass.roomNumber)
                        MetadataItem(Icons.Outlined.Groups, "${assignedClass.studentCount} students")
                    }
                    Spacer(modifier = Modifier.height(AlgionsSpacing.md))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                    ) {
                        AlgionsSecondaryButton(
                            text = "Details",
                            onClick = { onViewClass(assignedClass) },
                            modifier = Modifier.weight(1f),
                        )
                        AlgionsPrimaryButton(
                            text = if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) {
                                "Take attendance"
                            } else {
                                "Update attendance"
                            },
                            onClick = { onTakeAttendance(assignedClass) },
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceTabContent(
    attendance: AttendanceSummaryState,
    classes: List<AssignedClass>,
    refreshError: String?,
    onRetryRefresh: () -> Unit,
    onMarkAttendanceClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onClassActionClick: (AssignedClass) -> Unit,
    onClassViewClick: (AssignedClass) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
    ) {
        if (!refreshError.isNullOrBlank()) {
            item {
                AlgionsErrorBanner(
                    message = refreshError,
                    actionLabel = "Retry",
                    onAction = onRetryRefresh,
                )
            }
        }

        item {
            AttendanceSummaryCard(
                totalClasses = classes.size,
                totalStudents = classes.sumOf { it.studentCount },
                summary = attendance,
                canMarkAttendance = classes.isNotEmpty(),
                onMarkAttendance = onMarkAttendanceClick,
                onAttendanceHistory = onHistoryClick,
            )
        }

        item {
            AlgionsSectionHeader(
                title = "Class roll-call",
                modifier = Modifier.padding(top = AlgionsSpacing.xs),
            )
        }

        if (classes.isEmpty()) {
            item {
                AlgionsEmptyState(
                    title = "No classes assigned",
                    message = "Assign classes to begin recording daily attendance.",
                    icon = Icons.Outlined.HowToReg,
                )
            }
        } else {
            items(classes, key = { it.id }) { assignedClass ->
                AlgionsCard(onClick = { onClassViewClick(assignedClass) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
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
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Spacer(modifier = Modifier.height(AlgionsSpacing.xs))
                            val statusDetail = if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                                "${assignedClass.presentCount} present · ${assignedClass.absentCount} absent" +
                                    if (assignedClass.lateCount > 0) " · ${assignedClass.lateCount} late" else ""
                            } else {
                                "${assignedClass.unmarkedCount} unmarked students"
                            }
                            Text(
                                text = statusDetail,
                                color = if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                                    AlgionsColors.Success
                                } else {
                                    AlgionsColors.Warning
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                        ClassStatusBadge(assignedClass = assignedClass)
                    }
                    Spacer(modifier = Modifier.height(AlgionsSpacing.md))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                    ) {
                        AlgionsSecondaryButton(
                            text = "View roster",
                            onClick = { onClassViewClick(assignedClass) },
                            modifier = Modifier.weight(1f),
                        )
                        AlgionsPrimaryButton(
                            text = if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) {
                                "Mark roll-call"
                            } else {
                                "Edit roll-call"
                            },
                            onClick = { onClassActionClick(assignedClass) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabContent(
    profile: TeacherProfile,
    unreadCount: Long,
    pushEnabled: Boolean,
    isSigningOut: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenNotificationsInbox: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.lg),
    ) {
        AlgionsCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(AlgionsColors.Primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = profile.displayName.firstOrNull()?.uppercase() ?: "T",
                        color = AlgionsColors.OnPrimary,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                Spacer(modifier = Modifier.width(AlgionsSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.displayName.ifBlank { "Teacher" },
                        color = AlgionsColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (profile.email.isNotBlank()) {
                        Text(
                            text = profile.email,
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        text = "${profile.roleTitle} · ${profile.schoolName}",
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        AlgionsCard(contentPadding = PaddingValues(0.dp)) {
            Column(modifier = Modifier.padding(AlgionsSpacing.lg)) {
                Text(
                    text = "Notifications",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            HorizontalDivider(color = AlgionsColors.Outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clickable(onClick = onOpenNotificationsInbox)
                    .padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Notifications inbox",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadCount > 0L) {
                        AlgionsStatusTag(
                            text = "$unreadCount unread",
                            contentColor = AlgionsColors.Error,
                            backgroundColor = AlgionsColors.ErrorSoft,
                        )
                        Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = AlgionsColors.TextSecondary,
                    )
                }
            }
            HorizontalDivider(color = AlgionsColors.Outline, modifier = Modifier.padding(horizontal = AlgionsSpacing.lg))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(onClick = onOpenNotificationSettings)
                    .padding(horizontal = AlgionsSpacing.lg, vertical = AlgionsSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notification preferences",
                        color = AlgionsColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = if (pushEnabled) "Device alerts enabled" else "Device alerts off",
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = AlgionsColors.TextSecondary,
                )
            }
        }

        AlgionsSecondaryButton(
            text = if (isSigningOut) "Signing out..." else "Sign out",
            onClick = onLogoutClick,
            enabled = !isSigningOut,
            borderColor = AlgionsColors.Error.copy(alpha = 0.5f),
            contentColor = AlgionsColors.Error,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun LocalTime.formatHm(): String = "%02d:%02d".format(hour, minute)

@Composable
private fun WeeklyTimetableSection(assignedClass: AssignedClass) {
    val today = SchoolClock.todayDayOfWeek()
    val timetable = assignedClass.weeklyTimetable()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AlgionsColors.SurfaceSubtle, RoundedCornerShape(AlgionsRadius.md))
            .padding(AlgionsSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
    ) {
        DayOfWeek.entries.forEach { day ->
            val slots = timetable[day].orEmpty()
            val isToday = day == today
            val dayLabel = day.getDisplayName(TextStyle.FULL, Locale.getDefault())
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = if (isToday) "$dayLabel (Today)" else dayLabel,
                    color = if (isToday) AlgionsColors.Primary else AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                Text(
                    text = if (slots.isEmpty()) {
                        "No class"
                    } else {
                        slots.joinToString("\n") { "${it.startTime.formatHm()} - ${it.endTime.formatHm()}" }
                    },
                    color = if (slots.isEmpty()) AlgionsColors.TextMuted else AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (slots.isEmpty()) FontWeight.Normal else FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassDetailsDialog(
    assignedClass: AssignedClass,
    roster: List<StudentRosterItem>,
    onDismiss: () -> Unit,
    onMarkAttendanceClick: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AlgionsColors.Surface,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 540.dp)
            .heightIn(max = 680.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${assignedClass.className} · ${assignedClass.section}",
                        style = MaterialTheme.typography.titleMedium,
                        color = AlgionsColors.TextPrimary,
                    )
                    Text(
                        text = assignedClass.subject,
                        style = MaterialTheme.typography.bodySmall,
                        color = AlgionsColors.TextSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = AlgionsColors.TextSecondary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlgionsColors.SurfaceSubtle, RoundedCornerShape(AlgionsRadius.md))
                        .padding(AlgionsSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                ) {
                    DialogMetaBlock("Schedule", assignedClass.scheduleTime)
                    DialogMetaBlock("Room", assignedClass.roomNumber)
                    DialogMetaBlock("Students", assignedClass.studentCount.toString())
                }

                val statusMsg = if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                    "Today: ${assignedClass.presentCount} present · ${assignedClass.absentCount} absent" +
                        if (assignedClass.lateCount > 0) " · ${assignedClass.lateCount} late" else ""
                } else {
                    "Today: ${assignedClass.unmarkedCount} unmarked students"
                }
                AlgionsStatusTag(
                    text = statusMsg,
                    contentColor = if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                        AlgionsColors.Success
                    } else {
                        AlgionsColors.Warning
                    },
                    backgroundColor = if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                        AlgionsColors.SuccessSoft
                    } else {
                        AlgionsColors.WarningSoft
                    },
                )

                Text(
                    text = "Weekly timetable",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                )
                WeeklyTimetableSection(assignedClass)

                Text(
                    text = "Student roster (${roster.size})",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                )

                if (roster.isEmpty()) {
                    Text(
                        text = "No students enrolled in this class.",
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs)) {
                        roster.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = "#%02d".format(item.rollNumber),
                                        color = AlgionsColors.TextSecondary,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.width(38.dp),
                                    )
                                    Text(
                                        text = item.studentName,
                                        color = AlgionsColors.TextPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                                val (fg, bg) = when (item.status) {
                                    "Present" -> AlgionsColors.Success to AlgionsColors.SuccessSoft
                                    "Absent" -> AlgionsColors.Error to AlgionsColors.ErrorSoft
                                    "Late" -> AlgionsColors.Warning to AlgionsColors.WarningSoft
                                    else -> AlgionsColors.TextSecondary to AlgionsColors.SurfaceSubtle
                                }
                                AlgionsStatusTag(item.status, fg, bg)
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AlgionsColors.TextSecondary)
            }
        },
        confirmButton = {
            AlgionsPrimaryButton(
                text = if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) {
                    "Mark attendance"
                } else {
                    "Update attendance"
                },
                onClick = onMarkAttendanceClick,
            )
        },
    )
}

@Composable
private fun DialogMetaBlock(label: String, value: String) {
    Column {
        Text(text = label, color = AlgionsColors.TextSecondary, style = MaterialTheme.typography.labelSmall)
        Text(text = value, color = AlgionsColors.TextPrimary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun AttendanceHistoryDialog(
    history: List<AttendanceHistoryRecord>,
    historyError: String?,
    currentRate: Float,
    hasMarkedToday: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AlgionsColors.Surface,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 540.dp)
            .heightIn(max = 660.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Attendance history",
                        style = MaterialTheme.typography.titleMedium,
                        color = AlgionsColors.TextPrimary,
                    )
                    Text(
                        text = "Recent recorded sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlgionsColors.TextSecondary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = AlgionsColors.TextSecondary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlgionsColors.PrimarySoft, RoundedCornerShape(AlgionsRadius.md))
                        .padding(AlgionsSpacing.md),
                ) {
                    Text(
                        text = "Today's marked rate",
                        color = AlgionsColors.Primary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = if (hasMarkedToday) "%.1f%% present".format(currentRate) else "No roll-call recorded today",
                        color = AlgionsColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (!historyError.isNullOrBlank()) {
                    AlgionsErrorBanner(
                        message = historyError,
                        actionLabel = "Retry",
                        onAction = onRetry,
                    )
                }

                if (history.isEmpty()) {
                    Text(
                        text = "No previous attendance sessions recorded yet.",
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else {
                    history.forEach { record ->
                        AlgionsCard(contentPadding = PaddingValues(AlgionsSpacing.md)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (record.dayName.isNotBlank()) {
                                            "${record.dayName}, ${record.dateText}"
                                        } else {
                                            record.dateText
                                        },
                                        color = AlgionsColors.TextPrimary,
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "${record.presentCount} present · ${record.lateCount} late · ${record.absentCount} absent (${record.markedStudentsCount}/${record.totalStudents} marked)",
                                        color = AlgionsColors.TextSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                                Text(
                                    text = "%.1f%%".format(record.percentage),
                                    color = AlgionsColors.Success,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AlgionsPrimaryButton(text = "Close", onClick = onDismiss)
        },
    )
}

@Composable
private fun SchoolNoticeDetailDialog(
    notice: SchoolNotice,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AlgionsColors.Surface,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .widthIn(max = 540.dp)
            .heightIn(max = 660.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "School notice",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = AlgionsColors.TextSecondary,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
                ) {
                    AlgionsStatusTag(
                        text = notice.category,
                        contentColor = if (notice.isImportant) AlgionsColors.Error else AlgionsColors.Primary,
                        backgroundColor = if (notice.isImportant) AlgionsColors.ErrorSoft else AlgionsColors.PrimarySoft,
                    )
                    if (notice.isImportant) {
                        AlgionsStatusTag("Important", AlgionsColors.Error, AlgionsColors.ErrorSoft)
                    }
                }
                Text(
                    text = notice.title,
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "${notice.dateText} · ${notice.sourceLabel}",
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(AlgionsSpacing.xxs))
                Text(
                    text = notice.fullMessage.ifBlank { notice.summary },
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            AlgionsPrimaryButton(text = "Close", onClick = onDismiss)
        },
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun TeacherDashboardPreview() {
    AlgionsSchoolManagementTheme {
        TeacherDashboardScreen(
            repository = SyntheticDemoDashboardRepository(),
        )
    }
}
