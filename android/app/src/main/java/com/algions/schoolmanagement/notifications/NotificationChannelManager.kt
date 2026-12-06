package com.algions.schoolmanagement.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.algions.schoolmanagement.MainActivity
import com.algions.schoolmanagement.R
import java.util.Collections
import java.util.LinkedHashSet
import java.util.concurrent.atomic.AtomicInteger

object NotificationChannelManager {

    const val CHANNEL_ID = "algions_school_updates"
    private const val CHANNEL_NAME = "School updates"
    private const val CHANNEL_DESCRIPTION =
        "School announcements, attendance updates and reminders from ALGIONS SCHOOL"

    private val fallbackNotificationId = AtomicInteger(1000)
    private val displayedForegroundKeys: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ActivityCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun showForegroundNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: String?,
    ) {
        if (!hasNotificationPermission(context)) return

        val dedupKey = notificationId?.takeIf { it.isNotBlank() }
        if (dedupKey != null) {
            synchronized(displayedForegroundKeys) {
                if (displayedForegroundKeys.contains(dedupKey)) return
                if (displayedForegroundKeys.size >= 64) {
                    displayedForegroundKeys.iterator().let { iter ->
                        if (iter.hasNext()) {
                            iter.next()
                            iter.remove()
                        }
                    }
                }
                displayedForegroundKeys.add(dedupKey)
            }
        }

        ensureChannel(context)

        val platformNotificationId = notificationId?.hashCode() ?: fallbackNotificationId.incrementAndGet()
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.algions.schoolmanagement.OPEN_NOTIFICATION_${notificationId ?: platformNotificationId}"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationDeepLink.EXTRA_DESTINATION, NotificationDeepLink.DESTINATION_NOTIFICATIONS)
            if (!notificationId.isNullOrBlank()) {
                putExtra(NotificationDeepLink.EXTRA_NOTIFICATION_ID, notificationId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            platformNotificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_algions_notification)
            .setContentTitle(title.ifBlank { "ALGIONS SCHOOL" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(context).notify(platformNotificationId, builder.build())
    }
}
