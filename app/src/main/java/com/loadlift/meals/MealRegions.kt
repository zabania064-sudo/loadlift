package com.loadlift.meals

/**
 * Region model for meal seeding and price estimates. Countries map to one
 * region; the region drives which meals are suggested and which price table
 * applies. Estimates are honestly labeled in the UI — they are planning
 * aids, not market data.
 */
object MealRegions {

    /** Region keys. */
    const val SEA = "SEA"   // Southeast Asia
    const val EA = "EA"     // East Asia
    const val SA = "SA"     // South Asia
    const val NA = "NA"     // North America
    const val EU = "EU"     // Europe (EU)
    const val UK = "UK"     // UK + Ireland
    const val ME = "ME"     // Middle East
    const val WA = "WA"     // West Africa
    const val EAF = "EAF"   // East / Southern Africa
    const val LAT = "LAT"   // Latin America
    const val OC = "OC"     // Oceania

    val NAMES = mapOf(
        SEA to "Southeast Asia", EA to "East Asia", SA to "South Asia",
        NA to "North America", EU to "Europe", UK to "UK & Ireland",
        ME to "Middle East", WA to "West Africa", EAF to "East & Southern Africa",
        LAT to "Latin America", OC to "Oceania"
    )

    /** ISO-3166 → region. */
    private val COUNTRY_REGION = mapOf(
        "PH" to SEA, "ID" to SEA, "MY" to SEA, "TH" to SEA, "VN" to SEA, "SG" to SEA,
        "JP" to EA, "KR" to EA, "CN" to EA, "HK" to EA, "TW" to EA,
        "IN" to SA,
        "US" to NA, "CA" to NA,
        "DE" to EU, "FR" to EU, "ES" to EU, "IT" to EU, "NL" to EU,
        "AT" to EU, "BE" to EU, "PT" to EU, "GR" to EU, "FI" to EU,
        "PL" to EU, "SE" to EU, "NO" to EU, "DK" to EU, "CH" to EU,
        "GB" to UK, "IE" to UK,
        "AE" to ME, "SA" to ME, "IL" to ME, "TR" to ME, "EG" to ME,
        "NG" to WA,
        "KE" to EAF, "ZA" to EAF,
        "MX" to LAT, "BR" to LAT, "AR" to LAT, "CL" to LAT, "CO" to LAT, "PE" to LAT,
        "AU" to OC, "NZ" to OC,
    )

    fun forCountry(iso: String): String =
        COUNTRY_REGION[iso.uppercase()] ?: NA

    fun nameOf(region: String): String = NAMES[region] ?: region
}
