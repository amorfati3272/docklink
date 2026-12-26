package com.example.ui.components

import java.util.Locale

/**
 * Supported 3x4 and reduced-keypad text input systems shared by the Control tab
 * and the DockLink Android system IME keyboard.
 */
enum class KeypadInputSystem(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    T9("t9", "T9 Predictive", "T9", "Dictionary word match from 1 tap per letter"),
    ABC("abc", "Multi-Tap ABC", "ABC", "Classic tap-to-cycle letters & accents"),
    ITAP("itap", "iTap", "iTap", "Inline prefix auto-completion (Space accepts)"),
    LETTERWISE("letterwise", "LetterWise", "LW", "Contextual letter probability without word lock-in"),
    EZITEXT("ezitext", "eZiText", "eZi", "Greedy word completion + next-word prediction"),
    SURETYPE("suretype", "SureType", "Sure", "BlackBerry-style 5-column reduced QWERTY");

    companion object {
        fun fromId(id: String?): KeypadInputSystem =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) }
                ?: T9
    }
}

internal data class SureTypeKeySpec(
    val id: String,
    val label: String,
    val subLabel: String,
    val chars: String,
    val tag: String
)

/**
 * 5-column SureType reduced-QWERTY layout.
 * Accented characters for TR/DE/ES/FR are folded into their base key signature.
 */
internal fun sureTypeRows(): List<List<SureTypeKeySpec>> = listOf(
    listOf(
        SureTypeKeySpec("qw", "QW", "1", "qw", "sure_key_qw"),
        SureTypeKeySpec("er", "ER", "2", "eréèêë", "sure_key_er"),
        SureTypeKeySpec("ty", "TY", "3", "ty", "sure_key_ty"),
        SureTypeKeySpec("ui", "UI", "4", "uiüúùûıíîï", "sure_key_ui"),
        SureTypeKeySpec("op", "OP", "5", "opöóòô", "sure_key_op")
    ),
    listOf(
        SureTypeKeySpec("as", "AS", "6", "asäáàâşß", "sure_key_as"),
        SureTypeKeySpec("df", "DF", "7", "df", "sure_key_df"),
        SureTypeKeySpec("gh", "GH", "8", "ghğ", "sure_key_gh"),
        SureTypeKeySpec("jk", "JK", "9", "jk", "sure_key_jk"),
        SureTypeKeySpec("l", "L", "0", "l", "sure_key_l")
    ),
    listOf(
        SureTypeKeySpec("zx", "ZX", ".", "zx", "sure_key_zx"),
        SureTypeKeySpec("cv", "CV", ",", "cvç", "sure_key_cv"),
        SureTypeKeySpec("bn", "BN", "?", "bnñ", "sure_key_bn"),
        SureTypeKeySpec("m", "M", "!", "m", "sure_key_m")
    )
)

internal fun sureTypeKeyForChar(ch: Char): String? = when (ch.lowercaseChar()) {
    'q', 'w' -> "q"
    'e', 'é', 'è', 'ê', 'ë', 'r' -> "e"
    't', 'y', 'ÿ' -> "t"
    'u', 'ü', 'ú', 'ù', 'û', 'i', 'ı', 'İ', 'í', 'î', 'ï' -> "u"
    'o', 'ö', 'ó', 'ò', 'ô', 'õ', 'œ', 'p' -> "o"
    'a', 'ä', 'á', 'à', 'â', 'ã', 's', 'ş', 'ß' -> "a"
    'd', 'f' -> "d"
    'g', 'ğ', 'h' -> "g"
    'j', 'k' -> "j"
    'l' -> "l"
    'z', 'x' -> "z"
    'c', 'ç', 'v' -> "c"
    'b', 'n', 'ñ' -> "b"
    'm' -> "m"
    else -> null
}

/**
 * Unified offline prediction facade for T9, iTap, LetterWise, eZiText, and SureType.
 * Uses only the bundled [T9Dictionaries] for all 5 supported languages (EN, TR, DE, ES, FR).
 */
internal object KeypadSystemEngine {

    private data class WordEntry(
        val word: String,
        val t9Sig: String,
        val sureSig: String,
        val rank: Int
    )

    private data class LanguageModel(
        val entries: List<WordEntry>,
        val t9Exact: Map<String, List<WordEntry>>,
        val sureExact: Map<String, List<WordEntry>>,
        val unigram: Map<Char, Int>,
        val bigram: Map<String, Int>,
        val trigram: Map<String, Int>
    )

    private fun wordsFor(language: T9Language): List<String> = when (language) {
        T9Language.EN -> T9Dictionaries.EN_WORDS
        T9Language.TR -> T9Dictionaries.TR_WORDS
        T9Language.DE -> T9Dictionaries.DE_WORDS
        T9Language.ES -> T9Dictionaries.ES_WORDS
        T9Language.FR -> T9Dictionaries.FR_WORDS
    }

    private fun wordToSureTypeSignature(word: String): String = buildString {
        for (ch in word) {
            val k = sureTypeKeyForChar(ch) ?: continue
            append(k)
        }
    }

    private fun buildModel(language: T9Language): LanguageModel {
        val rawWords = wordsFor(language)
        val loc = language.locale()
        val entries = ArrayList<WordEntry>(rawWords.size)
        val unigram = HashMap<Char, Int>()
        val bigram = HashMap<String, Int>()
        val trigram = HashMap<String, Int>()

        rawWords.forEachIndexed { idx, raw ->
            val clean = raw.trim()
            if (clean.isEmpty()) return@forEachIndexed
            val t9Sig = T9PredictiveEngine.wordToDigits(clean)
            val sureSig = wordToSureTypeSignature(clean)
            if (t9Sig.isNotEmpty() && sureSig.isNotEmpty()) {
                entries.add(WordEntry(clean, t9Sig, sureSig, idx))
            }

            // Higher-priority conversational words carry more weight in LetterWise n-gram stats.
            val weight = when {
                idx < 80 -> 14
                idx < 250 -> 8
                idx < 600 -> 4
                else -> 2
            }
            val padded = "^${clean.lowercase(loc)}$"
            for (i in 1 until padded.length) {
                val ch = padded[i]
                if (ch != '$') {
                    unigram[ch] = (unigram[ch] ?: 0) + weight
                }
                val bg = padded.substring(i - 1, i + 1)
                bigram[bg] = (bigram[bg] ?: 0) + weight
                if (i >= 2) {
                    val tg = padded.substring(i - 2, i + 1)
                    trigram[tg] = (trigram[tg] ?: 0) + weight
                }
            }
        }

        return LanguageModel(
            entries = entries,
            t9Exact = entries.groupBy { it.t9Sig },
            sureExact = entries.groupBy { it.sureSig },
            unigram = unigram,
            bigram = bigram,
            trigram = trigram
        )
    }

    private val MODELS: Map<T9Language, LanguageModel> by lazy {
        T9Language.entries.associateWith { buildModel(it) }
    }

    private val NEXT_WORD_MAP: Map<T9Language, Map<String, List<String>>> = mapOf(
        T9Language.EN to mapOf(
            "i" to listOf("am", "will", "have", "can", "think", "need"),
            "you" to listOf("are", "can", "have", "want", "know", "need"),
            "we" to listOf("are", "can", "will", "have", "need", "should"),
            "the" to listOf("best", "next", "new", "same", "first", "app"),
            "to" to listOf("be", "do", "go", "get", "make", "see"),
            "in" to listOf("the", "my", "this", "time", "a", "one"),
            "on" to listOf("the", "my", "time", "it", "this", "your"),
            "for" to listOf("the", "you", "me", "now", "this", "a"),
            "is" to listOf("a", "the", "good", "great", "not", "ready"),
            "are" to listOf("you", "we", "they", "good", "ready", "here"),
            "how" to listOf("are", "is", "to", "can", "about", "much"),
            "what" to listOf("is", "are", "do", "about", "time", "you"),
            "thank" to listOf("you", "god", "so"),
            "thanks" to listOf("for", "a", "so", "again"),
            "good" to listOf("morning", "night", "idea", "job", "time", "to"),
            "see" to listOf("you", "it", "the", "that", "what"),
            "please" to listOf("send", "check", "open", "wait", "let", "help"),
            "hello" to listOf("how", "world", "everyone", "there")
        ),
        T9Language.TR to mapOf(
            "ben" to listOf("de", "bir", "şimdi", "bunu", "iyiyim"),
            "sen" to listOf("de", "ne", "nasıl", "iyi", "bunu"),
            "çok" to listOf("güzel", "iyi", "teşekkür", "sağol", "fazla"),
            "iyi" to listOf("günler", "akşamlar", "geceler", "ki", "oldu"),
            "ne" to listOf("var", "oldu", "zaman", "kadar", "yapıyorsun"),
            "merhaba" to listOf("nasıl", "arkadaşlar", "herkese", "bugün"),
            "teşekkür" to listOf("ederim", "ediyorum", "ler"),
            "tamam" to listOf("olur", "hemen", "şimdi", "teşekkürler"),
            "bir" to listOf("şey", "saniye", "dakika", "tane", "az"),
            "bu" to listOf("çok", "kadar", "güzel", "yüzden", "arada")
        ),
        T9Language.DE to mapOf(
            "ich" to listOf("bin", "habe", "kann", "will", "denke", "brauche"),
            "du" to listOf("bist", "hast", "kannst", "willst", "weißt"),
            "wir" to listOf("sind", "haben", "können", "wollen", "gehen"),
            "wie" to listOf("geht", "spät", "viel", "ist", "kann"),
            "guten" to listOf("morgen", "tag", "abend", "nacht"),
            "vielen" to listOf("dank", "grüße"),
            "danke" to listOf("sehr", "für", "dir", "schön"),
            "das" to listOf("ist", "war", "kann", "geht", "stimmt")
        ),
        T9Language.ES to mapOf(
            "hola" to listOf("cómo", "qué", "todos", "buenos"),
            "cómo" to listOf("estás", "está", "te", "va"),
            "qué" to listOf("tal", "pasa", "hora", "haces", "bien"),
            "buenos" to listOf("días", "tardes", "noches"),
            "muchas" to listOf("gracias"),
            "gracias" to listOf("por", "amigo", "todo"),
            "yo" to listOf("estoy", "soy", "tengo", "puedo", "quiero"),
            "está" to listOf("bien", "listo", "aquí", "muy", "todo")
        ),
        T9Language.FR to mapOf(
            "je" to listOf("suis", "vais", "peux", "veux", "pense", "crois"),
            "tu" to listOf("es", "as", "peux", "veux", "vas"),
            "nous" to listOf("sommes", "avons", "pouvons", "allons"),
            "bonjour" to listOf("comment", "à", "tous", "et"),
            "merci" to listOf("beaucoup", "pour", "bien"),
            "très" to listOf("bien", "bon", "vite", "joli"),
            "comment" to listOf("ça", "vas", "allez", "faire"),
            "cest" to listOf("bien", "bon", "super", "vrai", "moi")
        )
    )

    private val DEFAULT_STARTERS: Map<T9Language, List<String>> = mapOf(
        T9Language.EN to listOf("the", "I", "to", "is", "yes", "ok"),
        T9Language.TR to listOf("merhaba", "evet", "tamam", "çok", "iyi", "bir"),
        T9Language.DE to listOf("hallo", "ich", "ja", "danke", "gut", "und"),
        T9Language.ES to listOf("hola", "sí", "gracias", "bien", "que", "no"),
        T9Language.FR to listOf("bonjour", "oui", "merci", "bien", "je", "le")
    )

    /**
     * Predicts words for [KeypadInputSystem.T9], [KeypadInputSystem.ITAP], and
     * [KeypadInputSystem.EZITEXT].
     * - T9 prioritizes exact matches then shortest completions.
     * - iTap ranks the most frequent prefix completion strongly so Space accepts inline text.
     * - eZiText greedily favors the highest-priority word starting with [digits].
     */
    fun predictDigits(
        digits: String,
        system: KeypadInputSystem,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8
    ): List<String> = when (system) {
        KeypadInputSystem.T9 -> T9PredictiveEngine.predict(digits, language, shiftState, maxResults)
        KeypadInputSystem.ITAP -> predictITap(digits, language, shiftState, maxResults)
        KeypadInputSystem.EZITEXT -> predictEZiText(digits, language, shiftState, maxResults)
        else -> T9PredictiveEngine.predict(digits, language, shiftState, maxResults)
    }

    /**
     * iTap style: exact matches first, then highest-priority completions (even longer ones)
     * so common words auto-complete quickly from just 2-3 taps.
     */
    fun predictITap(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8
    ): List<String> {
        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()
        val model = MODELS[language] ?: return listOf(cleanDigits)

        val exact = model.t9Exact[cleanDigits].orEmpty()
        val completions = model.entries
            .asSequence()
            .filter { it.t9Sig.length > cleanDigits.length && it.t9Sig.startsWith(cleanDigits) }
            .sortedWith(compareBy<WordEntry> { it.rank }.thenBy { it.t9Sig.length })
            .take(maxResults)
            .toList()

        val combined = LinkedHashSet<String>()
        // iTap keeps the best exact match first, followed immediately by top completion(s).
        if (exact.isNotEmpty()) {
            combined.add(applyT9WordCase(exact.first().word, shiftState, language))
        }
        if (completions.isNotEmpty()) {
            combined.add(applyT9WordCase(completions.first().word, shiftState, language))
        }
        exact.drop(1).forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }
        completions.drop(1).forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }

        if (combined.isEmpty()) {
            return T9PredictiveEngine.predict(cleanDigits, language, shiftState, maxResults)
        }
        if (combined.size < maxResults) {
            combined.add(cleanDigits)
        }
        return combined.take(maxResults)
    }

    /**
     * eZiText style: greedy word-completion ranking where top frequency prefix matches
     * surface first alongside exact matches.
     */
    fun predictEZiText(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8
    ): List<String> {
        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()
        val model = MODELS[language] ?: return listOf(cleanDigits)

        val greedy = model.entries
            .asSequence()
            .filter { it.t9Sig.startsWith(cleanDigits) }
            .sortedWith(
                compareBy<WordEntry> { if (it.t9Sig == cleanDigits) 0 else 1 }
                    .thenBy { it.rank }
                    .thenBy { it.t9Sig.length }
            )
            .take(maxResults)
            .map { applyT9WordCase(it.word, shiftState, language) }
            .toList()

        if (greedy.isEmpty()) {
            return T9PredictiveEngine.predict(cleanDigits, language, shiftState, maxResults)
        }
        val combined = LinkedHashSet<String>(greedy)
        if (combined.size < maxResults) {
            combined.add(cleanDigits)
        }
        return combined.take(maxResults)
    }

    /**
     * LetterWise style: ranks every character assigned to [digit] using trigram, bigram,
     * and unigram probabilities conditioned on the trailing characters in [prefix].
     */
    fun predictLetterWiseChoices(
        prefix: String,
        digit: String,
        language: T9Language,
        shiftState: T9ShiftState
    ): List<String> {
        val spec = t9RowsForLanguage(language)
            .flatten()
            .firstOrNull { it.digit == digit }
            ?: return listOf(digit)

        val model = MODELS[language]
        val loc = language.locale()
        val letters = spec.cycleChars.filter { it.isLetter() }
        val nonLetters = spec.cycleChars.filter { !it.isLetter() }

        val cleanPrefix = prefix.lowercase(loc).takeLast(2)
        val prev1 = cleanPrefix.lastOrNull() ?: '^'
        val prev2 = if (cleanPrefix.length >= 2) cleanPrefix[cleanPrefix.length - 2] else null

        val rankedLetters = letters
            .mapIndexed { idx, ch ->
                val lower = ch.lowercaseChar()
                val tgCount = if (model != null && prev2 != null) {
                    model.trigram["$prev2$prev1$lower"] ?: 0
                } else 0
                val bgCount = if (model != null) {
                    model.bigram["$prev1$lower"] ?: 0
                } else 0
                val ugCount = if (model != null) {
                    model.unigram[lower] ?: 0
                } else 0
                // Prefer ASCII base letters on exact ties.
                val asciiBonus = if (lower.code in 'a'.code..'z'.code) 1 else 0
                val totalScore = (tgCount * 100_000L) + (bgCount * 1_000L) + ugCount + asciiBonus
                Triple(ch, totalScore, idx)
            }
            .sortedWith(compareByDescending<Triple<Char, Long, Int>> { it.second }.thenBy { it.third })
            .map { applyT9CharCase(it.first, shiftState, language) }

        return rankedLetters + nonLetters.map { it.toString() }
    }

    /**
     * SureType 5-column reduced-QWERTY prediction from a sequence of key IDs
     * (each char mapped via [sureTypeKeyForChar]).
     */
    fun predictSureType(
        keySequence: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8
    ): List<String> {
        val cleanSig = keySequence.lowercase(Locale.ROOT).filter { it in 'a'..'z' }
        if (cleanSig.isEmpty()) return emptyList()
        val model = MODELS[language] ?: return listOf(cleanSig)

        val exact = model.sureExact[cleanSig]
            .orEmpty()
            .sortedBy { it.rank }
            .map { applyT9WordCase(it.word, shiftState, language) }

        val prefix = if (exact.size < maxResults) {
            model.entries
                .asSequence()
                .filter { it.sureSig.length > cleanSig.length && it.sureSig.startsWith(cleanSig) }
                .sortedWith(compareBy<WordEntry> { it.sureSig.length }.thenBy { it.rank })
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
            combined.add(applyT9WordCase(cleanSig, shiftState, language))
        }
        return combined.take(maxResults)
    }

    /**
     * Next-word suggestions shown after committing a word in eZiText (and optionally in SureType/IME).
     */
    fun predictNextWord(
        previousWord: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 6
    ): List<String> {
        val key = previousWord.trim().lowercase(language.locale())
        val mapped = NEXT_WORD_MAP[language]?.get(key)
        val raw = if (!mapped.isNullOrEmpty()) mapped else DEFAULT_STARTERS[language].orEmpty()
        return raw.take(maxResults).map { applyT9WordCase(it, shiftState, language) }
    }
}
