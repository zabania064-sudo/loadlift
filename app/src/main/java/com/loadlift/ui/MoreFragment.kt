package com.loadlift.ui

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import com.loadlift.databinding.FragmentMoreBinding

/** Settings + about. Paywall entry point lands in M6. */
class MoreFragment : Fragment() {
    private var _binding: FragmentMoreBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMoreBinding.inflate(inflater, container, false)
        binding.notificationSettingsButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        val ctx = requireContext()
        val on = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        binding.listenerStatus.text =
            if (on) "Notification access: ON ✓" else "Notification access: off"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
