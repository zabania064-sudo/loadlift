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
import com.loadlift.MainActivity
import com.loadlift.R
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Fires the reminder notification. Basic M3 version — no escalation yet. */
class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (id == -1L) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + DbWriteQueue.dispatcher).launch {
            try {
                val dao = DatabaseProvider.get(context).reminderDao()
                val reminder = dao.due(Long.MAX_VALUE).firstOrNull { it.id == id } ?: return@launch
                showNotification(context, reminder.title, id)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showNotification(context: Context, title: String, id: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Reminders", NotificationManager.IMPORTANCE_HIGH)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val openApp = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("LoadLift reminder")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        NotificationManagerCompat.from(context).notify(id.toInt(), notification)
    }

    companion object {
        const val EXTRA_REMINDER_ID = "reminder_id"
        private const val CHANNEL_ID = "loadlift_reminders"
    }
}
