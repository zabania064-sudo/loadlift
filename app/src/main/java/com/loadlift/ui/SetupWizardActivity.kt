package com.loadlift.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.loadlift.databinding.ActivitySetupWizardBinding

/**
 * One-time setup wizard. Every step skippable (framework §9).
 * Step 2 is the prominent disclosure Play policy requires before the
 * notification-listener system prompt (framework §4 wall 6).
 */
class SetupWizardActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySetupWizardBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePrefs.applyTo(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySetupWizardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.welcomeNext.setOnClickListener { showStep(2) }
        binding.welcomeSkip.setOnClickListener { finishWizard() }
        binding.disclosureEnable.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            showStep(3)
        }
        binding.disclosureSkip.setOnClickListener { showStep(3) }
        binding.doneFinish.setOnClickListener { finishWizard() }
    }

    private fun showStep(step: Int) {
        binding.stepWelcome.visibility = if (step == 1) View.VISIBLE else View.GONE
        binding.stepDisclosure.visibility = if (step == 2) View.VISIBLE else View.GONE
        binding.stepDone.visibility = if (step == 3) View.VISIBLE else View.GONE
    }

    private fun finishWizard() {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_WIZARD_DONE, true).apply()
        finish()
    }

    companion object {
        private const val PREFS = "loadlift_setup"
        const val KEY_WIZARD_DONE = "wizard_done"

        fun isWizardDone(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_WIZARD_DONE, false)
    }
}
