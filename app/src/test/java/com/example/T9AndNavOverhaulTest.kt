package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.components.DockKeyboardMode
import com.example.ui.components.MechT9Keypad
import com.example.ui.components.MechanicalKeyboardDeck
import com.example.ui.components.T9Language
import com.example.ui.components.T9PredictiveEngine
import com.example.ui.components.T9ShiftState
import com.example.ui.components.applyT9CharCase
import com.example.ui.components.applyT9WordCase
import com.example.ui.components.nextShiftStateOnTap
import com.example.core.scrcpy.ScrcpySessionClient
import com.example.core.scrcpy.SndcpyHostRuntime
import com.example.core.scrcpy.SndcpyHostService
import com.example.ui.components.t9RowsForLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h915dp")
@ConscryptMode(ConscryptMode.Mode.OFF)
class T9AndNavOverhaulTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dockAndLinkDestinations_stayFixedAcrossLocales() {
        val baseContext = RuntimeEnvironment.getApplication()
        var activeLang by mutableStateOf("en")
        var dockLabel = ""
        var linkLabel = ""
        var controlLabel = ""

        composeRule.setContent {
            val conf = remember(activeLang) {
                android.content.res.Configuration(baseContext.resources.configuration).apply {
                    setLocale(Locale.forLanguageTag(activeLang))
                }
            }
            val localizedContext = remember(conf) {
                baseContext.createConfigurationContext(conf)
            }
            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides conf
            ) {
                dockLabel = DockDestination.DOCK.labelText()
                linkLabel = DockDestination.LINK.labelText()
                controlLabel = DockDestination.CONTROL.labelText()
            }
        }

        listOf("en", "tr", "es", "de", "fr").forEach { lang ->
            composeRule.runOnIdle { activeLang = lang }
            composeRule.waitForIdle()

            assertEquals("Dock must stay untranslated in $lang", "Dock", dockLabel)
            assertEquals("Link must stay untranslated in $lang", "Link", linkLabel)
            assertTrue("Control tab should have non-empty label in $lang", controlLabel.isNotBlank())
        }
    }

    @Test
    fun embeddedSndcpyHost_exposesDockLinkPackagesAndIdleDefault() {
        assertTrue(ScrcpySessionClient.EMBEDDED_SNDCPY_PACKAGES.contains("com.aistudio.docklink.v7k2mx"))
        assertTrue(ScrcpySessionClient.EMBEDDED_SNDCPY_PACKAGES.contains("com.dock.scrcpy"))
        assertTrue(ScrcpySessionClient.EMBEDDED_SNDCPY_PACKAGES.contains("com.dock.control"))
        assertEquals("sndcpy", SndcpyHostService.SOCKET_NAME)
        assertEquals(48_000, SndcpyHostService.SAMPLE_RATE_HZ)
        assertFalse(SndcpyHostRuntime.state.value.isRunning)
    }

    @Test
    fun keyboardModesAndLanguages_excludeNumpadAndJapanese() {
        assertEquals(
            listOf(DockKeyboardMode.LIVE, DockKeyboardMode.MECHANICAL, DockKeyboardMode.T9),
            DockKeyboardMode.entries
        )
        assertEquals(
            listOf(T9Language.EN, T9Language.TR, T9Language.DE, T9Language.ES, T9Language.FR),
            T9Language.entries
        )
    }

    @Test
    fun t9KeyLayouts_placeSpecialCharsAfterDigits() {
        val tr = t9RowsForLanguage(T9Language.TR).flatten().associateBy { it.digit }
        assertEquals("abc2ç", tr.getValue("2").cycleChars)
        assertEquals("ghi4ğı", tr.getValue("4").cycleChars)
        assertEquals("mno6ö", tr.getValue("6").cycleChars)
        assertEquals("pqrs7ş", tr.getValue("7").cycleChars)
        assertEquals("tuv8ü", tr.getValue("8").cycleChars)

        val de = t9RowsForLanguage(T9Language.DE).flatten().associateBy { it.digit }
        assertEquals("abc2ä", de.getValue("2").cycleChars)
        assertEquals("pqrs7ß", de.getValue("7").cycleChars)

        val es = t9RowsForLanguage(T9Language.ES).flatten().associateBy { it.digit }
        assertEquals("mno6ñó", es.getValue("6").cycleChars)

        val fr = t9RowsForLanguage(T9Language.FR).flatten().associateBy { it.digit }
        assertEquals("abc2àâç", fr.getValue("2").cycleChars)
    }

    @Test
    fun t9ShiftStateMachine_supportsSingleShiftAndDoubleTapCapsLock() {
        // First tap: OFF -> SHIFT
        assertEquals(
            T9ShiftState.SHIFT,
            nextShiftStateOnTap(T9ShiftState.OFF, nowMs = 1000L, lastTapMs = 0L)
        )
        // Rapid second tap (200ms <= 450ms): SHIFT -> CAPS_LOCK
        assertEquals(
            T9ShiftState.CAPS_LOCK,
            nextShiftStateOnTap(T9ShiftState.SHIFT, nowMs = 1200L, lastTapMs = 1000L)
        )
        // Slow second tap (700ms > 450ms): SHIFT -> OFF
        assertEquals(
            T9ShiftState.OFF,
            nextShiftStateOnTap(T9ShiftState.SHIFT, nowMs = 1700L, lastTapMs = 1000L)
        )
        // Tap while CAPS_LOCK: CAPS_LOCK -> OFF
        assertEquals(
            T9ShiftState.OFF,
            nextShiftStateOnTap(T9ShiftState.CAPS_LOCK, nowMs = 1500L, lastTapMs = 1200L)
        )
    }

    @Test
    fun t9PredictiveEngine_predictsAcrossAllFiveLanguagesAndTurkishCase() {
        assertTrue(
            T9PredictiveEngine.predict("43556", T9Language.EN, T9ShiftState.OFF).contains("hello")
        )
        assertTrue(
            T9PredictiveEngine.predict("73526", T9Language.TR, T9ShiftState.SHIFT).contains("Selam")
        )
        assertTrue(
            T9PredictiveEngine.predict("42556", T9Language.DE, T9ShiftState.OFF).contains("hallo")
        )
        assertTrue(
            T9PredictiveEngine.predict("4652", T9Language.ES, T9ShiftState.OFF).contains("hola")
        )
        assertTrue(
            T9PredictiveEngine.predict("63724", T9Language.FR, T9ShiftState.OFF).contains("merci")
        )

        // Turkish dotted/dotless 'i' rules
        assertEquals("İ", applyT9CharCase('i', T9ShiftState.SHIFT, T9Language.TR))
        assertEquals("I", applyT9CharCase('ı', T9ShiftState.SHIFT, T9Language.TR))
        assertEquals("İYİYİM", applyT9WordCase("iyiyim", T9ShiftState.CAPS_LOCK, T9Language.TR))
    }

    @Test
    fun t9KeypadUi_removesBottomZeroButtonPredictsAndDoubleTapsCapsLock() {
        val committed = mutableListOf<String>()
        var shift by mutableStateOf(T9ShiftState.OFF)

        composeRule.setContent {
            MaterialTheme {
                MechT9Keypad(
                    language = T9Language.EN,
                    onCycleLanguage = {},
                    shiftState = shift,
                    onShiftStateChange = { shift = it },
                    onKeyClickFeedback = {},
                    onCommitText = { committed += it },
                    onSendKey = { _, _, _ -> }
                )
            }
        }

        // Bottom utility zero button must not exist anymore; 0 is on the main dialpad key
        assertEquals(0, composeRule.onAllNodesWithTag("t9_digit_0").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("t9_key_0").assertIsDisplayed()

        // Tap 4-3-5-5-6 ("hello") and commit with 0 key (prediction + trailing space)
        listOf("t9_key_4", "t9_key_3", "t9_key_5", "t9_key_5", "t9_key_6").forEach { tag ->
            composeRule.onNodeWithTag(tag).performClick()
        }
        composeRule.onNodeWithText("hello").assertIsDisplayed()
        composeRule.onNodeWithTag("t9_key_0").performClick()
        assertEquals(listOf("hello "), committed)

        // Single tap -> Shift ("Abc"), quick double tap -> Caps Lock ("ABC"), next tap -> OFF ("abc")
        composeRule.onNodeWithTag("t9_key_star").performClick()
        assertEquals(T9ShiftState.SHIFT, shift)
        composeRule.onNodeWithTag("t9_key_star").performClick()
        assertEquals(T9ShiftState.CAPS_LOCK, shift)
        composeRule.onNodeWithTag("t9_key_star").performClick()
        assertEquals(T9ShiftState.OFF, shift)
    }

    @Test
    fun mechanicalKeyboard_showsNumpadInPortraitAndFullKeyboardInLandscape() {
        var landscapeRequested = false
        val sentKeys = mutableListOf<Pair<Byte?, Int?>>()
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(width = 400.dp, height = 700.dp)) {
                    MechanicalKeyboardDeck(
                        isBluetoothHid = false,
                        onSendKey = { hid, _, adb -> sentKeys += hid to adb },
                        onRequestLandscape = { landscapeRequested = true },
                        initialT9Mode = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mechanical_keyboard_deck").assertIsDisplayed()
        composeRule.onNodeWithTag("mech_numpad_deck").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("mech_layout_chip").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("mech_numpad_key_7").assertIsDisplayed().performClick()
        assertEquals(listOf(0x5F.toByte() to 151), sentKeys)
        composeRule.onNodeWithTag("mech_rotate_landscape_chip").assertIsDisplayed().performClick()
        assertTrue(landscapeRequested)
        assertFalse(DockKeyboardMode.entries.any { it.name == "NUMPAD" })
    }

    @Test
    fun mechanicalKeyboardInLandscape_showsFullAnsiKeyboardNotNumpad() {
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(width = 800.dp, height = 360.dp)) {
                    MechanicalKeyboardDeck(
                        isBluetoothHid = false,
                        onSendKey = { _, _, _ -> },
                        initialT9Mode = false
                    )
                }
            }
        }

        composeRule.onNodeWithTag("mechanical_keyboard_deck").assertIsDisplayed()
        composeRule.onNodeWithTag("mech_layout_chip").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithTag("mech_numpad_deck").fetchSemanticsNodes().size)
    }
}
