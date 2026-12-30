package com.example.meinstundenzhler.data

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupManager(private val db: AppDatabase) {

    private val json = Json { prettyPrint = true }

    suspend fun createBackupJson(): String {
        val lists = db.monthlyListDao().getAllOnce()
        val shifts = db.shiftDao().getAllOnce()
        val notes = db.noteDao().getAllOnce()

        val backup = Backup(
            monthlyLists = lists,
            shifts = shifts,
            notes = notes
        )

        return json.encodeToString(backup)
    }

    suspend fun restoreBackupFromJson(jsonString: String) {
        val backup = json.decodeFromString<Backup>(jsonString)

        // Clear existing data
        db.monthlyListDao().deleteAll()
        db.shiftDao().deleteAll()
        db.noteDao().deleteAll()

        // Insert new data
        db.monthlyListDao().insertAll(backup.monthlyLists)
        db.shiftDao().insertAll(backup.shifts)
        db.noteDao().insertAll(backup.notes)
    }
}
