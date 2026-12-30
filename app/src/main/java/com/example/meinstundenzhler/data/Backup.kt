package com.example.meinstundenzhler.data

import kotlinx.serialization.Serializable

@Serializable
data class Backup(
    val monthlyLists: List<MonthlyList>,
    val shifts: List<Shift>,
    val notes: List<Note>
)
