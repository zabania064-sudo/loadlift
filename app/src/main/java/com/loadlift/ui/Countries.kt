package com.loadlift.ui

import java.util.Locale
import java.util.TimeZone

/**
 * Universal country model. The app is not PH-locked: the wizard suggests a
 * country from the device locale/timezone and the user confirms or picks
 * another. Country drives the default currency, meal estimate display, and
 * the Plus price shown on the paywall (Play Billing supplies the real
 * localized price once the $25 console fee is paid).
 */
data class Country(
    val name: String,
    val iso: String,          // ISO-3166 alpha-2
    val currency: String,     // ISO-4217 default
    val plusPriceLabel: String // display fallback, e.g. "₱149/mo"
)

object Countries {

    val ALL = listOf(
        Country("Philippines", "PH", "PHP", "₱149/mo"),
        Country("United States", "US", "USD", "$2.99/mo"),
        Country("United Kingdom", "GB", "GBP", "£2.49/mo"),
        Country("Canada", "CA", "CAD", "CA$3.99/mo"),
        Country("Australia", "AU", "AUD", "A$4.49/mo"),
        Country("Ireland", "IE", "EUR", "€2.99/mo"),
        Country("Germany", "DE", "EUR", "€2.99/mo"),
        Country("France", "FR", "EUR", "€2.99/mo"),
        Country("Spain", "ES", "EUR", "€2.99/mo"),
        Country("Italy", "IT", "EUR", "€2.99/mo"),
        Country("Netherlands", "NL", "EUR", "€2.99/mo"),
        Country("India", "IN", "INR", "₹199/mo"),
        Country("Singapore", "SG", "SGD", "S$3.98/mo"),
        Country("Malaysia", "MY", "MYR", "RM12.90/mo"),
        Country("Indonesia", "ID", "IDR", "Rp44,900/mo"),
        Country("Thailand", "TH", "THB", "฿99/mo"),
        Country("Vietnam", "VN", "VND", "₫59,000/mo"),
        Country("Japan", "JP", "JPY", "¥450/mo"),
        Country("South Korea", "KR", "KRW", "₩3,900/mo"),
        Country("China", "CN", "CNY", "¥21/mo"),
        Country("Hong Kong", "HK", "HKD", "HK$23/mo"),
        Country("Taiwan", "TW", "TWD", "NT$95/mo"),
        Country("New Zealand", "NZ", "NZD", "NZ$4.99/mo"),
        Country("United Arab Emirates", "AE", "AED", "AED 11/mo"),
        Country("Saudi Arabia", "SA", "SAR", "SAR 11/mo"),
        Country("Mexico", "MX", "MXN", "MX$49/mo"),
        Country("Brazil", "BR", "BRL", "R$14.90/mo"),
        Country("Argentina", "AR", "ARS", "ARS 2,500/mo"),
        Country("South Africa", "ZA", "ZAR", "R55/mo"),
        Country("Nigeria", "NG", "NGN", "₦3,800/mo"),
        Country("Kenya", "KE", "KES", "KSh 330/mo"),
        Country("Egypt", "EG", "EGP", "E£120/mo"),
        Country("Israel", "IL", "ILS", "₪11/mo"),
        Country("Turkey", "TR", "TRY", "₺90/mo"),
        Country("Poland", "PL", "PLN", "zł12/mo"),
        Country("Sweden", "SE", "SEK", "kr35/mo"),
        Country("Norway", "NO", "NOK", "kr35/mo"),
        Country("Switzerland", "CH", "CHF", "CHF 3/mo"),
        Country("Austria", "AT", "EUR", "€2.99/mo"),
        Country("Belgium", "BE", "EUR", "€2.99/mo"),
        Country("Portugal", "PT", "EUR", "€2.99/mo"),
        Country("Greece", "GR", "EUR", "€2.99/mo"),
        Country("Denmark", "DK", "DKK", "kr22/mo"),
        Country("Finland", "FI", "EUR", "€2.99/mo"),
        Country("Chile", "CL", "CLP", "CL$2,900/mo"),
        Country("Colombia", "CO", "COP", "COL$12,000/mo"),
        Country("Peru", "PE", "PEN", "S/11/mo"),
        Country("Other", "ZZ", "USD", "$2.99/mo"),
    )

    fun byIso(iso: String): Country =
        ALL.find { it.iso.equals(iso, ignoreCase = true) } ?: ALL.last()

    /**
     * Best-effort country detection without any permission: device locale
     * first, timezone as a sanity check. Never wrong by force — the wizard
     * always lets the user correct it.
     */
    fun detect(): Country {
        val localeCountry = try {
            Locale.getDefault().country.uppercase()
        } catch (e: Exception) { "" }
        if (localeCountry.length == 2) {
            val match = ALL.find { it.iso == localeCountry && it.iso != "ZZ" }
            if (match != null) return match
        }
        // Timezone fallback: map common zones to countries.
        val tz = try { TimeZone.getDefault().id } catch (e: Exception) { "" }
        val tzMatch = when {
            "Manila" in tz -> "PH"
            "Singapore" in tz -> "SG"
            "Kuala_Lumpur" in tz -> "MY"
            "Jakarta" in tz -> "ID"
            "Bangkok" in tz -> "TH"
            "Tokyo" in tz -> "JP"
            "Seoul" in tz -> "KR"
            "Dubai" in tz -> "AE"
            "London" in tz -> "GB"
            "New_York" in tz || "Chicago" in tz || "Los_Angeles" in tz -> "US"
            else -> null
        }
        return tzMatch?.let { byIso(it) } ?: byIso("PH")
    }
}
