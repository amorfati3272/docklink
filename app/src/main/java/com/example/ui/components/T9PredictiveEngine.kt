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
            T9KeySpec("2", "ABC Ç", "abc2ç", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI Ğ İ", "ghi4ğı", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO Ö", "mno6ö", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS Ş", "pqrs7ş", "t9_key_7"),
            T9KeySpec("8", "TUV Ü", "tuv8ü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.DE -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
            T9KeySpec("2", "ABC Ä", "abc2ä", "t9_key_2"),
            T9KeySpec("3", "DEF", "def3", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI", "ghi4", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO Ö", "mno6ö", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS ß", "pqrs7ß", "t9_key_7"),
            T9KeySpec("8", "TUV Ü", "tuv8ü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.ES -> listOf(
        listOf(
            T9KeySpec("1", ".,?! ¿¡", ".,?!1¿¡@", "t9_key_1"),
            T9KeySpec("2", "ABC Á", "abc2á", "t9_key_2"),
            T9KeySpec("3", "DEF É", "def3é", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI Í", "ghi4í", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO Ñ Ó", "mno6ñó", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7", "t9_key_7"),
            T9KeySpec("8", "TUV Ú Ü", "tuv8úü", "t9_key_8"),
            T9KeySpec("9", "WXYZ", "wxyz9", "t9_key_9")
        )
    )
    T9Language.FR -> listOf(
        listOf(
            T9KeySpec("1", ".,?!", ".,?!1@", "t9_key_1"),
            T9KeySpec("2", "ABC ÀÂÇ", "abc2àâç", "t9_key_2"),
            T9KeySpec("3", "DEF ÉÈÊ", "def3éèê", "t9_key_3")
        ),
        listOf(
            T9KeySpec("4", "GHI Î", "ghi4î", "t9_key_4"),
            T9KeySpec("5", "JKL", "jkl5", "t9_key_5"),
            T9KeySpec("6", "MNO Ô", "mno6ô", "t9_key_6")
        ),
        listOf(
            T9KeySpec("7", "PQRS", "pqrs7", "t9_key_7"),
            T9KeySpec("8", "TUV ÙÛ", "tuv8ùû", "t9_key_8"),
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
 * Self-contained offline T9 predictive dictionary supporting EN, TR, DE, ES, and FR.
 */
internal object T9PredictiveEngine {

    private data class WordEntry(val word: String, val signature: String, val rank: Int)

    private fun charToDigit(ch: Char): Char? = when (ch.lowercaseChar()) {
        'a', 'b', 'c', 'ç', 'ä', 'á', 'à', 'â' -> '2'
        'd', 'e', 'f', 'é', 'è', 'ê' -> '3'
        'g', 'ğ', 'h', 'i', 'ı', 'İ', 'í', 'î' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'ñ', 'o', 'ö', 'ó', 'ô' -> '6'
        'p', 'q', 'r', 's', 'ş', 'ß' -> '7'
        't', 'u', 'ü', 'ú', 'ù', 'û', 'v' -> '8'
        'w', 'x', 'y', 'z' -> '9'
        else -> null
    }

    fun wordToDigits(word: String): String = buildString {
        for (ch in word) {
            val d = charToDigit(ch) ?: continue
            append(d)
        }
    }

    private fun buildEntries(words: List<String>): List<WordEntry> =
        words.mapIndexedNotNull { idx, raw ->
            val clean = raw.trim()
            val sig = wordToDigits(clean)
            if (clean.isEmpty() || sig.isEmpty()) null else WordEntry(clean, sig, idx)
        }

    private val DICTIONARIES: Map<T9Language, List<WordEntry>> by lazy {
        mapOf(
            T9Language.EN to buildEntries(EN_WORDS),
            T9Language.TR to buildEntries(TR_WORDS),
            T9Language.DE to buildEntries(DE_WORDS),
            T9Language.ES to buildEntries(ES_WORDS),
            T9Language.FR to buildEntries(FR_WORDS)
        )
    }

    fun predict(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 6
    ): List<String> {
        val cleanDigits = digits.filter { it in '2'..'9' }
        if (cleanDigits.isEmpty()) return emptyList()

        val entries = DICTIONARIES[language].orEmpty()
        val exact = entries
            .asSequence()
            .filter { it.signature == cleanDigits }
            .sortedBy { it.rank }
            .map { applyT9WordCase(it.word, shiftState, language) }
            .toList()

        val prefix = if (exact.size < maxResults) {
            entries
                .asSequence()
                .filter { it.signature.length > cleanDigits.length && it.signature.startsWith(cleanDigits) }
                .sortedWith(compareBy<WordEntry> { it.signature.length }.thenBy { it.rank })
                .map { applyT9WordCase(it.word, shiftState, language) }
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

    private val EN_WORDS = listOf(
        "the", "and", "you", "for", "that", "this", "with", "have", "from", "they",
        "are", "was", "not", "but", "what", "all", "can", "out", "use", "get",
        "go", "in", "on", "to", "it", "is", "of", "my", "we", "me", "do", "so", "no", "ok", "hi", "hey",
        "hello", "thanks", "thank", "please", "sorry", "yes", "yeah", "sure", "good", "great",
        "nice", "cool", "fine", "well", "home", "back", "next", "open", "close", "exit",
        "play", "pause", "stop", "mute", "volume", "sound", "audio", "video", "music", "movie",
        "show", "game", "start", "save", "load", "send", "search", "find", "skip", "fast",
        "up", "down", "left", "right", "enter", "menu", "home", "settings", "display", "screen",
        "phone", "watch", "tablet", "desktop", "laptop", "computer", "server", "connect", "link", "dock",
        "wifi", "bluetooth", "stream", "mirror", "remote", "control", "keyboard", "mouse", "trackpad",
        "time", "today", "now", "later", "soon", "here", "there", "where", "when", "why", "how",
        "who", "will", "would", "could", "should", "about", "just", "like", "know", "take",
        "want", "look", "need", "make", "work", "help", "call", "text", "chat", "mail",
        "youtube", "netflix", "spotify", "twitch", "steam", "discord", "chrome", "terminal", "code",
        "test", "check", "update", "install", "run", "restart", "sleep", "wake", "lock", "unlock",
        "bright", "dark", "night", "day", "battery", "power", "charge", "fast", "slow", "high", "low",
        "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "zero",
        "love", "friend", "family", "morning", "evening", "goodnight", "welcome", "ready", "done",
        "click", "tap", "scroll", "zoom", "copy", "paste", "undo", "redo", "delete", "clear",
        "file", "folder", "window", "tab", "page", "url", "app", "apps", "host", "port", "pin"
    )

    private val TR_WORDS = listOf(
        "bir", "ve", "bu", "da", "de", "için", "ile", "ne", "var", "yok",
        "ben", "sen", "biz", "siz", "onlar", "ama", "çok", "daha", "en", "gibi",
        "evet", "hayır", "tamam", "olur", "peki", "lütfen", "teşekkür", "teşekkürler", "sağol",
        "merhaba", "selam", "nasılsın", "iyiyim", "günaydın", "iyi", "akşamlar", "geceler", "hoşgeldin",
        "aç", "kapat", "başlat", "durdur", "oynat", "duraklat", "geç", "atla", "geri", "ileri",
        "ses", "sessiz", "artır", "azalt", "müzik", "video", "film", "dizi", "oyun", "yayın",
        "ekran", "parlaklık", "ayarlar", "menü", "giriş", "çıkış", "kaydet", "sil", "temizle", "gönder",
        "ara", "bul", "bağlan", "kes", "telefon", "saat", "tablet", "bilgisayar", "sunucu", "klavye",
        "fare", "kumanda", "dokunmatik", "tarayıcı", "uygulama", "dosya", "klasör", "pencere", "sekme",
        "şimdi", "sonra", "hemen", "bugün", "yarın", "dün", "burada", "orada", "nerede", "nasıl",
        "neden", "kim", "hangi", "kaç", "zaman", "iş", "ev", "okul", "yol", "güzel", "harika",
        "süper", "hızlı", "yavaş", "yüksek", "düşük", "karanlık", "aydınlık", "pil", "şarj", "uyku",
        "uyandır", "kilitle", "kopyala", "yapıştır", "yakınlaştır", "kaydır", "tıkla", "onayla", "iptal",
        "aşkım", "canım", "dostum", "arkadaş", "aile", "sabah", "akşam", "gece", "hazır", "bitti",
        "youtube", "netflix", "spotify", "steam", "discord", "chrome", "terminal", "dock", "link",
        "bilgi", "yardım", "kontrol", "güncelle", "yükle", "çalıştır", "yeniden", "açık", "kapalı",
        "solda", "sağda", "yukarı", "aşağı", "orta", "tam", "küçük", "büyük", "yeni", "eski",
        "çalış", "bekle", "gel", "git", "bak", "gör", "al", "ver", "yap", "et", "ol", "kal"
    )

    private val DE_WORDS = listOf(
        "der", "die", "das", "und", "ist", "ich", "du", "wir", "ihr", "sie",
        "nicht", "mit", "auf", "für", "von", "zu", "in", "an", "es", "ein", "eine",
        "hallo", "hi", "danke", "bitte", "ja", "nein", "okay", "gut", "sehr", "super", "toll",
        "entschuldigung", "guten", "morgen", "abend", "nacht", "willkommen", "tschüss", "bis", "bald",
        "öffnen", "schließen", "starten", "stopp", "pause", "weiter", "zurück", "vor", "menü", "suche",
        "ton", "laut", "leise", "stumm", "musik", "video", "film", "spiel", "bildschirm", "anzeige",
        "einstellungen", "speichern", "löschen", "senden", "kopieren", "einfügen", "klicken", "scrollen",
        "telefon", "uhr", "tablet", "rechner", "computer", "server", "verbinden", "trennen", "tastatur",
        "maus", "steuerung", "browser", "app", "datei", "ordner", "fenster", "seite", "akku", "strom",
        "heute", "morgen", "jetzt", "später", "hier", "dort", "wo", "wann", "warum", "wie", "wer", "was",
        "schnell", "langsam", "hell", "dunkel", "schlaf", "wecken", "sperren", "fertig", "bereit",
        "liebe", "freund", "familie", "haus", "arbeit", "zeit", "hilfe", "frage", "antwort", "bild",
        "youtube", "netflix", "spotify", "steam", "discord", "chrome", "terminal", "dock", "link",
        "groß", "klein", "hoch", "runter", "links", "rechts", "mitte", "neu", "alt", "an", "aus"
    )

    private val ES_WORDS = listOf(
        "el", "la", "los", "las", "y", "de", "que", "en", "a", "un", "una",
        "yo", "tú", "él", "ella", "nosotros", "con", "por", "para", "sin", "es", "son",
        "hola", "gracias", "favor", "sí", "no", "vale", "bueno", "bien", "genial", "perfecto",
        "perdón", "lo", "siento", "buenos", "días", "tardes", "noches", "adiós", "hasta", "luego",
        "abrir", "cerrar", "iniciar", "parar", "pausa", "reproducir", "siguiente", "atrás", "menú", "buscar",
        "volumen", "sonido", "silencio", "música", "vídeo", "película", "juego", "pantalla", "brillo",
        "ajustes", "guardar", "borrar", "enviar", "copiar", "pegar", "clic", "desplazar", "zoom",
        "teléfono", "reloj", "tableta", "ordenador", "pc", "servidor", "conectar", "desconectar", "teclado",
        "ratón", "mando", "navegador", "aplicación", "archivo", "carpeta", "ventana", "página", "batería",
        "hoy", "mañana", "ahora", "después", "aquí", "allí", "dónde", "cuándo", "cómo", "qué", "quién",
        "rápido", "lento", "alto", "bajo", "oscuro", "claro", "dormir", "despertar", "bloquear", "listo",
        "amor", "amigo", "familia", "casa", "trabajo", "tiempo", "ayuda", "grande", "pequeño", "nuevo",
        "youtube", "netflix", "spotify", "steam", "discord", "chrome", "terminal", "dock", "link",
        "arriba", "abajo", "izquierda", "derecha", "entrar", "salir", "todo", "nada", "más", "menos"
    )

    private val FR_WORDS = listOf(
        "le", "la", "les", "et", "de", "un", "une", "des", "est", "en", "à",
        "je", "tu", "il", "elle", "nous", "vous", "avec", "pour", "par", "sans", "dans", "sur",
        "bonjour", "salut", "merci", "oui", "non", "accord", "bon", "bien", "super", "parfait",
        "pardon", "désolé", "bonsoir", "bonne", "nuit", "au", "revoir", "à", "bientôt", "bienvenue",
        "ouvrir", "fermer", "démarrer", "arrêter", "pause", "lire", "suivant", "retour", "menu", "chercher",
        "volume", "son", "muet", "musique", "vidéo", "film", "jeu", "écran", "luminosité",
        "paramètres", "enregistrer", "effacer", "envoyer", "copier", "coller", "cliquer", "défiler", "zoom",
        "téléphone", "montre", "tablette", "ordinateur", "serveur", "connecter", "déconnecter", "clavier",
        "souris", "manette", "navigateur", "application", "fichier", "dossier", "fenêtre", "page", "batterie",
        "aujourd", "demain", "maintenant", "tard", "ici", "là", "où", "quand", "pourquoi", "comment", "qui",
        "rapide", "lent", "haut", "bas", "sombre", "clair", "veille", "réveiller", "verrouiller", "prêt",
        "amour", "ami", "famille", "maison", "travail", "temps", "aide", "grand", "petit", "nouveau",
        "youtube", "netflix", "spotify", "steam", "discord", "chrome", "terminal", "dock", "link",
        "gauche", "droite", "entrer", "sortir", "tout", "rien", "plus", "moins", "toujours", "jamais"
    )
}
