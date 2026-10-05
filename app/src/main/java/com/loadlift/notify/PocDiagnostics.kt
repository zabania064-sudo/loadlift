package com.loadlift.notify

import android.content.Context

/**
 * PoC-only diagnostics: records whether the listener service ever fired and
 * the last error seen on the DB path. Surfaced on the diagnostics screen so
 * failures are visible instead of silent. Not part of the product.
 */
object PocDiagnostics {
    private const val PREFS = "loadlift_poc_diag"
    private const val KEY_LAST_FIRED = "last_fired"
    private const val KEY_LAST_ERROR = "last_error"

    fun markFired(context: Context) {
        prefs(context).edit().putLong(KEY_LAST_FIRED, System.currentTimeMillis()).apply()
    }

    fun markError(context: Context, t: Throwable) {
        val msg = "${t.javaClass.simpleName}: ${t.message}".take(300)
        prefs(context).edit().putString(KEY_LAST_ERROR, msg).apply()
    }

    fun clearError(context: Context) {
        prefs(context).edit().remove(KEY_LAST_ERROR).apply()
    }

    fun lastFired(context: Context): Long =
        prefs(context).getLong(KEY_LAST_FIRED, 0L)

    fun lastError(context: Context): String? =
        prefs(context).getString(KEY_LAST_ERROR, null)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
