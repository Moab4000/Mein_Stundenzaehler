package com.example.meinstundenzhler.ui.dialogs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.meinstundenzhler.R
import com.example.meinstundenzhler.data.Shift
import com.example.meinstundenzhler.ui.detail.components.TimeField
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftEditorDialog(
    title: String,
    initial: Shift?, // null = new, otherwise edit
    onDismiss: () -> Unit,
    onSave: (LocalDate, Pair<Int, Int>, Pair<Int, Int>, Int, String) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initStart = initial?.let { Instant.ofEpochMilli(it.startEpochMillis).atZone(zone) }
    val initEnd = initial?.let { Instant.ofEpochMilli(it.endEpochMillis).atZone(zone) }

    // Defaults: new => 00:00; edit => existing times
    var date by remember { mutableStateOf(initStart?.toLocalDate() ?: LocalDate.now()) }
    var startH by remember { mutableStateOf(initStart?.hour ?: 0) }
    var startM by remember { mutableStateOf(initStart?.minute ?: 0) }
    var endH by remember { mutableStateOf(initEnd?.hour ?: 0) }
    var endM by remember { mutableStateOf(initEnd?.minute ?: 0) }
    var breakMin by remember { mutableStateOf(initial?.breakMinutes ?: 0) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    val dateFormat = DateTimeFormatter.ofPattern(stringResource(id = R.string.date_format))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(id = R.string.shift_editor_date, date.format(dateFormat)))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { date = date.minusDays(1) }) { Text(stringResource(id = R.string.shift_editor_minus_day)) }
                    OutlinedButton(onClick = { date = date.plusDays(1) }) { Text(stringResource(id = R.string.shift_editor_plus_day)) }
                }

                // Time fields (numeric input, auto-colon, "Now" button)
                TimeField(
                    label = stringResource(id = R.string.shift_editor_start_time),
                    value = startH to startM,
                    onValueChange = { h, m -> startH = h; startM = m }
                )
                TimeField(
                    label = stringResource(id = R.string.shift_editor_end_time),
                    value = endH to endM,
                    onValueChange = { h, m -> endH = h; endM = m }
                )

                // Break in minutes + ±5
                Column {
                    OutlinedTextField(
                        value = breakMin.toString(),
                        onValueChange = { v -> breakMin = v.filter { it.isDigit() }.toIntOrNull() ?: 0 },
                        label = { Text(stringResource(id = R.string.shift_editor_break_minutes)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { breakMin = (breakMin - 5).coerceAtLeast(0) }) { Text(stringResource(id = R.string.shift_editor_minus_5)) }
                        FilledTonalButton(onClick = { breakMin += 5 }) { Text(stringResource(id = R.string.shift_editor_plus_5)) }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(id = R.string.shift_editor_note_optional)) },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    date,
                    startH to startM,
                    endH to endM,
                    breakMin,
                    note
                )
            }) { Text(stringResource(id = R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(id = R.string.cancel)) } }
    )
}
