package com.algions.schoolmanagement.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsEmptyState
import com.algions.schoolmanagement.ui.components.AlgionsErrorBanner
import com.algions.schoolmanagement.ui.components.AlgionsErrorState
import com.algions.schoolmanagement.ui.components.AlgionsLoadingState
import com.algions.schoolmanagement.ui.components.AlgionsSecondaryButton
import com.algions.schoolmanagement.ui.components.AlgionsStatusTag
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsRadius
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        containerColor = AlgionsColors.Background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AlgionsColors.Surface),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = AlgionsColors.TextPrimary,
                            )
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Notifications",
                                color = AlgionsColors.TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                            if (state.unreadCount > 0L) {
                                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                                AlgionsStatusTag(
                                    text = "${state.unreadCount} unread",
                                    contentColor = AlgionsColors.Error,
                                    backgroundColor = AlgionsColors.ErrorSoft,
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { stateHolder.loadInbox(showLoading = true) }) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh notifications",
                                tint = AlgionsColors.TextPrimary,
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Notification preferences",
                                tint = AlgionsColors.TextPrimary,
                            )
                        }
                    },
                )
                HorizontalDivider(color = AlgionsColors.Outline)
            }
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
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(AlgionsSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.md),
            ) {
                if (!isFcmClientConfigured) {
                    item {
                        AlgionsErrorBanner(
                            message = "Firebase client configuration is not present in this build. In-app alerts remain active.",
                            isWarning = true,
                        )
                    }
                } else if (!hasNotificationPermission) {
                    item {
                        AlgionsErrorBanner(
                            message = "System notifications are turned off on this device.",
                            actionLabel = "Enable",
                            onAction = onRequestPermissionOrSettings,
                            isWarning = true,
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
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm)) {
                            NotificationFilter.entries.forEach { filter ->
                                val selected = state.selectedFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { stateHolder.selectFilter(filter) },
                                    label = { Text(filter.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AlgionsColors.Primary,
                                        selectedLabelColor = AlgionsColors.OnPrimary,
                                        containerColor = AlgionsColors.Surface,
                                        labelColor = AlgionsColors.TextPrimary,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = AlgionsColors.Outline,
                                        selectedBorderColor = AlgionsColors.Primary,
                                    ),
                                )
                            }
                        }

                        if (state.unreadCount > 0L) {
                            TextButton(
                                enabled = !state.isMarkingAllRead,
                                onClick = { stateHolder.markAllAsRead() },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DoneAll,
                                    contentDescription = null,
                                    tint = AlgionsColors.Primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Mark all read", color = AlgionsColors.Primary)
                            }
                        }
                    }
                }

                if (state.errorMessage != null && state.items.isNotEmpty()) {
                    item {
                        AlgionsErrorBanner(
                            message = state.errorMessage,
                            actionLabel = "Retry",
                            onAction = { stateHolder.loadInbox(showLoading = true) },
                        )
                    }
                }

                when {
                    state.isLoading && state.items.isEmpty() -> {
                        item {
                            AlgionsLoadingState(message = "Loading notifications...")
                        }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        item {
                            AlgionsErrorState(
                                title = "Unable to load notifications",
                                message = state.errorMessage,
                                onRetry = { stateHolder.loadInbox(showLoading = true) },
                            )
                        }
                    }

                    state.items.isEmpty() -> {
                        item {
                            AlgionsEmptyState(
                                title = if (state.selectedFilter == NotificationFilter.UNREAD) {
                                    "No unread notifications"
                                } else {
                                    "No notifications"
                                },
                                message = if (state.selectedFilter == NotificationFilter.UNREAD) {
                                    "All inbox alerts have been read."
                                } else {
                                    "Attendance alerts, notices, and reminders will appear here."
                                },
                                icon = Icons.Outlined.NotificationsNone,
                            )
                        }
                    }

                    else -> {
                        items(state.items, key = { it.id }) { item ->
                            NotificationInboxCard(
                                item = item,
                                onClick = { stateHolder.openNotification(item.id) },
                            )
                        }

                        if (state.hasMorePages) {
                            item {
                                AlgionsSecondaryButton(
                                    text = if (state.isLoadingMore) "Loading..." else "Load older notifications",
                                    onClick = { stateHolder.loadMore() },
                                    enabled = !state.isLoadingMore,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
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
private fun NotificationInboxCard(
    item: NotificationItem,
    onClick: () -> Unit,
) {
    AlgionsCard(
        containerColor = if (item.isRead) AlgionsColors.Surface else AlgionsColors.PrimarySoft.copy(alpha = 0.35f),
        borderColor = if (item.isRead) AlgionsColors.Outline else AlgionsColors.Primary.copy(alpha = 0.28f),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        if (item.isImportant) AlgionsColors.ErrorSoft else AlgionsColors.SurfaceSubtle,
                        RoundedCornerShape(AlgionsRadius.sm),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = categoryIcon(item.category),
                    contentDescription = null,
                    tint = if (item.isImportant) AlgionsColors.Error else AlgionsColors.Primary,
                    modifier = Modifier.size(19.dp),
                )
            }

            Spacer(modifier = Modifier.width(AlgionsSpacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
                    ) {
                        Text(
                            text = item.category.label,
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                        )
                        if (item.isImportant) {
                            AlgionsStatusTag("Important", AlgionsColors.Error, AlgionsColors.ErrorSoft)
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!item.isRead) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(AlgionsColors.Error, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = item.createdAtLabel,
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = item.title,
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (item.isRead) FontWeight.Medium else FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = item.body,
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(AlgionsSpacing.xs))

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = AlgionsColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp),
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
