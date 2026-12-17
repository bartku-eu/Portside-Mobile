package com.bartku.portsidemobile

import com.bartku.portsidemobile.ui.terminal.TerminalInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalInputTest {
    @Test
    fun sanitizePasteNormalizesNewlinesAndRemovesTrailingNewlines() {
        val result = TerminalInput.sanitizePaste("echo one\r\necho two\r\n")

        assertEquals("echo one\necho two", result)
    }

    @Test
    fun sanitizePasteKeepsTabsAndUnicodeButStripsControlCharacters() {
        val result = TerminalInput.sanitizePaste("printf '\u001b[31mzażółć\u0007'\tkońcówka\u0000\n")

        assertEquals("printf '[31mzażółć'\tkońcówka", result)
    }

    @Test
    fun controlByteMapsLettersToTerminalControlCodes() {
        assertEquals(3, TerminalInput.controlByte('C')?.toInt())
        assertEquals(4, TerminalInput.controlByte('d')?.toInt())
        assertEquals(15, TerminalInput.controlByte('O')?.toInt())
        assertEquals(24, TerminalInput.controlByte('x')?.toInt())
        assertNull(TerminalInput.controlByte('1'))
    }

    @Test
    fun multilinePasteRequiresReviewWithoutBracketedPaste() {
        assertTrue(TerminalInput.needsPasteReview("one\ntwo", bracketedPasteEnabled = false))
        assertFalse(TerminalInput.needsPasteReview("one\ntwo", bracketedPasteEnabled = true))
        assertFalse(TerminalInput.needsPasteReview("echo one", bracketedPasteEnabled = false))
    }
}
