package com.loadlift.notify

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Notification ingestion (framework §3.3).
 *
 * System-bound service — no foreground service needed. Pipeline per notification:
 *   raw text (memory) → [Sanitizer] → classify → [SemanticToken] → Room.
 * Raw and sanitized strings go out of scope in this method and are never stored.
 *
 * Android 15+ may redact sensitive bodies before we see them: blank text falls
 * back to package/source metadata only — the classifier must tolerate that.
 */
class LoadLiftNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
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

        val sanitized = Sanitizer.sanitize("$rawTitle $rawText")
        val token = classify(pkg, sanitized)
        if (token.intent != NotificationIntent.AUTH_CODE) {
            persist(token)
        }
        // rawTitle, rawText, sanitized: out of scope here. Never stored, never logged.
    }

    private fun handleMetadataOnly(pkg: String) {
        // Phase 2: package-based heuristics for redacted notifications.
    }

    private fun classify(pkg: String, sanitized: String): SemanticToken {
        // Phase 1: keyword scaffold. ML Kit Entity Extraction lands in Phase 2.
        val lower = sanitized.lowercase()
        val intent = when {
            listOf("otp", "verification code", "one-time").any { it in lower } ->
                NotificationIntent.AUTH_CODE
            listOf("bill", "due", "payment due", "invoice").any { it in lower } ->
                NotificationIntent.BILL_DUE
            else -> NotificationIntent.OTHER
        }
        return SemanticToken(intent, merchant = null, dayOfMonth = null, sourcePackage = pkg)
    }

    private fun persist(token: SemanticToken) {
        // Phase 2: write via DbWriteQueue into NotificationTokenDao.
        // Stubbed in the skeleton so the module compiles standalone.
    }
}
