package com.bartku.portsidemobile.ui.terminal

import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import kotlin.math.roundToInt

class PortsideTerminalViewClient(
    private val terminalView: () -> TerminalView?,
    private val modifiers: StickyModifiers,
    initialFontSizePx: Int,
) : TerminalViewClient {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var baseFontSizePx = initialFontSizePx
    private var fontSizePx = initialFontSizePx

    val baseFontSize: Int
        get() = baseFontSizePx

    /** Applies the persisted base size; a later pinch zoom only changes the live size. */
    fun applyBaseFontSize(view: TerminalView, px: Int) {
        baseFontSizePx = px
        fontSizePx = px
        view.setTextSize(px)
    }

    override fun onScale(scale: Float): Float {
        val view = terminalView() ?: return 1f
        val density = view.resources.displayMetrics.scaledDensity
        val minPx = (MIN_FONT_SIZE_SP * density).roundToInt().coerceAtLeast(8)
        val maxPx = (MAX_FONT_SIZE_SP * density).roundToInt().coerceAtLeast(minPx)
        val nextPx = (fontSizePx * scale).roundToInt().coerceIn(minPx, maxPx)
        if (nextPx != fontSizePx) {
            fontSizePx = nextPx
            view.setTextSize(nextPx)
        }
        return 1f
    }

    override fun onSingleTapUp(e: MotionEvent) {
        showTerminalKeyboard(terminalView())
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
        const val MIN_FONT_SIZE_SP = 8
        const val MAX_FONT_SIZE_SP = 32
    }
}

/**
 * Restores focus and asks the IME to show again after the user dismissed the
 * keyboard. A plain requestFocus() is not enough when the terminal view already
 * has focus.
 */
internal fun showTerminalKeyboard(view: View?) {
    val target = view ?: return
    target.requestFocus()
    target.post {
        val inputMethodManager = target.context.getSystemService(InputMethodManager::class.java) ?: return@post
        inputMethodManager.showSoftInput(target, 0)
    }
}
