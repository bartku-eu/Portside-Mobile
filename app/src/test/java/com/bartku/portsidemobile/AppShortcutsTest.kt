package com.bartku.portsidemobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.ssh.TerminalConnectionState
import com.bartku.portsidemobile.terminal.TerminalSessionUi
import com.bartku.portsidemobile.terminal.TerminalUiState
import com.bartku.portsidemobile.ui.files.FilesSessionSummary
import com.bartku.portsidemobile.ui.files.FilesUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "pl-rPL")
class AppShortcutsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun parsesShortcutUris() {
        assertEquals(ShortcutDestination.SSH, ShortcutDestination.parse(Uri.parse(ShortcutDestination.URI_SSH)))
        assertEquals(ShortcutDestination.SFTP, ShortcutDestination.parse(Uri.parse(ShortcutDestination.URI_SFTP)))
        assertEquals(
            ShortcutDestination.ACTIVE_SSH,
            ShortcutDestination.parse(Uri.parse(ShortcutDestination.URI_ACTIVE_SSH)),
        )
        assertEquals(
            ShortcutDestination.ACTIVE_SFTP,
            ShortcutDestination.parse(Uri.parse(ShortcutDestination.URI_ACTIVE_SFTP)),
        )
        assertEquals(null, ShortcutDestination.parse(Uri.parse("portside://unknown")))
        assertEquals(null, ShortcutDestination.parse(null))
    }

    @Test
    fun buildsDynamicShortcutsWithSessionAndHostNames() {
        val terminal = TerminalUiState(
            sessions = listOf(
                TerminalSessionUi(
                    id = "ssh-1",
                    hostId = 1L,
                    hostName = "Debian",
                    address = "192.168.1.20",
                    status = TerminalConnectionState.CONNECTED,
                    displayName = "Produkcja",
                ),
            ),
            activeSessionId = "ssh-1",
        )
        val filesState = FilesUiState(sessionId = "sftp-1")
        val filesSessions = listOf(
            FilesSessionSummary(
                id = "sftp-1",
                hostId = 2L,
                hostName = "Homeport",
                address = "192.168.1.40",
                path = "/home/pi",
                displayName = "Testy",
            ),
        )

        val specs = buildShortcutSpecs(context, terminal, filesState, filesSessions)

        assertEquals(listOf(ID_LAST_SSH, ID_LAST_SFTP), specs.map { it.id })
        assertEquals("Produkcja · Debian", specs[0].shortLabel)
        assertEquals("Testy · Homeport", specs[1].shortLabel)
        assertEquals(ShortcutDestination.URI_ACTIVE_SSH, specs[0].uri)
        assertEquals(ShortcutDestination.URI_ACTIVE_SFTP, specs[1].uri)
        assertEquals(R.drawable.ic_shortcut_ssh_active, specs[0].iconRes)
        assertEquals(R.drawable.ic_shortcut_sftp_active, specs[1].iconRes)
        assertTrue(specs[0].longLabel.contains("Produkcja"))
        assertTrue(specs[0].longLabel.contains("Debian"))
        assertTrue(specs[1].longLabel.contains("Testy"))
        assertTrue(specs[1].longLabel.contains("Homeport"))
    }

    @Test
    fun dynamicShortcutIntentTargetsMainActivityExplicitly() {
        val intent = buildShortcutIntent(context, ShortcutDestination.URI_ACTIVE_SSH)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(context.packageName, intent.component?.packageName)
        assertEquals(ShortcutDestination.URI_ACTIVE_SSH, intent.dataString)
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            intent.flags and (Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    @Test
    fun hidesDynamicShortcutWhenSessionIsClosed() {
        val filesSessions = listOf(
            FilesSessionSummary(
                id = "sftp-1",
                hostId = 2L,
                hostName = "Homeport",
                address = "192.168.1.40",
                path = "/home/pi",
                displayName = "Testy",
            ),
        )

        val specs = buildShortcutSpecs(
            context = context,
            terminal = TerminalUiState(),
            filesState = FilesUiState(sessionId = null),
            filesSessions = filesSessions,
        )

        assertTrue(specs.isEmpty())
    }
}
