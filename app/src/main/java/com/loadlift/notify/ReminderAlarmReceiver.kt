package com.loadlift.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.loadlift.R
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Smart v2 — fires the reminder as a full-screen alarm.
 *
 * Posts a high-priority notification with a full-screen intent to
 * [AlarmActivity]: on a locked phone the alarm takes the screen; otherwise
 * it's a heads-up notification that opens the alarm on tap.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (id == -1L) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + DbWriteQueue.dispatcher).launch {
            try {
                val dao = DatabaseProvider.get(context).reminderDao()
                val reminder = dao.due(Long.MAX_VALUE).firstOrNull { it.id == id }
                    ?: return@launch
                showAlarm(context, reminder.title, id, reminder.isCantIgnore)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showAlarm(context: Context, title: String, id: Long, cantIgnore: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setBypassDnd(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
        val fullScreen = Intent(context, AlarmActivity::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, id)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPi = PendingIntent.getActivity(
            context, id.toInt(), fullScreen,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (cantIgnore) "Can't-ignore reminder" else "LoadLift reminder")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .build()
        NotificationManagerCompat.from(context).notify(id.toInt(), notification)
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        private const val CHANNEL_ID = "loadlift_reminders"
    }
}
