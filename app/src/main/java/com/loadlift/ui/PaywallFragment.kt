package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.loadlift.R
import com.loadlift.databinding.FragmentPaywallBinding
import com.loadlift.databinding.ItemSummaryRowBinding

/** Paywall (mockup s-paywall). No real billing yet — honest "not on sale" state. */
class PaywallFragment : Fragment() {

    private var _binding: FragmentPaywallBinding? = null
    private val binding get() = _binding!!

    private val features = listOf(
        Triple(R.drawable.ic_nav_bills, "Unified calendar", "Bills, reminders, and occasions in one view."),
        Triple(R.drawable.ic_nav_meals, "Detailed recipes", "Want to know how to cook it? Full steps."),
        Triple(R.drawable.ic_nav_meals, "Grocery planner", "Auto-built from your week."),
        Triple(R.drawable.ic_nav_home, "Subscription check", "Spots recurring charges and shows what canceling saves."),
        Triple(R.drawable.ic_nav_reminders, "Occasion radar", "Birthdays, school events — with a heads-up, not a panic."),
        Triple(R.drawable.ic_nav_reminders, "Medicine cabinet", "Tracks supply and refill dates for the whole family."),
        Triple(R.drawable.ic_nav_home, "Emergency cards", "Blood type, allergies, contacts — one tap to share.")
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPaywallBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.unlockButton.setOnClickListener {
            Toast.makeText(requireContext(),
                "Plus isn't on sale yet — you're on the free build.", Toast.LENGTH_LONG).show()
        }
        val inflater = LayoutInflater.from(requireContext())
        features.forEach { (icon, title, sub) ->
            val row = ItemSummaryRowBinding.inflate(inflater, binding.plusFeatures, false)
            row.rowIcon.setImageResource(icon)
            row.rowTitle.text = title
            row.rowSub.text = sub
            binding.plusFeatures.addView(row.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
