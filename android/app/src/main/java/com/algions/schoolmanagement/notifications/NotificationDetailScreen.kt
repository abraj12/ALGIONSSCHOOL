package com.algions.schoolmanagement.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.components.AlgionsStatusTag
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationDetailDialog(
    notification: NotificationItem?,
    isLoading: Boolean,
    errorMessage: String?,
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
                    text = "Notification",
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
                when {
                    isLoading && notification == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = AlgionsSpacing.xl),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = AlgionsColors.Primary)
                        }
                    }

                    notification == null -> {
                        AlgionsCard(
                            containerColor = AlgionsColors.SurfaceSubtle,
                            contentPadding = PaddingValues(AlgionsSpacing.md),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsOff,
                                    contentDescription = null,
                                    tint = AlgionsColors.TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                                Text(
                                    text = errorMessage ?: "This notification is no longer available.",
                                    color = AlgionsColors.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }

                    else -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
                        ) {
                            AlgionsStatusTag(
                                text = notification.category.label,
                                contentColor = AlgionsColors.Primary,
                                backgroundColor = AlgionsColors.PrimarySoft,
                            )
                            if (notification.isImportant) {
                                AlgionsStatusTag(
                                    text = "Important",
                                    contentColor = AlgionsColors.Error,
                                    backgroundColor = AlgionsColors.ErrorSoft,
                                )
                            }
                            AlgionsStatusTag(
                                text = if (notification.isRead) "Read" else "Unread",
                                contentColor = if (notification.isRead) AlgionsColors.Success else AlgionsColors.Warning,
                                backgroundColor = if (notification.isRead) AlgionsColors.SuccessSoft else AlgionsColors.WarningSoft,
                            )
                        }

                        Text(
                            text = notification.title,
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )

                        Text(
                            text = notification.createdAtLabel,
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )

                        Spacer(modifier = Modifier.height(AlgionsSpacing.xxs))

                        Text(
                            text = notification.body,
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        Spacer(modifier = Modifier.height(AlgionsSpacing.xs))

                        AlgionsCard(
                            containerColor = AlgionsColors.SurfaceSubtle,
                            contentPadding = PaddingValues(AlgionsSpacing.md),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = AlgionsColors.TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                                Text(
                                    text = notification.deliveryStatus.label,
                                    color = AlgionsColors.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AlgionsPrimaryButton(text = "Done", onClick = onDismiss)
        },
    )
}
