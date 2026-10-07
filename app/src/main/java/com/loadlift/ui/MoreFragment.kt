package com.loadlift.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.loadlift.R
import com.loadlift.databinding.FragmentMoreBinding
import com.loadlift.databinding.ItemSummaryRowBinding

/** Settings (mockup s-settings, exact): upgrade, appearance, alarms, household, sources, about. */
class MoreFragment : Fragment() {
    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.appbar.appbarTitle.text = "Settings"
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val ctx = requireContext()
        val inflater = LayoutInflater.from(ctx)

        // Upgrade row
        binding.upgradeRow.removeAllViews()
        addRow(inflater, binding.upgradeRow, R.drawable.ic_nav_bills,
            "Upgrade to Plus", "Subscriptions, occasions, medicine cabinet, more",
            "₱149/mo") { openPaywall() }

        // Segmented appearance
        styleSeg(binding.segWarm, binding.segWarmIcon, binding.segWarmLabel,
            ThemePrefs.get(ctx) == ThemePrefs.WARM)
        styleSeg(binding.segDark, binding.segDarkIcon, binding.segDarkLabel,
            ThemePrefs.get(ctx) == ThemePrefs.DARK)
        styleSeg(binding.segContrast, binding.segContrastIcon, binding.segContrastLabel,
            ThemePrefs.get(ctx) == ThemePrefs.CONTRAST)
        binding.segWarm.setOnClickListener { setTheme(ThemePrefs.WARM) }
        binding.segDark.setOnClickListener { setTheme(ThemePrefs.DARK) }
        binding.segContrast.setOnClickListener { setTheme(ThemePrefs.CONTRAST) }

        // Alarms
        binding.alarmRows.removeAllViews()
        addRow(inflater, binding.alarmRows, R.drawable.ic_nav_reminders,
            "Repeat", "How often a can't-ignore alarm nags",
            Prefs.getString(ctx, Prefs.KEY_REPEAT, Prefs.REPEATS[1])) { pickRepeat() }
        addRow(inflater, binding.alarmRows, R.drawable.ic_nav_reminders,
            "Ringtone", "Sound for alarms",
            Prefs.getString(ctx, Prefs.KEY_RINGTONE, Prefs.RINGTONES[0])) { pickRingtone() }
        addRow(inflater, binding.alarmRows, R.drawable.ic_nav_reminders,
            "Alarm lead time", "How early the first alarm fires before the due time.",
            "${Prefs.getInt(ctx, Prefs.KEY_LEAD, 15)} min") { pickLead() }

        // Household defaults
        binding.householdRows.removeAllViews()
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Family size", "People eating at home",
            Prefs.getInt(ctx, Prefs.KEY_FAMILY, 4).toString()) { pickFamily() }
        val budget = Prefs.getInt(ctx, Prefs.KEY_BUDGET, 3500)
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Weekly food budget", "",
            MoneyFormat.format(budget * 100L, "PHP")) { pickBudget() }
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Cooking skill", "Sets how detailed recipes get",
            Prefs.getString(ctx, Prefs.KEY_SKILL, Prefs.SKILLS[0])) { pickSkill() }
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Dietary needs", "Allergies, restrictions",
            Prefs.getString(ctx, Prefs.KEY_DIET, "None")) { pickDiet() }
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Location", "Currency and price source",
            Prefs.getString(ctx, Prefs.KEY_LOCATION, Prefs.LOCATIONS[0])) { pickLocation() }

        // Connected sources
        binding.sourceRows.removeAllViews()
        val on = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        addRow(inflater, binding.sourceRows, R.drawable.ic_nav_bills,
            "Notifications", "Bill and reminder detection",
            if (on) "On" else "Off") {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(ctx, "Couldn't open system settings.", Toast.LENGTH_SHORT).show()
            }
        }

        // About
        binding.aboutRows.removeAllViews()
        val pkg = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        val prow = ItemSummaryRowBinding.inflate(inflater, binding.aboutRows, false)
        prow.rowIcon.setImageResource(R.drawable.ic_nav_home)
        prow.rowTitle.text = "LoadLift"
        prow.rowSub.text = "v${pkg.versionName} · your data never leaves this phone"
        binding.aboutRows.addView(prow.root)
    }

    /** Row with a right-side value (mockup .rv). */
    private fun addRow(
        inflater: LayoutInflater, parent: LinearLayout,
        icon: Int, title: String, sub: String, value: String, onTap: () -> Unit
    ) {
        val row = ItemSummaryRowBinding.inflate(inflater, parent, false)
        row.rowIcon.setImageResource(icon)
        row.rowTitle.text = title
        if (sub.isBlank()) row.rowSub.visibility = View.GONE else row.rowSub.text = sub
        // Inject the value label before the chevron.
        val valueView = TextView(requireContext()).apply {
            text = value
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            val tv = android.util.TypedValue()
            requireContext().theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)
            setTextColor(tv.data)
            setPadding(0, 0, 8, 0)
        }
        (row.rowContent as LinearLayout).addView(valueView, (row.rowContent as LinearLayout).childCount - 1)
        row.rowContent.setOnClickListener { onTap() }
        parent.addView(row.root)
    }

    /** Prototype .segmented: track + sliding pill. Selected pill gets the surface
        fill and a soft shadow; icon/label tint follows selection. */
    private fun styleSeg(
        segment: LinearLayout, icon: android.widget.ImageView,
        label: TextView, selected: Boolean
    ) {
        val ctx = requireContext()
        val tv = android.util.TypedValue()
        if (selected) {
            segment.setBackgroundResource(R.drawable.seg_pill_on)
            segment.elevation =
                android.util.TypedValue.applyDimension(
                    android.util.TypedValue.COMPLEX_UNIT_DIP, 2f,
                    resources.displayMetrics
                )
            ctx.theme.resolveAttribute(R.attr.llInk, tv, true)
        } else {
            segment.setBackgroundResource(R.drawable.seg_pill_off)
            segment.elevation = 0f
            ctx.theme.resolveAttribute(R.attr.llMuted, tv, true)
        }
        label.setTextColor(tv.data)
        icon.setColorFilter(tv.data)
    }

    private fun setTheme(theme: Int) {
        ThemePrefs.set(requireContext(), theme)
        activity?.recreate()
    }

    private fun openPaywall() {
        parentFragmentManager.beginTransaction()
            .replace(R.id.navHost, PaywallFragment())
            .addToBackStack("paywall")
            .commit()
    }

    // ---- Pickers (all write to Prefs) ----

    private fun singleChoice(title: String, options: List<String>, current: String, onPick: (String) -> Unit) {
        val idx = options.indexOf(current).coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), idx) { d, which ->
                onPick(options[which]); d.dismiss(); render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickRepeat() = singleChoice("Repeat", Prefs.REPEATS,
        Prefs.getString(requireContext(), Prefs.KEY_REPEAT, Prefs.REPEATS[1])) {
        Prefs.setString(requireContext(), Prefs.KEY_REPEAT, it)
    }

    private fun pickRingtone() = singleChoice("Ringtone", Prefs.RINGTONES,
        Prefs.getString(requireContext(), Prefs.KEY_RINGTONE, Prefs.RINGTONES[0])) {
        Prefs.setString(requireContext(), Prefs.KEY_RINGTONE, it)
    }

    private fun pickSkill() = singleChoice("Cooking skill", Prefs.SKILLS,
        Prefs.getString(requireContext(), Prefs.KEY_SKILL, Prefs.SKILLS[0])) {
        Prefs.setString(requireContext(), Prefs.KEY_SKILL, it)
    }

    private fun pickLocation() = singleChoice("Location", Prefs.LOCATIONS,
        Prefs.getString(requireContext(), Prefs.KEY_LOCATION, Prefs.LOCATIONS[0])) {
        Prefs.setString(requireContext(), Prefs.KEY_LOCATION, it)
    }

    private fun pickLead() {
        val ctx = requireContext()
        val current = Prefs.getInt(ctx, Prefs.KEY_LEAD, 15)
        val seek = SeekBar(ctx).apply { max = 55; progress = (current - 5).coerceIn(0, 55) }
        val label = TextView(ctx).apply {
            text = "$current min"; textSize = 18f
            setPadding(48, 24, 48, 0)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { label.text = "${p + 5} min" }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(label); addView(seek); setPadding(24, 0, 24, 0)
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Alarm lead time")
            .setView(layout)
            .setPositiveButton("Save") { d, _ ->
                Prefs.setInt(ctx, Prefs.KEY_LEAD, seek.progress + 5); d.dismiss(); render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickBudget() {
        val ctx = requireContext()
        val current = Prefs.getInt(ctx, Prefs.KEY_BUDGET, 3500)
        val seek = SeekBar(ctx).apply { max = 38; progress = ((current - 1000) / 500).coerceIn(0, 38) }
        val label = TextView(ctx).apply {
            text = MoneyFormat.format(current * 100L, "PHP"); textSize = 18f
            setPadding(48, 24, 48, 0)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                label.text = MoneyFormat.format((1000 + p * 500) * 100L, "PHP")
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(label); addView(seek); setPadding(24, 0, 24, 0)
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Weekly food budget")
            .setView(layout)
            .setPositiveButton("Save") { d, _ ->
                Prefs.setInt(ctx, Prefs.KEY_BUDGET, 1000 + seek.progress * 500); d.dismiss(); render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickFamily() {
        val ctx = requireContext()
        var n = Prefs.getInt(ctx, Prefs.KEY_FAMILY, 4)
        val label = TextView(ctx).apply {
            text = n.toString(); textSize = 34f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = android.view.Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        val minus = Button(ctx).apply { text = "−"; textSize = 22f }
        val plus = Button(ctx).apply { text = "+"; textSize = 22f }
        minus.setOnClickListener { n = (n - 1).coerceAtLeast(1); label.text = n.toString() }
        plus.setOnClickListener { n = (n + 1).coerceAtMost(12); label.text = n.toString() }
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER
            addView(minus); addView(label); addView(plus)
        }
        (label.layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = 48; marginEnd = 48
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Family size")
            .setView(row)
            .setPositiveButton("Save") { d, _ ->
                Prefs.setInt(ctx, Prefs.KEY_FAMILY, n); d.dismiss(); render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun pickDiet() {
        val ctx = requireContext()
        val input = EditText(ctx).apply {
            setText(Prefs.getString(ctx, Prefs.KEY_DIET, "None"))
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(48, 24, 48, 24)
        }
        MaterialAlertDialogBuilder(ctx)
            .setTitle("Dietary needs")
            .setView(input)
            .setPositiveButton("Save") { d, _ ->
                val v = input.text.toString().trim().ifBlank { "None" }
                Prefs.setString(ctx, Prefs.KEY_DIET, v); d.dismiss(); render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
