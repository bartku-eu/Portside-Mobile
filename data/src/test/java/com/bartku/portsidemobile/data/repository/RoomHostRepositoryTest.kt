package com.bartku.portsidemobile.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.data.db.PortsideDatabase
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.secrets.SecretStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class RoomHostRepositoryTest {
    private lateinit var database: PortsideDatabase
    private lateinit var secrets: InMemorySecretStore
    private lateinit var repository: RoomHostRepository

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PortsideDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secrets = InMemorySecretStore()
        repository = RoomHostRepository(database.hostDao(), secrets)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun savesHostWithEncryptedSecretReferenceAndObservesIt() = runBlocking {
        val result = repository.saveHost(input())

        assertTrue(result is HostSaveResult.Saved)
        val saved = (result as HostSaveResult.Saved).host
        assertTrue(saved.id > 0)
        assertNotNull(saved.secretId)
        assertEquals("secret-password", secrets.get(saved.secretId!!))

        val hosts = repository.observeHosts().first()
        assertEquals(1, hosts.size)
        assertEquals("Debian Mini PC", hosts.single().name)
        assertEquals(2222, hosts.single().fallbackPort)
    }

    @Test
    fun editingWithoutSecretKeepsExistingSecret() = runBlocking {
        val saved = (repository.saveHost(input()) as HostSaveResult.Saved).host
        val oldSecretId = saved.secretId!!

        val updated = repository.saveHost(
            input().copy(
                id = saved.id,
                name = "Debian renamed",
                secret = "",
                secretId = oldSecretId,
                existingAuthType = AuthType.PASSWORD,
            ),
        )

        assertTrue(updated is HostSaveResult.Saved)
        assertEquals("Debian renamed", (updated as HostSaveResult.Saved).host.name)
        assertEquals(oldSecretId, updated.host.secretId)
        assertEquals("secret-password", secrets.get(oldSecretId))
    }

    @Test
    fun changingAuthMethodRequiresNewSecret() = runBlocking {
        val saved = (repository.saveHost(input()) as HostSaveResult.Saved).host

        val result = repository.saveHost(
            input().copy(
                id = saved.id,
                authType = AuthType.PRIVATE_KEY,
                secret = "",
                secretId = saved.secretId,
                existingAuthType = AuthType.PASSWORD,
            ),
        )

        assertTrue(result is HostSaveResult.Invalid)
        assertTrue("SECRET" in (result as HostSaveResult.Invalid).errors.keys.map { it.name })
    }

    @Test
    fun deletingHostDeletesItsSecret() = runBlocking {
        val saved = (repository.saveHost(input()) as HostSaveResult.Saved).host
        val secretId = saved.secretId!!

        repository.deleteHost(saved)

        assertTrue(repository.observeHosts().first().isEmpty())
        assertNull(secrets.get(secretId))
    }

    private fun input() = HostInput(
        name = "Debian Mini PC",
        groupName = "HOMELAB & LAN",
        address = "192.168.1.20",
        fallbackAddress = "100.64.0.20",
        fallbackPort = "2222",
        port = "22",
        username = "bartku",
        authType = AuthType.PASSWORD,
        secret = "secret-password",
        wolEnabled = true,
        macAddress = "AA:BB:CC:DD:EE:FF",
        broadcastAddress = "192.168.1.255",
        wolPort = "9",
    )
}

private class InMemorySecretStore : SecretStore {
    private val values = mutableMapOf<String, String>()

    override fun put(id: String, value: String) {
        values[id] = value
    }

    override fun get(id: String): String? = values[id]

    override fun delete(id: String) {
        values.remove(id)
    }
}
