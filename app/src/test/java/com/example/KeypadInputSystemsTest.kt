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

    @Test
    fun dictionaries_haveExpandedCleanCoverageAcrossAllFiveLanguages() {
        val en = com.example.ui.components.T9Dictionaries.EN_WORDS
        val tr = com.example.ui.components.T9Dictionaries.TR_WORDS
        val de = com.example.ui.components.T9Dictionaries.DE_WORDS
        val es = com.example.ui.components.T9Dictionaries.ES_WORDS
        val fr = com.example.ui.components.T9Dictionaries.FR_WORDS

        assertTrue("EN dictionary should have >= 6500 words, got ${en.size}", en.size >= 6500)
        assertTrue("TR dictionary should have >= 6500 words, got ${tr.size}", tr.size >= 6500)
        assertTrue("DE dictionary should have >= 6500 words, got ${de.size}", de.size >= 6500)
        assertTrue("ES dictionary should have >= 6500 words, got ${es.size}", es.size >= 6500)
        assertTrue("FR dictionary should have >= 6500 words, got ${fr.size}", fr.size >= 6500)

        assertFalse("Junk token 'tion' should be filtered from EN", en.contains("tion"))
        assertFalse("Junk token 'reg' should be filtered from EN", en.contains("reg"))
    }

    @Test
    fun bilingualPriority_ranksPrimaryLanguageBeforeSecondary() {
        // T9: TR + EN should predict both Turkish and English words with primary priority
        val trEn = com.example.ui.components.T9PredictiveEngine.predict(
            digits = "43556",
            language = T9Language.TR,
            shiftState = T9ShiftState.OFF,
            secondaryLanguage = T9Language.EN
        )
        assertTrue("TR+EN should still surface English 'hello' for 43556, got $trEn", trEn.contains("hello"))

        // QWERTY prefix: typing 'cok' in TR+EN predicts accented 'çok' first
        val trQwerty = KeypadSystemEngine.predictQwertyPrefix(
            prefix = "cok",
            language = T9Language.TR,
            shiftState = T9ShiftState.OFF,
            secondaryLanguage = T9Language.EN
        )
        assertEquals("çok", trQwerty.firstOrNull())

        // QWERTY prefix: typing 'hello' in TR+EN surfaces English 'hello' from secondary dict
        val trEnHello = KeypadSystemEngine.predictQwertyPrefix(
            prefix = "hello",
            language = T9Language.TR,
            shiftState = T9ShiftState.OFF,
            secondaryLanguage = T9Language.EN
        )
        assertTrue("TR+EN QWERTY should predict 'hello', got $trEnHello", trEnHello.contains("hello"))
    }

    @Test
    fun glideTyping_predictsWordsOnQwertyAndSureType() {
        val enGlide = KeypadSystemEngine.predictGlide(
            tracedPath = "hjerklpo",
            language = T9Language.EN,
            shiftState = T9ShiftState.OFF,
            isSureType = false
        )
        assertTrue("QWERTY glide should predict 'hello', got $enGlide", enGlide.contains("hello"))

        val trGlide = KeypadSystemEngine.predictGlide(
            tracedPath = "swedrflam",
            language = T9Language.TR,
            shiftState = T9ShiftState.OFF,
            isSureType = false,
            secondaryLanguage = T9Language.EN
        )
        assertTrue("TR QWERTY glide should predict 'selam', got $trGlide", trGlide.contains("selam"))

        // SureType glide for "hello" -> g-e-l-o
        val sureGlide = KeypadSystemEngine.predictGlide(
            tracedPath = "gedlo",
            language = T9Language.EN,
            shiftState = T9ShiftState.OFF,
            isSureType = true
        )
        assertTrue("SureType glide should predict 'hello', got $sureGlide", sureGlide.contains("hello"))
    }

    @Test
    fun imeModesAndDynamicSizes_coverAllThreeLayoutsAndFourScales() {
        assertEquals(
            listOf(
                com.example.ui.components.ImeKeyboardMode.MECH_QWERTY,
                com.example.ui.components.ImeKeyboardMode.KEYPAD_3X4,
                com.example.ui.components.ImeKeyboardMode.SURETYPE
            ),
            com.example.ui.components.ImeKeyboardMode.entries
        )
        assertEquals(4, com.example.ui.components.ImeKeyboardSize.entries.size)
        assertTrue(com.example.ui.components.ImeKeyboardSize.COMPACT.scale < com.example.ui.components.ImeKeyboardSize.NORMAL.scale)
        assertTrue(com.example.ui.components.ImeKeyboardSize.LARGE.scale < com.example.ui.components.ImeKeyboardSize.EXTRA_LARGE.scale)
    }

    @Test
    fun personalDictionary_learnsAndBoostsAcrossT9QwertyAndGlide() {
        val dict = com.example.ime.ImePersonalDictionary
        dict.clear(null)
        try {
            dict.learn(null, "docklink", T9Language.EN, boost = 3)
            assertTrue(dict.containsWord("docklink"))
            assertEquals(1, dict.wordCount())

            // T9 signature for "docklink": d(3) o(6) c(2) k(5) l(5) i(4) n(6) k(5)
            val t9Matches = com.example.ui.components.T9PredictiveEngine.predict(
                digits = "36255465",
                language = T9Language.EN,
                shiftState = T9ShiftState.OFF
            )
            assertEquals("docklink", t9Matches.firstOrNull())

            // QWERTY prefix
            val qwertyMatches = KeypadSystemEngine.predictQwertyPrefix(
                prefix = "dockl",
                language = T9Language.EN,
                shiftState = T9ShiftState.SHIFT
            )
            assertEquals("Docklink", qwertyMatches.firstOrNull())

            // Glide typing
            val glideMatches = KeypadSystemEngine.predictGlide(
                tracedPath = "docklink",
                language = T9Language.EN,
                shiftState = T9ShiftState.OFF,
                isSureType = false
            )
            assertEquals("docklink", glideMatches.firstOrNull())
        } finally {
            dict.clear(null)
        }
    }

    @Test
    fun smartMidWordKey1_predictsContractionsAcrossLanguages() {
        // EN: 36618 -> don't, 4817 -> it's (via both predict() and predictWithMidWordOne())
        val dont = com.example.ui.components.T9PredictiveEngine.predict(
            digits = "36618",
            language = T9Language.EN,
            shiftState = T9ShiftState.OFF
        )
        assertTrue("Expected don't for 36618, got $dont", dont.contains("don't"))

        val its = com.example.ui.components.T9PredictiveEngine.predictWithMidWordOne(
            rawMid = "4817",
            language = T9Language.EN,
            shiftState = T9ShiftState.SHIFT
        )
        assertTrue("Expected It's for 4817, got $its", its.contains("It's"))

        // FR: 21378 -> c'est
        val cest = com.example.ui.components.T9PredictiveEngine.predictWithMidWordOne(
            rawMid = "21378",
            language = T9Language.FR,
            shiftState = T9ShiftState.OFF
        )
        assertTrue("Expected c'est for 21378, got $cest", cest.contains("c'est"))
    }

    @Test
    fun regionalQwertyAuto_resolvesLocalizedLayoutsForAllFiveLanguages() {
        val auto = com.example.ui.components.ImeQwertyLayout.AUTO
        assertEquals(com.example.ui.components.ImeQwertyLayout.QWERTY, auto.resolveFor(T9Language.EN))
        assertEquals(com.example.ui.components.ImeQwertyLayout.TURKISH_Q, auto.resolveFor(T9Language.TR))
        assertEquals(com.example.ui.components.ImeQwertyLayout.QWERTZ, auto.resolveFor(T9Language.DE))
        assertEquals(com.example.ui.components.ImeQwertyLayout.AZERTY, auto.resolveFor(T9Language.FR))
        assertEquals(com.example.ui.components.ImeQwertyLayout.SPANISH, auto.resolveFor(T9Language.ES))
    }

    @Test
    fun clipboardStore_maintainsOrderPinningAndClearUnpinned() {
        val store = com.example.ime.ImeClipboardStore
        store.clearUnpinned(null)
        store.snapshot().forEach { store.remove(null, it.id) }
        try {
            store.push(null, "first clip")
            val afterSecond = store.push(null, "second clip")
            assertEquals("second clip", afterSecond.first().text)

            val firstId = afterSecond.first { it.text == "first clip" }.id
            val afterPin = store.togglePin(null, firstId)
            assertEquals("first clip", afterPin.first().text)
            assertTrue(afterPin.first().pinned)

            val afterClear = store.clearUnpinned(null)
            assertEquals(1, afterClear.size)
            assertEquals("first clip", afterClear.first().text)
        } finally {
            store.snapshot().forEach { store.remove(null, it.id) }
        }
    }
}


