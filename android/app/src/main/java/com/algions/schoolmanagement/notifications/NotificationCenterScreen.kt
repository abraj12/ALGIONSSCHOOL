package com.algions.schoolmanagement.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AlgionsNavy = Color(0xFF2D1B69)
private val AlgionsNavyDark = Color(0xFF1E1147)
private val AlgionsPastelBlue = Color(0xFFEFEAFB)
private val AlgionsPastelBlueLight = Color(0xFFF6F3FD)
private val AlgionsSlate = Color(0xFF6B6480)
private val AlgionsBorder = Color(0xFFE6E1F5)
private val AlgionsScreenBackground = Color(0xFFF8F6FD)
private val AlgionsPinkAccent = Color(0xFFE24A74)
private val AlgionsPinkSoft = Color(0xFFFDEAF0)
private val AlgionsAmberAccent = Color(0xFFD97706)
private val AlgionsAmberSoft = Color(0xFFFEF3C7)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    stateHolder: NotificationCenterStateHolder,
    hasNotificationPermission: Boolean,
    isFcmClientConfigured: Boolean,
    onOpenSettings: () -> Unit,
    onRequestPermissionOrSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = stateHolder.state
    var showAnnouncementDialog by rememberSaveable { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        stateHolder.loadCapabilitiesAndPreferences()
        stateHolder.loadInbox(showLoading = state.items.isEmpty())
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = AlgionsScreenBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AlgionsPastelBlueLight),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = AlgionsNavy,
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Notifications",
                            color = AlgionsNavyDark,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (state.unreadCount > 0L) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(AlgionsPinkAccent, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "${state.unreadCount} unread",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { stateHolder.loadInbox(showLoading = true) }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh notifications",
                            tint = AlgionsNavy,
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Notification settings",
                            tint = AlgionsNavy,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!isFcmClientConfigured) {
                    item {
                        StatusNoticeBanner(
                            text = "Push setup required — Firebase config is not present in this build. In-app inbox remains active.",
                            actionLabel = null,
                            onAction = {},
                        )
                    }
                } else if (!hasNotificationPermission) {
                    item {
                        StatusNoticeBanner(
                            text = "Push notifications are off on this device. You can still read all inbox alerts here.",
                            actionLabel = "Enable",
                            onAction = onRequestPermissionOrSettings,
                        )
                    }
                }

                if (state.capabilities.showcaseMode) {
                    item {
                        ShowcaseNotificationControlsCard(
                            capabilities = state.capabilities,
                            hasNotificationPermission = hasNotificationPermission,
                            isFcmClientConfigured = isFcmClientConfigured,
                            isBusy = state.isSendingShowcaseAction,
                            feedbackMessage = state.showcaseFeedbackMessage,
                            onSendTestPush = { stateHolder.sendTestPush() },
                            onSendDemoReminder = { stateHolder.sendDemoReminder() },
                            onCreateDemoAnnouncement = {
                                stateHolder.clearShowcaseFeedback()
                                showAnnouncementDialog = true
                            },
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NotificationFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = state.selectedFilter == filter,
                                    onClick = { stateHolder.selectFilter(filter) },
                                    label = {
                                        Text(
                                            text = filter.label,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AlgionsNavy,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        }

                        if (state.unreadCount > 0L) {
                            TextButton(
                                enabled = !state.isMarkingAllRead,
                                onClick = { stateHolder.markAllAsRead() },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DoneAll,
                                    contentDescription = null,
                                    tint = AlgionsNavy,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Mark all as read",
                                    color = AlgionsNavy,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                when {
                    state.isLoading && state.items.isEmpty() -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(color = AlgionsNavy)
                            }
                        }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, AlgionsBorder),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = state.errorMessage,
                                        color = AlgionsPinkAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = { stateHolder.loadInbox(showLoading = true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text("Retry", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    state.items.isEmpty() -> {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, AlgionsBorder),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(AlgionsPastelBlue, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.NotificationsNone,
                                            contentDescription = null,
                                            tint = AlgionsNavy,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "You're all caught up",
                                        color = AlgionsNavyDark,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (state.selectedFilter == NotificationFilter.UNREAD) {
                                            "No unread notifications right now."
                                        } else {
                                            "New attendance alerts, announcements, and reminders will appear here."
                                        },
                                        color = AlgionsSlate,
                                        fontSize = 12.5.sp,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(state.items, key = { it.id }) { item ->
                            NotificationInboxCard(
                                item = item,
                                onClick = { stateHolder.openNotification(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.selectedNotification != null || state.isLoadingDetail || state.detailErrorMessage != null) {
        NotificationDetailDialog(
            notification = state.selectedNotification,
            isLoading = state.isLoadingDetail,
            errorMessage = state.detailErrorMessage,
            onDismiss = { stateHolder.dismissNotificationDetail() },
        )
    }

    if (showAnnouncementDialog) {
        ShowcaseAnnouncementComposerDialog(
            isPublishing = state.isSendingShowcaseAction,
            onDismiss = { showAnnouncementDialog = false },
            onPublish = { title, summary, message, category, important ->
                stateHolder.publishShowcaseAnnouncement(
                    title = title,
                    summary = summary,
                    message = message,
                    category = category,
                    important = important,
                    onComplete = { success -> if (success) showAnnouncementDialog = false },
                )
            },
        )
    }
}

@Composable
private fun StatusNoticeBanner(
    text: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AlgionsAmberSoft),
        border = BorderStroke(1.dp, AlgionsAmberAccent.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = AlgionsNavyDark,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null) {
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = onAction) {
                    Text(
                        text = actionLabel,
                        color = AlgionsNavy,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationInboxCard(
    item: NotificationItem,
    onClick: () -> Unit,
) {
    val containerColor = if (item.isRead) Color.White else AlgionsPastelBlueLight
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, if (item.isRead) AlgionsBorder else AlgionsNavy.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (item.isImportant) AlgionsPinkSoft else AlgionsPastelBlue,
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(item.category),
                    contentDescription = null,
                    tint = if (item.isImportant) AlgionsPinkAccent else AlgionsNavy,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.category.label.uppercase(),
                            color = AlgionsSlate,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        )
                        if (item.isImportant) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .background(AlgionsPinkSoft, RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            ) {
                                Text(
                                    text = "Important",
                                    color = AlgionsPinkAccent,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!item.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(AlgionsPinkAccent, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = item.createdAtLabel,
                            color = AlgionsSlate,
                            fontSize = 11.sp,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = item.title,
                    color = AlgionsNavyDark,
                    fontSize = 14.sp,
                    fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = item.body,
                    color = Color(0xFF4A4366),
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = AlgionsSlate,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(18.dp),
            )
        }
    }
}

private fun categoryIcon(category: NotificationCategoryUi): ImageVector = when (category) {
    NotificationCategoryUi.ANNOUNCEMENT -> Icons.Outlined.Campaign
    NotificationCategoryUi.ATTENDANCE -> Icons.Outlined.HowToReg
    NotificationCategoryUi.TIMETABLE, NotificationCategoryUi.REMINDER -> Icons.Outlined.Schedule
    NotificationCategoryUi.SYSTEM -> Icons.Outlined.Notifications
}
