package com.loadlift.plus

import com.loadlift.data.db.BillEntity

/**
 * Subscription killer — detection half (framework §2: "subscription killer").
 *
 * A merchant appearing 2+ times in bill history is treated as a recurring
 * charge. Amounts use the median (bills vary month to month); the yearly
 * figure is what canceling actually saves.
 */
data class DetectedSubscription(
    val merchant: String,
    val monthlyMinor: Long,
    val currency: String,
    val occurrences: Int,
) {
    val yearlyMinor: Long get() = monthlyMinor * 12
    /** Stable key for the cancelled store. */
    val key: String get() = "${merchant.trim().lowercase()}|$monthlyMinor|$currency"
}

object SubscriptionDetector {

    fun detect(bills: List<BillEntity>): List<DetectedSubscription> =
        bills
            .filter { !it.isPaid }
            .groupBy { it.name.trim().lowercase() }
            .mapNotNull { (_, group) ->
                if (group.size < 2) return@mapNotNull null
                val amounts = group.map { it.amountMinor }.sorted()
                val median = amounts[amounts.size / 2]
                DetectedSubscription(
                    merchant = group.first().name.trim(),
                    monthlyMinor = median,
                    currency = group.first().currencyCode,
                    occurrences = group.size,
                )
            }
            .sortedByDescending { it.yearlyMinor }
}
