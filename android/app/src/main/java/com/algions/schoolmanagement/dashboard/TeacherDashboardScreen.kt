package com.algions.schoolmanagement.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.MeetingRoom
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.algions.schoolmanagement.dashboard.data.SyntheticDemoDashboardRepository
import com.algions.schoolmanagement.dashboard.data.TeacherDashboardRepository
import com.algions.schoolmanagement.notifications.NotificationCenterScreen
import com.algions.schoolmanagement.notifications.NotificationCenterStateHolder
import com.algions.schoolmanagement.notifications.NotificationPreferencesScreen
import com.algions.schoolmanagement.notifications.SyntheticDemoNotificationRepository
import com.algions.schoolmanagement.ui.theme.AlgionsSchoolManagementTheme
import kotlinx.coroutines.launch

// Algions Design System Palette
// Indigo/violet brand palette (names kept for compatibility across screens).
private val AlgionsNavy = Color(0xFF2D1B69)
private val AlgionsNavyDark = Color(0xFF1E1147)
private val AlgionsNavyLight = Color(0xFF7C5CFC)
private val AlgionsPastelBlue = Color(0xFFEFEAFB)
private val AlgionsPastelBlueLight = Color(0xFFF6F3FD)
private val AlgionsSlate = Color(0xFF6B6480)
private val AlgionsTextPrimary = Color(0xFF241B4D)
private val AlgionsBorder = Color(0xFFE6E1F5)
private val AlgionsCardBackground = Color(0xFFFFFFFF)
private val AlgionsScreenBackground = Color(0xFFF8F6FD)

private val AlgionsPinkAccent = Color(0xFFE24A74)
private val AlgionsPinkSoft = Color(0xFFFDEAF0)
private val AlgionsGreenAccent = Color(0xFF1C8254)
private val AlgionsGreenSoft = Color(0xFFE8F6EE)
private val AlgionsAmberAccent = Color(0xFFD97706)
private val AlgionsAmberSoft = Color(0xFFFEF3C7)

/**
 * Main Teacher Dashboard Screen.
 * Accepts a [TeacherDashboardRepository] interface to cleanly separate synthetic
 * demo data from real production backend services.
 */
@Composable
fun TeacherDashboardScreen(
    repository: TeacherDashboardRepository = remember { SyntheticDemoDashboardRepository() },
    notificationStateHolder: NotificationCenterStateHolder? = null,
    hasNotificationPermission: Boolean = true,
    isFcmClientConfigured: Boolean = false,
    pendingDeepLinkOpenNotifications: Boolean = false,
    pendingDeepLinkNotificationId: String? = null,
    onDeepLinkConsumed: () -> Unit = {},
    onRequestPermissionOrSettings: () -> Unit = {},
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
            onAuthExpired = onLogoutClick,
        )
    }
    val notificationState = activeNotificationHolder.state

    // Interactive Dialog States (persisted across configuration changes)
    var selectedClassForDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedNoticeForDetailsId by rememberSaveable { mutableStateOf<String?>(null) }
    var showMarkAttendanceFlow by rememberSaveable { mutableStateOf(false) }
    var markAttendanceInitialClassId by rememberSaveable { mutableStateOf<String?>(null) }
    var isAttendanceHistoryDialogOpen by rememberSaveable { mutableStateOf(false) }
    var showNotificationCenter by rememberSaveable { mutableStateOf(false) }
    var showNotificationSettings by rememberSaveable { mutableStateOf(false) }

    val selectedClassForDetails = selectedClassForDetailsId?.let { id ->
        state.classes.find { it.id == id }
    }
    val selectedNoticeForDetails = selectedNoticeForDetailsId?.let { id ->
        state.notices.find { it.id == id }
    }
    val markAttendanceInitialClass = markAttendanceInitialClassId?.let { id ->
        state.classes.find { it.id == id }
    }

    var isRefreshing by remember { mutableStateOf(true) }
    var refreshError by remember { mutableStateOf<String?>(null) }

    suspend fun refreshDashboard() {
        isRefreshing = true
        when (val result = repository.refresh()) {
            is com.algions.schoolmanagement.network.NetworkResult.Success -> refreshError = null
            is com.algions.schoolmanagement.network.NetworkResult.Error -> {
                if (result.isAuthExpired) {
                    isRefreshing = false
                    onLogoutClick()
                    return
                }
                refreshError = result.message
            }
        }
        activeNotificationHolder.refreshUnreadCount()
        isRefreshing = false
    }

    LaunchedEffect(Unit) {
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

    LaunchedEffect(refreshError) {
        val message = refreshError ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(message = message, actionLabel = "Retry")
        if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
            refreshDashboard()
        }
    }

    fun openMarkAttendance(initialClass: AssignedClass?) {
        markAttendanceInitialClassId = initialClass?.id
        showMarkAttendanceFlow = true
    }

    if (showMarkAttendanceFlow) {
        com.algions.schoolmanagement.dashboard.attendance.MarkAttendanceFlowScreen(
            assignedClasses = state.classes,
            initialClass = markAttendanceInitialClass,
            repository = repository,
            onAuthExpired = onLogoutClick,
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
        containerColor = AlgionsScreenBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
            if (isRefreshing && state.classes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = AlgionsNavy)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                ) {
                    when (selectedTab) {
                        DashboardTab.HOME -> {
                            DashboardHomeContent(
                                state = state,
                                unreadNotificationCount = notificationState.unreadCount,
                                onViewClass = { assignedClass ->
                                    selectedClassForDetailsId = assignedClass.id
                                },
                                onMarkAttendance = {
                                    openMarkAttendance(null)
                                },
                                onAttendanceHistory = {
                                    isAttendanceHistoryDialogOpen = true
                                },
                                onNoticeClick = { notice ->
                                    selectedNoticeForDetailsId = notice.id
                                },
                                onRetryNotices = {
                                    coroutineScope.launch {
                                        val res = repository.refreshNotices()
                                        if (res is com.algions.schoolmanagement.network.NetworkResult.Error && res.isAuthExpired) {
                                            onLogoutClick()
                                        }
                                    }
                                },
                                onNotificationClick = {
                                    showNotificationCenter = true
                                },
                            )
                        }

                        DashboardTab.CLASSES -> {
                            ClassesTabContent(
                                classes = state.classes,
                                onViewClass = { assignedClass ->
                                    selectedClassForDetailsId = assignedClass.id
                                },
                            )
                        }

                        DashboardTab.ATTENDANCE -> {
                            AttendanceTabContent(
                                attendance = state.attendance,
                                classes = state.classes,
                                onMarkAttendanceClick = {
                                    openMarkAttendance(null)
                                },
                                onHistoryClick = {
                                    isAttendanceHistoryDialogOpen = true
                                },
                                onClassClick = { assignedClass ->
                                    selectedClassForDetailsId = assignedClass.id
                                },
                            )
                        }

                        DashboardTab.PROFILE -> {
                            ProfileTabContent(
                                profile = state.profile,
                                pushEnabled = notificationState.preferences.pushEnabled && hasNotificationPermission,
                                onOpenNotificationSettings = { showNotificationSettings = true },
                                onOpenNotificationsInbox = { showNotificationCenter = true },
                                onLogoutClick = onLogoutClick,
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal 1: Functional View Class Details Dialog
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

    // Modal 2: Functional Attendance History Dialog
    if (isAttendanceHistoryDialogOpen) {
        AttendanceHistoryDialog(
            history = state.history,
            currentRate = state.attendance.markedAttendancePercentage,
            onDismiss = { isAttendanceHistoryDialogOpen = false },
        )
    }

    // Modal 3: School Notice Detail Dialog
    selectedNoticeForDetails?.let { notice ->
        SchoolNoticeDetailDialog(
            notice = notice,
            onDismiss = { selectedNoticeForDetailsId = null },
        )
    }
}

/**
 * 1. Home Tab:
 * Displays Header, Today's Overview, Attendance summary card, My Classes cards, School Notices.
 */
@Composable
private fun DashboardHomeContent(
    state: DashboardUiState,
    unreadNotificationCount: Long,
    onViewClass: (AssignedClass) -> Unit,
    onMarkAttendance: () -> Unit,
    onAttendanceHistory: () -> Unit,
    onNoticeClick: (SchoolNotice) -> Unit,
    onRetryNotices: () -> Unit,
    onNotificationClick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Section 1: Header
        item {
            DashboardHeaderSection(
                profile = state.profile,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onNotificationClick,
            )
        }

        // Section 2: Today's Overview (Accurately calculated from marked students)
        item {
            TodayOverviewSection(
                overview = state.overview,
                attendance = state.attendance,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }

        // Section 3: Attendance Summary with 35 Unmarked Students highlighted
        item {
            AttendanceSection(
                summary = state.attendance,
                onMarkAttendance = onMarkAttendance,
                onAttendanceHistory = onAttendanceHistory,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }

        // Section 4: My Classes with scrollable cards
        item {
            MyClassesHeader(
                totalClasses = state.classes.size,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            )
        }

        items(state.classes, key = { it.id }) { assignedClass ->
            ClassCardItem(
                assignedClass = assignedClass,
                onViewClass = { onViewClass(assignedClass) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
        }

        // Section 5: School Notices
        item {
            SchoolNoticesSection(
                notices = state.notices,
                onNoticeClick = onNoticeClick,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                errorMessage = state.noticesErrorMessage,
                onRetry = onRetryNotices,
            )
        }
    }
}

/**
 * 2. Header Section
 */
@Composable
fun DashboardHeaderSection(
    profile: TeacherProfile,
    modifier: Modifier = Modifier,
    unreadNotificationCount: Long = 0L,
    onNotificationClick: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(AlgionsPastelBlue, AlgionsPastelBlueLight),
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Algions Brand Badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .background(
                            color = Color.White.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(20.dp),
                        )
                        .border(1.dp, AlgionsBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = AlgionsNavy,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "ALGIONS",
                        color = AlgionsNavy,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = "  •  TEACHER PORTAL",
                        color = AlgionsSlate,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Profile Avatar & Notification Bell
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onNotificationClick,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color.White, CircleShape)
                            .border(1.dp, AlgionsBorder, CircleShape),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0L) {
                                    Badge(
                                        containerColor = AlgionsPinkAccent,
                                        contentColor = Color.White,
                                    ) {
                                        Text(
                                            text = if (unreadNotificationCount > 99L) "99+" else unreadNotificationCount.toString(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = AlgionsNavy,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .shadow(2.dp, CircleShape)
                            .background(AlgionsNavy, CircleShape)
                            .border(2.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = profile.displayName.firstOrNull()?.uppercase() ?: "T",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            val hour = java.time.LocalTime.now().hour
            val greeting = when {
                hour < 12 -> "Good morning"
                hour < 17 -> "Good afternoon"
                else -> "Good evening"
            }
            val displayName = profile.displayName.ifBlank { "Teacher" }

            Text(
                text = "$greeting, $displayName!",
                color = AlgionsNavyDark,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${profile.department}  •  ${profile.schoolName}",
                color = AlgionsSlate,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/**
 * 3. Today's Overview Section:
 * Accurate attendance percentage calculated strictly from marked students.
 */
@Composable
fun TodayOverviewSection(
    overview: TeacherOverviewState,
    attendance: AttendanceSummaryState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Today's Overview",
                color = AlgionsNavy,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )

            if (attendance.unmarkedCount > 0) {
                Box(
                    modifier = Modifier
                        .background(AlgionsAmberSoft, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${attendance.unmarkedCount} Unmarked",
                        color = AlgionsAmberAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Total Assigned Classes
            OverviewMetricCard(
                title = "Classes",
                value = overview.totalAssignedClasses.toString(),
                subtitle = "Assigned",
                icon = Icons.Outlined.School,
                accentColor = AlgionsNavyLight,
                backgroundColor = AlgionsPastelBlue,
                modifier = Modifier.weight(1f),
            )

            // 2. Total Students
            OverviewMetricCard(
                title = "Students",
                value = overview.totalStudents.toString(),
                subtitle = "Enrolled",
                icon = Icons.Outlined.Groups,
                accentColor = AlgionsPinkAccent,
                backgroundColor = AlgionsPinkSoft,
                modifier = Modifier.weight(1f),
            )

            // 3. Attendance Percentage: Strictly calculated from marked students (101/107 = 94.4%)
            val rateText = if (attendance.totalMarkedStudents > 0) {
                "%.1f%%".format(attendance.markedAttendancePercentage)
            } else {
                "0.0%"
            }
            OverviewMetricCard(
                title = "Attendance",
                value = rateText,
                subtitle = "Marked (${attendance.presentCount}/${attendance.totalMarkedStudents})",
                icon = Icons.Outlined.CheckCircle,
                accentColor = AlgionsGreenAccent,
                backgroundColor = AlgionsGreenSoft,
                modifier = Modifier.weight(1.2f),
            )
        }
    }
}

@Composable
private fun OverviewMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.shadow(
            elevation = 2.dp,
            shape = RoundedCornerShape(16.dp),
            ambientColor = AlgionsNavy.copy(alpha = 0.05f),
            spotColor = AlgionsNavy.copy(alpha = 0.1f),
        ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AlgionsCardBackground),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(backgroundColor, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = value,
                color = AlgionsNavy,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = "$title ($subtitle)",
                color = AlgionsSlate,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 4. Attendance Section:
 * Accurately shows 101 Present, 6 Absent, 35 Unmarked, and accurate percentage based on marked students.
 */
@Composable
fun AttendanceSection(
    summary: AttendanceSummaryState,
    onMarkAttendance: () -> Unit,
    onAttendanceHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 3.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = AlgionsNavy.copy(alpha = 0.05f),
                spotColor = AlgionsNavy.copy(alpha = 0.12f),
            ),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AlgionsCardBackground),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(AlgionsPastelBlue, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HowToReg,
                            contentDescription = null,
                            tint = AlgionsNavy,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Daily Attendance",
                            color = AlgionsNavy,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Today's summary: ${summary.lastUpdatedTime}",
                            color = AlgionsSlate,
                            fontSize = 11.5.sp,
                        )
                    }
                }

                Text(
                    text = "${summary.classesMarkedToday}/${summary.totalClassesToday} Classes Marked",
                    color = if (summary.isAllMarked) AlgionsGreenAccent else AlgionsPinkAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Progress Bar: Marked Classes / Total Classes
            val progressFraction = summary.classesMarkedToday.toFloat() / summary.totalClassesToday.coerceAtLeast(1)
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = AlgionsNavy,
                trackColor = AlgionsPastelBlue,
                strokeCap = StrokeCap.Round,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Detailed Attendance Breakdown: 101 Present, 6 Absent, 35 Unmarked
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AlgionsScreenBackground, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 1. Present
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AlgionsGreenAccent, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${summary.presentCount} Present",
                        color = AlgionsTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // 2. Absent
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AlgionsPinkAccent, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${summary.absentCount} Absent",
                        color = AlgionsTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // 3. 35 Unmarked Students (Explicitly shown)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(AlgionsAmberAccent, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${summary.unmarkedCount} Unmarked",
                        color = AlgionsAmberAccent,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Accurate Rate Description
            Text(
                text = "Attendance rate: %.1f%% based on %d marked students (%d pending roll-call)".format(
                    summary.markedAttendancePercentage,
                    summary.totalMarkedStudents,
                    summary.unmarkedCount,
                ),
                color = AlgionsSlate,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onMarkAttendance,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlgionsNavy,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HowToReg,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Mark Attendance",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = onAttendanceHistory,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AlgionsBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AlgionsNavy,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "History",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/**
 * 5. My Classes Section:
 * Header and Class card item displaying class name, section, student count, and functional View Class action.
 */
@Composable
fun MyClassesHeader(
    totalClasses: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "My Classes",
                color = AlgionsNavy,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .background(AlgionsPastelBlue, RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "$totalClasses Active",
                    color = AlgionsNavy,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Text(
            text = "Academic Schedule",
            color = AlgionsSlate,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun ClassStatusBadge(assignedClass: AssignedClass) {
    if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
        StatusPill(text = "Marked", background = AlgionsGreenSoft, color = AlgionsGreenAccent)
        return
    }

    when (assignedClass.computeTimeStatus()) {
        com.algions.schoolmanagement.dashboard.ClassTimeStatus.ONGOING ->
            StatusPill(text = "Ongoing", background = AlgionsPastelBlue, color = AlgionsNavyLight)
        com.algions.schoolmanagement.dashboard.ClassTimeStatus.UPCOMING ->
            StatusPill(text = "Upcoming", background = AlgionsPastelBlueLight, color = AlgionsSlate)
        com.algions.schoolmanagement.dashboard.ClassTimeStatus.MISSED ->
            StatusPill(text = "Missed", background = AlgionsPinkSoft, color = AlgionsPinkAccent)
        com.algions.schoolmanagement.dashboard.ClassTimeStatus.NONE ->
            StatusPill(text = "Pending", background = AlgionsAmberSoft, color = AlgionsAmberAccent)
    }
}

@Composable
private fun StatusPill(text: String, background: Color, color: Color) {
    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ClassCardItem(
    assignedClass: AssignedClass,
    onViewClass: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onViewClass)
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = AlgionsNavy.copy(alpha = 0.04f),
                spotColor = AlgionsNavy.copy(alpha = 0.08f),
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = AlgionsCardBackground),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = assignedClass.className,
                            color = AlgionsNavy,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .background(AlgionsPastelBlue, RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = assignedClass.section,
                                color = AlgionsNavy,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        // Status badge: Marked, or a time-aware Ongoing/Upcoming/Missed/Pending
                        Spacer(modifier = Modifier.width(6.dp))
                        ClassStatusBadge(assignedClass = assignedClass)
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = assignedClass.subject,
                        color = AlgionsSlate,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                // Student count pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(AlgionsScreenBackground, RoundedCornerShape(10.dp))
                        .border(1.dp, AlgionsBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = null,
                        tint = AlgionsNavyLight,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = assignedClass.studentCount.toString(),
                        color = AlgionsTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            HorizontalDivider(color = AlgionsBorder, thickness = 0.8.dp)

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = AlgionsSlate,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = assignedClass.scheduleTime,
                        color = AlgionsSlate,
                        fontSize = 11.5.sp,
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Icon(
                        imageVector = Icons.Outlined.MeetingRoom,
                        contentDescription = null,
                        tint = AlgionsSlate,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = assignedClass.roomNumber,
                        color = AlgionsSlate,
                        fontSize = 11.5.sp,
                    )
                }

                // Functional View Class Action Button
                Button(
                    onClick = onViewClass,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AlgionsPastelBlue,
                        contentColor = AlgionsNavy,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(
                        text = "View Class",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

/**
 * 6. School Notices Section
 */
@Composable
fun SchoolNoticesSection(
    notices: List<SchoolNotice>,
    onNoticeClick: (SchoolNotice) -> Unit,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    onRetry: () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "School Notices",
                    color = AlgionsNavy,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Campaign,
                    contentDescription = null,
                    tint = AlgionsPinkAccent,
                    modifier = Modifier.size(18.dp),
                )
            }

            Text(
                text = "Recent Updates",
                color = AlgionsSlate,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 2.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = AlgionsNavy.copy(alpha = 0.04f),
                    spotColor = AlgionsNavy.copy(alpha = 0.08f),
                ),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = AlgionsCardBackground),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
            ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    errorMessage != null && notices.isEmpty() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = errorMessage,
                                color = AlgionsPinkAccent,
                                fontSize = 12.5.sp,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetry) {
                                Text(
                                    text = "Retry",
                                    color = AlgionsNavy,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    notices.isEmpty() -> {
                        Text(
                            text = "No active school notices yet.",
                            color = AlgionsSlate,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(16.dp),
                        )
                    }

                    else -> {
                        notices.forEachIndexed { index, notice ->
                            NoticeItemRow(
                                notice = notice,
                                onClick = { onNoticeClick(notice) },
                            )
                            if (index < notices.lastIndex) {
                                HorizontalDivider(
                                    color = AlgionsBorder,
                                    thickness = 0.8.dp,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeItemRow(
    notice: SchoolNotice,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(
                            if (notice.isImportant) AlgionsPinkSoft else AlgionsPastelBlue,
                            RoundedCornerShape(6.dp),
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = notice.category,
                        color = if (notice.isImportant) AlgionsPinkAccent else AlgionsNavy,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = notice.dateText,
                    color = AlgionsSlate,
                    fontSize = 11.5.sp,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = notice.title,
                color = AlgionsNavy,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = notice.summary,
                color = AlgionsSlate,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = AlgionsSlate.copy(alpha = 0.7f),
            modifier = Modifier
                .padding(top = 18.dp)
                .size(18.dp),
        )
    }
}

/**
 * 7. Bottom Navigation Bar (Functional)
 */
@Composable
fun DashboardBottomNavigation(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                ambientColor = AlgionsNavy.copy(alpha = 0.08f),
                spotColor = AlgionsNavy.copy(alpha = 0.16f),
            )
            .navigationBarsPadding(),
        containerColor = Color.White,
        tonalElevation = 6.dp,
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
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        text = tab.title,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AlgionsNavy,
                    selectedTextColor = AlgionsNavy,
                    unselectedIconColor = AlgionsSlate,
                    unselectedTextColor = AlgionsSlate,
                    indicatorColor = AlgionsPastelBlue,
                ),
            )
        }
    }
}

/**
 * Functional Content for Tab: CLASSES
 */
@Composable
private fun ClassesTabContent(
    classes: List<AssignedClass>,
    onViewClass: (AssignedClass) -> Unit,
) {
    var selectedFilter by remember { mutableStateOf("All") }

    val filteredClasses = remember(classes, selectedFilter) {
        when (selectedFilter) {
            "Marked" -> classes.filter { it.attendanceStatus == ClassAttendanceStatus.MARKED }
            "Pending" -> classes.filter { it.attendanceStatus == ClassAttendanceStatus.PENDING }
            else -> classes
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
    ) {
        item {
            Text(
                text = "My Assigned Classes",
                color = AlgionsNavy,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Manage schedules, student rosters, and roll-calls",
                color = AlgionsSlate,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Marked", "Pending").forEach { filter ->
                    val isSelected = selectedFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedFilter = filter },
                        label = {
                            val count = when (filter) {
                                "Marked" -> classes.count { it.attendanceStatus == ClassAttendanceStatus.MARKED }
                                "Pending" -> classes.count { it.attendanceStatus == ClassAttendanceStatus.PENDING }
                                else -> classes.size
                            }
                            Text(text = "$filter ($count)")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AlgionsNavy,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = AlgionsNavy,
                        ),
                        border = BorderStroke(1.dp, if (isSelected) AlgionsNavy else AlgionsBorder),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        items(filteredClasses, key = { it.id }) { assignedClass ->
            ClassCardItem(
                assignedClass = assignedClass,
                onViewClass = { onViewClass(assignedClass) },
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
    }
}

/**
 * Functional Content for Tab: ATTENDANCE HUB
 */
@Composable
private fun AttendanceTabContent(
    attendance: AttendanceSummaryState,
    classes: List<AssignedClass>,
    onMarkAttendanceClick: () -> Unit,
    onHistoryClick: () -> Unit,
    onClassClick: (AssignedClass) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
    ) {
        item {
            Text(
                text = "Attendance Management",
                color = AlgionsNavy,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Daily attendance overview & student roll-call records",
                color = AlgionsSlate,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Attendance Section Card
            AttendanceSection(
                summary = attendance,
                onMarkAttendance = onMarkAttendanceClick,
                onAttendanceHistory = onHistoryClick,
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Class Roll-Call Status",
                color = AlgionsNavy,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(10.dp))
        }

        items(classes, key = { it.id }) { assignedClass ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clickable { onClassClick(assignedClass) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = CardDefaults.outlinedCardBorder().copy(
                    brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${assignedClass.className} • ${assignedClass.section}",
                            color = AlgionsNavy,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${assignedClass.subject}  •  ${assignedClass.studentCount} Students",
                            color = AlgionsSlate,
                            fontSize = 12.sp,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                            Text(
                                text = "Marked: ${assignedClass.presentCount} Present, ${assignedClass.absentCount} Absent" +
                                    if (assignedClass.lateCount > 0) ", ${assignedClass.lateCount} Late" else "",
                                color = AlgionsGreenAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Text(
                                text = "Pending Roll-Call: ${assignedClass.unmarkedCount} Unmarked Students",
                                color = AlgionsAmberAccent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) {
                        Button(
                            onClick = onMarkAttendanceClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AlgionsNavy,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(text = "Mark Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onClassClick(assignedClass) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AlgionsBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Text(text = "View", color = AlgionsNavy, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Functional Content for Tab: PROFILE
 */
@Composable
private fun ProfileTabContent(
    profile: TeacherProfile,
    pushEnabled: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenNotificationsInbox: () -> Unit,
    onLogoutClick: () -> Unit,
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Avatar
        Box(
            modifier = Modifier
                .size(80.dp)
                .shadow(4.dp, CircleShape)
                .background(AlgionsNavy, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = profile.displayName.firstOrNull()?.uppercase() ?: "T",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = profile.displayName,
            color = AlgionsNavy,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )

        Text(
            text = profile.roleTitle,
            color = AlgionsSlate,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Faculty Information Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "FACULTY DETAILS",
                    color = AlgionsSlate,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                ProfileInfoRow(label = "Employee ID", value = profile.id)
                HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(label = "Email Address", value = profile.email)
                HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(label = "Department", value = profile.department)
                HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(label = "Institution", value = profile.schoolName)
                HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 10.dp))
                ProfileInfoRow(label = "Active Session", value = profile.academicTerm)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Academic Settings Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "NOTIFICATIONS & PREFERENCES",
                    color = AlgionsSlate,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotificationsInbox)
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Notifications Inbox",
                        color = AlgionsNavy,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = AlgionsSlate,
                        modifier = Modifier.size(18.dp),
                    )
                }

                HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotificationSettings)
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Push & Alert Settings",
                            color = AlgionsNavy,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (pushEnabled) "Device push alerts enabled" else "Device push alerts off",
                            color = AlgionsSlate,
                            fontSize = 11.5.sp,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = AlgionsSlate,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Sign Out Button
        OutlinedButton(
            onClick = onLogoutClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AlgionsPinkAccent.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AlgionsPinkAccent),
        ) {
            Text(
                text = "Sign Out from Teacher Portal",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun ProfileInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, color = AlgionsSlate, fontSize = 12.5.sp)
        Text(
            text = value,
            color = AlgionsNavy,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun java.time.LocalTime.formatHm(): String =
    "%02d:%02d".format(hour, minute)

@Composable
private fun WeeklyTimetableSection(assignedClass: AssignedClass) {
    val today = java.time.DayOfWeek.from(java.time.LocalDate.now())
    val timetable = assignedClass.weeklyTimetable()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AlgionsScreenBackground, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        java.time.DayOfWeek.entries.forEach { day ->
            val slots = timetable[day].orEmpty()
            val isToday = day == today
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = day.name.lowercase().replaceFirstChar { it.uppercase() },
                    color = if (isToday) AlgionsNavy else AlgionsSlate,
                    fontSize = 12.sp,
                    fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.SemiBold,
                )
                Text(
                    text = if (slots.isEmpty()) {
                        "No class"
                    } else {
                        slots.joinToString(" • ") { "${it.startTime.formatHm()} - ${it.endTime.formatHm()}" }
                    },
                    color = if (slots.isEmpty()) AlgionsSlate.copy(alpha = 0.6f) else AlgionsTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (slots.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * ============================================================================
 * INTERACTIVE DIALOG 1: Class Details Dialog
 * ============================================================================
 */
@Composable
private fun ClassDetailsDialog(
    assignedClass: AssignedClass,
    roster: List<StudentRosterItem>,
    onDismiss: () -> Unit,
    onMarkAttendanceClick: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 520.dp)
            .heightIn(max = 680.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${assignedClass.className} • ${assignedClass.section}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AlgionsNavy,
                    )
                    Text(
                        text = assignedClass.subject,
                        fontSize = 13.sp,
                        color = AlgionsSlate,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Outlined.Close, contentDescription = "Close", tint = AlgionsSlate)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                // Class Metadata Summary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlgionsPastelBlueLight, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(text = "Schedule", color = AlgionsSlate, fontSize = 11.sp)
                        Text(text = assignedClass.scheduleTime, color = AlgionsNavy, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(text = "Room", color = AlgionsSlate, fontSize = 11.sp)
                        Text(text = assignedClass.roomNumber, color = AlgionsNavy, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text(text = "Roster", color = AlgionsSlate, fontSize = 11.sp)
                        Text(text = "${assignedClass.studentCount} Students", color = AlgionsNavy, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Status Banner
                if (assignedClass.attendanceStatus == ClassAttendanceStatus.MARKED) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AlgionsGreenSoft, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "Today's Roll-Call: ${assignedClass.presentCount} Present  •  ${assignedClass.absentCount} Absent" +
                                if (assignedClass.lateCount > 0) "  •  ${assignedClass.lateCount} Late" else "",
                            color = AlgionsGreenAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AlgionsAmberSoft, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "Today's Roll-Call: Pending (${assignedClass.unmarkedCount} Unmarked)",
                            color = AlgionsAmberAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "WEEKLY TIMETABLE",
                    color = AlgionsSlate,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )

                Spacer(modifier = Modifier.height(8.dp))

                WeeklyTimetableSection(assignedClass)

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "STUDENT ROSTER PREVIEW (${roster.size} Enrolled)",
                    color = AlgionsSlate,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Scrollable roster preview
                roster.take(15).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#%02d".format(item.rollNumber),
                                color = AlgionsSlate,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(36.dp),
                            )
                            Text(
                                text = item.studentName,
                                color = AlgionsTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        val badgeBg = when (item.status) {
                            "Present" -> AlgionsGreenSoft
                            "Absent" -> AlgionsPinkSoft
                            "Late" -> AlgionsAmberSoft
                            else -> AlgionsPastelBlue
                        }
                        val badgeColor = when (item.status) {
                            "Present" -> AlgionsGreenAccent
                            "Absent" -> AlgionsPinkAccent
                            "Late" -> AlgionsAmberAccent
                            else -> AlgionsSlate
                        }

                        Box(
                            modifier = Modifier
                                .background(badgeBg, RoundedCornerShape(6.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = item.status,
                                color = badgeColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (roster.size > 15) {
                    Text(
                        text = "+ ${roster.size - 15} more students enrolled",
                        color = AlgionsSlate,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            if (assignedClass.attendanceStatus == ClassAttendanceStatus.PENDING) {
                Button(
                    onClick = onMarkAttendanceClick,
                    colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(text = "Mark Roll-Call Now", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(text = "Done", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AlgionsBorder),
            ) {
                Text(text = "Close", color = AlgionsNavy, fontSize = 12.5.sp)
            }
        },
    )
}

/**
 * ============================================================================
 * INTERACTIVE DIALOG 3: Attendance History Dialog
 * ============================================================================
 */
@Composable
private fun AttendanceHistoryDialog(
    history: List<AttendanceHistoryRecord>,
    currentRate: Float,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Attendance History",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = AlgionsNavy,
                    )
                    Text(
                        text = "Current week attendance logs",
                        fontSize = 12.sp,
                        color = AlgionsSlate,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Outlined.Close, contentDescription = "Close", tint = AlgionsSlate)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                // Average summary box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlgionsPastelBlue, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(text = "Today's Marked Rate", color = AlgionsSlate, fontSize = 11.sp)
                            Text(
                                text = "%.1f%% Attendance".format(currentRate),
                                color = AlgionsNavy,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = AlgionsGreenAccent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "PREVIOUS SESSIONS",
                    color = AlgionsSlate,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (history.isEmpty()) {
                    Text(
                        text = "No previous attendance sessions recorded yet.",
                        color = AlgionsSlate,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                history.forEach { record ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = CardDefaults.outlinedCardBorder().copy(
                            brush = Brush.linearGradient(listOf(AlgionsBorder, AlgionsBorder)),
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${record.dayName} (${record.dateText})",
                                    color = AlgionsNavy,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${record.presentCount} of ${record.totalStudents} Students Present",
                                    color = AlgionsSlate,
                                    fontSize = 11.5.sp,
                                )
                            }

                            Text(
                                text = "%.1f%%".format(record.percentage),
                                color = AlgionsGreenAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(text = "Close", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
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
        containerColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "School Notice",
                    color = AlgionsNavy,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close",
                        tint = AlgionsSlate,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (notice.isImportant) AlgionsPinkSoft else AlgionsPastelBlue,
                                RoundedCornerShape(6.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = notice.category,
                            color = if (notice.isImportant) AlgionsPinkAccent else AlgionsNavy,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (notice.isImportant) {
                        Box(
                            modifier = Modifier
                                .background(AlgionsPinkSoft, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "Important",
                                color = AlgionsPinkAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = notice.title,
                    color = AlgionsNavyDark,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${notice.dateText} • ${notice.sourceLabel}",
                    color = AlgionsSlate,
                    fontSize = 12.sp,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = notice.fullMessage.ifBlank { notice.summary },
                    color = AlgionsTextPrimary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(text = "Close", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun TeacherDashboardPreview() {
    AlgionsSchoolManagementTheme {
        TeacherDashboardScreen()
    }
}
