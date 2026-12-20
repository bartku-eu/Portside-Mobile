package com.bartku.portsidemobile

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.backup.BackupCrypto
import com.bartku.portsidemobile.backup.BackupException
import com.bartku.portsidemobile.backup.PortsideBackupManager
import com.bartku.portsidemobile.data.db.PortsideDatabase
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.repository.HostSaveResult
import com.bartku.portsidemobile.data.repository.RoomHostRepository
import com.bartku.portsidemobile.data.repository.RoomSnippetRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupTest {
    private lateinit var database: PortsideDatabase
    private lateinit var secrets: InMemorySecrets
    private lateinit var hostRepository: RoomHostRepository
    private lateinit var snippetRepository: RoomSnippetRepository
    private lateinit var manager: PortsideBackupManager

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PortsideDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secrets = InMemorySecrets()
        hostRepository = RoomHostRepository(database.hostDao(), secrets)
        snippetRepository = RoomSnippetRepository(database.snippetDao())
        manager = PortsideBackupManager(hostRepository, snippetRepository, secrets)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun encryptedBackupRoundTripsPasswordAndHidesPlaintext() {
        val plain = """{"hello":"portside"}"""
        val encrypted = BackupCrypto.encrypt(plain, "tajne-haslo")
        val envelope = JSONObject(encrypted)
        assertTrue(envelope.getBoolean("encrypted"))
        assertFalse(encrypted.contains("hello"))
        assertEquals(plain, BackupCrypto.decrypt(envelope, "tajne-haslo"))

        try {
            BackupCrypto.decrypt(envelope, "zle-haslo")
            org.junit.Assert.fail("Expected BackupException")
        } catch (_: BackupException) {
            // expected
        }
    }

    @Test
    fun exportAndImportRestoresHostsSecretsSnippetsAndRelay() = runBlocking {
        val relay = (hostRepository.saveHost(hostInput("Relay Pi", "192.168.1.10", "relay-secret")) as HostSaveResult.Saved).host
        val target = hostRepository.saveHost(
            hostInput("Debian Mini PC", "192.168.1.20", "target-secret").copy(
                relayHostId = relay.id,
                fallbackAddress = "100.64.0.20",
                fallbackPort = "2222",
            ),
        ) as HostSaveResult.Saved
        snippetRepository.addSnippet("List files", "ls -la", true)
        snippetRepository.addSnippet("Status", "uptime", false)

        val json = manager.exportJson("backup-pass")
        assertTrue(manager.isEncrypted(json))
        assertFalse(json.contains("target-secret"))

        // Simulate restoring on a fresh database by deleting all data.
        hostRepository.deleteHost(relay)
        hostRepository.deleteHost(target.host)
        snippetRepository.observeSnippets().first().forEach { snippetRepository.deleteSnippet(it) }
        assertTrue(hostRepository.observeHosts().first().isEmpty())
        assertTrue(snippetRepository.observeSnippets().first().isEmpty())

        val result = manager.importJson(json, "backup-pass")
        assertEquals(2, result.importedHosts)
        assertEquals(2, result.importedSnippets)

        val restoredHosts = hostRepository.observeHosts().first()
        assertEquals(2, restoredHosts.size)
        val restoredRelay = restoredHosts.first { it.name == "Relay Pi" }
        val restoredTarget = restoredHosts.first { it.name == "Debian Mini PC" }
        assertEquals(restoredRelay.id, restoredTarget.relayHostId)
        assertEquals("100.64.0.20", restoredTarget.fallbackAddress)
        assertEquals(2222, restoredTarget.fallbackPort)
        assertEquals("target-secret", secrets.get(restoredTarget.secretId!!))
        assertEquals("relay-secret", secrets.get(restoredRelay.secretId!!))
        assertEquals(2, snippetRepository.observeSnippets().first().size)
    }

    @Test
    fun plainBackupCanBeImportedWithoutPassword() = runBlocking {
        hostRepository.saveHost(hostInput("Host A", "192.168.1.30", "secret-a"))
        val json = manager.exportJson(null)
        assertFalse(manager.isEncrypted(json))

        val result = manager.importJson(json, null)
        assertEquals(1, result.importedHosts)
        assertEquals(0, result.importedSnippets)
        assertEquals(2, hostRepository.observeHosts().first().size)
    }

    @Test
    fun wrongPasswordIsRejected() = runBlocking {
        hostRepository.saveHost(hostInput("Host A", "192.168.1.30", "secret-a"))
        val json = manager.exportJson("correct")

        try {
            manager.importJson(json, "wrong")
            org.junit.Assert.fail("Expected BackupException")
        } catch (_: BackupException) {
            // expected
        }
        assertEquals(1, hostRepository.observeHosts().first().size)
    }

    private fun hostInput(name: String, address: String, secret: String) = HostInput(
        name = name,
        groupName = "HOMELAB & LAN",
        address = address,
        fallbackAddress = "",
        port = "22",
        username = "bartku",
        authType = AuthType.PASSWORD,
        secret = secret,
        wolEnabled = false,
        macAddress = "",
        broadcastAddress = "255.255.255.255",
        wolPort = "9",
    )
}

private class InMemorySecrets : SecretStore {
    private val values = mutableMapOf<String, String>()

    override fun put(id: String, value: String) {
        values[id] = value
    }

    override fun get(id: String): String? = values[id]

    override fun delete(id: String) {
        values.remove(id)
    }
}
