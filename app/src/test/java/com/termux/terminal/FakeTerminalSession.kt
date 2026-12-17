package com.termux.terminal

/**
 * Test-only terminal session with an external transport. It lets Robolectric/Roborazzi
 * render deterministic terminal output without starting a PTY or opening a network socket.
 */
class FakeTerminalSession(
    client: TerminalSessionClient,
) : TerminalSession(client) {
    init {
        setExternalRunning(true, 0)
        updateSize(80, 24, 8, 16)
    }

    override fun updateSize(columns: Int, rows: Int, cellWidthPixels: Int, cellHeightPixels: Int) {
        updateExternalEmulatorSize(columns, rows, cellWidthPixels, cellHeightPixels)
    }

    override fun write(data: ByteArray, offset: Int, count: Int) = Unit

    override fun finishIfRunning() {
        setExternalRunning(false, 0)
    }

    fun feed(text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        appendExternalOutput(bytes, bytes.size)
    }
}

class NoopTerminalSessionClient : TerminalSessionClient {
    override fun onTextChanged(changedSession: TerminalSession) = Unit
    override fun onTitleChanged(changedSession: TerminalSession) = Unit
    override fun onSessionFinished(finishedSession: TerminalSession) = Unit
    override fun onCopyTextToClipboard(session: TerminalSession, text: String) = Unit
    override fun onPasteTextFromClipboard(session: TerminalSession?) = Unit
    override fun onBell(session: TerminalSession) = Unit
    override fun onColorsChanged(session: TerminalSession) = Unit
    override fun onTerminalCursorStateChange(state: Boolean) = Unit
    override fun setTerminalShellPid(session: TerminalSession, pid: Int) = Unit
    override fun getTerminalCursorStyle(): Int? = null
    override fun logError(tag: String, message: String) = Unit
    override fun logWarn(tag: String, message: String) = Unit
    override fun logInfo(tag: String, message: String) = Unit
    override fun logDebug(tag: String, message: String) = Unit
    override fun logVerbose(tag: String, message: String) = Unit
    override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) = Unit
    override fun logStackTrace(tag: String, e: Exception) = Unit
    override fun hasLogLevelDebug(): Boolean = false
    override fun hasLogLevelVerbose(): Boolean = false
}
