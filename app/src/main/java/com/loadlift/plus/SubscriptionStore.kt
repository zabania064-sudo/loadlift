package com.loadlift.plus

import android.content.Context

/**
 * Tracks which subscriptions the user actually cancelled and the resulting
 * savings. Only real cancellations count (framework §2) — "remind me later"
 * does not move the number.
 */
object SubscriptionStore {

    private const val PREFS = "loadlift_subscriptions"
    private const val KEY_CANCELLED = "cancelled_keys" // Set<String> of DetectedSubscription.key

    fun cancelledKeys(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_CANCELLED, emptySet()) ?: emptySet()

    fun markCancelled(context: Context, sub: DetectedSubscription) {
        val cur = cancelledKeys(context).toMutableSet()
        cur.add(sub.key)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_CANCELLED, cur).apply()
    }

    fun uncancel(context: Context, key: String) {
        val cur = cancelledKeys(context).toMutableSet()
        cur.remove(key)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_CANCELLED, cur).apply()
    }

    fun isCancelled(context: Context, sub: DetectedSubscription): Boolean =
        sub.key in cancelledKeys(context)

    /** Savings per currency, from actual cancellations only. */
    fun savingsByCurrency(
        context: Context,
        detected: List<DetectedSubscription>
    ): Map<String, Long> {
        val cancelled = cancelledKeys(context)
        return detected.filter { it.key in cancelled }
            .groupBy { it.currency }
            .mapValues { (_, subs) -> subs.sumOf { it.yearlyMinor } }
    }
}
