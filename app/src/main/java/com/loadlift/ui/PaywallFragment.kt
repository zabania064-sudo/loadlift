package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.loadlift.BuildConfig
import com.loadlift.R
import com.loadlift.billing.BillingManager
import com.loadlift.billing.EntitlementManager
import com.loadlift.databinding.FragmentPaywallBinding
import com.loadlift.databinding.ItemSummaryRowBinding

/**
 * Plus paywall (framework §2, §8). Price comes from Play when the product
 * exists; otherwise the country-based fallback label. Until the Play Console
 * product is live ($25 fee), debug builds get a test-mode toggle that
 * simulates Plus end-to-end.
 */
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
        val ctx = requireContext()
        binding.backButton.text = "‹ Menu"
        binding.backButton.setOnClickListener { (activity as? com.loadlift.MainActivity)?.openDrawer() }

        val billing = BillingManager.get(ctx)
        // Country-based fallback until Play returns the real localized price.
        binding.priceLine.text =
            "${Prefs.country(ctx).plusPriceLabel} · cancel anytime\nEverything below stays hidden until you join."
        billing.setOnPriceListener { price ->
            activity?.runOnUiThread {
                if (price != null) binding.priceLine.text =
                    "$price · cancel anytime\nEverything below stays hidden until you join."
            }
        }
        billing.setOnEntitlementChanged { activity?.runOnUiThread { renderStatus() } }
        billing.connect()

        binding.unlockButton.setOnClickListener {
            if (EntitlementManager.isPlus(ctx)) {
                Toast.makeText(ctx, "Plus is already active.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Real purchase when the Play product exists; test-mode toggle
            // in debug builds until the $25 console fee is paid.
            if (!billing.launchPurchase(requireActivity()) && BuildConfig.DEBUG) {
                val currentlyPlus = EntitlementManager.testOverride(ctx) == true
                EntitlementManager.setTestOverride(ctx, !currentlyPlus)
                if (!currentlyPlus) EntitlementManager.markPlusActive(ctx)
                renderStatus()
                Toast.makeText(
                    ctx,
                    if (!currentlyPlus) "Test mode: Plus ON" else "Test mode: Plus OFF",
                    Toast.LENGTH_SHORT
                ).show()
            } else if (BuildConfig.DEBUG) {
                // Play sheet launched; result arrives via the purchase listener.
            } else {
                Toast.makeText(ctx, "Plus isn't on sale yet.", Toast.LENGTH_LONG).show()
            }
        }

        val inflater = LayoutInflater.from(ctx)
        features.forEach { (icon, title, sub) ->
            val row = ItemSummaryRowBinding.inflate(inflater, binding.plusFeatures, false)
            row.rowIcon.setImageResource(icon)
            row.rowTitle.text = title
            row.rowSub.text = sub
            binding.plusFeatures.addView(row.root)
        }
        renderStatus()
    }

    private fun renderStatus() {
        val ctx = context ?: return
        binding.statusLine.text = when (EntitlementManager.state(ctx)) {
            EntitlementManager.State.PLUS_ACTIVE ->
                if (BuildConfig.DEBUG && EntitlementManager.testOverride(ctx) != null)
                    "TEST MODE — Plus simulated. Tap Unlock to turn off."
                else "Plus is active. Thank you!"
            EntitlementManager.State.PLUS_GRACE ->
                "Payment issue — Plus stays on for a few more days. Update payment to keep it."
            EntitlementManager.State.FREE ->
                if (BuildConfig.DEBUG) "Test mode available — tap Unlock to simulate Plus."
                else "Plus isn't on sale yet — this build is free while we finish it."
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
