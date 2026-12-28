package com.example.ui.components

/**
 * High-frequency offline predictive word dictionaries for EN, TR, DE, ES, and FR.
 * Each language contains 6,600 clean, conversational/frequency-ranked words (33,000 total),
 * split into modular files for fast incremental compilation and safe JVM string chunk sizes.
 */
internal object T9Dictionaries {

    private fun parseWords(vararg chunks: String): List<String> {
        val seen = LinkedHashSet<String>(7000)
        for (chunk in chunks) {
            val trimmed = chunk.trim()
            if (trimmed.isEmpty()) continue
            var start = 0
            val len = trimmed.length
            while (start < len) {
                while (start < len && trimmed[start].isWhitespace()) start++
                if (start >= len) break
                var end = start
                while (end < len && !trimmed[end].isWhitespace()) end++
                seen.add(trimmed.substring(start, end))
                start = end
            }
        }
        return ArrayList(seen)
    }

    val EN_WORDS: List<String> by lazy { parseWords(T9DictEn.CHUNK_A, T9DictEn.CHUNK_B, T9DictEn.CHUNK_C) }
    val TR_WORDS: List<String> by lazy { parseWords(T9DictTr.CHUNK_A, T9DictTr.CHUNK_B, T9DictTr.CHUNK_C) }
    val DE_WORDS: List<String> by lazy { parseWords(T9DictDe.CHUNK_A, T9DictDe.CHUNK_B, T9DictDe.CHUNK_C) }
    val ES_WORDS: List<String> by lazy { parseWords(T9DictEs.CHUNK_A, T9DictEs.CHUNK_B, T9DictEs.CHUNK_C) }
    val FR_WORDS: List<String> by lazy { parseWords(T9DictFr.CHUNK_A, T9DictFr.CHUNK_B, T9DictFr.CHUNK_C) }
}
