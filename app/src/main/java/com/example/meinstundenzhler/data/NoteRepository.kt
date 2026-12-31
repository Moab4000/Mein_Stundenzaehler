package com.example.meinstundenzhler.data

class NoteRepository(private val noteDao: NoteDao) {
    suspend fun addNote(note: Note): Long {
        return noteDao.insert(note)
    }

    suspend fun deleteNote(note: Note) {
        noteDao.delete(note)
    }

    suspend fun getNoteById(id: Long): Note? {
        return noteDao.getById(id)
    }

    suspend fun updateNote(note: Note) {
        noteDao.update(note)
    }

    fun getAllNotes() = noteDao.getAll()

    fun getAllCollections() = noteDao.getAllCollections()

    fun getAllCollectionMetadata() = noteDao.getAllCollectionMetadata()

    suspend fun createCollection(name: String) {
        noteDao.insertCollectionIfAbsent(NoteCollection(name = name.trim()))
    }

    suspend fun renameCollection(oldName: String, newName: String) {
        noteDao.renameCollection(oldName, newName.trim())
    }

    suspend fun setCollectionColor(name: String, colorHex: Long) {
        noteDao.upsertCollection(NoteCollection(name = name, colorHex = colorHex))
    }

    suspend fun deleteCollectionOnly(name: String) {
        noteDao.deleteCollectionOnly(name)
    }

    suspend fun deleteCollectionWithNotes(name: String) {
        noteDao.deleteCollectionWithNotes(name)
    }

    fun getAttachmentsForNote(noteId: Long) = noteDao.getAttachmentsForNote(noteId)

    suspend fun getAttachmentsForNoteOnce(noteId: Long) = noteDao.getAttachmentsForNoteOnce(noteId)

    fun getAllAttachments() = noteDao.getAllAttachments()

    fun getAttachmentCounts() = noteDao.getAttachmentCounts()

    suspend fun getAttachmentFileNamesForNote(noteId: Long) =
        noteDao.getAttachmentFileNamesForNote(noteId)

    suspend fun getAttachmentFileNamesForCollection(collectionName: String) =
        noteDao.getAttachmentFileNamesForCollection(collectionName)

    suspend fun addAttachment(attachment: NoteAttachment) {
        noteDao.insertAttachment(attachment)
    }

    suspend fun restoreAttachments(attachments: List<NoteAttachment>) {
        if (attachments.isNotEmpty()) {
            noteDao.insertAllAttachments(attachments)
        }
    }

    suspend fun deleteAttachment(attachment: NoteAttachment) {
        noteDao.deleteAttachment(attachment)
    }
}
