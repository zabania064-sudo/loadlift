package com.loadlift.notify

import android.content.Context
import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession

/**
 * Smart v2 — on-device BERT intent classifier.
 *
 * Loads bert_intent.onnx + vocab.txt from assets (lazy, once). Runs the
 * WordPiece tokenizer + ONNX Runtime on the sanitized notification text.
 *
 * Returns null when the model is missing or inference fails — the caller
 * falls back to the keyword scaffold. Raw text never leaves this object.
 */
class BertClassifier private constructor(private val context: Context) {

    private var session: OrtSession? = null
    private var tokenizer: WordPieceTokenizer? = null

    data class Result(val intent: NotificationIntent, val confidence: Float)

    companion object {
        private const val TAG = "BertClassifier"
        private const val MODEL = "bert_intent.onnx"
        private const val VOCAB = "vocab.txt"
        private const val MAX_LEN = 64

        // Training label order — must match the fine-tuned model.
        private val LABELS = listOf(
            NotificationIntent.BILL_DUE,
            NotificationIntent.REMINDER,
            NotificationIntent.PROMO,
            NotificationIntent.AUTH_CODE,
            NotificationIntent.OTHER
        )

        /**
         * Temperature scaling (see bert-data/calibrate_hard.py, temperature.txt).
         * T=1.05 tuned on the hard-case calibration set: softens slightly
         * overconfident logits so the 65% gate means ~65%. Retune if the
         * model is retrained.
         */
        private const val TEMPERATURE = 1.05f

        @Volatile private var instance: BertClassifier? = null

        fun get(context: Context): BertClassifier =
            instance ?: synchronized(this) {
                instance ?: BertClassifier(context.applicationContext).also { instance = it }
            }
    }

    @Synchronized
    private fun ensureLoaded(): Boolean {
        if (session != null) return true
        return try {
            val assets = context.assets
            val vocab = mutableMapOf<String, Int>()
            assets.open(VOCAB).bufferedReader().useLines { lines ->
                lines.forEachIndexed { i, line -> vocab[line.trim()] = i }
            }
            if (vocab.isEmpty()) return false
            tokenizer = WordPieceTokenizer(vocab)
            val modelBytes = assets.open(MODEL).readBytes()
            val env = OrtEnvironment.getEnvironment()
            session = env.createSession(modelBytes)
            Log.i(TAG, "BERT intent model loaded (vocab=${vocab.size})")
            true
        } catch (e: Exception) {
            Log.w(TAG, "BERT model unavailable, using keyword fallback: ${e.message}")
            session = null
            tokenizer = null
            false
        }
    }

    /** Classify sanitized text. Null on any failure (caller falls back). */
    fun classify(sanitized: String): Result? {
        if (!ensureLoaded()) return null
        var inputIds: OnnxTensor? = null
        var mask: OnnxTensor? = null
        return try {
            val tok = tokenizer ?: return null
            val sess = session ?: return null
            val env = OrtEnvironment.getEnvironment()
            val (ids, maskArr) = tok.encode(sanitized, MAX_LEN)

            // ONNX model takes int64 [1, 64].
            val idsLong = Array(1) { LongArray(MAX_LEN) { ids[it].toLong() } }
            val maskLong = Array(1) { LongArray(MAX_LEN) { maskArr[it].toLong() } }
            inputIds = OnnxTensor.createTensor(env, idsLong)
            mask = OnnxTensor.createTensor(env, maskLong)

            val inputs = mapOf(
                "input_ids" to inputIds,
                "attention_mask" to mask
            )
            sess.run(inputs).use { results ->
                val logits = (results[0].value as Array<FloatArray>)[0]
                val scaled = FloatArray(logits.size) { i -> logits[i] / TEMPERATURE }
                val probs = softmax(scaled)
                val best = probs.indices.maxByOrNull { probs[it] } ?: return null
                Result(LABELS[best], probs[best])
            }
        } catch (e: Exception) {
            Log.w(TAG, "BERT inference failed: ${e.message}")
            null
        } finally {
            try { inputIds?.close() } catch (e: Exception) { }
            try { mask?.close() } catch (e: Exception) { }
        }
    }

    private fun softmax(logits: FloatArray): FloatArray {
        val max = logits.maxOrNull() ?: 0f
        val exps = logits.map { kotlin.math.exp((it - max).toDouble()).toFloat() }
        val sum = exps.sum()
        return exps.map { it / sum }.toFloatArray()
    }
}
