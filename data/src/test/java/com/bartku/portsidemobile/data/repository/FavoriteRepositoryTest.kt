package com.bartku.portsidemobile.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.bartku.portsidemobile.data.db.PortsideDatabase
import com.bartku.portsidemobile.data.model.AuthType
import com.bartku.portsidemobile.data.model.Host
import com.bartku.portsidemobile.data.db.toEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FavoriteRepositoryTest {
    private lateinit var database: PortsideDatabase
    private lateinit var repository: RoomFavoriteRepository
    private var hostId: Long = 0L

    @Before
    fun setUp() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PortsideDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomFavoriteRepository(database.favoriteDao())
        val host = Host(
            id = 0L,
            name = "Debian Mini PC",
            groupName = "HOMELAB & LAN",
            address = "192.168.1.20",
            port = 22,
            username = "bartku",
            authType = AuthType.PASSWORD,
            secretId = "secret",
        )
        hostId = database.hostDao().insert(host.toEntity())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun addsObservesAndRemovesFavorites() = runBlocking {
        repository.addFavorite(hostId, "/home/bartku/app.apk", "app.apk", isDirectory = false)
        repository.addFavorite(hostId, "/home/bartku/projects", "projects", isDirectory = true)

        val favorites = repository.observeFavorites(hostId).first()
        assertEquals(2, favorites.size)
        assertTrue(favorites.any { it.path == "/home/bartku/app.apk" && !it.isDirectory })
        assertTrue(favorites.any { it.path == "/home/bartku/projects" && it.isDirectory })

        repository.removeFavorite(hostId, "/home/bartku/app.apk")
        assertEquals(1, repository.observeFavorites(hostId).first().size)
    }

    @Test
    fun renamingAndDeletingFoldersUpdatesFavoritePaths() = runBlocking {
        repository.addFavorite(hostId, "/home/bartku/projects", "projects", isDirectory = true)
        repository.addFavorite(hostId, "/home/bartku/projects/app.yml", "app.yml", isDirectory = false)
        repository.addFavorite(hostId, "/home/bartku/other.txt", "other.txt", isDirectory = false)

        repository.renameFavorite(hostId, "/home/bartku/projects", "/home/bartku/work", "work")
        val renamed = repository.observeFavorites(hostId).first()
        assertTrue(renamed.any { it.path == "/home/bartku/work" && it.name == "work" })
        assertTrue(renamed.any { it.path == "/home/bartku/work/app.yml" })
        assertTrue(renamed.any { it.path == "/home/bartku/other.txt" })

        repository.removeFavoriteTree(hostId, "/home/bartku/work")
        assertEquals(listOf("/home/bartku/other.txt"), repository.observeFavorites(hostId).first().map { it.path })
    }
}
