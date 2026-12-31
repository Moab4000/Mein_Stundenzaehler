package com.example.meinstundenzhler.data

import kotlinx.serialization.Serializable

@Serializable
data class BackupCollection(
    val name: String,
    val colorHex: Long = 0L
)

@Serializable
data class BackupAttachment(
    val id: Long = 0,
    val noteId: Long,
    val displayName: String,
    val fileName: String,
    val mimeType: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class Backup(
    val monthlyLists: List<MonthlyList>,
    val shifts: List<Shift>,
    val notes: List<Note>,
    val noteCollections: List<BackupCollection> = emptyList(),
    val noteAttachments: List<BackupAttachment> = emptyList()
)
