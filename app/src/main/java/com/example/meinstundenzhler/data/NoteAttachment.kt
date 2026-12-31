package com.example.meinstundenzhler.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "note_attachments",
    foreignKeys = [
        ForeignKey(
            entity = Note::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["noteId"])]
)
data class NoteAttachment(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val noteId: Long,
    val displayName: String,
    val fileName: String,
    val mimeType: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class NoteAttachmentCount(
    val noteId: Long,
    val count: Int
)
