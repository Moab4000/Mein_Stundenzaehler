package com.example.meinstundenzhler.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "note_collections")
data class NoteCollection(
    @PrimaryKey
    val name: String,
    val colorHex: Long = 0L
)
