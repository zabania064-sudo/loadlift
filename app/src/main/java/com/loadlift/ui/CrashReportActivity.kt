package com.loadlift.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.loadlift.databinding.ActivityCrashReportBinding
import java.io.File

/**
 * Last-resort crash screen. Runs in the :crash process so it survives the
 * death of the main process, and shows the actual stack trace with
 * copy/share actions. Installed via LoadLiftApp's uncaught-exception handler.
 */
class CrashReportActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // NOTE: deliberately not calling ThemePrefs.applyTo — if the crash is
        // theme-related this screen must still come up.
        super.onCreate(savedInstanceState)
        val binding = ActivityCrashReportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val trace = intent.getStringExtra(EXTRA_TRACE)
            ?: readTraceFile()
            ?: "(no stack trace captured)"
        binding.crashTrace.text = trace

        binding.copyButton.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("LoadLift crash", trace))
            Toast.makeText(this, "Stack trace copied", Toast.LENGTH_SHORT).show()
        }
        binding.shareButton.setOnClickListener {
            startActivity(Intent.createChooser(
                Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "LoadLift crash:\n\n$trace"),
                "Send crash trace"
            ))
        }
        binding.dismissButton.setOnClickListener { finish() }
    }

    private fun readTraceFile(): String? = try {
        File(filesDir, "crash.log").takeIf { it.exists() }?.readText()
    } catch (_: Exception) {
        null
    }

    companion object {
        const val EXTRA_TRACE = "trace"
    }
}
