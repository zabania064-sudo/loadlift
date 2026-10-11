package com.loadlift.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.loadlift.R

/**
 * Debug-only test notification sender (smart v2 stress test tool).
 *
 * Posts REAL system notifications that [LoadLiftNotificationListener] picks
 * up exactly like production ones — end-to-end test of BERT classification,
 * the confidence gate, and bill auto-detection. Debug builds only surface it.
 */
object TestNotificationSender {

    data class Scenario(val label: String, val title: String, val text: String)

    val SCENARIOS = listOf(
        Scenario(
            "Meralco bill (PH)",
            "Meralco",
            "Your Meralco bill of ₱2,480 is due on Oct 15."
        ),
        Scenario(
            "Electric bill (US)",
            "Electric Company",
            "Your electric bill of \$89.99 is due November 1."
        ),
        Scenario(
            "Promo blast",
            "Store",
            "SALE! Up to 50% off everything this weekend only!"
        ),
        Scenario(
            "OTP code",
            "GCash",
            "Your OTP is 483920. Do not share it with anyone."
        ),
        Scenario(
            "Reminder",
            "Calendar",
            "Reminder: Doctor's appointment tomorrow at 2pm."
        ),
        Scenario(
            "Tricky: bill, no amount",
            "Meralco",
            "Your Meralco bill is now available. Tap to view."
        ),
        Scenario(
            "Tricky: payment confirm",
            "Meralco",
            "Payment of ₱2,480 to Meralco was successful."
        ),
        Scenario(
            "Tricky: vague due",
            "Internet Provider",
            "Your internet bill is due soon. Please pay on time."
        ),
    )

    private const val CHANNEL_ID = "loadlift_test"
    private var nextId = 1000

    fun send(context: Context, scenario: Scenario) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Test notifications", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(scenario.title)
            .setContentText(scenario.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(scenario.text))
            .setAutoCancel(true)
            .build()
        nm.notify(nextId++, notification)
    }
}
