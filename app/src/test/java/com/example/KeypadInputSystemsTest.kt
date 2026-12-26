package com.example

import com.example.ui.components.KeypadInputSystem
import com.example.ui.components.KeypadSystemEngine
import com.example.ui.components.MechKeycapTheme
import com.example.ui.components.MechSwitchSound
import com.example.ui.components.T9Language
import com.example.ui.components.T9ShiftState
import com.example.ui.components.sureTypeKeyForChar
import com.example.ui.components.sureTypeRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeypadInputSystemsTest {

    @Test
    fun allSixKeypadSystems_areExposedInExpectedOrder() {
        assertEquals(
            listOf(
                KeypadInputSystem.T9,
                KeypadInputSystem.ABC,
                KeypadInputSystem.ITAP,
                KeypadInputSystem.LETTERWISE,
                KeypadInputSystem.EZITEXT,
                KeypadInputSystem.SURETYPE
            ),
            KeypadInputSystem.entries
        )
    }

    @Test
    fun itapAndEZiText_predictAndCompleteAcrossLanguages() {
        // iTap: 4-3-5-5 ("hell") should include "hello" completion quickly
        val itapEn = KeypadSystemEngine.predictITap("4355", T9Language.EN, T9ShiftState.OFF)
        assertTrue("iTap EN should offer 'hello' for 4355, got $itapEn", itapEn.contains("hello"))

        // eZiText: Turkish 7-3-5-2-6 ("selam")
        val eziTr = KeypadSystemEngine.predictEZiText("73526", T9Language.TR, T9ShiftState.SHIFT)
        assertTrue("eZiText TR should offer 'Selam' for 73526, got $eziTr", eziTr.contains("Selam"))

        // eZiText: German 4-2-5-5-6 ("hallo")
        val eziDe = KeypadSystemEngine.predictEZiText("42556", T9Language.DE, T9ShiftState.OFF)
        assertTrue("eZiText DE should offer 'hallo' for 42556, got $eziDe", eziDe.contains("hallo"))

        // eZiText next-word suggestions
        val nextEn = KeypadSystemEngine.predictNextWord("thank", T9Language.EN, T9ShiftState.OFF)
        assertTrue("Expected 'you' after 'thank', got $nextEn", nextEn.contains("you"))
        val nextEs = KeypadSystemEngine.predictNextWord("hola", T9Language.ES, T9ShiftState.OFF)
        assertFalse("Expected ES next-word suggestions after 'hola'", nextEs.isEmpty())
    }

    @Test
    fun letterWise_ranksContextualNextLettersWithoutWordLockIn() {
        // After 'q' in EN, key '8' (t,u,v) must strongly rank 'u' first!
        val afterQ = KeypadSystemEngine.predictLetterWiseChoices("q", "8", T9Language.EN, T9ShiftState.OFF)
        assertEquals("u", afterQ.first())
        assertTrue(afterQ.containsAll(listOf("t", "u", "v")))

        // After 't' in EN, key '4' (g,h,i) should rank 'h' ahead of 'g'
        val afterT = KeypadSystemEngine.predictLetterWiseChoices("t", "4", T9Language.EN, T9ShiftState.OFF)
        assertTrue("Expected 'h' before 'g' after 't', got $afterT", afterT.indexOf("h") < afterT.indexOf("g"))

        // Turkish dotted I preserved under SHIFT
        val trShifted = KeypadSystemEngine.predictLetterWiseChoices("s", "4", T9Language.TR, T9ShiftState.SHIFT)
        assertTrue("Expected Turkish shifted I or İ in $trShifted", trShifted.contains("İ") || trShifted.contains("I"))
    }

    @Test
    fun sureType_mapsReducedQwertyAndPredictsAcrossLanguages() {
        val rows = sureTypeRows()
        assertEquals(3, rows.size)
        assertEquals(5, rows[0].size)
        assertEquals(5, rows[1].size)
        assertEquals(4, rows[2].size)

        // "hello" -> h(g), e(e), l(l), l(l), o(o)
        val helloSig = "hello".mapNotNull { sureTypeKeyForChar(it) }.joinToString("")
        val enPreds = KeypadSystemEngine.predictSureType(helloSig, T9Language.EN, T9ShiftState.OFF)
        assertTrue("SureType EN should predict 'hello' from $helloSig, got $enPreds", enPreds.contains("hello"))

        // "merci" -> m(m), e(e), r(e), c(c), i(u)
        val merciSig = "merci".mapNotNull { sureTypeKeyForChar(it) }.joinToString("")
        val frPreds = KeypadSystemEngine.predictSureType(merciSig, T9Language.FR, T9ShiftState.OFF)
        assertTrue("SureType FR should predict 'merci' from $merciSig, got $frPreds", frPreds.contains("merci"))

        // "hola" -> h(g), o(o), l(l), a(a)
        val holaSig = "hola".mapNotNull { sureTypeKeyForChar(it) }.joinToString("")
        val esPreds = KeypadSystemEngine.predictSureType(holaSig, T9Language.ES, T9ShiftState.SHIFT)
        assertTrue("SureType ES should predict 'Hola' from $holaSig, got $esPreds", esPreds.contains("Hola"))
    }

    @Test
    fun mechanicalThemesAndSounds_expandedWithDockTheme() {
        assertEquals(9, MechKeycapTheme.entries.size)
        assertEquals(MechKeycapTheme.DOCK, MechKeycapTheme.entries.first())
        assertEquals(8, MechSwitchSound.entries.size)
        assertTrue(MechKeycapTheme.entries.contains(MechKeycapTheme.DOCK))
        assertTrue(MechKeycapTheme.entries.contains(MechKeycapTheme.TERMINAL))
        assertTrue(MechKeycapTheme.entries.contains(MechKeycapTheme.BOTANICAL))
        assertTrue(MechKeycapTheme.entries.contains(MechKeycapTheme.OCEAN))
        assertTrue(MechKeycapTheme.entries.contains(MechKeycapTheme.SUNSET))
    }
}
