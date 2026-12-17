package com.bartku.portsidemobile.ui.terminal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class StickyModifiers {
    var ctrl by mutableStateOf(false)
        private set
    var alt by mutableStateOf(false)
        private set

    fun toggleCtrl() {
        ctrl = !ctrl
    }

    fun toggleAlt() {
        alt = !alt
    }

    fun clear() {
        ctrl = false
        alt = false
    }
}

object TerminalInput {
    /**
     * Normalizes clipboard text for terminal input:
     * - CRLF/CR become LF,
     * - trailing newlines are removed so a paste does not auto-execute,
     * - ESC, C0 controls (except TAB/LF) and C1 controls are stripped.
     */
    fun sanitizePaste(text: String): String {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val output = StringBuilder(normalized.length)
        for (character in normalized) {
            val code = character.code
            when {
                character == '\n' || character == '\t' -> output.append(character)
                code < 0x20 || code == 0x7F -> Unit
                code in 0x80..0x9F -> Unit
                else -> output.append(character)
            }
        }
        return output.toString().trimEnd('\n')
    }

    fun controlByte(letter: Char): Byte? = when (letter) {
        in 'a'..'z' -> (letter - 'a' + 1).toByte()
        in 'A'..'Z' -> (letter - 'A' + 1).toByte()
        else -> null
    }

    fun controlSequence(letter: Char): ByteArray? = controlByte(letter)?.let { byteArrayOf(it) }

    fun needsPasteReview(sanitizedText: String, bracketedPasteEnabled: Boolean): Boolean =
        sanitizedText.contains('\n') && !bracketedPasteEnabled
}
