package com.bartku.portsidemobile.data.repository

import com.bartku.portsidemobile.data.db.Snippet
import com.bartku.portsidemobile.data.db.SnippetDao
import com.bartku.portsidemobile.data.db.SnippetEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface SnippetRepository {
    fun observeSnippets(): Flow<List<Snippet>>
    suspend fun addSnippet(name: String, command: String, requiresEnter: Boolean): Long
    suspend fun deleteSnippet(snippet: Snippet)
}

class RoomSnippetRepository(
    private val dao: SnippetDao,
) : SnippetRepository {
    override fun observeSnippets(): Flow<List<Snippet>> =
        dao.observeAll().map { entities ->
            entities.map { Snippet(it.id, it.name, it.command, it.requiresEnter) }
        }

    override suspend fun addSnippet(name: String, command: String, requiresEnter: Boolean): Long =
        dao.insert(
            SnippetEntity(
                name = name.trim(),
                command = command,
                requiresEnter = requiresEnter,
            ),
        )

    override suspend fun deleteSnippet(snippet: Snippet) {
        dao.delete(SnippetEntity(snippet.id, snippet.name, snippet.command, snippet.requiresEnter))
    }
}
