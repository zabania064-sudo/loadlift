package com.loadlift.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import com.loadlift.R
import com.loadlift.databinding.FragmentMoreBinding
import com.loadlift.databinding.ItemSummaryRowBinding

/** Settings (mockup s-settings): appearance, notifications, about. Paywall entry = M6. */
class MoreFragment : Fragment() {
    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val ctx = requireContext()
        val inflater = LayoutInflater.from(ctx)

        binding.appearanceRows.removeAllViews()
        addRow(inflater, binding.appearanceRows, R.drawable.ic_nav_more,
            "Theme", ThemePrefs.name(ThemePrefs.get(ctx))) { pickTheme() }

        binding.notificationRows.removeAllViews()
        val on = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        addRow(inflater, binding.notificationRows, R.drawable.ic_nav_reminders,
            "Notification access", if (on) "On" else "Off — tap to enable") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        binding.aboutRows.removeAllViews()
        val pkg = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        addRow(inflater, binding.aboutRows, R.drawable.ic_nav_home,
            "LoadLift", "v${pkg.versionName} · your data never leaves this phone", null)
    }

    private fun addRow(
        inflater: LayoutInflater, parent: LinearLayout,
        icon: Int, title: String, sub: String, onTap: (() -> Unit)?
    ) {
        val row = ItemSummaryRowBinding.inflate(inflater, parent, false)
        row.rowIcon.setImageResource(icon)
        row.rowTitle.text = title
        row.rowSub.text = sub
        if (onTap != null) row.rowContent.setOnClickListener { onTap() }
        parent.addView(row.root)
    }

    private fun pickTheme() {
        val ctx = requireContext()
        val options = arrayOf("Warm light", "Soft dark", "High contrast")
        AlertDialog.Builder(ctx)
            .setTitle("Appearance")
            .setSingleChoiceItems(options, ThemePrefs.get(ctx)) { dialog, which ->
                ThemePrefs.set(ctx, which)
                dialog.dismiss()
                activity?.recreate()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
