package com.bartku.portsidemobile.data.repository

import com.bartku.portsidemobile.data.db.FavoriteDao
import com.bartku.portsidemobile.data.db.FavoriteEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

data class Favorite(
    val id: Long,
    val hostId: Long,
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val addedAt: Long,
)

interface FavoriteRepository {
    fun observeFavorites(hostId: Long): Flow<List<Favorite>>
    suspend fun addFavorite(hostId: Long, path: String, name: String, isDirectory: Boolean)
    suspend fun removeFavorite(hostId: Long, path: String)
    suspend fun removeFavoriteTree(hostId: Long, path: String)
    suspend fun renameFavorite(hostId: Long, oldPath: String, newPath: String, newName: String)
}

class RoomFavoriteRepository(
    private val dao: FavoriteDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : FavoriteRepository {
    override fun observeFavorites(hostId: Long): Flow<List<Favorite>> =
        dao.observeForHost(hostId).map { entities ->
            entities.map { entity ->
                Favorite(
                    id = entity.id,
                    hostId = entity.hostId,
                    path = entity.path,
                    name = entity.name,
                    isDirectory = entity.isDirectory,
                    addedAt = entity.addedAt,
                )
            }
        }

    override suspend fun addFavorite(hostId: Long, path: String, name: String, isDirectory: Boolean) {
        withContext(ioDispatcher) {
            dao.insert(
                FavoriteEntity(
                    hostId = hostId,
                    path = path,
                    name = name,
                    isDirectory = isDirectory,
                    addedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    override suspend fun removeFavorite(hostId: Long, path: String) {
        withContext(ioDispatcher) {
            dao.delete(hostId, path)
        }
    }

    override suspend fun removeFavoriteTree(hostId: Long, path: String) {
        withContext(ioDispatcher) {
            dao.deleteTree(hostId, path)
        }
    }

    override suspend fun renameFavorite(hostId: Long, oldPath: String, newPath: String, newName: String) {
        withContext(ioDispatcher) {
            dao.renameExact(hostId, oldPath, newPath, newName)
            dao.renameChildren(hostId, oldPath, newPath)
        }
    }
}
