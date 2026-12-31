package com.example.meinstundenzhler.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: Note): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<Note>)

    @Delete
    suspend fun delete(note: Note)

    @Update
    suspend fun update(note: Note)

    @Query("SELECT * FROM notes")
    suspend fun getAllOnce(): List<Note>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getById(id: Long): Note?

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, dateMillis DESC")
    fun getAll(): Flow<List<Note>>

    @Query(
        """
        SELECT name FROM note_collections
        UNION
        SELECT DISTINCT collection AS name FROM notes WHERE collection != ''
        ORDER BY name ASC
        """
    )
    fun getAllCollections(): Flow<List<String>>

    @Query("SELECT * FROM note_collections ORDER BY name ASC")
    fun getAllCollectionMetadata(): Flow<List<NoteCollection>>

    @Query("SELECT * FROM note_collections")
    suspend fun getAllCollectionsOnce(): List<NoteCollection>

    @Query("SELECT * FROM note_collections WHERE name = :name LIMIT 1")
    suspend fun getCollectionByName(name: String): NoteCollection?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollection(collection: NoteCollection)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCollections(collections: List<NoteCollection>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCollectionIfAbsent(collection: NoteCollection)

    @Query("DELETE FROM note_collections WHERE name = :name")
    suspend fun deleteCollectionMetadata(name: String)

    @Query("DELETE FROM note_collections")
    suspend fun deleteAllCollections()

    @Query("UPDATE notes SET collection = '' WHERE collection = :name")
    suspend fun clearCollectionFromNotes(name: String)

    @Query("UPDATE notes SET collection = :newName WHERE collection = :oldName")
    suspend fun updateCollectionNameInNotes(oldName: String, newName: String)

    @Query("DELETE FROM notes WHERE collection = :name")
    suspend fun deleteNotesByCollection(name: String)

    @Transaction
    suspend fun renameCollection(oldName: String, newName: String) {
        if (oldName == newName || newName.isBlank()) return
        val existingColor = getCollectionByName(oldName)?.colorHex ?: 0L
        upsertCollection(NoteCollection(name = newName, colorHex = existingColor))
        updateCollectionNameInNotes(oldName, newName)
        deleteCollectionMetadata(oldName)
    }

    @Transaction
    suspend fun deleteCollectionOnly(name: String) {
        clearCollectionFromNotes(name)
        deleteCollectionMetadata(name)
    }

    @Transaction
    suspend fun deleteCollectionWithNotes(name: String) {
        deleteNotesByCollection(name)
        deleteCollectionMetadata(name)
    }

    @Query("SELECT * FROM note_attachments WHERE noteId = :noteId ORDER BY createdAt ASC")
    fun getAttachmentsForNote(noteId: Long): Flow<List<NoteAttachment>>

    @Query("SELECT * FROM note_attachments WHERE noteId = :noteId ORDER BY createdAt ASC")
    suspend fun getAttachmentsForNoteOnce(noteId: Long): List<NoteAttachment>

    @Query("SELECT * FROM note_attachments")
    fun getAllAttachments(): Flow<List<NoteAttachment>>

    @Query("SELECT * FROM note_attachments")
    suspend fun getAllAttachmentsOnce(): List<NoteAttachment>

    @Query("SELECT fileName FROM note_attachments WHERE noteId = :noteId")
    suspend fun getAttachmentFileNamesForNote(noteId: Long): List<String>

    @Query(
        """
        SELECT a.fileName FROM note_attachments a
        INNER JOIN notes n ON a.noteId = n.id
        WHERE n.collection = :collectionName
        """
    )
    suspend fun getAttachmentFileNamesForCollection(collectionName: String): List<String>

    @Query("SELECT noteId, COUNT(*) AS count FROM note_attachments GROUP BY noteId")
    fun getAttachmentCounts(): Flow<List<NoteAttachmentCount>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: NoteAttachment)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAttachments(attachments: List<NoteAttachment>)

    @Delete
    suspend fun deleteAttachment(attachment: NoteAttachment)

    @Query("DELETE FROM note_attachments")
    suspend fun deleteAllAttachments()

    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}
