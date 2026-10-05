package com.loadlift

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.databinding.ActivityMainBinding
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.enableListenerButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        binding.refreshButton.setOnClickListener { refresh() }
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

        lifecycleScope.launch {
            val tokens = runCatching {
                DatabaseProvider.get(this@MainActivity).tokenDao().recent(20)
            }.getOrElse { emptyList() }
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
}
