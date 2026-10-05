package com.loadlift.notify

/**
 * In-memory sanitization (framework §3.1). Runs INSIDE onNotificationPosted,
 * before classification or storage. Raw notification text:
 *   1. is processed here in memory,
 *   2. is NEVER logged,
 *   3. is NEVER persisted — only [SemanticToken]s reach the database.
 */
object Sanitizer {
    // 16-digit card runs first: otherwise the 4–6 digit pattern would eat the groups.
    private val CARD = Regex("""\b\d{4}[- ]\d{4}[- ]\d{4}[- ]\d{4}\b""")
    private val AMOUNT = Regex("""(\$|₱|¥|€|£|₹)\s*\d+(?:[.,]\d{1,2})?""")
    private val CODE = Regex("""\b\d{4,6}\b""")

    fun sanitize(raw: String): String =
        raw.replace(CARD, "[REDACTED_CARD]")
            .replace(AMOUNT, "[AMOUNT]")
            .replace(CODE, "[REDACTED_CODE]")
}
