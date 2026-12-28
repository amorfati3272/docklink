package com.example.ui.components

import com.example.ime.ImePersonalDictionary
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

    private val MID_WORD_CONTRACTIONS: Map<T9Language, Map<String, List<String>>> = mapOf(
        T9Language.EN to mapOf(
            "36618" to listOf("don't"),
            "22618" to listOf("can't"),
            "96618" to listOf("won't"),
            "4817" to listOf("it's"),
            "416" to listOf("I'm"),
            "4155" to listOf("I'll"),
            "4183" to listOf("I've"),
            "413" to listOf("I'd"),
            "968173" to listOf("you're"),
            "968155" to listOf("you'll"),
            "968183" to listOf("you've"),
            "93173" to listOf("we're"),
            "93155" to listOf("we'll"),
            "93183" to listOf("we've"),
            "8439173" to listOf("they're"),
            "8439183" to listOf("they've"),
            "842817" to listOf("that's"),
            "942817" to listOf("what's"),
            "8437317" to listOf("there's"),
            "437317" to listOf("here's"),
            "53817" to listOf("let's"),
            "343618" to listOf("didn't"),
            "3637618" to listOf("doesn't"),
            "47618" to listOf("isn't"),
            "273618" to listOf("aren't"),
            "927618" to listOf("wasn't"),
            "9373618" to listOf("weren't"),
            "4283618" to listOf("haven't"),
            "427618" to listOf("hasn't"),
            "26853618" to listOf("couldn't"),
            "96853618" to listOf("wouldn't"),
            "746853618" to listOf("shouldn't"),
            "4317" to listOf("he's"),
            "74317" to listOf("she's"),
            "94617" to listOf("who's"),
            "9437317" to listOf("where's")
        ),
        T9Language.FR to mapOf(
            "21378" to listOf("c'est"),
            "5124" to listOf("j'ai"),
            "3186" to listOf("d'un"),
            "31863" to listOf("d'une"),
            "5166" to listOf("l'on"),
            "51328" to listOf("l'eau"),
            "78145" to listOf("qu'il"),
            "7813553" to listOf("qu'elle"),
            "61378" to listOf("n'est"),
            "7145" to listOf("s'il"),
            "5143873" to listOf("l'heure"),
            "5146663" to listOf("l'homme")
        ),
        T9Language.TR to mapOf(
            "47826285132" to listOf("İstanbul'da"),
            "4782628512" to listOf("İstanbul'a"),
            "265272132" to listOf("Ankara'da"),
            "265272192" to listOf("Ankara'ya"),
            "49647133" to listOf("İzmir'de"),
            "8875493133" to listOf("Türkiye'de"),
            "8875493193" to listOf("Türkiye'ye")
        )
    )

    fun hasMidWordMatch(digitsWithOne: String, language: T9Language, secondaryLanguage: T9Language? = null): Boolean {
        if (!digitsWithOne.contains('1')) return false
        val primary = MID_WORD_CONTRACTIONS[language]?.keys?.any { it.startsWith(digitsWithOne) } == true
        if (primary) return true
        val sec = secondaryLanguage?.let { secLang ->
            MID_WORD_CONTRACTIONS[secLang]?.keys?.any { it.startsWith(digitsWithOne) } == true
        } == true
        return sec
    }

    fun predict(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        // Smart Mid-Word Key 1 handling (contractions, apostrophes, hyphenated compounds)
        val rawMid = digits.filter { it in '1'..'9' }
        if (rawMid.contains('1') && rawMid.first() != '1') {
            return predictWithMidWordOne(rawMid, language, shiftState, maxResults, secondaryLanguage)
        }

        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()

        val primaryIndex = INDICES[language] ?: return listOf(cleanDigits)
        val secondaryIndex = secondaryLanguage?.takeIf { it != language }?.let { INDICES[it] }

        val combined = LinkedHashSet<String>()
        // Personal dictionary learned words always rank first!
        combined.addAll(ImePersonalDictionary.predictT9(cleanDigits, language, shiftState, maxResults = 4))

        val primaryExact = primaryIndex.exactBySignature[cleanDigits]
            .orEmpty()
            .map { applyT9WordCase(it.word, shiftState, language) }

        val secondaryExact = if (secondaryIndex != null && combined.size + primaryExact.size < maxResults) {
            secondaryIndex.exactBySignature[cleanDigits]
                .orEmpty()
                .map { applyT9WordCase(it.word, shiftState, secondaryLanguage) }
        } else {
            emptyList()
        }

        combined.addAll(primaryExact)
        combined.addAll(secondaryExact)

        if (combined.size < maxResults) {
            val primaryPrefix = primaryIndex.allEntries
                .asSequence()
                .filter { it.signature.length > cleanDigits.length && it.signature.startsWith(cleanDigits) }
                .sortedWith(compareBy<WordEntry> { it.signature.length }.thenBy { it.rank })
                .map { applyT9WordCase(it.word, shiftState, language) }
                .take(maxResults)
                .toList()
            combined.addAll(primaryPrefix)
        }

        if (secondaryIndex != null && combined.size < maxResults) {
            val secondaryPrefix = secondaryIndex.allEntries
                .asSequence()
                .filter { it.signature.length > cleanDigits.length && it.signature.startsWith(cleanDigits) }
                .sortedWith(compareBy<WordEntry> { it.signature.length }.thenBy { it.rank })
                .map { applyT9WordCase(it.word, shiftState, secondaryLanguage) }
                .take(maxResults)
                .toList()
            combined.addAll(secondaryPrefix)
        }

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

    internal fun predictWithMidWordOne(
        rawMid: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        val combined = LinkedHashSet<String>()

        fun collectContractions(lang: T9Language) {
            val map = MID_WORD_CONTRACTIONS[lang] ?: return
            map[rawMid]?.forEach { combined.add(applyT9WordCase(it, shiftState, lang)) }
            map.entries
                .asSequence()
                .filter { it.key.length > rawMid.length && it.key.startsWith(rawMid) }
                .sortedBy { it.key.length }
                .take(maxResults)
                .forEach { entry ->
                    entry.value.forEach { combined.add(applyT9WordCase(it, shiftState, lang)) }
                }
        }

        collectContractions(language)
        secondaryLanguage?.takeIf { it != language }?.let { collectContractions(it) }

        // Dynamic fallback: split at '1' and compose apostrophe & hyphen variants (e.g. Ankara'da, well-known)
        val splitIdx = rawMid.indexOf('1')
        val leftDigits = rawMid.substring(0, splitIdx)
        val rightDigits = rawMid.substring(splitIdx + 1).filter { it in '2'..'9' }
        val leftWords = predict(leftDigits, language, shiftState, maxResults = 3, secondaryLanguage = secondaryLanguage)
            .filter { it.any { c -> c.isLetter() } }
        if (rightDigits.isEmpty()) {
            leftWords.forEach { lw ->
                combined.add("$lw'")
                combined.add("$lw-")
            }
        } else {
            val rightWords = predict(rightDigits, language, T9ShiftState.OFF, maxResults = 3, secondaryLanguage = secondaryLanguage)
                .filter { it.any { c -> c.isLetter() } }
            for (lw in leftWords.take(2)) {
                for (rw in rightWords.take(2)) {
                    combined.add("$lw'$rw")
                }
            }
            if (leftWords.isNotEmpty() && rightWords.isNotEmpty()) {
                combined.add("${leftWords.first()}-${rightWords.first()}")
            }
        }
        return combined.take(maxResults)
    }
}
