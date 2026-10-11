package com.loadlift.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.NotificationTokenEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Notification ingestion (framework §3.3).
 *
 * System-bound service — no foreground service needed. Pipeline per notification:
 *   raw text (memory) → [Sanitizer] → classify → [SemanticToken] → encrypted Room.
 * Raw and sanitized strings go out of scope in this method and are never stored.
 *
 * Android 15+ may redact sensitive bodies before we see them: blank text falls
 * back to package/source metadata only — the classifier must tolerate that.
 */
class LoadLiftNotificationListener : NotificationListenerService() {

    private val writeScope = CoroutineScope(SupervisorJob() + DbWriteQueue.dispatcher)

    override fun onDestroy() {
        writeScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        PocDiagnostics.markFired(this)
        val pkg = sbn.packageName ?: return
        // TODO(framework §5): verify sender package against an allowlist to blunt
        //  spoofed-notification / data-poisoning attacks.

        val extras = sbn.notification.extras
        val rawTitle = extras.getCharSequence("android.title")?.toString().orEmpty()
        val rawText = extras.getCharSequence("android.text")?.toString().orEmpty()

        if (rawTitle.isBlank() && rawText.isBlank()) {
            handleMetadataOnly(pkg)
            return
        }

        // BERT inference runs here (background); raw strings stay in memory only.
        writeScope.launch {
            val sanitized = Sanitizer.sanitize("$rawTitle $rawText")
            val token = classify(pkg, sanitized)
            if (token.intent != NotificationIntent.AUTH_CODE) {
                persist(token)
            }
            // Smart v2: bill auto-detection. Extraction runs on the RAW text in
            // memory (amounts are redacted by the Sanitizer above); only the
            // parsed candidate leaves this method.
            // Hardened: confidence gate + per-package cooldown on NEW bills.
            if (token.intent == NotificationIntent.BILL_DUE) {
                val confident = (token.confidence ?: 1f) >= CONFIDENCE_GATE
                if (confident) {
                    val candidate = BillExtractor.extract(this@LoadLiftNotificationListener, pkg, "$rawTitle $rawText")
                    if (candidate != null) {
                        upsertDetectedBill(candidate, pkg)
                    }
                }
            }
            // rawTitle, rawText, sanitized: out of scope here. Never stored, never logged.
        }
    }

    /**
     * Dedupe: an unpaid bill from the same merchant + app is a new reading of
     * the same bill — update it (no rate limit). Otherwise this is a new bill,
     * gated by the per-package cooldown so one noisy app can't flood bills.
     */
    private suspend fun upsertDetectedBill(
        candidate: BillExtractor.BillCandidate, pkg: String
    ) {
        runCatching {
            val dao = DatabaseProvider.get(this).billDao()
            val existing = dao.unpaid().find {
                it.name.equals(candidate.merchant, ignoreCase = true) &&
                        it.sourcePackage == pkg
            }
            if (existing != null) {
                dao.upsert(
                    existing.copy(
                        amountMinor = candidate.amountMinor,
                        dueDay = candidate.dueDay ?: existing.dueDay,
                        detectedAt = System.currentTimeMillis(),
                        isAutoDetected = true,
                        confidence = candidate.confidence.name
                    )
                )
            } else {
                if (!rateLimitOk("$pkg|${candidate.merchant}")) {
                    Log.i(TAG, "auto-detect rate-limited for $pkg|${candidate.merchant}")
                    return@runCatching
                }
                dao.upsert(
                    com.loadlift.data.db.BillEntity(
                        name = candidate.merchant,
                        amountMinor = candidate.amountMinor,
                        currencyCode = candidate.currencyCode,
                        dueDay = candidate.dueDay ?: 1,
                        sourcePackage = pkg,
                        detectedAt = System.currentTimeMillis(),
                        isAutoDetected = true,
                        confidence = candidate.confidence.name
                    )
                )
            }
        }.onFailure {
            Log.w(TAG, "detected bill upsert failed")
        }
    }

    private fun handleMetadataOnly(pkg: String) {
        // Redacted body (Android 15+): persist only that *something* arrived.
        persist(SemanticToken(NotificationIntent.OTHER, merchant = null, dayOfMonth = null, sourcePackage = pkg))
    }

    private fun classify(pkg: String, sanitized: String): SemanticToken {
        // Smart v2: on-device BERT first; keyword scaffold as fallback when
        // the model is missing or inference fails.
        val bert = BertClassifier.get(this).classify(sanitized)
        val intent = bert?.intent ?: keywordIntent(sanitized)
        return SemanticToken(
            intent, merchant = null, dayOfMonth = null,
            sourcePackage = pkg, confidence = bert?.confidence
        )
    }

    private fun keywordIntent(sanitized: String): NotificationIntent {
        val lower = sanitized.lowercase()
        return when {
            listOf("otp", "verification code", "one-time").any { it in lower } ->
                NotificationIntent.AUTH_CODE
            listOf("bill", "due", "payment due", "invoice").any { it in lower } ->
                NotificationIntent.BILL_DUE
            else -> NotificationIntent.OTHER
        }
    }

    private fun persist(token: SemanticToken) {
        val entity = NotificationTokenEntity(
            intent = token.intent.name,
            merchant = token.merchant,
            dayOfMonth = token.dayOfMonth,
            sourcePackage = token.sourcePackage,
            receivedAt = token.receivedAt
        )
        writeScope.launch {
            runCatching {
                DatabaseProvider.get(this@LoadLiftNotificationListener).tokenDao().insert(entity)
                PocDiagnostics.clearError(this@LoadLiftNotificationListener)
            }.onFailure {
                // Never crash the listener over a write; record it for the diagnostics screen.
                PocDiagnostics.markError(this@LoadLiftNotificationListener, it)
                Log.w(TAG, "notification token write failed")
            }
        }
    }

    companion object {
        private const val TAG = "LoadLiftListener"
        /** Min BERT confidence to auto-create a bill (Grimm: 65% final). */
        private const val CONFIDENCE_GATE = 0.65f
        /** Per-package auto-detect cooldown (ms) — one noisy app can't flood bills. */
        private const val PACKAGE_COOLDOWN_MS = 60 * 60_000L
        private val lastDetectAt = mutableMapOf<String, Long>()
    }

    /**
     * Best-effort rate limit for auto-detection, keyed by package + merchant.
     * Dedupe in upsertDetectedBill already collapses repeat readings of the
     * same bill; this stops distinct-bill floods while letting different
     * billers from one package (or a test app) each through.
     */
    @Synchronized
    private fun rateLimitOk(key: String): Boolean {
        val now = System.currentTimeMillis()
        val last = lastDetectAt[key] ?: 0L
        if (now - last < PACKAGE_COOLDOWN_MS) return false
        lastDetectAt[key] = now
        return true
    }
}
