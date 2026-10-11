package com.loadlift.ui

import androidx.fragment.app.Fragment
import com.loadlift.R
import com.loadlift.billing.EntitlementManager

/**
 * Single choke point for Plus gating. Free users hitting a Plus feature
 * land on the paywall; Plus users pass through. Every Plus feature calls
 * [require] at its entry point.
 */
object PlusGate {

    /** Returns true when the caller may proceed. Otherwise routes to paywall. */
    fun require(fragment: Fragment): Boolean {
        if (EntitlementManager.isPlus(fragment.requireContext())) return true
        fragment.parentFragmentManager.beginTransaction()
            .replace(R.id.navHost, PaywallFragment())
            .addToBackStack("paywall")
            .commit()
        return false
    }
}
