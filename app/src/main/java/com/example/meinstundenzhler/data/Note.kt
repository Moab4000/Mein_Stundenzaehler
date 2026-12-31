package com.example.meinstundenzhler.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val dateMillis: Long,
    val content: String = "",
    val collection: String = "",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
