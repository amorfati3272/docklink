package com.example.ui.components

import java.util.Locale

enum class T9Language(
    val code: String,
    val nativeLabel: String
) {
    EN("EN", "English"),
    TR("TR", "Türkçe"),
    DE("DE", "Deutsch"),
    ES("ES", "Español"),
    FR("FR", "Français");

    fun locale(): Locale = when (this) {
        EN -> Locale.ENGLISH
        TR -> Locale.forLanguageTag("tr-TR")
        DE -> Locale.GERMAN
        ES -> Locale.forLanguageTag("es-ES")
        FR -> Locale.FRENCH
    }
}

enum class T9ShiftState {
    OFF,
    SHIFT,
    CAPS_LOCK
}

internal fun nextShiftStateOnTap(
    current: T9ShiftState,
    nowMs: Long,
    lastTapMs: Long,
    doubleTapWindowMs: Long = 450L
): T9ShiftState {
    val isRapidSecondTap = lastTapMs > 0L && (nowMs - lastTapMs) <= doubleTapWindowMs
    return when (current) {
        T9ShiftState.OFF -> T9ShiftState.SHIFT
        T9ShiftState.SHIFT -> if (isRapidSecondTap) T9ShiftState.CAPS_LOCK else T9ShiftState.OFF
        T9ShiftState.CAPS_LOCK -> T9ShiftState.OFF
    }
}

internal data class T9KeySpec(
    val digit: String,
    val letters: String,
    val cycleChars: String,
    val tag: String
)

/**
 * Classic T9 key layouts: printed keycap legends always stay clean (ABC, DEF, GHI...),
 * while locale-specific accented/special characters live inside [T9KeySpec.cycleChars]
 * (for multi-tap) and in [T9PredictiveEngine] (for predictive text).
 */
internal fun t9RowsForLanguage(language: T9Language): List<List<T9KeySpec>> = when (language) {
    T9Language.EN -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
            T9KeySpec("2", "ABC", "abc2", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI", "ghi4", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO", "mno6", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7", "t9_key_7"),
            T9KeySpec("8", "TUV", "tuv8", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.TR -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
            T9KeySpec("2", "ABC", "abc2ç", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI", "ghi4ğı", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO", "mno6ö", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7ş", "t9_key_7"),
            T9KeySpec("8", "TUV", "tuv8ü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.DE -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
            T9KeySpec("2", "ABC", "abc2ä", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI", "ghi4", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO", "mno6ö", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7ß", "t9_key_7"),
            T9KeySpec("8", "TUV", "tuv8ü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.ES -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1¿¡@", "t9_key_1"),
            T9KeySpec("2", "ABC", "abc2á", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3é", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI", "ghi4í", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO", "mno6ñó", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7", "t9_key_7"),
            T9KeySpec("8", "TUV", "tuv8úü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.FR -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
            T9KeySpec("2", "ABC", "abc2àâç", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3éèêë", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI", "ghi4îï", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO", "mno6ô", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7", "t9_key_7"),
            T9KeySpec("8", "TUV", "tuv8ùûü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
}

internal fun applyT9CharCase(
    ch: Char,
    shiftState: T9ShiftState,
    language: T9Language
): String {
    if (shiftState == T9ShiftState.OFF || !ch.isLetter()) return ch.toString()
    return ch.toString().uppercase(language.locale())
}

internal fun applyT9WordCase(
    word: String,
    shiftState: T9ShiftState,
    language: T9Language
): String {
    if (word.isEmpty()) return word
    val loc = language.locale()
    return when (shiftState) {
        T9ShiftState.OFF -> word
        T9ShiftState.SHIFT -> {
            val first = word.substring(0, 1).uppercase(loc)
            first + word.substring(1)
        }
        T9ShiftState.CAPS_LOCK -> word.uppercase(loc)
    }
}

/**
 * Self-contained offline T9 predictive dictionary engine supporting EN, TR, DE, ES, and FR.
 */
internal object T9PredictiveEngine {

    private data class WordEntry(val word: String, val signature: String, val rank: Int)

    private data class LanguageIndex(
        val allEntries: List<WordEntry>,
        val exactBySignature: Map<String, List<WordEntry>>
    )

    private fun charToDigit(ch: Char): Char? = when (ch.lowercaseChar()) {
        'a', 'b', 'c', 'ç', 'ä', 'á', 'à', 'â', 'ã' -> '2'
        'd', 'e', 'f', 'é', 'è', 'ê', 'ë' -> '3'
        'g', 'ğ', 'h', 'i', 'ı', 'İ', 'í', 'î', 'ï' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'ñ', 'o', 'ö', 'ó', 'ò', 'ô', 'õ', 'œ' -> '6'
        'p', 'q', 'r', 's', 'ş', 'ß' -> '7'
        't', 'u', 'ü', 'ú', 'ù', 'û', 'v' -> '8'
        'w', 'x', 'y', 'z', 'ÿ' -> '9'
        else -> null
    }

    fun wordToDigits(word: String): String = buildString {
        for (ch in word) {
            val d = charToDigit(ch) ?: continue
            append(d)
        }
    }

    private fun buildIndex(words: List<String>): LanguageIndex {
        val entries = words.mapIndexedNotNull { idx, raw ->
            val clean = raw.trim()
            val sig = wordToDigits(clean)
            if (clean.isEmpty() || sig.isEmpty()) null else WordEntry(clean, sig, idx)
        }
        val exactMap = entries.groupBy { it.signature }
        return LanguageIndex(allEntries = entries, exactBySignature = exactMap)
    }

    private val INDICES: Map<T9Language, LanguageIndex> by lazy {
        mapOf(
            T9Language.EN to buildIndex(T9Dictionaries.EN_WORDS),
            T9Language.TR to buildIndex(T9Dictionaries.TR_WORDS),
            T9Language.DE to buildIndex(T9Dictionaries.DE_WORDS),
            T9Language.ES to buildIndex(T9Dictionaries.ES_WORDS),
            T9Language.FR to buildIndex(T9Dictionaries.FR_WORDS)
        )
    }

    fun predict(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8
    ): List<String> {
        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()

        val index = INDICES[language] ?: return listOf(cleanDigits)
        val exact = index.exactBySignature[cleanDigits]
            .orEmpty()
            .map { applyT9WordCase(it.word, shiftState, language) }

        val prefix = if (exact.size < maxResults) {
            index.allEntries
                .asSequence()
                .filter { it.signature.length > cleanDigits.length && it.signature.startsWith(cleanDigits) }
                .sortedWith(compareBy<WordEntry> { it.signature.length }.thenBy { it.rank })
                .map { applyT9WordCase(it.word, shiftState, language) }
                .take(maxResults)
                .toList()
        } else {
            emptyList()
        }

        val combined = LinkedHashSet<String>()
        combined.addAll(exact)
        combined.addAll(prefix)

        if (combined.isEmpty()) {
            val fallback = buildString {
                for (d in cleanDigits) {
                    append(
                        when (d) {
                            '2' -> 'a'
                            '3' -> 'd'
                            '4' -> 'g'
                            '5' -> 'j'
                            '6' -> 'm'
                            '7' -> 'p'
                            '8' -> 't'
                            '9' -> 'w'
                            else -> d
                        }
                    )
                }
            }
            combined.add(applyT9WordCase(fallback, shiftState, language))
        }

        if (combined.size < maxResults) {
            combined.add(cleanDigits)
        }
        return combined.take(maxResults)
    }
}
