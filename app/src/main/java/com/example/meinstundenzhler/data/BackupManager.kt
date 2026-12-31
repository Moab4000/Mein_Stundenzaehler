package com.example.meinstundenzhler.data

import androidx.room.withTransaction
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupManager(private val db: AppDatabase) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun createBackupJson(): String {
        val lists = db.monthlyListDao().getAllOnce()
        val shifts = db.shiftDao().getAllOnce()
        val notes = db.noteDao().getAllOnce()
        val collections = db.noteDao().getAllCollectionsOnce().map {
            BackupCollection(name = it.name, colorHex = it.colorHex)
        }
        val attachments = db.noteDao().getAllAttachmentsOnce().map {
            BackupAttachment(
                id = it.id,
                noteId = it.noteId,
                displayName = it.displayName,
                fileName = it.fileName,
                mimeType = it.mimeType,
                createdAt = it.createdAt
            )
        }

        val backup = Backup(
            monthlyLists = lists,
            shifts = shifts,
            notes = notes,
            noteCollections = collections,
            noteAttachments = attachments
        )

        return json.encodeToString(backup)
    }

    suspend fun restoreBackupFromJson(jsonString: String) {
        val backup = json.decodeFromString<Backup>(jsonString)

        db.withTransaction {
            // Clear existing data atomically so failures never lose existing data
            db.monthlyListDao().deleteAll()
            db.shiftDao().deleteAll()
            db.noteDao().deleteAllAttachments()
            db.noteDao().deleteAllCollections()
            db.noteDao().deleteAll()

            // Insert new data
            db.monthlyListDao().insertAll(backup.monthlyLists)
            db.shiftDao().insertAll(backup.shifts)
            db.noteDao().insertAllCollections(
                backup.noteCollections.map { NoteCollection(name = it.name, colorHex = it.colorHex) }
            )
            db.noteDao().insertAll(backup.notes)
            db.noteDao().insertAllAttachments(
                backup.noteAttachments.map {
                    NoteAttachment(
                        id = it.id,
                        noteId = it.noteId,
                        displayName = it.displayName,
                        fileName = it.fileName,
                        mimeType = it.mimeType,
                        createdAt = it.createdAt
                    )
                }
            )
        }
    }
}
