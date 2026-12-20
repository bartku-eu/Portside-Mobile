package com.bartku.portsidemobile.backup

import com.bartku.portsidemobile.data.db.Snippet
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.repository.HostRepository
import com.bartku.portsidemobile.data.repository.HostSaveResult
import com.bartku.portsidemobile.data.repository.SnippetRepository
import com.bartku.portsidemobile.data.secrets.SecretStore
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupImportResult(
    val importedHosts: Int,
    val importedSnippets: Int,
)

interface BackupManager {
    fun isEncrypted(json: String): Boolean
    suspend fun exportJson(password: String?): String
    suspend fun importJson(json: String, password: String?): BackupImportResult
}

class PortsideBackupManager(
    private val hostRepository: HostRepository,
    private val snippetRepository: SnippetRepository,
    private val secretStore: SecretStore,
) : BackupManager {
    override fun isEncrypted(json: String): Boolean =
        runCatching { JSONObject(json).optBoolean("encrypted", false) }.getOrDefault(false)

    override suspend fun exportJson(password: String?): String = withContext(Dispatchers.IO) {
        val hosts = hostRepository.observeHosts().first()
        val snippets = snippetRepository.observeSnippets().first()
        val payload = JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("encrypted", false)
            put("exportedAt", Instant.now().toString())
            put("hosts", JSONArray().apply { hosts.forEach { put(hostToJson(it)) } })
            put("snippets", JSONArray().apply { snippets.forEach { put(snippetToJson(it)) } })
        }
        val plain = payload.toString(2)
        val secretPassword = password?.takeIf { it.isNotEmpty() }
        if (secretPassword == null) plain else BackupCrypto.encrypt(plain, secretPassword)
    }

    override suspend fun importJson(json: String, password: String?): BackupImportResult =
        withContext(Dispatchers.IO) {
            val outer = runCatching { JSONObject(json) }.getOrElse {
                throw BackupException("Nieprawidłowy plik JSON.")
            }
            if (outer.optString("format") != FORMAT) {
                throw BackupException("To nie jest plik backupu Portside.")
            }
            val version = outer.optInt("version", -1)
            if (version != VERSION) {
                throw BackupException("Nieobsługiwana wersja backupu: $version.")
            }
            val payload = if (outer.optBoolean("encrypted", false)) {
                val secretPassword = password?.takeIf { it.isNotEmpty() }
                    ?: throw BackupException("Ten backup jest zaszyfrowany. Podaj hasło.")
                val decrypted = BackupCrypto.decrypt(outer, secretPassword)
                runCatching { JSONObject(decrypted) }.getOrElse {
                    throw BackupException("Uszkodzony backup.")
                }
            } else {
                outer
            }

            val importedHosts = parseHosts(payload.optJSONArray("hosts") ?: JSONArray())
            val importedSnippets = parseSnippets(payload.optJSONArray("snippets") ?: JSONArray())

            importedHosts.forEach { imported ->
                val validation = HostValidator.validate(imported.input)
                if (!validation.isValid) {
                    throw BackupException(
                        "Nieprawidłowy host w backupie: ${imported.input.name.ifBlank { "(bez nazwy)" }}.",
                    )
                }
            }

            val idMap = mutableMapOf<Long, Long>()
            val savedHosts = mutableListOf<Pair<BackupHost, Host>>()
            for (item in importedHosts) {
                when (val result = hostRepository.saveHost(item.input)) {
                    is HostSaveResult.Saved -> {
                        if (item.originalId > 0L) idMap[item.originalId] = result.host.id
                        savedHosts += item to result.host
                    }
                    is HostSaveResult.Invalid -> throw BackupException(
                        "Nie udało się zaimportować hosta: ${item.input.name}.",
                    )
                }
            }
            for ((item, saved) in savedHosts) {
                val newRelayId = item.relayHostId?.let { idMap[it] } ?: continue
                if (newRelayId == saved.id) continue
                val current = hostRepository.getHost(saved.id) ?: continue
                val updateInput = current.toInput().copy(
                    relayHostId = newRelayId,
                    secret = "",
                    secretId = current.secretId,
                    existingAuthType = current.authType,
                )
                hostRepository.saveHost(updateInput)
            }

            var importedSnippetCount = 0
            for (snippet in importedSnippets) {
                snippetRepository.addSnippet(snippet.name, snippet.command, snippet.requiresEnter)
                importedSnippetCount++
            }
            BackupImportResult(
                importedHosts = savedHosts.size,
                importedSnippets = importedSnippetCount,
            )
        }

    private fun parseHosts(array: JSONArray): List<BackupHost> {
        val result = mutableListOf<BackupHost>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: throw BackupException("Uszkodzony wpis hosta w backupie.")
            result += parseHost(obj)
        }
        return result
    }

    private fun parseHost(obj: JSONObject): BackupHost {
        val authType = AuthType.entries.firstOrNull { it.name == obj.optString("authType") }
            ?: AuthType.PASSWORD
        val relayHostId = if (obj.has("relayHostId") && !obj.isNull("relayHostId")) {
            obj.optLong("relayHostId").takeIf { it > 0L }
        } else {
            null
        }
        val fallbackPort = if (obj.has("fallbackPort") && !obj.isNull("fallbackPort")) {
            obj.optInt("fallbackPort").takeIf { it > 0 }?.toString().orEmpty()
        } else {
            ""
        }
        val input = HostInput(
            name = obj.optString("name", ""),
            groupName = obj.optString("groupName", HostValidator.DEFAULT_GROUP),
            address = obj.optString("address", ""),
            fallbackAddress = obj.optString("fallbackAddress", ""),
            fallbackPort = fallbackPort,
            port = obj.optInt("port", HostValidator.DEFAULT_PORT).toString(),
            username = obj.optString("username", ""),
            authType = authType,
            secret = obj.optString("secret", ""),
            wolEnabled = obj.optBoolean("wolEnabled", false),
            macAddress = obj.optString("macAddress", ""),
            broadcastAddress = obj.optString("broadcastAddress", HostValidator.DEFAULT_BROADCAST),
            wolPort = obj.optInt("wolPort", HostValidator.DEFAULT_WOL_PORT).toString(),
            relayCommand = obj.optString("relayCommand", HostValidator.DEFAULT_RELAY_COMMAND),
            powerSleepCommand = obj.optString("powerSleepCommand", "sudo systemctl suspend"),
            powerRebootCommand = obj.optString("powerRebootCommand", "sudo systemctl reboot"),
            powerPoweroffCommand = obj.optString("powerPoweroffCommand", "sudo poweroff"),
        )
        return BackupHost(
            originalId = obj.optLong("id", 0L),
            relayHostId = relayHostId,
            input = input,
        )
    }

    private fun parseSnippets(array: JSONArray): List<Snippet> {
        val result = mutableListOf<Snippet>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val name = obj.optString("name", "").trim()
            val command = obj.optString("command", "")
            if (name.isEmpty() || command.isBlank()) continue
            result += Snippet(
                id = 0L,
                name = name,
                command = command,
                requiresEnter = obj.optBoolean("requiresEnter", true),
            )
        }
        return result
    }

    private fun hostToJson(host: Host): JSONObject = JSONObject().apply {
        put("id", host.id)
        put("name", host.name)
        put("groupName", host.groupName)
        put("address", host.address)
        put("fallbackAddress", host.fallbackAddress)
        put("fallbackPort", host.fallbackPort)
        put("port", host.port)
        put("username", host.username)
        put("authType", host.authType.name)
        put("secret", host.secretId?.let { secretStore.get(it) } ?: "")
        put("wolEnabled", host.wolEnabled)
        put("macAddress", host.macAddress)
        put("broadcastAddress", host.broadcastAddress)
        put("wolPort", host.wolPort)
        put("relayHostId", host.relayHostId)
        put("relayCommand", host.relayCommand)
        put("powerSleepCommand", host.powerSleepCommand)
        put("powerRebootCommand", host.powerRebootCommand)
        put("powerPoweroffCommand", host.powerPoweroffCommand)
    }

    private fun snippetToJson(snippet: Snippet): JSONObject = JSONObject().apply {
        put("name", snippet.name)
        put("command", snippet.command)
        put("requiresEnter", snippet.requiresEnter)
    }

    private fun Host.toInput(): HostInput = HostInput(
        id = id,
        name = name,
        groupName = groupName,
        address = address,
        fallbackAddress = fallbackAddress.orEmpty(),
        fallbackPort = fallbackPort?.toString().orEmpty(),
        port = port.toString(),
        username = username,
        authType = authType,
        secret = "",
        secretId = secretId,
        existingAuthType = authType,
        wolEnabled = wolEnabled,
        macAddress = macAddress.orEmpty(),
        broadcastAddress = broadcastAddress,
        wolPort = wolPort.toString(),
        relayHostId = relayHostId,
        relayCommand = relayCommand,
        powerSleepCommand = powerSleepCommand,
        powerRebootCommand = powerRebootCommand,
        powerPoweroffCommand = powerPoweroffCommand,
    )

    private data class BackupHost(
        val originalId: Long,
        val relayHostId: Long?,
        val input: HostInput,
    )

    private companion object {
        const val FORMAT = "portside-backup"
        const val VERSION = 1
    }
}
