package com.algions.schoolmanagement.notifications

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AlgionsNavy = Color(0xFF2D1B69)
private val AlgionsNavyDark = Color(0xFF1E1147)
private val AlgionsPastelBlue = Color(0xFFEFEAFB)
private val AlgionsSlate = Color(0xFF6B6480)
private val AlgionsBorder = Color(0xFFE6E1F5)
private val AlgionsPinkAccent = Color(0xFFE24A74)
private val AlgionsPinkSoft = Color(0xFFFDEAF0)
private val AlgionsGreenAccent = Color(0xFF1C8254)
private val AlgionsGreenSoft = Color(0xFFE8F6EE)

@Composable
fun NotificationDetailDialog(
    notification: NotificationItem?,
    isLoading: Boolean,
    errorMessage: String?,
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
                    text = "Notification Details",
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
                when {
                    isLoading && notification == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = AlgionsNavy)
                        }
                    }

                    notification == null -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AlgionsPastelBlue),
                            border = BorderStroke(1.dp, AlgionsBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsOff,
                                    contentDescription = null,
                                    tint = AlgionsNavy,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = errorMessage ?: "This notification is no longer available.",
                                    color = AlgionsNavyDark,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                )
                            }
                        }
                    }

                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(AlgionsPastelBlue, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = notification.category.label,
                                    color = AlgionsNavy,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (notification.isImportant) {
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
                            Box(
                                modifier = Modifier
                                    .background(
                                        if (notification.isRead) AlgionsGreenSoft else AlgionsPinkSoft,
                                        RoundedCornerShape(6.dp),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = if (notification.isRead) "Read" else "Unread",
                                    color = if (notification.isRead) AlgionsGreenAccent else AlgionsPinkAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = notification.title,
                            color = AlgionsNavyDark,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = notification.createdAtLabel,
                            color = AlgionsSlate,
                            fontSize = 12.sp,
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = notification.body,
                            color = Color(0xFF241B4D),
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F3FD)),
                            border = BorderStroke(1.dp, AlgionsBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = AlgionsNavy,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = notification.deliveryStatus.label,
                                    color = AlgionsSlate,
                                    fontSize = 12.sp,
                                )
                            }
                        }

                        notification.referenceType?.takeIf { it.isNotBlank() }?.let { refType ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Linked module: $refType",
                                color = AlgionsSlate,
                                fontSize = 11.5.sp,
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
                Text(text = "Done", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        },
    )
}
