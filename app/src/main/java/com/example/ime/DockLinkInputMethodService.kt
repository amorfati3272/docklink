package com.example.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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
import com.example.ui.components.ImeKeyboardMode
import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.LAYOUT_PREFS_NAME
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.MechanicalSoundEngine
import com.example.ui.components.T9Language
import com.example.ui.components.loadImeHapticsEnabled
import com.example.ui.components.loadImeKeyboardMode
import com.example.ui.components.loadImeNumberRow
import com.example.ui.components.loadKeypadInputSystem
import com.example.ui.components.loadMechKeycapTheme
import com.example.ui.components.loadMechSwitchSound
import com.example.ui.components.loadT9Language
import com.example.ui.components.saveImeHapticsEnabled
import com.example.ui.components.saveImeKeyboardMode
import com.example.ui.components.saveImeNumberRow
import com.example.ui.components.saveKeypadInputSystem
import com.example.ui.components.saveMechKeycapTheme
import com.example.ui.components.saveMechSwitchSound
import com.example.ui.components.saveT9Language
import com.example.ui.theme.DockLinkTheme

/**
 * Real offline Android InputMethodService providing Mechanical QWERTY plus
 * T9, ABC, iTap, LetterWise, eZiText, and 5-column SureType keypads with
 * synthesized mechanical switch sounds and 8 keycap themes.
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
    private var keypadSystem by mutableStateOf(KeypadInputSystem.T9)
    private var language by mutableStateOf(T9Language.EN)
    private var switchSound by mutableStateOf(MechSwitchSound.MX_BROWN)
    private var keycapTheme by mutableStateOf(MechKeycapTheme.BLUSH)
    private var hapticsEnabled by mutableStateOf(true)
    private var showNumberRow by mutableStateOf(true)
    private var activeImeAction by mutableIntStateOf(EditorInfo.IME_ACTION_NONE)
    private var isMultiLineField by mutableStateOf(false)

    private var prefs: SharedPreferences? = null
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        syncPreferencesFromDisk()
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        syncPreferencesFromDisk()
        prefs = getSharedPreferences(LAYOUT_PREFS_NAME, Context.MODE_PRIVATE).also {
            it.registerOnSharedPreferenceChangeListener(prefsListener)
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
                        keypadSystem = keypadSystem,
                        onKeypadSystemChange = { next ->
                            keypadSystem = next
                            saveKeypadInputSystem(this@DockLinkInputMethodService, next)
                        },
                        language = language,
                        onLanguageChange = { next ->
                            language = next
                            saveT9Language(this@DockLinkInputMethodService, next)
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
                        enterLabel = enterLabelForAction(activeImeAction, isMultiLineField),
                        onCommitText = { text ->
                            currentInputConnection?.commitText(text, 1)
                        },
                        onBackspace = {
                            val ic = currentInputConnection ?: return@DockLinkImeKeyboardView
                            val selected = ic.getSelectedText(0)
                            if (!selected.isNullOrEmpty()) {
                                ic.commitText("", 1)
                            } else {
                                ic.deleteSurroundingText(1, 0)
                            }
                        },
                        onEnter = { handleEnterAction() },
                        onSendKeyCode = { keyCode ->
                            sendKeyCode(keyCode)
                        },
                        onPasteClipboard = { pasteFromClipboard() },
                        onOpenImePicker = {
                            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        }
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
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.currentState = Lifecycle.State.STARTED
        }
    }

    override fun onDestroy() {
        prefs?.unregisterOnSharedPreferenceChangeListener(prefsListener)
        prefs = null
        MechanicalSoundEngine.releaseAll()
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        }
        store.clear()
        super.onDestroy()
    }

    private fun syncPreferencesFromDisk() {
        imeMode = loadImeKeyboardMode(this)
        keypadSystem = loadKeypadInputSystem(this)
        language = loadT9Language(this)
        switchSound = loadMechSwitchSound(this)
        keycapTheme = loadMechKeycapTheme(this)
        hapticsEnabled = loadImeHapticsEnabled(this)
        showNumberRow = loadImeNumberRow(this)
    }

    private fun updateEditorAction(info: EditorInfo?) {
        if (info == null) {
            activeImeAction = EditorInfo.IME_ACTION_NONE
            isMultiLineField = false
            return
        }
        val rawAction = info.imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        isMultiLineField = (info.inputType and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        activeImeAction = if (noEnterAction) EditorInfo.IME_ACTION_NONE else rawAction
    }

    private fun enterLabelForAction(action: Int, multiLine: Boolean): String = when {
        multiLine -> "↵"
        action == EditorInfo.IME_ACTION_GO -> "Go"
        action == EditorInfo.IME_ACTION_SEARCH -> "Search"
        action == EditorInfo.IME_ACTION_SEND -> "Send"
        action == EditorInfo.IME_ACTION_NEXT -> "Next"
        action == EditorInfo.IME_ACTION_DONE -> "Done"
        else -> "↵"
    }

    private fun handleEnterAction() {
        val ic = currentInputConnection ?: return
        if (!isMultiLineField && activeImeAction != EditorInfo.IME_ACTION_NONE && activeImeAction != EditorInfo.IME_ACTION_UNSPECIFIED) {
            val handled = ic.performEditorAction(activeImeAction)
            if (handled) return
        }
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }

    private fun sendKeyCode(keyCode: Int) {
        val ic = currentInputConnection ?: return
        if (keyCode == KeyEvent.KEYCODE_ENTER) {
            handleEnterAction()
            return
        }
        if (keyCode == KeyEvent.KEYCODE_DEL) {
            val selected = ic.getSelectedText(0)
            if (!selected.isNullOrEmpty()) {
                ic.commitText("", 1)
            } else {
                ic.deleteSurroundingText(1, 0)
            }
            return
        }
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun pasteFromClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() ?: return
        if (text.isNotEmpty()) {
            currentInputConnection?.commitText(text, 1)
        }
    }
}
