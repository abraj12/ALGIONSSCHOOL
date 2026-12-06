package com.algions.schoolmanagement.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsErrorBanner
import com.algions.schoolmanagement.ui.components.AlgionsPrimaryButton
import com.algions.schoolmanagement.ui.components.AlgionsSecondaryButton
import com.algions.schoolmanagement.ui.components.AlgionsStatusTag
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsRadius
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing

private val NOTICE_CATEGORIES = listOf("Academic", "Deadline", "Activity", "Event", "Urgent")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShowcaseNotificationControlsCard(
    capabilities: ShowcaseCapabilities,
    hasNotificationPermission: Boolean,
    isFcmClientConfigured: Boolean,
    isBusy: Boolean,
    feedbackMessage: String?,
    onSendTestPush: () -> Unit,
    onSendDemoReminder: () -> Unit,
    onCreateDemoAnnouncement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!capabilities.showcaseMode) return

    val statusText: String
    val statusBg: Color
    val statusFg: Color
    when {
        !isFcmClientConfigured -> {
            statusText = "Push setup required"
            statusBg = AlgionsColors.WarningSoft
            statusFg = AlgionsColors.Warning
        }
        !hasNotificationPermission -> {
            statusText = "Permission off"
            statusBg = AlgionsColors.WarningSoft
            statusFg = AlgionsColors.Warning
        }
        !capabilities.pushConfigured -> {
            statusText = "Server push off"
            statusBg = AlgionsColors.WarningSoft
            statusFg = AlgionsColors.Warning
        }
        !capabilities.hasRegisteredInstallation -> {
            statusText = "No registered device"
            statusBg = AlgionsColors.PrimarySoft
            statusFg = AlgionsColors.Primary
        }
        else -> {
            statusText = "Push ready"
            statusBg = AlgionsColors.SuccessSoft
            statusFg = AlgionsColors.Success
        }
    }

    AlgionsCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Showcase tools",
                color = AlgionsColors.TextPrimary,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
            AlgionsStatusTag(statusText, statusFg, statusBg)
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Targets only your signed-in teacher account and registered app installation.",
            color = AlgionsColors.TextSecondary,
            style = MaterialTheme.typography.bodySmall,
        )

        Spacer(modifier = Modifier.height(AlgionsSpacing.md))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.sm),
        ) {
            AlgionsPrimaryButton(
                text = "Send test push",
                onClick = onSendTestPush,
                enabled = !isBusy,
                icon = Icons.Outlined.NotificationsActive,
            )
            AlgionsSecondaryButton(
                text = "Class reminder",
                onClick = onSendDemoReminder,
                enabled = !isBusy,
                icon = Icons.Outlined.Schedule,
            )
            AlgionsSecondaryButton(
                text = "Create announcement",
                onClick = onCreateDemoAnnouncement,
                enabled = !isBusy,
                icon = Icons.Outlined.Campaign,
            )
        }

        if (isBusy) {
            Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = AlgionsColors.Primary,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(AlgionsSpacing.sm))
                Text(
                    text = "Sending...",
                    color = AlgionsColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        feedbackMessage?.takeIf { it.isNotBlank() }?.let { feedback ->
            Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
            AlgionsCard(
                containerColor = AlgionsColors.SurfaceSubtle,
                contentPadding = PaddingValues(AlgionsSpacing.sm),
            ) {
                Text(
                    text = feedback,
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShowcaseAnnouncementComposerDialog(
    isPublishing: Boolean,
    onDismiss: () -> Unit,
    onPublish: (title: String, summary: String, message: String, category: String, important: Boolean) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var summary by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("Academic") }
    var important by rememberSaveable { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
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
                        text = "New showcase announcement",
                        color = AlgionsColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Creates a notice and self-targeted notification",
                        color = AlgionsColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                IconButton(onClick = { if (!isPublishing) onDismiss() }) {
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
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it; validationError = null },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(AlgionsRadius.md),
                )

                OutlinedTextField(
                    value = summary,
                    onValueChange = { if (it.length <= 300) summary = it; validationError = null },
                    label = { Text("Summary") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(AlgionsRadius.md),
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.length <= 2000) message = it; validationError = null },
                    label = { Text("Full message") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(AlgionsRadius.md),
                )

                Text(
                    text = "Category",
                    color = AlgionsColors.TextPrimary,
                    style = MaterialTheme.typography.labelLarge,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AlgionsSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.xxs),
                ) {
                    NOTICE_CATEGORIES.forEach { cat ->
                        val selected = category == cat
                        FilterChip(
                            selected = selected,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AlgionsColors.PrimarySoft,
                                selectedLabelColor = AlgionsColors.Primary,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { important = !important },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Mark as important",
                        color = AlgionsColors.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = important,
                        onCheckedChange = { important = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AlgionsColors.OnPrimary,
                            checkedTrackColor = AlgionsColors.Error,
                        ),
                    )
                }

                validationError?.let { error ->
                    AlgionsErrorBanner(message = error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isPublishing) {
                Text("Cancel", color = AlgionsColors.TextSecondary)
            }
        },
        confirmButton = {
            AlgionsPrimaryButton(
                text = if (isPublishing) "Publishing..." else "Publish",
                enabled = !isPublishing,
                isLoading = isPublishing,
                onClick = {
                    if (title.isBlank() || summary.isBlank() || message.isBlank()) {
                        validationError = "Enter title, summary, and full message."
                        return@AlgionsPrimaryButton
                    }
                    validationError = null
                    onPublish(title.trim(), summary.trim(), message.trim(), category, important)
                },
            )
        },
    )
}
