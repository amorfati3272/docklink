package com.example.ui.components

import androidx.annotation.StringRes
import com.example.R
import com.example.ime.ImePersonalDictionary
import java.util.Locale

/**
 * Supported 3x4 and reduced-keypad text input systems shared by the Control tab
 * and the DockLink Android system IME keyboard.
 */
enum class KeypadInputSystem(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    @param:StringRes val descRes: Int
) {
    T9("t9", "T9 Predictive", "T9", "Dictionary word match from 1 tap per letter", R.string.kbd_sys_desc_t9),
    ABC("abc", "Multi-Tap ABC", "ABC", "Classic tap-to-cycle letters & accents", R.string.kbd_sys_desc_abc),
    ITAP("itap", "iTap", "iTap", "Inline prefix auto-completion (Space accepts)", R.string.kbd_sys_desc_itap),
    LETTERWISE("letterwise", "LetterWise", "LW", "Contextual letter probability without word lock-in", R.string.kbd_sys_desc_letterwise),
    EZITEXT("ezitext", "eZiText", "eZi", "Greedy word completion + next-word prediction", R.string.kbd_sys_desc_ezitext),
    SURETYPE("suretype", "SureType", "Sure", "BlackBerry-style 5-column reduced QWERTY", R.string.kbd_sys_desc_suretype);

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

internal fun foldToQwertyAscii(ch: Char): Char? = when (ch.lowercaseChar()) {
    in 'a'..'z' -> ch.lowercaseChar()
    'ä', 'á', 'à', 'â', 'ã' -> 'a'
    'ç' -> 'c'
    'é', 'è', 'ê', 'ë' -> 'e'
    'ğ' -> 'g'
    'ı', 'İ', 'í', 'î', 'ï' -> 'i'
    'ñ' -> 'n'
    'ö', 'ó', 'ò', 'ô', 'õ', 'œ' -> 'o'
    'ş', 'ß' -> 's'
    'ü', 'ú', 'ù', 'û' -> 'u'
    'ÿ' -> 'y'
    else -> null
}

/**
 * Unified offline prediction facade for T9, iTap, LetterWise, eZiText, SureType,
 * QWERTY inline suggestions, and Glide / Swipe-to-Write typing.
 * Supports combined bilingual dictionaries with primary-language priority across EN, TR, DE, ES, FR.
 */
internal object KeypadSystemEngine {

    private data class WordEntry(
        val word: String,
        val ascii: String,
        val asciiCollapsed: String,
        val t9Sig: String,
        val sureSig: String,
        val sureCollapsed: String,
        val rank: Int
    )

    private data class LanguageModel(
        val entries: List<WordEntry>,
        val t9Exact: Map<String, List<WordEntry>>,
        val sureExact: Map<String, List<WordEntry>>,
        val byFirstAscii: Map<Char, List<WordEntry>>,
        val byFirstSure: Map<Char, List<WordEntry>>,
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

    private fun wordToSureTypeSignature(word: String): String = buildString(word.length) {
        for (ch in word) {
            val k = sureTypeKeyForChar(ch) ?: continue
            append(k)
        }
    }

    private fun wordToAscii(word: String): String = buildString(word.length) {
        for (ch in word) {
            val a = foldToQwertyAscii(ch) ?: continue
            append(a)
        }
    }

    private fun collapseConsecutive(s: String): String = buildString(s.length) {
        var prev = '\u0000'
        for (ch in s) {
            if (ch != prev) {
                append(ch)
                prev = ch
            }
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
            val ascii = wordToAscii(clean)
            if (t9Sig.isNotEmpty() && sureSig.isNotEmpty() && ascii.isNotEmpty()) {
                entries.add(
                    WordEntry(
                        word = clean,
                        ascii = ascii,
                        asciiCollapsed = collapseConsecutive(ascii),
                        t9Sig = t9Sig,
                        sureSig = sureSig,
                        sureCollapsed = collapseConsecutive(sureSig),
                        rank = idx
                    )
                )
            }

            // Higher-priority conversational words carry more weight in LetterWise n-gram stats.
            val weight = when {
                idx < 100 -> 14
                idx < 400 -> 8
                idx < 1200 -> 4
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
            byFirstAscii = entries.groupBy { it.asciiCollapsed.first() },
            byFirstSure = entries.groupBy { it.sureCollapsed.first() },
            unigram = unigram,
            bigram = bigram,
            trigram = trigram
        )
    }

    private val MODELS: Map<T9Language, LanguageModel> by lazy {
        T9Language.entries.associateWith { buildModel(it) }
    }

    private val QWERTY_NEIGHBORS: Map<Char, String> = mapOf(
        'q' to "wa", 'w' to "qeas", 'e' to "wrsd", 'r' to "etdf", 't' to "ryfg",
        'y' to "tugh", 'u' to "yihj", 'i' to "uojk", 'o' to "ipkl", 'p' to "ol",
        'a' to "qwsz", 's' to "qweadz", 'd' to "wersfx", 'f' to "ertdgc", 'g' to "rtyfhv",
        'h' to "tyugjb", 'j' to "yuihkn", 'k' to "uiojlm", 'l' to "iopk",
        'z' to "asx", 'x' to "zsdc", 'c' to "xdfv", 'v' to "cfgb", 'b' to "vghn",
        'n' to "bhjm", 'm' to "njk"
    )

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
            "hello" to listOf("how", "world", "everyone", "there"),
            "can" to listOf("you", "i", "we", "help", "do"),
            "let" to listOf("me", "us", "you", "it")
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
            "bu" to listOf("çok", "kadar", "güzel", "yüzden", "arada"),
            "kolay" to listOf("gelsin", "olur", "değil"),
            "sorun" to listOf("değil", "yok", "var"),
            "merak" to listOf("etme", "ediyorum", "ettim"),
            "görüşmek" to listOf("üzere", "için")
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

    fun predictDigits(
        digits: String,
        system: KeypadInputSystem,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8,
        secondaryLanguage: T9Language? = null
    ): List<String> = when (system) {
        KeypadInputSystem.T9 -> T9PredictiveEngine.predict(digits, language, shiftState, maxResults, secondaryLanguage)
        KeypadInputSystem.ITAP -> predictITap(digits, language, shiftState, maxResults, secondaryLanguage)
        KeypadInputSystem.EZITEXT -> predictEZiText(digits, language, shiftState, maxResults, secondaryLanguage)
        else -> T9PredictiveEngine.predict(digits, language, shiftState, maxResults, secondaryLanguage)
    }

    fun predictITap(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        if (digits.contains('1') && digits.first() != '1') {
            return T9PredictiveEngine.predict(digits, language, shiftState, maxResults, secondaryLanguage)
        }
        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()
        val primary = MODELS[language] ?: return listOf(cleanDigits)
        val secondary = secondaryLanguage?.takeIf { it != language }?.let { MODELS[it] }

        val pExact = primary.t9Exact[cleanDigits].orEmpty()
        val pCompletions = primary.entries
            .asSequence()
            .filter { it.t9Sig.length > cleanDigits.length && it.t9Sig.startsWith(cleanDigits) }
            .sortedWith(compareBy<WordEntry> { it.rank }.thenBy { it.t9Sig.length })
            .take(maxResults)
            .toList()

        val combined = LinkedHashSet<String>()
        combined.addAll(ImePersonalDictionary.predictT9(cleanDigits, language, shiftState, maxResults = 3))
        if (pExact.isNotEmpty()) {
            combined.add(applyT9WordCase(pExact.first().word, shiftState, language))
        }
        if (pCompletions.isNotEmpty()) {
            combined.add(applyT9WordCase(pCompletions.first().word, shiftState, language))
        }
        pExact.drop(1).forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }

        if (secondary != null && combined.size < maxResults) {
            val sExact = secondary.t9Exact[cleanDigits].orEmpty()
            sExact.forEach { combined.add(applyT9WordCase(it.word, shiftState, secondaryLanguage)) }
        }

        pCompletions.drop(1).forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }

        if (secondary != null && combined.size < maxResults) {
            secondary.entries
                .asSequence()
                .filter { it.t9Sig.length > cleanDigits.length && it.t9Sig.startsWith(cleanDigits) }
                .sortedWith(compareBy<WordEntry> { it.rank }.thenBy { it.t9Sig.length })
                .take(maxResults)
                .forEach { combined.add(applyT9WordCase(it.word, shiftState, secondaryLanguage)) }
        }

        if (combined.isEmpty()) {
            return T9PredictiveEngine.predict(cleanDigits, language, shiftState, maxResults, secondaryLanguage)
        }
        if (combined.size < maxResults) {
            combined.add(cleanDigits)
        }
        return combined.take(maxResults)
    }

    fun predictEZiText(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        if (digits.contains('1') && digits.first() != '1') {
            return T9PredictiveEngine.predict(digits, language, shiftState, maxResults, secondaryLanguage)
        }
        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()
        val primary = MODELS[language] ?: return listOf(cleanDigits)
        val secondary = secondaryLanguage?.takeIf { it != language }?.let { MODELS[it] }

        val combined = LinkedHashSet<String>()
        combined.addAll(ImePersonalDictionary.predictT9(cleanDigits, language, shiftState, maxResults = 3))
        primary.entries
            .asSequence()
            .filter { it.t9Sig.startsWith(cleanDigits) }
            .sortedWith(
                compareBy<WordEntry> { if (it.t9Sig == cleanDigits) 0 else 1 }
                    .thenBy { it.rank }
                    .thenBy { it.t9Sig.length }
            )
            .take(maxResults)
            .forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }

        if (secondary != null && combined.size < maxResults) {
            secondary.entries
                .asSequence()
                .filter { it.t9Sig.startsWith(cleanDigits) }
                .sortedWith(
                    compareBy<WordEntry> { if (it.t9Sig == cleanDigits) 0 else 1 }
                        .thenBy { it.rank }
                        .thenBy { it.t9Sig.length }
                )
                .take(maxResults)
                .forEach { combined.add(applyT9WordCase(it.word, shiftState, secondaryLanguage)) }
        }

        if (combined.isEmpty()) {
            return T9PredictiveEngine.predict(cleanDigits, language, shiftState, maxResults, secondaryLanguage)
        }
        if (combined.size < maxResults) {
            combined.add(cleanDigits)
        }
        return combined.take(maxResults)
    }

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
                val asciiBonus = if (lower.code in 'a'.code..'z'.code) 1 else 0
                val totalScore = (tgCount * 100_000L) + (bgCount * 1_000L) + ugCount + asciiBonus
                Triple(ch, totalScore, idx)
            }
            .sortedWith(compareByDescending<Triple<Char, Long, Int>> { it.second }.thenBy { it.third })
            .map { applyT9CharCase(it.first, shiftState, language) }

        return rankedLetters + nonLetters.map { it.toString() }
    }

    fun predictSureType(
        keySequence: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 8,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        val cleanSig = keySequence.lowercase(Locale.ROOT).filter { it in 'a'..'z' }
        if (cleanSig.isEmpty()) return emptyList()
        val primary = MODELS[language] ?: return listOf(cleanSig)
        val secondary = secondaryLanguage?.takeIf { it != language }?.let { MODELS[it] }

        val combined = LinkedHashSet<String>()
        combined.addAll(ImePersonalDictionary.predictSureType(cleanSig, language, shiftState, maxResults = 3))
        primary.sureExact[cleanSig]
            .orEmpty()
            .sortedBy { it.rank }
            .forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }

        if (secondary != null && combined.size < maxResults) {
            secondary.sureExact[cleanSig]
                .orEmpty()
                .sortedBy { it.rank }
                .forEach { combined.add(applyT9WordCase(it.word, shiftState, secondaryLanguage)) }
        }

        if (combined.size < maxResults) {
            primary.entries
                .asSequence()
                .filter { it.sureSig.length > cleanSig.length && it.sureSig.startsWith(cleanSig) }
                .sortedWith(compareBy<WordEntry> { it.sureSig.length }.thenBy { it.rank })
                .take(maxResults)
                .forEach { combined.add(applyT9WordCase(it.word, shiftState, language)) }
        }

        if (secondary != null && combined.size < maxResults) {
            secondary.entries
                .asSequence()
                .filter { it.sureSig.length > cleanSig.length && it.sureSig.startsWith(cleanSig) }
                .sortedWith(compareBy<WordEntry> { it.sureSig.length }.thenBy { it.rank })
                .take(maxResults)
                .forEach { combined.add(applyT9WordCase(it.word, shiftState, secondaryLanguage)) }
        }

        if (combined.isEmpty()) {
            combined.add(applyT9WordCase(cleanSig, shiftState, language))
        }
        return combined.take(maxResults)
    }

    /**
     * Inline QWERTY prefix/accent suggestions as the user types letters on Mech QWERTY.
     * Ranks primary language first, then optional secondary language.
     */
    fun predictQwertyPrefix(
        prefix: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 6,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        val cleanAscii = wordToAscii(prefix)
        if (cleanAscii.isEmpty()) return emptyList()
        val primary = MODELS[language] ?: return emptyList()
        val secondary = secondaryLanguage?.takeIf { it != language }?.let { MODELS[it] }

        val combined = LinkedHashSet<String>()
        combined.addAll(ImePersonalDictionary.predictQwertyPrefix(cleanAscii, language, shiftState, maxResults = 4))
        fun collect(model: LanguageModel, lang: T9Language) {
            val bucket = model.byFirstAscii[cleanAscii.first()].orEmpty()
            bucket.asSequence()
                .filter { it.ascii.startsWith(cleanAscii) }
                .sortedWith(
                    compareBy<WordEntry> { if (it.ascii == cleanAscii) 0 else 1 }
                        .thenBy { it.rank }
                        .thenBy { it.ascii.length }
                )
                .take(maxResults)
                .forEach { combined.add(applyT9WordCase(it.word, shiftState, lang)) }
        }

        collect(primary, language)
        if (secondary != null && combined.size < maxResults) {
            collect(secondary, secondaryLanguage)
        }
        return combined.take(maxResults)
    }

    /**
     * Swipe-to-Write (glide typing) matcher for both Mech QWERTY and 5-column SureType.
     * Matches the collapsed sequence of visited keys against primary (priority) and secondary dictionaries.
     */
    fun predictGlide(
        tracedPath: String,
        language: T9Language,
        shiftState: T9ShiftState,
        isSureType: Boolean = false,
        maxResults: Int = 6,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        val path = collapseConsecutive(tracedPath.lowercase(Locale.ROOT).filter { it in 'a'..'z' })
        if (path.length < 2) return emptyList()

        val firstKey = path.first()
        val lastKey = path.last()
        val startCandidates = if (isSureType) {
            listOf(firstKey)
        } else {
            buildList {
                add(firstKey)
                QWERTY_NEIGHBORS[firstKey]?.forEach { add(it) }
            }
        }
        val endNeighbors = if (isSureType) "" else QWERTY_NEIGHBORS[lastKey].orEmpty()

        data class Scored(val word: String, val score: Int)
        val scored = ArrayList<Scored>(24)

        fun scoreModel(model: LanguageModel, lang: T9Language, langPenalty: Int) {
            val map = if (isSureType) model.byFirstSure else model.byFirstAscii
            for (startCh in startCandidates) {
                val exactStart = startCh == firstKey
                val bucket = map[startCh] ?: continue
                for (entry in bucket) {
                    val target = if (isSureType) entry.sureCollapsed else entry.asciiCollapsed
                    if (target.length < 2 || target.length > path.length + 2) continue
                    val targetLast = target.last()
                    val exactEnd = targetLast == lastKey
                    if (!exactEnd && targetLast !in endNeighbors) continue

                    // Check ordered subsequence with 1-key neighbor tolerance on non-SureType
                    var pIdx = 0
                    var exactHits = 0
                    var matched = true
                    for (tIdx in target.indices) {
                        val needed = target[tIdx]
                        var found = -1
                        var isExact = false
                        var scan = pIdx
                        while (scan < path.length) {
                            val pc = path[scan]
                            if (pc == needed) {
                                found = scan
                                isExact = true
                                break
                            }
                            scan++
                        }
                        if (found < 0 && !isSureType && tIdx in 1 until target.lastIndex) {
                            val nbrs = QWERTY_NEIGHBORS[needed].orEmpty()
                            scan = pIdx
                            while (scan < path.length) {
                                if (path[scan] in nbrs) {
                                    found = scan
                                    break
                                }
                                scan++
                            }
                        }
                        if (found < 0) {
                            matched = false
                            break
                        }
                        if (isExact) exactHits++
                        pIdx = found + 1
                    }
                    if (!matched) continue

                    val lenDelta = kotlin.math.abs(path.length - target.length)
                    val missCount = target.length - exactHits
                    val score = langPenalty +
                        (if (exactStart) 0 else 450) +
                        (if (exactEnd) 0 else 450) +
                        (missCount * 320) +
                        (lenDelta * 75) +
                        (entry.rank / 8)
                    scored.add(Scored(applyT9WordCase(entry.word, shiftState, lang), score))
                }
            }
        }

        MODELS[language]?.let { scoreModel(it, language, langPenalty = 0) }
        secondaryLanguage?.takeIf { it != language }?.let { sec ->
            MODELS[sec]?.let { scoreModel(it, sec, langPenalty = 280) }
        }

        val result = LinkedHashSet<String>()
        result.addAll(ImePersonalDictionary.predictGlide(path, isSureType, language, shiftState, maxResults = 3))
        if (scored.isNotEmpty()) {
            scored.sortBy { it.score }
            for (item in scored) {
                result.add(item.word)
                if (result.size >= maxResults) break
            }
        }
        return result.take(maxResults)
    }

    fun predictNextWord(
        previousWord: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 6,
        secondaryLanguage: T9Language? = null
    ): List<String> {
        val key = previousWord.trim().lowercase(language.locale())
        val combined = LinkedHashSet<String>()
        val primaryMapped = NEXT_WORD_MAP[language]?.get(key)
        if (!primaryMapped.isNullOrEmpty()) {
            primaryMapped.forEach { combined.add(applyT9WordCase(it, shiftState, language)) }
        }
        if (secondaryLanguage != null && secondaryLanguage != language && combined.size < maxResults) {
            val secKey = previousWord.trim().lowercase(secondaryLanguage.locale())
            NEXT_WORD_MAP[secondaryLanguage]?.get(secKey)?.forEach {
                combined.add(applyT9WordCase(it, shiftState, secondaryLanguage))
            }
        }
        if (combined.isEmpty()) {
            DEFAULT_STARTERS[language].orEmpty().forEach {
                combined.add(applyT9WordCase(it, shiftState, language))
            }
        }
        return combined.take(maxResults)
    }
}
