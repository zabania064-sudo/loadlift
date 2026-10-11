package com.loadlift.notify

import android.content.Context
import android.content.pm.PackageManager

/**
 * Smart v2 — heuristic bill extraction (framework §5).
 *
 * Runs IN MEMORY on raw notification text, BEFORE [Sanitizer] redacts amounts.
 * Only parsed values (merchant name, minor-unit amount, day of month) leave this
 * object — raw text is never stored, logged, or returned.
 */
object BillExtractor {

    enum class Confidence { HIGH, MEDIUM }

    data class BillCandidate(
        val merchant: String,
        val amountMinor: Long,
        val currencyCode: String,   // ISO 4217, detected from the text
        val dueDay: Int?,          // null when the text states no date
        val confidence: Confidence
    )

    // Symbols and ISO codes we recognize. $ → USD and ¥ → JPY are defaults;
    // ambiguous cases (AUD, CNY…) are left for the user to correct on the
    // detail screen.
    private val SYMBOL_CURRENCY = mapOf(
        "₱" to "PHP", "$" to "USD", "€" to "EUR", "£" to "GBP",
        "₹" to "INR", "¥" to "JPY", "₩" to "KRW"
    )
    private val ISO_CURRENCIES = setOf(
        "PHP", "USD", "EUR", "GBP", "INR", "JPY", "KRW", "AUD", "CAD",
        "SGD", "MYR", "THB", "IDR", "VND", "AED", "SAR", "CNY", "HKD",
        "TWD", "NZD", "CHF", "SEK", "NOK", "DKK"
    )
    // No minor units (no centavos equivalent).
    private val ZERO_DECIMAL = setOf("JPY", "KRW", "VND")

    // "₱2,500.50" / "PHP 2500" / "$89.99" / "€45,50" / "¥1,200"
    // Note: \$ is regex-escaped — a bare $ means "end of input".
    private val AMOUNT = Regex(
        """(₱|\$|€|£|₹|¥|₩|PHP|USD|EUR|GBP|INR|JPY|KRW|AUD|CAD|SGD|MYR|THB|IDR|VND|AED|SAR|CNY|HKD|TWD|NZD|CHF|SEK|NOK|DKK)\s*(\d[\d.,\s]*\d|\d)""",
        RegexOption.IGNORE_CASE)
    // "due on the 15th" / "due Oct 15" / "due: 15/10"
    private val DUE_DAY_WORD = Regex("""due[^.]{0,40}?\b(\d{1,2})(?:st|nd|rd|th)?\b""",
        RegexOption.IGNORE_CASE)
    private val DUE_MONTH_DAY = Regex(
        """\b(\d{1,2})\s*(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)""",
        RegexOption.IGNORE_CASE)
    private val DUE_SLASH = Regex("""\b(\d{1,2})/(\d{1,2})(?:/\d{2,4})?\b""")

    // "Your Meralco bill" / "Your electric bill" → merchant name.
    private val MERCHANT_IN_TEXT = Regex(
        """your\s+([A-Za-z][A-Za-z .&'-]{1,30}?)\s+bill\b""",
        RegexOption.IGNORE_CASE)

    /**
     * Returns a candidate only when there is enough signal to act on:
     * merchant + amount are required; due day is a bonus.
     * HIGH = merchant + amount + due day. MEDIUM = merchant + amount.
     */
    fun extract(context: Context, pkg: String, rawText: String): BillCandidate? {
        val money = extractMoney(rawText) ?: return null
        val merchant = merchantFromText(rawText) ?: merchantName(context, pkg) ?: return null
        val dueDay = extractDueDay(rawText)
        return BillCandidate(
            merchant = merchant,
            amountMinor = money.amountMinor,
            currencyCode = money.currencyCode,
            dueDay = dueDay,
            confidence = if (dueDay != null) Confidence.HIGH else Confidence.MEDIUM
        )
    }

    private fun merchantFromText(raw: String): String? {
        val m = MERCHANT_IN_TEXT.find(raw) ?: return null
        return m.groupValues[1].trim().take(40).takeIf { it.length >= 2 }
    }

    private data class Money(val amountMinor: Long, val currencyCode: String)

    private fun extractMoney(raw: String): Money? {
        val m = AMOUNT.find(raw) ?: return null
        val token = m.groupValues[1]
        val currency = SYMBOL_CURRENCY[token]
            ?: token.uppercase().takeIf { it in ISO_CURRENCIES }
            ?: return null
        val minor = parseMinorUnits(m.groupValues[2], currency) ?: return null
        return Money(minor, currency).takeIf { minor > 0 }
    }

    /**
     * Locale-safe number parsing. The LAST separator is the decimal mark
     * ("1,200.50" and "1.200,50" both → 120050); a lone comma followed by
     * exactly 3 digits is a thousands separator ("2,480" → 248000).
     */
    private fun parseMinorUnits(raw: String, currency: String): Long? {
        val s = raw.trim()
        val lastDot = s.lastIndexOf('.')
        val lastComma = s.lastIndexOf(',')
        val intPart: String
        val fracPart: String
        when {
            lastDot > lastComma -> {
                intPart = s.substring(0, lastDot)
                fracPart = s.substring(lastDot + 1)
            }
            lastComma > lastDot -> {
                val after = s.substring(lastComma + 1)
                if (after.length in 1..2 && after.all { it.isDigit() }) {
                    intPart = s.substring(0, lastComma)   // decimal comma: "45,50"
                    fracPart = after
                } else {
                    intPart = s                            // thousands: "2,480"
                    fracPart = ""
                }
            }
            else -> { intPart = s; fracPart = "" }
        }
        val major = intPart.replace(Regex("[.,\\s]"), "").toLongOrNull() ?: return null
        if (currency in ZERO_DECIMAL) return major   // ¥1,200 → 1200 minor units
        val minor = fracPart.replace(Regex("\\D"), "")
            .padEnd(2, '0').take(2).toLongOrNull() ?: 0
        return major * 100 + minor
    }

    private fun extractDueDay(raw: String): Int? {
        DUE_DAY_WORD.find(raw)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 1..31 }?.let { return it }
        DUE_MONTH_DAY.find(raw)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 1..31 }?.let { return it }
        DUE_SLASH.find(raw)?.let {
            // Ambiguous dd/mm vs mm/dd — take the first group only when it
            // looks like a day someone would write first in PH (d/m).
            val first = it.groupValues[1].toIntOrNull()
            if (first != null && first in 1..31) return first
        }
        return null
    }

    private fun merchantName(context: Context, pkg: String): String? {
        return try {
            val pm = context.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
                .trim().take(40).takeIf { it.isNotBlank() }
        } catch (e: PackageManager.NameNotFoundException) {
            pkg.substringAfterLast(".").takeIf { it.isNotBlank() }
        }
    }
}
