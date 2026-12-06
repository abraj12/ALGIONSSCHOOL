package com.algions.schoolmanagement.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algions.schoolmanagement.ui.components.AlgionsCard
import com.algions.schoolmanagement.ui.components.AlgionsErrorBanner
import com.algions.schoolmanagement.ui.components.AlgionsLoadingState
import com.algions.schoolmanagement.ui.components.AlgionsSecondaryButton
import com.algions.schoolmanagement.ui.theme.AlgionsColors
import com.algions.schoolmanagement.ui.theme.AlgionsSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationPreferencesScreen(
    stateHolder: NotificationCenterStateHolder,
    hasNotificationPermission: Boolean,
    isFcmClientConfigured: Boolean,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = stateHolder.state
    val prefs = state.preferences

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        stateHolder.loadCapabilitiesAndPreferences()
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
                        Text(
                            text = "Notification preferences",
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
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
            if (state.isLoadingPreferences) {
                AlgionsLoadingState(message = "Loading preferences...")
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(AlgionsSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlgionsSpacing.lg),
                ) {
                    AlgionsCard {
                        Text(
                            text = "Device delivery status",
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
                        StatusRow(
                            label = "Android permission",
                            value = if (hasNotificationPermission) "Allowed" else "Off",
                        )
                        HorizontalDivider(color = AlgionsColors.Outline, modifier = Modifier.padding(vertical = AlgionsSpacing.sm))
                        StatusRow(
                            label = "Firebase client",
                            value = if (isFcmClientConfigured) "Configured" else "Not configured",
                        )
                        HorizontalDivider(color = AlgionsColors.Outline, modifier = Modifier.padding(vertical = AlgionsSpacing.sm))
                        StatusRow(
                            label = "Server push delivery",
                            value = if (state.capabilities.pushConfigured) "Enabled" else "Not configured",
                        )

                        if (!hasNotificationPermission) {
                            Spacer(modifier = Modifier.height(AlgionsSpacing.md))
                            AlgionsSecondaryButton(
                                text = "Open Android notification settings",
                                onClick = onOpenSystemSettings,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    AlgionsCard {
                        Text(
                            text = "Push categories",
                            color = AlgionsColors.TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(AlgionsSpacing.sm))

                        PreferenceToggleRow(
                            title = "Push notifications",
                            subtitle = "Master switch for FCM push alerts to your devices",
                            checked = prefs.pushEnabled,
                            enabled = !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(pushEnabled = it))
                            },
                        )
                        HorizontalDivider(color = AlgionsColors.Outline, modifier = Modifier.padding(vertical = AlgionsSpacing.sm))

                        PreferenceToggleRow(
                            title = "School announcements",
                            subtitle = "Notices and school announcements",
                            checked = prefs.announcementsEnabled,
                            enabled = prefs.pushEnabled && !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(announcementsEnabled = it))
                            },
                        )
                        HorizontalDivider(color = AlgionsColors.Outline, modifier = Modifier.padding(vertical = AlgionsSpacing.sm))

                        PreferenceToggleRow(
                            title = "Attendance updates",
                            subtitle = "Roll-call summaries and QR check-in alerts",
                            checked = prefs.attendanceEnabled,
                            enabled = prefs.pushEnabled && !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(attendanceEnabled = it))
                            },
                        )
                        HorizontalDivider(color = AlgionsColors.Outline, modifier = Modifier.padding(vertical = AlgionsSpacing.sm))

                        PreferenceToggleRow(
                            title = "Reminders & timetable",
                            subtitle = "Class reminders and schedule changes",
                            checked = prefs.remindersEnabled,
                            enabled = prefs.pushEnabled && !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(remindersEnabled = it))
                            },
                        )

                        Spacer(modifier = Modifier.height(AlgionsSpacing.md))
                        Text(
                            text = "Turning off push alerts keeps all messages available in your in-app inbox.",
                            color = AlgionsColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )

                        state.preferencesMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(AlgionsSpacing.sm))
                            if (state.preferencesIsError) {
                                AlgionsErrorBanner(
                                    message = msg,
                                    actionLabel = "Retry",
                                    onAction = { stateHolder.loadCapabilitiesAndPreferences() },
                                )
                            } else {
                                Text(
                                    text = msg,
                                    color = AlgionsColors.Success,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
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
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = AlgionsColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            color = AlgionsColors.TextPrimary,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = AlgionsSpacing.md),
        ) {
            Text(
                text = title,
                color = if (enabled) AlgionsColors.TextPrimary else AlgionsColors.TextMuted,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                color = AlgionsColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AlgionsColors.OnPrimary,
                checkedTrackColor = AlgionsColors.Primary,
            ),
        )
    }
}
