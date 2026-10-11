package com.loadlift.notify

import android.content.Context
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.exp

/**
 * Smart v2 — on-device BERT intent classifier.
 *
 * Loads bert_intent.tflite + vocab.txt from assets (lazy, once). Runs the
 * WordPiece tokenizer + TFLite interpreter on the sanitized notification text.
 *
 * Returns null when the model is missing or inference fails — the caller
 * falls back to the keyword scaffold. Raw text never leaves this object.
 */
class BertClassifier private constructor(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var tokenizer: WordPieceTokenizer? = null

    data class Result(val intent: NotificationIntent, val confidence: Float)

    companion object {
        private const val TAG = "BertClassifier"
        private const val MODEL = "bert_intent.tflite"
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

        @Volatile private var instance: BertClassifier? = null

        fun get(context: Context): BertClassifier =
            instance ?: synchronized(this) {
                instance ?: BertClassifier(context.applicationContext).also { instance = it }
            }
    }

    /** True if the model assets exist and loaded. */
    fun isAvailable(): Boolean = ensureLoaded()

    @Synchronized
    private fun ensureLoaded(): Boolean {
        if (interpreter != null) return true
        return try {
            val assets = context.assets
            // Vocab first — cheap; model second.
            val vocab = mutableMapOf<String, Int>()
            assets.open(VOCAB).bufferedReader().useLines { lines ->
                lines.forEachIndexed { i, line -> vocab[line.trim()] = i }
            }
            if (vocab.isEmpty()) return false
            tokenizer = WordPieceTokenizer(vocab)
            val modelBuffer = loadModelFile()
            interpreter = Interpreter(modelBuffer)
            Log.i(TAG, "BERT intent model loaded (vocab=${vocab.size})")
            true
        } catch (e: Exception) {
            Log.w(TAG, "BERT model unavailable, using keyword fallback: ${e.message}")
            interpreter = null
            tokenizer = null
            false
        }
    }

    private fun loadModelFile(): MappedByteBuffer {
        val fd = context.assets.openFd(MODEL)
        FileInputStream(fd.fileDescriptor).use { stream ->
            val channel = stream.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        }
    }

    /** Classify sanitized text. Null on any failure (caller falls back). */
    fun classify(sanitized: String): Result? {
        if (!ensureLoaded()) return null
        return try {
            val tok = tokenizer ?: return null
            val interp = interpreter ?: return null
            val (ids, mask) = tok.encode(sanitized, MAX_LEN)

            // Model takes [input_ids, attention_mask] as int32 [1, 64].
            val inputIds = arrayOf(ids)
            val attentionMask = arrayOf(mask)
            val output = Array(1) { FloatArray(LABELS.size) }
            interp.runForMultipleInputsOutputs(
                arrayOf(inputIds, attentionMask),
                mapOf(0 to output)
            )

            val probs = softmax(output[0])
            val best = probs.indices.maxByOrNull { probs[it] } ?: return null
            Result(LABELS[best], probs[best])
        } catch (e: Exception) {
            Log.w(TAG, "BERT inference failed: ${e.message}")
            null
        }
    }

    private fun softmax(logits: FloatArray): FloatArray {
        val max = logits.maxOrNull() ?: 0f
        val exps = logits.map { exp((it - max).toDouble()).toFloat() }
        val sum = exps.sum()
        return exps.map { it / sum }.toFloatArray()
    }
}
