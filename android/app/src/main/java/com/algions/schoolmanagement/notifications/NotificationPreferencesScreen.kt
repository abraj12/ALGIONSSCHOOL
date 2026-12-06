package com.algions.schoolmanagement.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AlgionsNavy = Color(0xFF2D1B69)
private val AlgionsNavyDark = Color(0xFF1E1147)
private val AlgionsPastelBlueLight = Color(0xFFF6F3FD)
private val AlgionsSlate = Color(0xFF6B6480)
private val AlgionsBorder = Color(0xFFE6E1F5)
private val AlgionsScreenBackground = Color(0xFFF8F6FD)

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
                    Text(
                        text = "Notification Settings",
                        color = AlgionsNavyDark,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, AlgionsBorder),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "DEVICE PUSH STATUS",
                            color = AlgionsSlate,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        StatusRow(
                            label = "Android Permission",
                            value = if (hasNotificationPermission) "Allowed" else "Off",
                        )
                        HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 8.dp))
                        StatusRow(
                            label = "Firebase Client Config",
                            value = if (isFcmClientConfigured) "Configured" else "Push setup required",
                        )
                        HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 8.dp))
                        StatusRow(
                            label = "Backend Push Delivery",
                            value = if (state.capabilities.pushConfigured) "Enabled" else "Not configured",
                        )

                        if (!hasNotificationPermission) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onOpenSystemSettings,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, AlgionsNavy),
                            ) {
                                Text(
                                    text = "Open Android Notification Settings",
                                    color = AlgionsNavy,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, AlgionsBorder),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "PUSH CATEGORIES",
                            color = AlgionsSlate,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        PreferenceToggleRow(
                            title = "Push notifications",
                            subtitle = "Master switch for FCM push alerts to your devices",
                            checked = prefs.pushEnabled,
                            enabled = !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(pushEnabled = it))
                            },
                        )

                        HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 8.dp))

                        PreferenceToggleRow(
                            title = "School announcements",
                            subtitle = "Notices and showcase announcements",
                            checked = prefs.announcementsEnabled,
                            enabled = prefs.pushEnabled && !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(announcementsEnabled = it))
                            },
                        )

                        HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 8.dp))

                        PreferenceToggleRow(
                            title = "Attendance updates",
                            subtitle = "Roll-call summaries and QR check-in alerts",
                            checked = prefs.attendanceEnabled,
                            enabled = prefs.pushEnabled && !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(attendanceEnabled = it))
                            },
                        )

                        HorizontalDivider(color = AlgionsBorder, modifier = Modifier.padding(vertical = 8.dp))

                        PreferenceToggleRow(
                            title = "Reminders & timetable",
                            subtitle = "Class reminders and timetable updates",
                            checked = prefs.remindersEnabled,
                            enabled = prefs.pushEnabled && !state.isSavingPreferences,
                            onCheckedChange = {
                                stateHolder.updatePreferences(prefs.copy(remindersEnabled = it))
                            },
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Turning off push alerts never deletes your in-app notification inbox.",
                            color = AlgionsSlate,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )

                        state.preferencesMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg,
                                color = AlgionsNavy,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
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
        Text(text = label, color = AlgionsSlate, fontSize = 12.5.sp)
        Text(
            text = value,
            color = AlgionsNavyDark,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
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
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = if (enabled) AlgionsNavyDark else AlgionsSlate,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = AlgionsSlate,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AlgionsNavy,
            ),
        )
    }
}
