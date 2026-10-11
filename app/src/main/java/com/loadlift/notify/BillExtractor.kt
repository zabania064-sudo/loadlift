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
        val dueDay: Int?,          // null when the text states no date
        val confidence: Confidence
    )

    // ₱2,500.50 / PHP 2500 / ₱ 1,200
    private val AMOUNT = Regex("""(?:₱|PHP)\s*([\d,]+(?:\.\d{1,2})?)""",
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
        val amountMinor = extractAmount(rawText) ?: return null
        val merchant = merchantFromText(rawText) ?: merchantName(context, pkg) ?: return null
        val dueDay = extractDueDay(rawText)
        return BillCandidate(
            merchant = merchant,
            amountMinor = amountMinor,
            dueDay = dueDay,
            confidence = if (dueDay != null) Confidence.HIGH else Confidence.MEDIUM
        )
    }

    private fun merchantFromText(raw: String): String? {
        val m = MERCHANT_IN_TEXT.find(raw) ?: return null
        return m.groupValues[1].trim().take(40).takeIf { it.length >= 2 }
    }

    private fun extractAmount(raw: String): Long? {
        val m = AMOUNT.find(raw) ?: return null
        val digits = m.groupValues[1].replace(",", "")
        val major = digits.substringBefore(".")
        val minor = digits.substringAfter(".", "").padEnd(2, '0').take(2)
        val minorUnits = (major.toLongOrNull() ?: return null) * 100 +
                (minor.toLongOrNull() ?: 0)
        return minorUnits.takeIf { it > 0 }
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
