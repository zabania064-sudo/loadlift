package com.loadlift.ui

import android.content.Context

/** All user prefs (mockup settings + onboarding). Single store, "loadlift_setup". */
object Prefs {
    private const val PREFS = "loadlift_setup"

    // Onboarding
    const val KEY_PERSONA = "persona"
    const val KEY_LOCATION = "location"   // legacy city string; superseded by KEY_COUNTRY
    const val KEY_COUNTRY = "country_iso"
    const val KEY_FAMILY = "family_size"

    // Household defaults
    const val KEY_BUDGET = "weekly_budget"
    const val KEY_SKILL = "cooking_skill"
    const val KEY_DIET = "dietary_needs"

    // Meals
    const val KEY_WEEKEND = "plan_weekend"

    // Alarms
    const val KEY_REPEAT = "alarm_repeat"
    const val KEY_RINGTONE = "alarm_ringtone"
    const val KEY_LEAD = "alarm_lead_min"

    val PERSONAS = listOf(
        "Mom" to "Running the household day to day",
        "Living alone" to "Everything lands on you",
        "Busy professional" to "Work eats the calendar",
        "Student" to "Classes, deadlines, tight budget"
    )
    // Legacy PH-city list — superseded by Countries.ALL. Kept so old
    // installs can migrate; new code uses KEY_COUNTRY.
    val LOCATIONS = listOf(
        "Quezon City, PH", "Makati, PH", "Cebu City, PH", "Davao City, PH",
        "Outside the Philippines"
    )
    val REPEATS = listOf("Every 5 min", "Every 15 min", "Every 30 min")
    val RINGTONES = listOf("Default chime", "Gentle", "Urgent")
    val SKILLS = listOf("Beginner — teach me", "Okay — keep it simple", "Confident — full detail")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getString(ctx: Context, key: String, def: String): String =
        prefs(ctx).getString(key, def) ?: def

    fun setString(ctx: Context, key: String, value: String) =
        prefs(ctx).edit().putString(key, value).apply()

    fun getInt(ctx: Context, key: String, def: Int): Int =
        prefs(ctx).getInt(key, def)

    fun setInt(ctx: Context, key: String, value: Int) =
        prefs(ctx).edit().putInt(key, value).apply()

    fun getBoolean(ctx: Context, key: String, def: Boolean): Boolean =
        prefs(ctx).getBoolean(key, def)

    fun setBoolean(ctx: Context, key: String, value: Boolean) =
        prefs(ctx).edit().putBoolean(key, value).apply()

    /** The user's country. Auto-detected from the device on first read so the
        app is never PH-locked; the wizard and Settings let the user correct it. */
    fun country(ctx: Context): Country {
        val stored = getString(ctx, KEY_COUNTRY, "")
        if (stored.isNotBlank()) return Countries.byIso(stored)
        val detected = Countries.detect()
        setString(ctx, KEY_COUNTRY, detected.iso)
        return detected
    }

    fun setCountry(ctx: Context, iso: String) = setString(ctx, KEY_COUNTRY, iso)
}
