package com.bartku.portsidemobile.ui.terminal

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import kotlin.math.roundToInt

class PortsideTerminalViewClient(
    private val terminalView: () -> TerminalView?,
    private val modifiers: StickyModifiers,
) : TerminalViewClient {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var fontSizeSp = DEFAULT_FONT_SIZE_SP

    override fun onScale(scale: Float): Float {
        val view = terminalView() ?: return 1f
        val nextSize = (fontSizeSp * scale).roundToInt().coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)
        if (nextSize != fontSizeSp) {
            fontSizeSp = nextSize
            view.setTextSize(fontSizeSp)
        }
        return 1f
    }

    override fun onSingleTapUp(e: MotionEvent) {
        terminalView()?.requestFocus()
    }

    override fun shouldBackButtonBeMappedToEscape(): Boolean = false

    override fun shouldEnforceCharBasedInput(): Boolean = true

    override fun shouldUseCtrlSpaceWorkaround(): Boolean = false

    override fun isTerminalViewSelected(): Boolean = true

    override fun copyModeChanged(copyMode: Boolean) = Unit

    override fun onKeyDown(keyCode: Int, e: KeyEvent, session: TerminalSession): Boolean {
        scheduleModifierConsume()
        return false
    }

    override fun onKeyUp(keyCode: Int, e: KeyEvent): Boolean = false

    override fun onLongPress(event: MotionEvent): Boolean = false

    override fun readControlKey(): Boolean = modifiers.ctrl

    override fun readAltKey(): Boolean = modifiers.alt

    override fun readShiftKey(): Boolean = false

    override fun readFnKey(): Boolean = false

    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean {
        scheduleModifierConsume()
        return false
    }

    override fun onEmulatorSet() = Unit

    private fun scheduleModifierConsume() {
        if (!modifiers.ctrl && !modifiers.alt) return
        mainHandler.post { modifiers.clear() }
    }

    override fun logError(tag: String, message: String) = Unit
    override fun logWarn(tag: String, message: String) = Unit
    override fun logInfo(tag: String, message: String) = Unit
    override fun logDebug(tag: String, message: String) = Unit
    override fun logVerbose(tag: String, message: String) = Unit
    override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) = Unit
    override fun logStackTrace(tag: String, e: Exception) = Unit

    private companion object {
        const val DEFAULT_FONT_SIZE_SP = 12
        const val MIN_FONT_SIZE_SP = 8
        const val MAX_FONT_SIZE_SP = 32
    }
}
