package com.loadlift.ui

import java.text.NumberFormat
import java.util.Locale

/** Formats minor units (centavos) into a human amount string. */
object MoneyFormat {
    private val symbols = mapOf(
        "PHP" to "₱", "USD" to "$", "EUR" to "€",
        "GBP" to "£", "JPY" to "¥", "INR" to "₹"
    )

    fun format(amountMinor: Long, currencyCode: String): String {
        val symbol = symbols[currencyCode] ?: currencyCode
        val zeroDecimal = currencyCode in setOf("JPY", "KRW", "VND")
        val major = if (zeroDecimal) amountMinor.toDouble() else amountMinor / 100.0
        val nf = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = if (zeroDecimal) 0 else 2
            maximumFractionDigits = if (zeroDecimal) 0 else 2
        }
        return "$symbol${nf.format(major)}"
    }

    /** Parses "2450.50" into 245050 minor units. Returns null on bad input. */
    fun parseToMinor(input: String): Long? = parseToMinor(input, "PHP")

    fun parseToMinor(input: String, currencyCode: String): Long? {
        val major = input.trim().toDoubleOrNull() ?: return null
        if (major < 0) return null
        return if (currencyCode in setOf("JPY", "KRW", "VND")) major.toLong()
        else (major * 100).toLong()
    }
}
