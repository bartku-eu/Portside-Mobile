package com.bartku.portsidemobile

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.HostSaveResult
import com.bartku.portsidemobile.data.secrets.SecretStore
import com.bartku.portsidemobile.ssh.SshHostKeyVerifier
import com.bartku.portsidemobile.terminal.TerminalSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "pl-rPL")
class TerminalSessionManagerTest {
    private val host = Host(
        id = 1L,
        name = "Debian Mini PC",
        groupName = "HOMELAB & LAN",
        address = "127.0.0.1",
        port = 1,
        username = "bartku",
        authType = AuthType.PASSWORD,
        secretId = "secret-1",
    )

    private fun manager(secrets: SecretStore): TerminalSessionManager {
        val context: Context = ApplicationProvider.getApplicationContext()
        val repository = object : HostRepository {
            override fun observeHosts(): Flow<List<Host>> = flowOf(listOf(host))
            override suspend fun getHost(id: Long): Host? = host.takeIf { it.id == id }
            override suspend fun saveHost(input: HostInput): HostSaveResult =
                HostSaveResult.Invalid(emptyMap())
            override suspend fun deleteHost(host: Host) = Unit
        }
        return TerminalSessionManager(
            context = context,
            hostRepository = repository,
            secretStore = secrets,
            hostKeyVerifier = SshHostKeyVerifier { _, _, _ -> true },
        )
    }

    @Test
    fun addSessionAlwaysCreatesFreshEntryForSameHost() {
        val secrets = MapSecretStore(mapOf("secret-1" to "secret"))
        val manager = manager(secrets)

        try {
            assertTrue(manager.addSession(host))
            assertTrue(manager.addSession(host))
            val sessions = manager.uiState.value.sessions
            assertEquals(2, sessions.size)
            assertEquals(2, sessions.count { it.hostId == host.id })
            assertEquals(listOf("Sesja 1", "Sesja 2"), sessions.map { it.displayName })
            assertEquals(2, manager.uiState.value.activeConnectionCount)
            assertEquals("Sesja 2", manager.uiState.value.activeSessionDisplayName)
        } finally {
            manager.disconnectAll()
        }
    }

    @Test
    fun renameSessionIsRememberedOnlyWhileSessionIsOpen() {
        val secrets = MapSecretStore(mapOf("secret-1" to "secret"))
        val manager = manager(secrets)

        try {
            manager.addSession(host)
            manager.addSession(host)
            val second = manager.uiState.value.sessions.last()
            manager.renameSession(second.id, "Produkcja")
            assertEquals("Produkcja", manager.uiState.value.sessions.last().displayName)
            assertEquals("Produkcja", manager.uiState.value.activeSessionDisplayName)

            manager.closeSession(second.id)
            assertEquals(listOf("Sesja 1"), manager.uiState.value.sessions.map { it.displayName })

            manager.addSession(host)
            val fresh = manager.uiState.value.sessions.last()
            assertEquals("Sesja 3", fresh.displayName)
        } finally {
            manager.disconnectAll()
        }
    }

    @Test
    fun addSessionWithoutStoredSecretReturnsFalse() {
        val manager = manager(MapSecretStore(emptyMap()))

        assertFalse(manager.addSession(host))
        assertTrue(manager.uiState.value.sessions.isEmpty())
    }
}

private class MapSecretStore(
    private val values: Map<String, String>,
) : SecretStore {
    override fun put(id: String, value: String) = Unit
    override fun get(id: String): String? = values[id]
    override fun delete(id: String) = Unit
}
