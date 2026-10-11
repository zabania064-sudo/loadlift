package com.loadlift.notify

/**
 * WordPiece tokenizer for the on-device BERT intent classifier.
 *
 * Standard BERT tokenization: lowercase, split on whitespace/punctuation,
 * then greedy longest-match WordPiece segmentation. Vocab comes from the
 * model's vocab.txt asset.
 */
class WordPieceTokenizer(private val vocab: Map<String, Int>) {

    private val unkId = vocab["[UNK]"] ?: 100
    private val clsId = vocab["[CLS]"] ?: 101
    private val sepId = vocab["[SEP]"] ?: 102
    private val padId = vocab["[PAD]"] ?: 0

    /** Tokenize to fixed-length input ids + attention mask. */
    fun encode(text: String, maxLen: Int = 64): Pair<IntArray, IntArray> {
        val tokens = mutableListOf<Int>()
        tokens.add(clsId)
        for (piece in basicTokenize(text)) {
            tokens.addAll(wordpiece(piece))
            if (tokens.size >= maxLen - 1) break
        }
        tokens.add(sepId)

        val ids = IntArray(maxLen) { padId }
        val mask = IntArray(maxLen) { 0 }
        val len = tokens.size.coerceAtMost(maxLen)
        for (i in 0 until len) {
            ids[i] = tokens[i]
            mask[i] = 1
        }
        return ids to mask
    }

    private fun basicTokenize(text: String): List<String> {
        // Lowercase, split on whitespace, isolate punctuation.
        return text.lowercase()
            .split(Regex("\\s+"))
            .flatMap { word ->
                val out = mutableListOf<String>()
                val cur = StringBuilder()
                for (ch in word) {
                    if (ch.isLetterOrDigit()) {
                        cur.append(ch)
                    } else {
                        if (cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() }
                        out.add(ch.toString())
                    }
                }
                if (cur.isNotEmpty()) out.add(cur.toString())
                out
            }
            .filter { it.isNotBlank() }
    }

    private fun wordpiece(token: String): List<Int> {
        if (token.length > 100) return listOf(unkId)
        val ids = mutableListOf<Int>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var found: Int? = null
            while (start < end) {
                val piece = (if (start > 0) "##" else "") + token.substring(start, end)
                val id = vocab[piece]
                if (id != null) { found = id; break }
                end--
            }
            if (found == null) return listOf(unkId)
            ids.add(found)
            start = end
        }
        return ids
    }
}
