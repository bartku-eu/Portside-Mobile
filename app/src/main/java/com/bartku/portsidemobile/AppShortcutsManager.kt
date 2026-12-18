package com.bartku.portsidemobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.bartku.portsidemobile.terminal.TerminalSessionManager
import com.bartku.portsidemobile.terminal.TerminalUiState
import com.bartku.portsidemobile.ui.files.FilesSessionManager
import com.bartku.portsidemobile.ui.files.FilesSessionSummary
import com.bartku.portsidemobile.ui.files.FilesUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal const val ID_LAST_SSH = "last_ssh_session"
internal const val ID_LAST_SFTP = "last_sftp_session"

internal data class ShortcutSpec(
    val id: String,
    val shortLabel: String,
    val longLabel: String,
    val iconRes: Int,
    val uri: String,
    val rank: Int,
)

internal fun buildShortcutIntent(context: Context, uri: String): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        .setClass(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

internal fun buildShortcutSpecs(
    context: Context,
    terminal: TerminalUiState,
    filesState: FilesUiState,
    filesSessions: List<FilesSessionSummary>,
): List<ShortcutSpec> {
    val specs = mutableListOf<ShortcutSpec>()
    val activeTerminal = terminal.activeSession
    if (activeTerminal != null) {
        val displayName = activeTerminal.displayName.ifBlank { activeTerminal.hostName }
        specs += ShortcutSpec(
            id = ID_LAST_SSH,
            shortLabel = "$displayName · ${activeTerminal.hostName}",
            longLabel = context.getString(
                R.string.shortcut_last_ssh_long,
                displayName,
                activeTerminal.hostName,
            ),
            iconRes = R.drawable.ic_shortcut_ssh_active,
            uri = ShortcutDestination.URI_ACTIVE_SSH,
            rank = 0,
        )
    }
    val activeFiles = filesSessions.firstOrNull { it.id == filesState.sessionId }
    if (activeFiles != null) {
        val displayName = activeFiles.displayName.ifBlank { activeFiles.hostName }
        specs += ShortcutSpec(
            id = ID_LAST_SFTP,
            shortLabel = "$displayName · ${activeFiles.hostName}",
            longLabel = context.getString(
                R.string.shortcut_last_sftp_long,
                displayName,
                activeFiles.hostName,
            ),
            iconRes = R.drawable.ic_shortcut_sftp_active,
            uri = ShortcutDestination.URI_ACTIVE_SFTP,
            rank = 1,
        )
    }
    return specs
}

/**
 * Keeps launcher shortcuts in sync with in-memory SSH and SFTP sessions.
 * Dynamic shortcuts disappear when their session is closed and are cleaned
 * up on the next start if the process was killed in the meantime.
 */
class AppShortcutsManager(
    context: Context,
    terminalSessionManager: TerminalSessionManager,
    filesSessionManager: FilesSessionManager,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var lastPublished: List<ShortcutSpec>? = null

    init {
        scope.launch {
            combine(
                terminalSessionManager.uiState,
                filesSessionManager.uiState,
                filesSessionManager.sessions,
            ) { terminal, filesState, filesSessions ->
                Triple(terminal, filesState, filesSessions)
            }
                .distinctUntilChanged()
                .collect { (terminal, filesState, filesSessions) ->
                    val specs = buildShortcutSpecs(appContext, terminal, filesState, filesSessions)
                    if (specs != lastPublished) {
                        lastPublished = specs
                        publish(specs)
                    }
                }
        }
    }

    private fun publish(specs: List<ShortcutSpec>) {
        try {
            if (specs.isEmpty()) {
                ShortcutManagerCompat.removeAllDynamicShortcuts(appContext)
            } else {
                val shortcuts = specs.map { spec ->
                    ShortcutInfoCompat.Builder(appContext, spec.id)
                        .setShortLabel(spec.shortLabel)
                        .setLongLabel(spec.longLabel)
                        .setIcon(IconCompat.createWithResource(appContext, spec.iconRes))
                        .setIntent(buildShortcutIntent(appContext, spec.uri))
                        .setRank(spec.rank)
                        .build()
                }
                ShortcutManagerCompat.setDynamicShortcuts(appContext, shortcuts)
            }
        } catch (_: Exception) {
            // Launchers may not support dynamic shortcuts; static shortcuts still work.
        }
    }
}
