package com.algions.schoolmanagement.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AlgionsNavy = Color(0xFF2D1B69)
private val AlgionsNavyDark = Color(0xFF1E1147)
private val AlgionsPastelBlue = Color(0xFFEFEAFB)
private val AlgionsPastelBlueLight = Color(0xFFF6F3FD)
private val AlgionsSlate = Color(0xFF6B6480)
private val AlgionsBorder = Color(0xFFE6E1F5)
private val AlgionsPinkAccent = Color(0xFFE24A74)
private val AlgionsPinkSoft = Color(0xFFFDEAF0)
private val AlgionsGreenAccent = Color(0xFF1C8254)
private val AlgionsGreenSoft = Color(0xFFE8F6EE)
private val AlgionsAmberAccent = Color(0xFFD97706)
private val AlgionsAmberSoft = Color(0xFFFEF3C7)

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
    val statusColor: Color
    when {
        !isFcmClientConfigured -> {
            statusText = "Push setup required"
            statusBg = AlgionsAmberSoft
            statusColor = AlgionsAmberAccent
        }
        !hasNotificationPermission -> {
            statusText = "Notifications permission off"
            statusBg = AlgionsAmberSoft
            statusColor = AlgionsAmberAccent
        }
        !capabilities.pushConfigured -> {
            statusText = "Push not configured"
            statusBg = AlgionsAmberSoft
            statusColor = AlgionsAmberAccent
        }
        !capabilities.hasRegisteredInstallation -> {
            statusText = "No registered device"
            statusBg = AlgionsPastelBlue
            statusColor = AlgionsNavy
        }
        else -> {
            statusText = "Push configured"
            statusBg = AlgionsGreenSoft
            statusColor = AlgionsGreenAccent
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, AlgionsBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Science,
                        contentDescription = null,
                        tint = AlgionsNavy,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Showcase Demo Tools",
                        color = AlgionsNavy,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Box(
                    modifier = Modifier
                        .background(statusBg, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Actions target only your signed-in teacher account and registered app installations.",
                color = AlgionsSlate,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSendTestPush,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Send test push", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onSendDemoReminder,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AlgionsBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlgionsNavy),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Send class reminder", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onCreateDemoAnnouncement,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AlgionsPinkAccent.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AlgionsPinkAccent),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Campaign,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Create demo announcement", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            if (isBusy) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = AlgionsNavy,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Sending showcase request…", color = AlgionsSlate, fontSize = 12.sp)
                }
            }

            feedbackMessage?.takeIf { it.isNotBlank() }?.let { feedback ->
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AlgionsPastelBlueLight, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = feedback,
                        color = AlgionsNavyDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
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
        containerColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Create Demo Announcement",
                        color = AlgionsNavy,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Showcase notice + push for your account",
                        color = AlgionsSlate,
                        fontSize = 11.5.sp,
                    )
                }
                IconButton(onClick = { if (!isPublishing) onDismiss() }) {
                    Icon(imageVector = Icons.Outlined.Close, contentDescription = "Close", tint = AlgionsSlate)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 140) title = it },
                    label = { Text("Title") },
                    placeholder = { Text("Parent-Teacher Meeting Update") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                )

                OutlinedTextField(
                    value = summary,
                    onValueChange = { if (it.length <= 300) summary = it },
                    label = { Text("Summary") },
                    placeholder = { Text("Short overview shown in School Notices") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.length <= 2000) message = it },
                    label = { Text("Full message") },
                    placeholder = { Text("Detailed notice text opened on tap") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                )

                Text(
                    text = "Category",
                    color = AlgionsNavy,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NOTICE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(text = cat, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AlgionsPastelBlue,
                                selectedLabelColor = AlgionsNavy,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { important = !important }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Mark as Important",
                        color = AlgionsNavy,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = important,
                        onCheckedChange = { important = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AlgionsPinkAccent,
                        ),
                    )
                }

                if (title.isNotBlank() || summary.isNotBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = AlgionsPastelBlueLight),
                        border = BorderStroke(1.dp, AlgionsBorder),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "PREVIEW",
                                color = AlgionsSlate,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (important) AlgionsPinkSoft else AlgionsPastelBlue,
                                        RoundedCornerShape(6.dp),
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = category,
                                    color = if (important) AlgionsPinkAccent else AlgionsNavy,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = title.ifBlank { "Announcement title" },
                                color = AlgionsNavy,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (summary.isNotBlank()) {
                                Text(
                                    text = summary,
                                    color = AlgionsSlate,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }

                validationError?.let { error ->
                    Text(
                        text = error,
                        color = AlgionsPinkAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isPublishing) {
                Text("Cancel", color = AlgionsSlate)
            }
        },
        confirmButton = {
            Button(
                enabled = !isPublishing,
                onClick = {
                    if (title.isBlank() || summary.isBlank() || message.isBlank()) {
                        validationError = "Please enter title, summary, and full message."
                        return@Button
                    }
                    validationError = null
                    onPublish(title.trim(), summary.trim(), message.trim(), category, important)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AlgionsNavy),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = if (isPublishing) "Publishing…" else "Publish Showcase",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}
