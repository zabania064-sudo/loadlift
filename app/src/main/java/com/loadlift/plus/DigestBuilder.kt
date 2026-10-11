package com.loadlift.plus

import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.OccasionEntity
import com.loadlift.data.db.ReminderEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Synthesis digest (Plus): one smart daily summary combining bills,
 * reminders, and occasions. Fully on-device — templates + heuristics, no
 * AI API, no network, no cost. Deterministic and private by design.
 */
object DigestBuilder {

    data class Input(
        val bills: List<BillEntity>,
        val reminders: List<ReminderEntity>,
        val occasions: List<OccasionEntity>,
        val currency: String,
        val now: Long = System.currentTimeMillis()
    )

    /** Returns 1–3 sentences, or a quiet-day line when nothing is pressing. */
    fun build(input: Input): String {
        val sentences = mutableListOf<String>()
        billSentence(input)?.let { sentences.add(it) }
        reminderSentence(input)?.let { sentences.add(it) }
        occasionSentence(input)?.let { sentences.add(it) }
        if (sentences.isEmpty()) {
            return "Nothing urgent on the horizon. Enjoy the quiet — I'll keep watch."
        }
        return sentences.joinToString(" ")
    }

    private fun billSentence(input: Input): String? {
        val now = Calendar.getInstance().apply { timeInMillis = input.now }
        val today = now.get(Calendar.DAY_OF_MONTH)
        val dueSoon = input.bills.filter { !it.isPaid && it.dueDay >= today && it.dueDay - today <= 7 }
        if (dueSoon.isEmpty()) return null
        // Group totals by currency for correctness.
        val byCurrency = dueSoon.groupBy { it.currencyCode }
        val parts = byCurrency.map { (cur, bs) ->
            val total = bs.sumOf { it.amountMinor }
            "${bs.size} bill${if (bs.size > 1) "s" else ""} (${formatTotal(total, cur)})"
        }
        val urgent = dueSoon.filter { it.dueDay - today <= 2 }
        val base = "${parts.joinToString(" + ")} due this week."
        return if (urgent.isNotEmpty()) {
            val names = urgent.take(2).joinToString(" and ") { it.name }
            "$base ${names} ${if (urgent.size == 1) "needs" else "need"} attention first."
        } else base
    }

    private fun reminderSentence(input: Input): String? {
        val upcoming = input.reminders.filter {
            it.state in listOf("SCHEDULED", "SNOOZED") &&
                    it.triggerAt in input.now..input.now + 48 * 3600_000L
        }.sortedBy { it.triggerAt }
        if (upcoming.isEmpty()) return null
        val first = upcoming.first()
        val cal = Calendar.getInstance().apply { timeInMillis = first.triggerAt }
        val whenStr = when {
            isToday(cal, input.now) ->
                "today at ${fmtTime(first.triggerAt)}"
            isTomorrow(cal, input.now) ->
                "tomorrow at ${fmtTime(first.triggerAt)}"
            else -> "on ${fmtDay(first.triggerAt)}"
        }
        val extra = if (upcoming.size > 1) " (+${upcoming.size - 1} more)" else ""
        return "Reminder: ${first.title} $whenStr$extra."
    }

    private fun occasionSentence(input: Input): String? {
        val now = Calendar.getInstance().apply { timeInMillis = input.now }
        val upcoming = input.occasions.mapNotNull { occ ->
            val daysAway = daysUntil(occ.month, occ.day, now)
            if (daysAway in 0..14) occ to daysAway else null
        }.sortedBy { it.second }
        if (upcoming.isEmpty()) return null
        val (occ, days) = upcoming.first()
        val kind = occ.type.lowercase().replaceFirstChar(Char::titlecase)
        val whenStr = when (days) {
            0 -> "today"
            1 -> "tomorrow"
            else -> "in $days days (${dayName(occ.month, occ.day)})"
        }
        val extra = if (upcoming.size > 1) " (+${upcoming.size - 1} more coming up)" else ""
        return "$kind: ${occ.name} $whenStr$extra."
    }

    // -- helpers --------------------------------------------------------

    private fun formatTotal(minor: Long, currency: String): String {
        // Simple major-unit formatting; MoneyFormat lives in ui, keep this
        // dependency-free for testability.
        val symbols = mapOf(
            "PHP" to "₱", "USD" to "$", "EUR" to "€", "GBP" to "£",
            "JPY" to "¥", "INR" to "₹", "KRW" to "₩"
        )
        val sym = symbols[currency] ?: "$currency "
        return if (currency in setOf("JPY", "KRW", "VND")) "$sym$minor"
        else "$sym${"%,.2f".format(minor / 100.0)}"
    }

    private fun isToday(cal: Calendar, now: Long): Boolean {
        val n = Calendar.getInstance().apply { timeInMillis = now }
        return cal.get(Calendar.YEAR) == n.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR)
    }

    private fun isTomorrow(cal: Calendar, now: Long): Boolean {
        val n = Calendar.getInstance().apply { timeInMillis = now + 24 * 3600_000L }
        return cal.get(Calendar.YEAR) == n.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == n.get(Calendar.DAY_OF_YEAR)
    }

    private fun fmtTime(at: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(at))

    private fun fmtDay(at: Long): String =
        SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(at))

    private fun dayName(month: Int, day: Int): String {
        val c = Calendar.getInstance().apply {
            set(Calendar.MONTH, month - 1); set(Calendar.DAY_OF_MONTH, day)
        }
        return SimpleDateFormat("EEEE", Locale.getDefault()).format(c.time)
    }

    private fun daysUntil(month: Int, day: Int, now: Calendar): Int {
        val target = (now.clone() as Calendar).apply {
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val today = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        var diff = ((target.timeInMillis - today.timeInMillis) / 86400_000L).toInt()
        if (diff < 0) {
            // Already passed this year — count to next year's occurrence.
            target.add(Calendar.YEAR, 1)
            diff = ((target.timeInMillis - today.timeInMillis) / 86400_000L).toInt()
        }
        return diff
    }
}
