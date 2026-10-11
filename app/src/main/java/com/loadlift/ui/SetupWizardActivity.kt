package com.loadlift.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import com.loadlift.R
import com.loadlift.databinding.ActivitySetupWizardBinding
import com.loadlift.databinding.ItemSummaryRowBinding

/**
 * Setup wizard (mockup onboarding): welcome → persona → location → household
 * → notification disclosure (Play policy) → done. Every step skippable.
 */
class SetupWizardActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySetupWizardBinding
    private var step = 1
    private var famCount = 4

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePrefs.applyTo(this)
        super.onCreate(savedInstanceState)
        binding = ActivitySetupWizardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        buildPersonaRows()
        buildLocationRows()

        binding.famMinus.setOnClickListener { setFam(famCount - 1) }
        binding.famPlus.setOnClickListener { setFam(famCount + 1) }

        binding.primaryButton.setOnClickListener { next() }
        binding.skipButton.setOnClickListener { finishWizard() }
        showStep(1)
    }

    private fun buildPersonaRows() {
        val inflater = LayoutInflater.from(this)
        val icons = listOf(
            R.drawable.ic_nav_more, R.drawable.ic_nav_home,
            R.drawable.ic_nav_bills, R.drawable.ic_nav_meals
        )
        Prefs.PERSONAS.forEachIndexed { i, (title, sub) ->
            addRow(inflater, binding.personaRows, icons[i % icons.size], title, sub) {
                Prefs.setString(this, Prefs.KEY_PERSONA, title)
                next()
            }
        }
    }

    private fun buildLocationRows() {
        val inflater = LayoutInflater.from(this)
        binding.locationRows.removeAllViews()
        // Auto-suggestion from device locale/timezone — no permission needed.
        // The user confirms or picks another; never locked in silently.
        val detected = Countries.detect()
        addRow(inflater, binding.locationRows, R.drawable.ic_nav_home,
            "Yes — ${detected.name}", "Currency: ${detected.currency}") {
            Prefs.setCountry(this, detected.iso)
            next()
        }
        addRow(inflater, binding.locationRows, R.drawable.ic_nav_more,
            "Choose a different country", "Full list") {
            showCountryPicker(inflater)
        }
    }

    private fun showCountryPicker(inflater: LayoutInflater) {
        binding.locationRows.removeAllViews()
        Countries.ALL.forEach { c ->
            addRow(inflater, binding.locationRows, R.drawable.ic_nav_home,
                c.name, "Currency: ${c.currency}") {
                Prefs.setCountry(this, c.iso)
                next()
            }
        }
    }

    private fun addRow(
        inflater: LayoutInflater, parent: LinearLayout,
        icon: Int, title: String, sub: String, onTap: () -> Unit
    ) {
        val row = ItemSummaryRowBinding.inflate(inflater, parent, false)
        row.rowIcon.setImageResource(icon)
        row.rowTitle.text = title
        if (sub.isBlank()) row.rowSub.visibility = View.GONE else row.rowSub.text = sub
        row.rowContent.setOnClickListener { onTap() }
        parent.addView(row.root)
    }

    private fun setFam(n: Int) {
        famCount = n.coerceIn(1, 12)
        binding.famCount.text = famCount.toString()
        Prefs.setInt(this, Prefs.KEY_FAMILY, famCount)
    }

    private fun showStep(s: Int) {
        step = s
        binding.stepWelcome.visibility = if (s == 1) View.VISIBLE else View.GONE
        binding.stepPersona.visibility = if (s == 2) View.VISIBLE else View.GONE
        binding.stepLocation.visibility = if (s == 3) View.VISIBLE else View.GONE
        binding.stepHousehold.visibility = if (s == 4) View.VISIBLE else View.GONE
        binding.stepDisclosure.visibility = if (s == 5) View.VISIBLE else View.GONE
        binding.stepDone.visibility = if (s == 6) View.VISIBLE else View.GONE
        binding.primaryButton.text = when (s) {
            1 -> "Next"
            4 -> "Next"
            5 -> "Enable notification access"
            6 -> "Start using LoadLift"
            else -> "Skip"
        }
        // Persona/location advance by tapping a row; the button skips them.
        binding.primaryButton.visibility = if (s == 2 || s == 3) View.GONE else View.VISIBLE
        binding.skipButton.visibility = if (s == 6) View.GONE else View.VISIBLE
    }

    private fun next() {
        when (step) {
            1, 4 -> showStep(step + 1)
            5 -> {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                showStep(6)
            }
            6 -> finishWizard()
            else -> showStep(step + 1)
        }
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
