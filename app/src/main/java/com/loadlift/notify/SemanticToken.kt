package com.loadlift.notify

/** Coarse intent classes. ML Kit Entity Extraction refines these in Phase 2. */
enum class NotificationIntent {
    BILL_DUE,
    REMINDER,
    PROMO,
    AUTH_CODE, // detected so it can be IGNORED — never stored
    OTHER
}

/**
 * The only thing notification ingestion may persist (framework §3.1).
 * Example: "Your VECO bill of ₱2,500 due Oct 15" →
 *   SemanticToken(BILL_DUE, merchant="VECO", dayOfMonth=15, sourcePackage="com.veconline").
 */
data class SemanticToken(
    val intent: NotificationIntent,
    val merchant: String?,
    val dayOfMonth: Int?,
    val sourcePackage: String,
    val receivedAt: Long = System.currentTimeMillis(),
    /** BERT confidence 0..1, or null when the keyword fallback classified it. */
    val confidence: Float? = null
)
