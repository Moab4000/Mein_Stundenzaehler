package com.example.meinstundenzhler.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import com.example.meinstundenzhler.R

// Returns a list of month names, correctly localized.
@Composable
fun getLocalizedMonths(): Array<String> {
    return stringArrayResource(R.array.months)
}

@Composable
fun monthName(monthIndex: Int): String {
    return getLocalizedMonths()[monthIndex]
}

fun monthNameFromContext(context: Context, monthIndex: Int): String {
    return context.resources.getStringArray(R.array.months)[monthIndex]
}

fun computeDurationMinutes(startEpochMillis: Long, endEpochMillis: Long?, breakMinutes: Int): Long {
    if (endEpochMillis == null) return 0
    val duration = endEpochMillis - startEpochMillis
    return (duration / 1000 / 60) - breakMinutes
}

fun formatHours(minutes: Long): String {
    val h = minutes / 60
    val m = minutes % 60
    return "%d:%02d".format(h, m)
}
