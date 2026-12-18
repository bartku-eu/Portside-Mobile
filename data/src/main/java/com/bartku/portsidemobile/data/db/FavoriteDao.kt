package com.bartku.portsidemobile.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE hostId = :hostId ORDER BY isDirectory DESC, name COLLATE NOCASE ASC")
    fun observeForHost(hostId: Long): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE hostId = :hostId AND path = :path LIMIT 1")
    suspend fun get(hostId: Long, path: String): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity): Long

    @Query("DELETE FROM favorites WHERE hostId = :hostId AND path = :path")
    suspend fun delete(hostId: Long, path: String)

    @Query(
        "DELETE FROM favorites WHERE hostId = :hostId AND " +
            "(path = :path OR substr(path, 1, length(:path) + 1) = :path || '/')",
    )
    suspend fun deleteTree(hostId: Long, path: String)

    @Query("DELETE FROM favorites WHERE hostId = :hostId")
    suspend fun deleteForHost(hostId: Long)

    @Query("UPDATE favorites SET path = :newPath, name = :newName WHERE hostId = :hostId AND path = :oldPath")
    suspend fun renameExact(hostId: Long, oldPath: String, newPath: String, newName: String)

    @Query(
        "UPDATE favorites SET path = :newPath || substr(path, length(:oldPath) + 1) " +
            "WHERE hostId = :hostId AND substr(path, 1, length(:oldPath) + 1) = :oldPath || '/'",
    )
    suspend fun renameChildren(hostId: Long, oldPath: String, newPath: String)
}
