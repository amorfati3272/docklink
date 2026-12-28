package com.example.ime

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.example.ui.components.ImeHandedMode
import com.example.ui.components.ImeKeyboardMode
import com.example.ui.components.ImeKeyboardSize
import com.example.ui.components.ImeQwertyLayout
import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.LAYOUT_PREFS_NAME
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MechanicalSoundEngine
import com.example.ui.components.T9Language
import com.example.ui.components.loadImeAutoCap
import com.example.ui.components.loadImeHandedMode
import com.example.ui.components.loadImeHapticsEnabled
import com.example.ui.components.loadImeKeyboardMode
import com.example.ui.components.loadImeKeyboardSize
import com.example.ui.components.loadImeNumberRow
import com.example.ui.components.loadImeQwertyLayout
import com.example.ui.components.loadImeShowCursorBar
import com.example.ui.components.loadImeSmartPunctuation
import com.example.ui.components.loadImeSwapStarHash
import com.example.ui.components.loadImeSwipeCursor
import com.example.ui.components.loadImeSwipeToControl
import com.example.ui.components.loadImeSwipeToWrite
import com.example.ui.components.loadKeypadInputSystem
import com.example.ui.components.loadMechKeycapTheme
import com.example.ui.components.loadMechSwitchSound
import com.example.ui.components.loadT9Language
import com.example.ui.components.loadT9SecondaryLanguage
import com.example.ui.components.saveImeAutoCap
import com.example.ui.components.saveImeHandedMode
import com.example.ui.components.saveImeHapticsEnabled
import com.example.ui.components.saveImeKeyboardMode
import com.example.ui.components.saveImeKeyboardSize
import com.example.ui.components.saveImeNumberRow
import com.example.ui.components.saveImeQwertyLayout
import com.example.ui.components.saveImeShowCursorBar
import com.example.ui.components.saveImeSmartPunctuation
import com.example.ui.components.saveImeSwapStarHash
import com.example.ui.components.saveImeSwipeCursor
import com.example.ui.components.saveImeSwipeToControl
import com.example.ui.components.saveImeSwipeToWrite
import com.example.ui.components.saveKeypadInputSystem
import com.example.ui.components.saveMechKeycapTheme
import com.example.ui.components.saveMechSwitchSound
import com.example.ui.components.saveT9Language
import com.example.ui.components.saveT9SecondaryLanguage
import com.example.ui.theme.DockLinkTheme

/**
 * Offline Android InputMethodService ("DockLink") providing Mechanical QWERTY (with regional layouts),
 * 3x4 Keypad (T9 / ABC / iTap / LetterWise / eZiText), and 5-column SureType with bilingual priority
 * prediction, on-device learning dictionary, clipboard history, one-handed mode, auto-cap,
 * smart punctuation spacing, swipe gestures, hold-to-repeat, and long-press popups.
 */
class DockLinkInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private var imeMode by mutableStateOf(ImeKeyboardMode.MECH_QWERTY)
    private var imeSize by mutableStateOf(ImeKeyboardSize.NORMAL)
    private var qwertyLayout by mutableStateOf(ImeQwertyLayout.AUTO)
    private var handedMode by mutableStateOf(ImeHandedMode.FULL)
    private var keypadSystem by mutableStateOf(KeypadInputSystem.T9)
    private var language by mutableStateOf(T9Language.EN)
    private var secondaryLanguage by mutableStateOf<T9Language?>(null)
    private var switchSound by mutableStateOf(MechSwitchSound.MX_BROWN)
    private var keycapTheme by mutableStateOf(MechKeycapTheme.DOCK)
    private var hapticsEnabled by mutableStateOf(true)
    private var showNumberRow by mutableStateOf(true)
    private var swipeToWrite by mutableStateOf(true)
    private var swipeToControl by mutableStateOf(true)
    private var swipeCursor by mutableStateOf(true)
    private var showCursorBar by mutableStateOf(true)
    private var autoCapEnabled by mutableStateOf(true)
    private var smartPunctuation by mutableStateOf(true)
    private var swapStarHash by mutableStateOf(false)
    private var activeImeAction by mutableIntStateOf(EditorInfo.IME_ACTION_NONE)
    private var isMultiLineField by mutableStateOf(false)
    private var isPasswordField = false
    private var canAutoCapField = true
    private var autoCapSignalNonce by mutableIntStateOf(0)
    private var inputSessionNonce by mutableIntStateOf(0)
    private var shouldAutoCapOnStart by mutableStateOf(false)
    private var cursorResetNonce by mutableIntStateOf(0)
    private var pendingInternalEdits = 0
    private var clipboardEntries by mutableStateOf<List<ImeClipboardEntry>>(emptyList())
    private var personalDictCount by mutableIntStateOf(0)
    private var lastSpaceTapMs = 0L

    private var prefs: SharedPreferences? = null
    private var clipboardManager: ClipboardManager? = null

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        syncPreferencesFromDisk()
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        captureCurrentPrimaryClip()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        ImePersonalDictionary.init(this)
        ImeClipboardStore.init(this)
        personalDictCount = ImePersonalDictionary.wordCount()
        clipboardEntries = ImeClipboardStore.snapshot()
        syncPreferencesFromDisk()
        prefs = getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE).also {
            it.registerOnSharedPreferenceChangeListener(prefsListener)
        }
        clipboardManager = (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.also { cm ->
            runCatching { cm.addPrimaryClipChangedListener(clipListener) }
        }
    }

    override fun onCreateInputView(): View {
        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@DockLinkInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@DockLinkInputMethodService)
            setViewTreeViewModelStoreOwner(this@DockLinkInputMethodService)
            setContent {
                DockLinkTheme {
                    DockLinkImeKeyboardView(
                        imeMode = imeMode,
                        onImeModeChange = { next ->
                            imeMode = next
                            saveImeKeyboardMode(this@DockLinkInputMethodService, next)
                        },
                        imeSize = imeSize,
                        onImeSizeChange = { next ->
                            imeSize = next
                            saveImeKeyboardSize(this@DockLinkInputMethodService, next)
                        },
                        qwertyLayout = qwertyLayout,
                        onQwertyLayoutChange = { next ->
                            qwertyLayout = next
                            saveImeQwertyLayout(this@DockLinkInputMethodService, next)
                        },
                        handedMode = handedMode,
                        onHandedModeChange = { next ->
                            handedMode = next
                            saveImeHandedMode(this@DockLinkInputMethodService, next)
                        },
                        keypadSystem = keypadSystem,
                        onKeypadSystemChange = { next ->
                            keypadSystem = next
                            saveKeypadInputSystem(this@DockLinkInputMethodService, next)
                        },
                        language = language,
                        onLanguageChange = { next ->
                            language = next
                            saveT9Language(this@DockLinkInputMethodService, next)
                            if (secondaryLanguage == next) {
                                secondaryLanguage = null
                                saveT9SecondaryLanguage(this@DockLinkInputMethodService, null)
                            }
                        },
                        secondaryLanguage = secondaryLanguage,
                        onSecondaryLanguageChange = { next ->
                            val clean = next?.takeIf { it != language }
                            secondaryLanguage = clean
                            saveT9SecondaryLanguage(this@DockLinkInputMethodService, clean)
                        },
                        switchSound = switchSound,
                        onSwitchSoundChange = { next ->
                            switchSound = next
                            saveMechSwitchSound(this@DockLinkInputMethodService, next)
                            MechanicalSoundEngine.play(next)
                        },
                        keycapTheme = keycapTheme,
                        onKeycapThemeChange = { next ->
                            keycapTheme = next
                            saveMechKeycapTheme(this@DockLinkInputMethodService, next)
                        },
                        hapticsEnabled = hapticsEnabled,
                        onToggleHaptics = { next ->
                            hapticsEnabled = next
                            saveImeHapticsEnabled(this@DockLinkInputMethodService, next)
                        },
                        showNumberRow = showNumberRow,
                        onToggleNumberRow = { next ->
                            showNumberRow = next
                            saveImeNumberRow(this@DockLinkInputMethodService, next)
                        },
                        swipeToWrite = swipeToWrite,
                        onToggleSwipeToWrite = { next ->
                            swipeToWrite = next
                            saveImeSwipeToWrite(this@DockLinkInputMethodService, next)
                        },
                        swipeToControl = swipeToControl,
                        onToggleSwipeToControl = { next ->
                            swipeToControl = next
                            saveImeSwipeToControl(this@DockLinkInputMethodService, next)
                        },
                        swipeCursor = swipeCursor,
                        onToggleSwipeCursor = { next ->
                            swipeCursor = next
                            saveImeSwipeCursor(this@DockLinkInputMethodService, next)
                        },
                        showCursorBar = showCursorBar,
                        onToggleShowCursorBar = { next ->
                            showCursorBar = next
                            saveImeShowCursorBar(this@DockLinkInputMethodService, next)
                        },
                        autoCapEnabled = autoCapEnabled,
                        onToggleAutoCap = { next ->
                            autoCapEnabled = next
                            saveImeAutoCap(this@DockLinkInputMethodService, next)
                        },
                        smartPunctuation = smartPunctuation,
                        onToggleSmartPunctuation = { next ->
                            smartPunctuation = next
                            saveImeSmartPunctuation(this@DockLinkInputMethodService, next)
                        },
                        swapStarHash = swapStarHash,
                        onToggleSwapStarHash = { next ->
                            swapStarHash = next
                            saveImeSwapStarHash(this@DockLinkInputMethodService, next)
                        },
                        autoCapSignalNonce = autoCapSignalNonce,
                        inputSessionNonce = inputSessionNonce,
                        shouldAutoCapOnStart = shouldAutoCapOnStart,
                        cursorResetNonce = cursorResetNonce,
                        personalDictCount = personalDictCount,
                        onLearnWord = { word -> learnWordIfAllowed(word) },
                        onClearPersonalDict = {
                            ImePersonalDictionary.clear(this@DockLinkInputMethodService)
                            personalDictCount = 0
                        },
                        clipboardEntries = clipboardEntries,
                        onTogglePinClip = { id ->
                            clipboardEntries = ImeClipboardStore.togglePin(this@DockLinkInputMethodService, id)
                        },
                        onDeleteClip = { id ->
                            clipboardEntries = ImeClipboardStore.remove(this@DockLinkInputMethodService, id)
                        },
                        onClearUnpinnedClips = {
                            clipboardEntries = ImeClipboardStore.clearUnpinned(this@DockLinkInputMethodService)
                        },
                        enterLabel = enterLabelForAction(activeImeAction, isMultiLineField),
                        onCommitText = { text ->
                            markInternalEdit()
                            currentInputConnection?.commitText(text, 1)
                            if (text.endsWith("\n") || text.endsWith(". ") || text.endsWith("! ") || text.endsWith("? ")) {
                                refreshAutoCapSignal()
                            }
                        },
                        onSmartCommitPunctuation = { punct -> commitSmartPunctuation(punct) },
                        onSmartSpace = { handleSmartSpace() },
                        onReplaceLastChars = { deleteCount, replacement ->
                            val ic = currentInputConnection ?: return@DockLinkImeKeyboardView
                            markInternalEdit()
                            if (deleteCount > 0) {
                                ic.deleteSurroundingText(deleteCount, 0)
                            }
                            ic.commitText(replacement, 1)
                            if (replacement.endsWith(". ") || replacement.endsWith("! ") || replacement.endsWith("? ")) {
                                refreshAutoCapSignal()
                            }
                        },
                        onBackspace = { deleteOneChar() },
                        onDeleteWord = { deletePreviousWord() },
                        onEnter = { handleEnterAction() },
                        onCommitNewline = { commitNewline() },
                        onSendKeyCode = { keyCode -> sendKeyCode(keyCode) },
                        onPasteClipboard = { pasteFromClipboard() }
                    )
                }
            }
        }
        window?.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
        }
        return composeView
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        syncPreferencesFromDisk()
        updateEditorAction(info)
        captureCurrentPrimaryClip()
        personalDictCount = ImePersonalDictionary.wordCount()
        clipboardEntries = ImeClipboardStore.snapshot()
        pendingInternalEdits = 0
        lastSpaceTapMs = 0L
        shouldAutoCapOnStart = shouldAutoCapitalizeNow()
        inputSessionNonce += 1
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (pendingInternalEdits > 0) {
            pendingInternalEdits = (pendingInternalEdits - 1).coerceAtLeast(0)
            return
        }
        val movedExternally = newSelStart != oldSelStart || newSelEnd != oldSelEnd
        if (movedExternally) {
            cursorResetNonce += 1
            refreshAutoCapSignal()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.currentState = Lifecycle.State.STARTED
        }
    }

    private fun markInternalEdit() {
        pendingInternalEdits = (pendingInternalEdits + 1).coerceAtMost(8)
    }

    override fun onDestroy() {
        prefs?.unregisterOnSharedPreferenceChangeListener(prefsListener)
        prefs = null
        clipboardManager?.let { cm ->
            runCatching { cm.removePrimaryClipChangedListener(clipListener) }
        }
        clipboardManager = null
        MechanicalSoundEngine.releaseAll()
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        }
        store.clear()
        super.onDestroy()
    }

    private fun syncPreferencesFromDisk() {
        imeMode = loadImeKeyboardMode(this)
        imeSize = loadImeKeyboardSize(this)
        qwertyLayout = loadImeQwertyLayout(this)
        handedMode = loadImeHandedMode(this)
        keypadSystem = loadKeypadInputSystem(this)
        language = loadT9Language(this)
        secondaryLanguage = loadT9SecondaryLanguage(this)?.takeIf { it != language }
        switchSound = loadMechSwitchSound(this)
        keycapTheme = loadMechKeycapTheme(this)
        hapticsEnabled = loadImeHapticsEnabled(this)
        showNumberRow = loadImeNumberRow(this)
        swipeToWrite = loadImeSwipeToWrite(this)
        swipeToControl = loadImeSwipeToControl(this)
        swipeCursor = loadImeSwipeCursor(this)
        showCursorBar = loadImeShowCursorBar(this)
        autoCapEnabled = loadImeAutoCap(this)
        smartPunctuation = loadImeSmartPunctuation(this)
        swapStarHash = loadImeSwapStarHash(this)
    }

    private fun updateEditorAction(info: EditorInfo?) {
        if (info == null) {
            activeImeAction = EditorInfo.IME_ACTION_NONE
            isMultiLineField = false
            isPasswordField = false
            canAutoCapField = true
            return
        }
        val rawAction = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val inputType = info.inputType
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION

        isMultiLineField = (inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        activeImeAction = if (noEnterAction) EditorInfo.IME_ACTION_NONE else rawAction

        isPasswordField = when (inputClass) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }

        val isUriOrEmail = inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_URI ||
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            )
        val noSuggestions = (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0
        canAutoCapField = !isPasswordField && !isUriOrEmail && !noSuggestions && inputClass != InputType.TYPE_CLASS_NUMBER
    }

    private fun shouldAutoCapitalizeNow(): Boolean {
        if (!autoCapEnabled || !canAutoCapField) return false
        val ic = currentInputConnection ?: return false
        val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
        if (before.isEmpty()) return true
        if (before.endsWith("\n")) return true
        return before.endsWith(". ") || before.endsWith("! ") || before.endsWith("? ")
    }

    private fun refreshAutoCapSignal() {
        if (shouldAutoCapitalizeNow()) {
            autoCapSignalNonce += 1
        }
    }

    private fun learnWordIfAllowed(word: String) {
        if (isPasswordField) return
        ImePersonalDictionary.learn(this, word, language)
        personalDictCount = ImePersonalDictionary.wordCount()
    }

    private fun captureCurrentPrimaryClip() {
        if (isPasswordField) return
        val cm = clipboardManager ?: (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager) ?: return
        val clip = runCatching { cm.primaryClip }.getOrNull() ?: return
        if (clip.itemCount <= 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isSensitive = clip.description?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true
            if (isSensitive) return
        }
        val text = runCatching { clip.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull().orEmpty()
        if (text.isNotBlank()) {
            clipboardEntries = ImeClipboardStore.push(this, text)
        }
    }

    private fun enterLabelForAction(action: Int, multiLine: Boolean): String = when {
        multiLine -> "↵"
        action == EditorInfo.IME_ACTION_GO -> getString(R.string.ime_enter_go)
        action == EditorInfo.IME_ACTION_SEARCH -> getString(R.string.ime_enter_search)
        action == EditorInfo.IME_ACTION_SEND -> getString(R.string.ime_enter_send)
        action == EditorInfo.IME_ACTION_NEXT -> getString(R.string.ime_enter_next)
        action == EditorInfo.IME_ACTION_DONE -> getString(R.string.ime_enter_done)
        else -> "↵"
    }

    private fun commitSmartPunctuation(punct: String) {
        val ic = currentInputConnection ?: return
        markInternalEdit()
        if (!smartPunctuation || !canAutoCapField) {
            ic.commitText(punct, 1)
            refreshAutoCapSignal()
            return
        }
        val before = ic.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        val spacedPunct = setOf(".", ",", "?", "!", ";", ":")
        val closingPunct = setOf(")", "]", "}")
        when {
            punct in spacedPunct -> {
                if (before.length >= 2 && before.last() == ' ' && before[before.lastIndex - 1].isLetterOrDigit()) {
                    ic.deleteSurroundingText(1, 0)
                    ic.commitText("$punct ", 1)
                } else if (before.isNotEmpty() && before.last().isLetter()) {
                    ic.commitText("$punct ", 1)
                } else {
                    ic.commitText(punct, 1)
                }
            }
            punct in closingPunct -> {
                if (before.length >= 2 && before.last() == ' ' && !before[before.lastIndex - 1].isWhitespace()) {
                    ic.deleteSurroundingText(1, 0)
                }
                ic.commitText(punct, 1)
            }
            else -> ic.commitText(punct, 1)
        }
        lastSpaceTapMs = 0L
        refreshAutoCapSignal()
    }

    private fun handleSmartSpace() {
        val ic = currentInputConnection ?: return
        markInternalEdit()
        val now = SystemClock.uptimeMillis()
        if (smartPunctuation && canAutoCapField && (now - lastSpaceTapMs) in 1L..480L) {
            val before = ic.getTextBeforeCursor(3, 0)?.toString().orEmpty()
            if (before.length >= 2 && before.last() == ' ' && before[before.lastIndex - 1].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTapMs = 0L
                refreshAutoCapSignal()
                return
            }
        }
        lastSpaceTapMs = now
        ic.commitText(" ", 1)
        refreshAutoCapSignal()
    }

    private fun commitNewline() {
        markInternalEdit()
        currentInputConnection?.commitText("\n", 1)
        lastSpaceTapMs = 0L
        refreshAutoCapSignal()
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        markInternalEdit()
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        refreshAutoCapSignal()
    }

    private fun deletePreviousWord() {
        val ic = currentInputConnection ?: return
        markInternalEdit()
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            refreshAutoCapSignal()
            return
        }
        val before = ic.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        if (before.isEmpty()) {
            ic.deleteSurroundingText(1, 0)
            refreshAutoCapSignal()
            return
        }
        var idx = before.length
        while (idx > 0 && before[idx - 1].isWhitespace()) idx--
        while (idx > 0 && !before[idx - 1].isWhitespace()) idx--
        val deleteLen = (before.length - idx).coerceAtLeast(1)
        ic.deleteSurroundingText(deleteLen, 0)
        refreshAutoCapSignal()
    }

    private fun handleEnterAction() {
        val ic = currentInputConnection ?: return
        markInternalEdit()
        if (!isMultiLineField && activeImeAction != EditorInfo.IME_ACTION_NONE && activeImeAction != EditorInfo.IME_ACTION_UNSPECIFIED) {
            val handled = ic.performEditorAction(activeImeAction)
            if (handled) return
        }
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        refreshAutoCapSignal()
    }

    private fun sendKeyCode(keyCode: Int) {
        val ic = currentInputConnection ?: return
        if (keyCode == KeyEvent.KEYCODE_ENTER) {
            handleEnterAction()
            return
        }
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            deleteOneChar()
            return
        }
        markInternalEdit()
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun pasteFromClipboard() {
        val cm = clipboardManager ?: (getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager) ?: return
        val text = runCatching { cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
        val fallback = text?.takeIf { it.isNotEmpty() } ?: clipboardEntries.firstOrNull()?.text ?: return
        markInternalEdit()
        currentInputConnection?.commitText(fallback, 1)
    }
}
