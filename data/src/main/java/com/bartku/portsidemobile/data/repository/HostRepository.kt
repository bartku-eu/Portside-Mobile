package com.bartku.portsidemobile.data.repository

import com.bartku.portsidemobile.data.db.HostDao
import com.bartku.portsidemobile.data.db.toDomain
import com.bartku.portsidemobile.data.db.toEntity
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.model.HostField
import com.bartku.portsidemobile.data.model.HostFieldError
import com.bartku.portsidemobile.data.model.HostInput
import com.bartku.portsidemobile.data.model.HostValidator
import com.bartku.portsidemobile.data.secrets.SecretStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed interface HostSaveResult {
    data class Saved(val host: Host) : HostSaveResult
    data class Invalid(val errors: Map<HostField, HostFieldError>) : HostSaveResult
}

interface HostRepository {
    fun observeHosts(): Flow<List<Host>>
    suspend fun getHost(id: Long): Host?
    suspend fun saveHost(input: HostInput): HostSaveResult
    suspend fun deleteHost(host: Host)
}

class RoomHostRepository(
    private val dao: HostDao,
    private val secretStore: SecretStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HostRepository {
    override fun observeHosts(): Flow<List<Host>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getHost(id: Long): Host? = withContext(ioDispatcher) {
        dao.getById(id)?.toDomain()
    }

    override suspend fun saveHost(input: HostInput): HostSaveResult {
        val validation = HostValidator.validate(input)
        val host = validation.host
        if (!validation.isValid || host == null) {
            return HostSaveResult.Invalid(validation.errors)
        }

        return withContext(ioDispatcher) {
            val existingSecretId = if (host.id != 0L) dao.getById(host.id)?.secretId else null
            val normalizedSecret = HostValidator.normalizeSecret(host.authType, input.secret)
            val secretId = host.secretId
            var newSecretStored = false
            try {
                if (normalizedSecret != null && !secretId.isNullOrBlank()) {
                    secretStore.put(secretId, normalizedSecret)
                    newSecretStored = true
                }
                val savedId = if (host.id == 0L) {
                    dao.insert(host.toEntity())
                } else {
                    dao.update(host.toEntity())
                    host.id
                }
                if (existingSecretId != null && existingSecretId != secretId) {
                    secretStore.delete(existingSecretId)
                }
                val savedHost = host.copy(id = savedId)
                HostSaveResult.Saved(savedHost)
            } catch (error: Exception) {
                if (newSecretStored && existingSecretId != secretId && secretId != null) {
                    secretStore.delete(secretId)
                }
                throw error
            }
        }
    }

    override suspend fun deleteHost(host: Host) {
        withContext(ioDispatcher) {
            dao.delete(host.toEntity())
            host.secretId?.let { secretStore.delete(it) }
        }
    }
}
