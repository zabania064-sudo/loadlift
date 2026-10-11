package com.loadlift.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.loadlift.R
import com.loadlift.billing.EntitlementManager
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

        // Inline controls (prototype .sliderbox / .stepper) write straight to Prefs.
        binding.leadSlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                Prefs.setInt(requireContext(), Prefs.KEY_LEAD, value.toInt())
                binding.leadValue.text = "${value.toInt()} min"
            }
        }
        binding.budgetSlider.addOnChangeListener { _, value, fromUser ->
            if (fromUser) {
                Prefs.setInt(requireContext(), Prefs.KEY_BUDGET, value.toInt())
                binding.budgetValue.text = MoneyFormat.format(value.toInt() * 100L, Prefs.country(requireContext()).currency)
            }
        }
        binding.famMinus.setOnClickListener { stepFamily(-1) }
        binding.famPlus.setOnClickListener { stepFamily(1) }
    }

    private fun stepFamily(delta: Int) {
        val ctx = requireContext()
        val n = (Prefs.getInt(ctx, Prefs.KEY_FAMILY, 4) + delta).coerceIn(1, 12)
        Prefs.setInt(ctx, Prefs.KEY_FAMILY, n)
        binding.famValue.text = n.toString()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val ctx = requireContext()
        val inflater = LayoutInflater.from(ctx)

        // Upgrade row (prototype: .rv in primary for the price)
        binding.upgradeRow.removeAllViews()
        addRow(inflater, binding.upgradeRow, R.drawable.ic_nav_bills,
            "Upgrade to Plus", "Subscriptions, occasions, medicine cabinet, more",
            "₱149/mo", valuePrimary = true) { openPaywall() }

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

        // Alarms (prototype: rows + lead-time sliderbox)
        binding.alarmRows.removeAllViews()
        addRow(inflater, binding.alarmRows, R.drawable.ic_nav_reminders,
            "Repeat", "How often a can't-ignore alarm nags",
            Prefs.getString(ctx, Prefs.KEY_REPEAT, Prefs.REPEATS[1])) { pickRepeat() }
        addRow(inflater, binding.alarmRows, R.drawable.ic_nav_reminders,
            "Ringtone", "Sound for alarms",
            Prefs.getString(ctx, Prefs.KEY_RINGTONE, Prefs.RINGTONES[0])) { pickRingtone() }
        val lead = Prefs.getInt(ctx, Prefs.KEY_LEAD, 15)
        binding.leadSlider.value = lead.toFloat()
        binding.leadValue.text = "$lead min"

        // Household defaults (prototype: stepper + budget slider + rows)
        binding.famValue.text = Prefs.getInt(ctx, Prefs.KEY_FAMILY, 4).toString()
        val budget = Prefs.getInt(ctx, Prefs.KEY_BUDGET, 3500)
        binding.budgetSlider.value = budget.toFloat()
        binding.budgetValue.text = MoneyFormat.format(budget * 100L, Prefs.country(ctx).currency)
        binding.householdRows.removeAllViews()
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Cooking skill", "Sets how detailed recipes get",
            Prefs.getString(ctx, Prefs.KEY_SKILL, Prefs.SKILLS[0])) { pickSkill() }
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Dietary needs", "Allergies, restrictions",
            Prefs.getString(ctx, Prefs.KEY_DIET, "None")) { pickDiet() }
        addRow(inflater, binding.householdRows, R.drawable.ic_nav_meals,
            "Country", "Currency and price source",
            Prefs.country(ctx).name) { pickCountry() }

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

        // Plus
        binding.plusRows.removeAllViews()
        val isPlus = EntitlementManager.isPlus(ctx)
        val plusState = when (EntitlementManager.state(ctx)) {
            EntitlementManager.State.PLUS_ACTIVE -> "Active"
            EntitlementManager.State.PLUS_GRACE -> "Grace period"
            else -> "Free"
        }
        addRow(inflater, binding.plusRows, R.drawable.ic_nav_home,
            "LoadLift Plus", Prefs.country(ctx).plusPriceLabel, plusState) {
            openFragment(PaywallFragment())
        }
        val lockSuffix = if (isPlus) "" else " · Plus"
        addRow(inflater, binding.plusRows, R.drawable.ic_nav_bills,
            "Subscription check", "Find recurring charges$lockSuffix",
            if (isPlus) "" else "Locked") {
            openFragment(SubscriptionKillerFragment())
        }
        addRow(inflater, binding.plusRows, R.drawable.ic_nav_reminders,
            "Unified calendar", "Bills, reminders, occasions$lockSuffix",
            if (isPlus) "" else "Locked") {
            openFragment(UnifiedCalendarFragment())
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

    private fun openFragment(f: Fragment) {
        parentFragmentManager.beginTransaction()
            .replace(R.id.navHost, f)
            .addToBackStack(f.javaClass.simpleName)
            .commit()
    }

    /** Row with a right-side value (prototype .rv: muted, 14sp/600;
        primary only for the upgrade price). */
    private fun addRow(
        inflater: LayoutInflater, parent: LinearLayout,
        icon: Int, title: String, sub: String, value: String,
        valuePrimary: Boolean = false, onTap: () -> Unit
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
            requireContext().theme.resolveAttribute(
                if (valuePrimary) androidx.appcompat.R.attr.colorPrimary else R.attr.llMuted,
                tv, true
            )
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

    private fun pickCountry() {
        val ctx = requireContext()
        val names = Countries.ALL.map { "${it.name} (${it.currency})" }
        val current = Countries.ALL.indexOfFirst { it.iso == Prefs.country(ctx).iso }
            .takeIf { it >= 0 } ?: 0
        singleChoice("Country", names, names[current]) { selected ->
            val iso = Countries.ALL[names.indexOf(selected)].iso
            Prefs.setCountry(ctx, iso)
        }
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
