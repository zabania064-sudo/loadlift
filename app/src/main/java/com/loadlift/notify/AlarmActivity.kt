package com.loadlift.notify

import android.app.KeyguardManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.ActivityAlarmBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Smart v2 — full-screen alarm for reminders.
 *
 * Shows over the lock screen with the alarm sound + vibration.
 * - Done: marks the reminder DONE.
 * - Snooze: re-alarms in 10 min, logs to the audit trail.
 * - Dismiss: silences this firing (can't-ignore reminders hide Dismiss —
 *   they keep nagging until done or MISSED).
 */
class AlarmActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmBinding
    private var player: MediaPlayer? = null
    private var reminderId: Long = -1L
    private var cantIgnore: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        binding = ActivityAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)

        reminderId = intent.getLongExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, -1L)
        if (reminderId == -1L) { finish(); return }

        lifecycleScope.launch {
            val reminder = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(this@AlarmActivity).reminderDao()
                    .due(Long.MAX_VALUE).firstOrNull { it.id == reminderId }
            } ?: run { finish(); return@launch }

            cantIgnore = reminder.isCantIgnore
            binding.alarmTitle.text = reminder.title
            binding.alarmTime.text = SimpleDateFormat("h:mm a", Locale.getDefault())
                .format(Date(reminder.triggerAt)) + " · " +
                if (cantIgnore) "can't-ignore" else "reminder"
            // Can't-ignore: no Dismiss — snooze or get it done.
            binding.alarmDismiss.visibility = if (cantIgnore) View.GONE else View.VISIBLE
            if (cantIgnore && reminder.snoozeCount > 0) {
                binding.alarmSnooze.text = "Snooze 10 min (×${reminder.snoozeCount})"
            }
            startAlert()
        }

        binding.alarmDone.setOnClickListener { markDone() }
        binding.alarmSnooze.setOnClickListener { snooze() }
        binding.alarmDismiss.setOnClickListener { finish() }
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        (getSystemService(KEYGUARD_SERVICE) as KeyguardManager).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                requestDismissKeyguard(this@AlarmActivity, null)
            }
        }
    }

    private fun startAlert() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            player = MediaPlayer().apply {
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            // Sound is a nice-to-have; vibration still fires.
        }
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 500, 500, 500, 500)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(pattern, 0)
        }
    }

    private fun stopAlert() {
        try { player?.stop(); player?.release() } catch (e: Exception) { }
        player = null
        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        vib.cancel()
    }

    private fun markDone() {
        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                val dao = DatabaseProvider.get(this@AlarmActivity).reminderDao()
                val fmt = SimpleDateFormat("MMM d h:mm a", Locale.getDefault())
                dao.transition(
                    reminderId, "DONE",
                    "done@${fmt.format(Date(System.currentTimeMillis()))};"
                )
            }
            finish()
        }
    }

    private fun snooze() {
        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                val dao = DatabaseProvider.get(this@AlarmActivity).reminderDao()
                val reminder = dao.due(Long.MAX_VALUE).firstOrNull { it.id == reminderId }
                if (reminder != null) {
                    val fmt = SimpleDateFormat("MMM d h:mm a", Locale.getDefault())
                    val now = fmt.format(Date(System.currentTimeMillis()))
                    // Re-alarm in 10 min; escalate can't-ignore toward MISSED.
                    val nextAt = System.currentTimeMillis() + 10 * 60_000L
                    dao.upsert(
                        reminder.copy(
                            triggerAt = nextAt,
                            snoozeCount = reminder.snoozeCount + 1,
                            state = "SNOOZED",
                            auditTrail = reminder.auditTrail + "snoozed@${now};"
                        )
                    )
                    ReminderAlarmScheduler.schedule(this@AlarmActivity, reminderId, nextAt)
                    // Can't-ignore: 6 snoozes (≈1h) with no Done → MISSED.
                    if (reminder.isCantIgnore && reminder.snoozeCount + 1 >= 6) {
                        dao.transition(
                            reminderId, "MISSED",
                            "missed@${now} (6 snoozes, can't-ignore);"
                        )
                        ReminderAlarmScheduler.cancel(this@AlarmActivity, reminderId)
                    }
                }
            }
            finish()
        }
    }

    override fun onDestroy() {
        stopAlert()
        super.onDestroy()
    }
}
