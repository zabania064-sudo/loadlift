package com.loadlift.billing

import android.content.Context
import com.android.billingclient.api.Purchase
import com.loadlift.BuildConfig

/**
 * Plus entitlement state (framework §2, §8).
 *
 * States:
 * - PLUS_ACTIVE: Play reports an active subscription.
 * - PLUS_GRACE:  had Plus, Play no longer reports it, still inside the local
 *   7-day grace window → warning UI, features keep working.
 * - FREE:       otherwise.
 *
 * Until the Play Console product exists ($25 fee), Play calls return nothing
 * and the paywall runs in TEST MODE (debug builds only): a toggle simulates
 * Plus so every gate and grace path is testable end-to-end today.
 */
object EntitlementManager {

    enum class State { FREE, PLUS_ACTIVE, PLUS_GRACE }

    private const val PREFS = "loadlift_billing"
    private const val KEY_LAST_PLUS_AT = "last_plus_at"
    private const val KEY_PLAY_ACTIVE = "play_active"
    private const val KEY_TEST_OVERRIDE = "test_plus_override"
    private const val GRACE_MS = 7L * 24 * 60 * 60 * 1000

    fun state(context: Context): State {
        testOverride(context)?.let { return if (it) State.PLUS_ACTIVE else State.FREE }
        if (prefs(context).getBoolean(KEY_PLAY_ACTIVE, false)) return State.PLUS_ACTIVE
        val lastPlus = prefs(context).getLong(KEY_LAST_PLUS_AT, 0L)
        if (lastPlus == 0L) return State.FREE
        // Had Plus, Play no longer reports it: 7-day grace with warning UI.
        return if (System.currentTimeMillis() - lastPlus < GRACE_MS) State.PLUS_GRACE
        else State.FREE
    }

    /** True when Plus features should work: active, or inside grace. */
    fun isPlus(context: Context): Boolean =
        state(context) != State.FREE

    /** Called by BillingManager whenever Play reports purchases. */
    fun refreshFromPlay(context: Context, purchases: List<Purchase>) {
        val active = purchases.any {
            it.products.contains(BillingManager.PRODUCT_PLUS_MONTHLY) &&
                    it.purchaseState == Purchase.PurchaseState.PURCHASED
        }
        val e = prefs(context).edit().putBoolean(KEY_PLAY_ACTIVE, active)
        if (active) e.putLong(KEY_LAST_PLUS_AT, System.currentTimeMillis())
        e.apply()
        // If not active we deliberately do NOT clear lastPlusAt: the grace
        // window is measured from the last known-good purchase.
    }

    /** Explicit active signal (e.g. right after a successful purchase flow). */
    fun markPlusActive(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_PLUS_AT, System.currentTimeMillis()).apply()
    }

    // -- Test mode (debug only) -------------------------------------------

    /** null = follow Play; true/false = forced. Debug builds only. */
    fun testOverride(context: Context): Boolean? {
        if (!BuildConfig.DEBUG) return null
        return if (prefs(context).contains(KEY_TEST_OVERRIDE))
            prefs(context).getBoolean(KEY_TEST_OVERRIDE, false) else null
    }

    fun setTestOverride(context: Context, plus: Boolean?) {
        if (!BuildConfig.DEBUG) return
        val e = prefs(context).edit()
        if (plus == null) e.remove(KEY_TEST_OVERRIDE) else e.putBoolean(KEY_TEST_OVERRIDE, plus)
        e.apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
