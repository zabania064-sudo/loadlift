package com.loadlift.ui

import android.app.Activity
import android.content.Context
import com.loadlift.R

/** Appearance setting from the mockup: Warm light / Soft dark / High contrast. */
object ThemePrefs {
    const val WARM = 0
    const val DARK = 1
    const val CONTRAST = 2

    private const val PREFS = "loadlift_setup"
    private const val KEY = "theme"

    fun get(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY, WARM)

    fun set(context: Context, theme: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY, theme).apply()
    }

    fun name(theme: Int): String = when (theme) {
        DARK -> "Soft dark"
        CONTRAST -> "High contrast"
        else -> "Warm light"
    }

    /** Call before super.onCreate() in every activity. */
    fun applyTo(activity: Activity) {
        activity.setTheme(
            when (get(activity)) {
                DARK -> R.style.Theme_LoadLift_Dark
                CONTRAST -> R.style.Theme_LoadLift_Contrast
                else -> R.style.Theme_LoadLift
            }
        )
    }
}
