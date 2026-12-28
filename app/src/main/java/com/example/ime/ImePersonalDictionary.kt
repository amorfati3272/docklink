package com.example.ime

import android.content.Context
import com.example.ui.components.LAYOUT_PREFS_NAME
import com.example.ui.components.T9Language
import com.example.ui.components.T9PredictiveEngine
import com.example.ui.components.T9ShiftState
import com.example.ui.components.applyT9WordCase
import com.example.ui.components.foldToQwertyAscii
import com.example.ui.components.sureTypeKeyForChar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight on-device personal learning dictionary.
 * Learns frequently typed words (excluding passwords/digits) and boosts them
 * ahead of built-in dictionaries across T9, iTap, eZiText, SureType, QWERTY, and Glide.
 */
object ImePersonalDictionary {

    private const val KEY_PERSONAL_WORDS = "ime_personal_dict_v1"
    private const val MAX_WORDS = 500

    private data class LearnedEntry(
        val word: String,
        val ascii: String,
        val asciiCollapsed: String,
        val t9Sig: String,
        val sureSig: String,
        val sureCollapsed: String,
        val count: Int
    )

    private val entries = ConcurrentHashMap<String, LearnedEntry>()
    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_PERSONAL_WORDS, null).orEmpty()
            if (raw.isNotBlank()) {
                raw.split('\n').forEach { line ->
                    val sep = line.lastIndexOf('\t')
                    if (sep > 0 && sep < line.lastIndex) {
                        val word = line.substring(0, sep).trim()
                        val count = line.substring(sep + 1).toIntOrNull() ?: 1
                        if (word.length >= 2) {
                            buildEntry(word, count)?.let { entries[word.lowercase(Locale.ROOT)] = it }
                        }
                    }
                }
            }
            loaded = true
        }
    }

    fun learn(context: Context?, rawWord: String, language: T9Language, boost: Int = 1) {
        val clean = rawWord.trim().trim { !it.isLetter() && it != '\'' && it != '-' }
        if (clean.length < 2 || clean.length > 32) return
        if (clean.none { it.isLetter() }) return
        if (clean.any { it.isDigit() }) return
        val normalized = if (clean.all { it.isUpperCase() } && clean.length <= 4) {
            clean // Preserve short acronyms like "OK", "USB", "ADB", "VLC"
        } else {
            clean.lowercase(language.locale())
        }
        val key = normalized.lowercase(Locale.ROOT)
        val existing = entries[key]
        val nextCount = (existing?.count ?: 0) + boost.coerceAtLeast(1)
        val entry = buildEntry(normalized, nextCount) ?: return
        entries[key] = entry
        trimIfNeeded()
        context?.let { persist(it) }
    }

    fun clear(context: Context?) {
        entries.clear()
        context?.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_PERSONAL_WORDS)
            ?.apply()
    }

    fun wordCount(): Int = entries.size

    fun containsWord(word: String): Boolean = entries.containsKey(word.trim().lowercase(Locale.ROOT))

    fun predictT9(
        digits: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 4
    ): List<String> {
        if (entries.isEmpty() || digits.isEmpty()) return emptyList()
        return entries.values
            .asSequence()
            .filter { it.t9Sig.startsWith(digits) }
            .sortedWith(
                compareBy<LearnedEntry> { if (it.t9Sig == digits) 0 else 1 }
                    .thenByDescending { it.count }
                    .thenBy { it.t9Sig.length }
            )
            .take(maxResults)
            .map { applyT9WordCase(it.word, shiftState, language) }
            .toList()
    }

    fun predictSureType(
        sureSig: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 4
    ): List<String> {
        if (entries.isEmpty() || sureSig.isEmpty()) return emptyList()
        return entries.values
            .asSequence()
            .filter { it.sureSig.startsWith(sureSig) }
            .sortedWith(
                compareBy<LearnedEntry> { if (it.sureSig == sureSig) 0 else 1 }
                    .thenByDescending { it.count }
                    .thenBy { it.sureSig.length }
            )
            .take(maxResults)
            .map { applyT9WordCase(it.word, shiftState, language) }
            .toList()
    }

    fun predictQwertyPrefix(
        prefixAscii: String,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 4
    ): List<String> {
        if (entries.isEmpty() || prefixAscii.isEmpty()) return emptyList()
        return entries.values
            .asSequence()
            .filter { it.ascii.startsWith(prefixAscii) }
            .sortedWith(
                compareBy<LearnedEntry> { if (it.ascii == prefixAscii) 0 else 1 }
                    .thenByDescending { it.count }
                    .thenBy { it.ascii.length }
            )
            .take(maxResults)
            .map { applyT9WordCase(it.word, shiftState, language) }
            .toList()
    }

    fun predictGlide(
        collapsedPath: String,
        isSureType: Boolean,
        language: T9Language,
        shiftState: T9ShiftState,
        maxResults: Int = 3
    ): List<String> {
        if (entries.isEmpty() || collapsedPath.length < 2) return emptyList()
        val first = collapsedPath.first()
        val last = collapsedPath.last()
        return entries.values
            .asSequence()
            .filter { entry ->
                val target = if (isSureType) entry.sureCollapsed else entry.asciiCollapsed
                target.length >= 2 &&
                    target.first() == first &&
                    target.last() == last &&
                    isSubsequence(target, collapsedPath)
            }
            .sortedWith(compareByDescending<LearnedEntry> { it.count }.thenBy { it.word.length })
            .take(maxResults)
            .map { applyT9WordCase(it.word, shiftState, language) }
            .toList()
    }

    private fun isSubsequence(target: String, path: String): Boolean {
        var ti = 0
        for (ch in path) {
            if (ch == target[ti]) {
                ti++
                if (ti == target.length) return true
            }
        }
        return false
    }

    private fun buildEntry(word: String, count: Int): LearnedEntry? {
        val t9 = T9PredictiveEngine.wordToDigits(word)
        val ascii = buildString(word.length) {
            for (ch in word) foldToQwertyAscii(ch)?.let { append(it) }
        }
        val sure = buildString(word.length) {
            for (ch in word) sureTypeKeyForChar(ch)?.let { append(it) }
        }
        if (t9.isEmpty() || ascii.isEmpty() || sure.isEmpty()) return null
        return LearnedEntry(
            word = word,
            ascii = ascii,
            asciiCollapsed = collapse(ascii),
            t9Sig = t9,
            sureSig = sure,
            sureCollapsed = collapse(sure),
            count = count
        )
    }

    private fun collapse(s: String): String = buildString(s.length) {
        var prev = '\u0000'
        for (ch in s) {
            if (ch != prev) {
                append(ch)
                prev = ch
            }
        }
    }

    private fun trimIfNeeded() {
        if (entries.size <= MAX_WORDS) return
        val toDrop = entries.entries
            .sortedBy { it.value.count }
            .take(entries.size - MAX_WORDS)
        toDrop.forEach { entries.remove(it.key) }
    }

    private fun persist(context: Context) {
        val serialized = entries.values
            .sortedByDescending { it.count }
            .take(MAX_WORDS)
            .joinToString("\n") { "${it.word}\t${it.count}" }
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PERSONAL_WORDS, serialized)
            .apply()
    }
}

data class ImeClipboardEntry(
    val id: Long,
    val text: String,
    val pinned: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * On-device clipboard history ring buffer with pin support.
 * Password / sensitive clips are never recorded.
 */
object ImeClipboardStore {

    private const val KEY_CLIPBOARD_HISTORY = "ime_clipboard_history_v1"
    private const val MAX_ITEMS = 16
    private const val MAX_CLIP_CHARS = 400

    private val lock = Any()
    private val items = ArrayList<ImeClipboardEntry>()
    @Volatile
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val raw = context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CLIPBOARD_HISTORY, null).orEmpty()
            if (raw.isNotBlank()) {
                raw.split("\u001E").forEach { record ->
                    val parts = record.split("\u001F")
                    if (parts.size >= 4) {
                        val id = parts[0].toLongOrNull() ?: return@forEach
                        val pinned = parts[1] == "1"
                        val ts = parts[2].toLongOrNull() ?: 0L
                        val txt = parts[3]
                        if (txt.isNotBlank()) {
                            items.add(ImeClipboardEntry(id = id, text = txt, pinned = pinned, timestampMs = ts))
                        }
                    }
                }
            }
            loaded = true
        }
    }

    private var lastId = 0L

    fun snapshot(): List<ImeClipboardEntry> = synchronized(lock) {
        items.sortedWith(compareByDescending<ImeClipboardEntry> { it.pinned }.thenByDescending { it.timestampMs })
    }

    fun push(context: Context?, rawText: String): List<ImeClipboardEntry> {
        val text = rawText.trim().take(MAX_CLIP_CHARS)
        if (text.isBlank()) return snapshot()
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val existingIdx = items.indexOfFirst { it.text == text }
            if (existingIdx >= 0) {
                val old = items.removeAt(existingIdx)
                items.add(0, old.copy(timestampMs = now))
            } else {
                val id = maxOf(now, lastId + 1L).also { lastId = it }
                items.add(0, ImeClipboardEntry(id = id, text = text, pinned = false, timestampMs = now))
            }
            while (items.size > MAX_ITEMS) {
                val dropIdx = items.indexOfLast { !it.pinned }
                if (dropIdx >= 0) items.removeAt(dropIdx) else break
            }
            context?.let { persistLocked(it) }
            return items.sortedWith(compareByDescending<ImeClipboardEntry> { it.pinned }.thenByDescending { it.timestampMs })
        }
    }

    fun togglePin(context: Context?, id: Long): List<ImeClipboardEntry> = synchronized(lock) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx >= 0) {
            items[idx] = items[idx].copy(pinned = !items[idx].pinned)
            context?.let { persistLocked(it) }
        }
        items.sortedWith(compareByDescending<ImeClipboardEntry> { it.pinned }.thenByDescending { it.timestampMs })
    }

    fun remove(context: Context?, id: Long): List<ImeClipboardEntry> = synchronized(lock) {
        items.removeAll { it.id == id }
        context?.let { persistLocked(it) }
        items.sortedWith(compareByDescending<ImeClipboardEntry> { it.pinned }.thenByDescending { it.timestampMs })
    }

    fun clearUnpinned(context: Context?): List<ImeClipboardEntry> = synchronized(lock) {
        items.removeAll { !it.pinned }
        context?.let { persistLocked(it) }
        items.sortedWith(compareByDescending<ImeClipboardEntry> { it.pinned }.thenByDescending { it.timestampMs })
    }

    private fun persistLocked(context: Context) {
        val encoded = items.joinToString("\u001E") { e ->
            val safe = e.text.replace("\u001E", " ").replace("\u001F", " ")
            "${e.id}\u001F${if (e.pinned) "1" else "0"}\u001F${e.timestampMs}\u001F$safe"
        }
        context.getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CLIPBOARD_HISTORY, encoded)
            .apply()
    }
}
