package com.bartku.portsidemobile.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val command: String,
    val requiresEnter: Boolean = true,
)

data class Snippet(
    val id: Long = 0L,
    val name: String,
    val command: String,
    val requiresEnter: Boolean = true,
)
