package com.loadlift

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.databinding.ActivityMainBinding
import com.loadlift.notify.PocDiagnostics
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 1 PoC diagnostics screen (framework §8 checklist: listener status,
 * notification-access disclosure, recent sanitized tokens). Not the product UI.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { postTestNotification() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        createTestChannel()

        binding.enableListenerButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        binding.refreshButton.setOnClickListener { refresh() }
        binding.testNotifButton.setOnClickListener { sendTestNotification() }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(this)
            .contains(packageName)
        binding.listenerStatus.text =
            if (enabled) "Listener: ENABLED ✓" else "Listener: disabled — tap the button below"

        val lastFired = PocDiagnostics.lastFired(this)
        val lastError = PocDiagnostics.lastError(this)
        val firedText = if (lastFired == 0L) {
            "Service: never fired — the OS is not delivering notifications to the listener"
        } else {
            val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            "Service: last fired at ${fmt.format(Date(lastFired))}"
        }
        binding.diagText.text = firedText + (lastError?.let { "\nLast error: $it" } ?: "")

        lifecycleScope.launch {
            val tokens = runCatching {
                DatabaseProvider.get(this@MainActivity).tokenDao().recent(20)
                    .also { PocDiagnostics.clearError(this@MainActivity) }
            }.getOrElse {
                PocDiagnostics.markError(this@MainActivity, it)
                emptyList()
            }
            binding.tokensList.text = if (tokens.isEmpty()) {
                "No tokens yet — post a notification after enabling access."
            } else {
                val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                tokens.joinToString("\n") {
                    "${fmt.format(Date(it.receivedAt))} · ${it.intent}" +
                        (it.merchant?.let { m -> " · $m" } ?: "") +
                        " · ${it.sourcePackage}"
                }
            }
        }
    }

    // --- Self-test: posts a bill-like notification that our own listener ingests. ---

    private fun createTestChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                TEST_CHANNEL_ID, "PoC test notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun sendTestNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        postTestNotification()
    }

    private fun postTestNotification() {
        val notification = NotificationCompat.Builder(this, TEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Meralco")
            .setContentText("Your bill of ₱2,450 is due on Oct 15. Pay on time to avoid disconnection.")
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(TEST_NOTIFICATION_ID, notification)
    }

    companion object {
        private const val TEST_CHANNEL_ID = "loadlift_poc_test"
        private const val TEST_NOTIFICATION_ID = 1001
    }
}
