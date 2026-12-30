package com.sahl.renew.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sahl.renew.MainActivity
import com.sahl.renew.R
import com.sahl.renew.domain.model.RenewalItem
import java.time.LocalDate

object ReminderNotifier {

    const val CHANNEL_ID = "sahl_renew_reminders"
    const val EXTRA_ITEM_ID = "extra_item_id"
    private const val PREFS_NAME = "sahl_renew_notif_dedup"

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun wasAlreadyNotifiedToday(context: Context, itemId: Long, dueDateIso: String, offsetDays: Int, today: LocalDate): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "${itemId}_${dueDateIso}_${offsetDays}"
        return prefs.getString(key, null) == today.toString()
    }

    fun markNotifiedToday(context: Context, itemId: Long, dueDateIso: String, offsetDays: Int, today: LocalDate) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "${itemId}_${dueDateIso}_${offsetDays}"
        prefs.edit().putString(key, today.toString()).apply()
    }

    fun showReminder(context: Context, item: RenewalItem, daysRemaining: Int) {
        if (!hasNotificationPermission(context)) return
        createChannel(context)

        val title = when {
            daysRemaining < 0 -> context.getString(R.string.notif_title_overdue, item.name)
            daysRemaining == 0 -> context.getString(R.string.notif_title_due_today, item.name)
            else -> context.getString(R.string.notif_title_due_soon, item.name)
        }
        val body = when {
            daysRemaining < 0 -> context.getString(R.string.notif_body_overdue, -daysRemaining, item.dueDateIso)
            daysRemaining == 0 -> context.getString(R.string.notif_body_due_today, item.dueDateIso)
            else -> context.getString(R.string.notif_body_due_soon, daysRemaining, item.dueDateIso)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ITEM_ID, item.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            item.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(item.id.toInt(), notification)
        } catch (_: SecurityException) {
            // Permission may be revoked at runtime.
        }
    }
}
