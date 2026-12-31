@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.meinstundenzhler.ui.settings

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.example.meinstundenzhler.R
import com.example.meinstundenzhler.data.AppDatabase
import com.example.meinstundenzhler.data.BackupManager
import com.example.meinstundenzhler.settings.SettingsRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val BACKUP_FILENAME_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm")

@Composable
fun SettingsScreen(
    db: AppDatabase,
    repo: SettingsRepo,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val state by repo.flow.collectAsState(initial = null)
    val ctx = LocalContext.current

    // Backup-Manager
    val backupManager = remember { BackupManager(db) }

    // Dialog-State
    var showRestoreDialog by remember { mutableStateOf(false) }
    var showLanguageRestartDialog by remember { mutableStateOf(false) }

    // Launcher für Dateiauswahl (Backup erstellen)
    val createDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val json = backupManager.createBackupJson()
                        ctx.contentResolver.openOutputStream(it)?.use { stream ->
                            stream.write(json.toByteArray())
                        }
                    }
                    Toast.makeText(ctx, R.string.settings_backup_create_success, Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        ctx,
                        ctx.getString(R.string.settings_backup_create_error, e.message ?: ""),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    // Launcher für Dateiauswahl (Backup wiederherstellen)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    val json = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(it)?.use { stream ->
                            stream.bufferedReader().readText()
                        }
                    }
                    if (json != null) {
                        withContext(Dispatchers.IO) {
                            backupManager.restoreBackupFromJson(json)
                        }
                        Toast.makeText(ctx, R.string.settings_backup_restore_success, Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(ctx, ctx.getString(R.string.settings_backup_restore_error, e.message), Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // Sheet-States
    var showThemeSheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                }
            )
        }
    ) { inner ->
        if (state == null) return@Scaffold
        val s = state!!

        // Inhalt
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.settings_section_general), style = MaterialTheme.typography.titleMedium)

            ElevatedCard(shape = MaterialTheme.shapes.extraLarge) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_theme)) },
                    supportingContent = { Text(stringResource(R.string.settings_theme_description)) },
                    trailingContent = { Text(stringResource(id = displayTheme(s.theme))) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showThemeSheet = true }
                        .padding(horizontal = 4.dp)
                )
            }
            ElevatedCard(shape = MaterialTheme.shapes.extraLarge) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_language)) },
                    supportingContent = { Text(stringResource(R.string.settings_language_description)) },
                    trailingContent = { Text(stringResource(id = displayLanguage(s.language))) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLanguageSheet = true }
                        .padding(horizontal = 4.dp)
                )
            }
            Text(stringResource(R.string.settings_section_backup), style = MaterialTheme.typography.titleMedium)

            ElevatedCard(shape = MaterialTheme.shapes.extraLarge) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_backup_create)) },
                    supportingContent = { Text(stringResource(R.string.settings_backup_create_description)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val timestamp = BACKUP_FILENAME_FORMATTER.format(LocalDateTime.now())
                            createDocumentLauncher.launch("WorkBase_Backup_$timestamp.json")
                        }
                        .padding(horizontal = 4.dp)
                )
            }
            ElevatedCard(shape = MaterialTheme.shapes.extraLarge) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_backup_restore)) },
                    supportingContent = { Text(stringResource(R.string.settings_backup_restore_description)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showRestoreDialog = true }
                        .padding(horizontal = 4.dp)
                )
            }
        }

        // Bottom-Sheet: Theme auswählen
        if (showThemeSheet) {
            ModalBottomSheet(
                onDismissRequest = { showThemeSheet = false },
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(stringResource(R.string.theme_picker_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))

                    ThemeOptionRow(
                        selected = s.theme == "system",
                        icon = { Icon(Icons.Outlined.Smartphone, contentDescription = stringResource(R.string.icon_smartphone_description)) },
                        title = stringResource(R.string.theme_option_system),
                        subtitle = stringResource(R.string.theme_option_system_description)
                    ) {
                        scope.launch { repo.setTheme("system") }
                        showThemeSheet = false
                    }
                    ThemeOptionRow(
                        selected = s.theme == "light",
                        icon = { Icon(Icons.Outlined.LightMode, contentDescription = stringResource(R.string.icon_light_mode_description)) },
                        title = stringResource(R.string.theme_option_light),
                        subtitle = stringResource(R.string.theme_option_light_description)
                    ) {
                        scope.launch { repo.setTheme("light") }
                        showThemeSheet = false
                    }
                    ThemeOptionRow(
                        selected = s.theme == "dark",
                        icon = { Icon(Icons.Outlined.DarkMode, contentDescription = stringResource(R.string.icon_dark_mode_description)) },
                        title = stringResource(R.string.theme_option_dark),
                        subtitle = stringResource(R.string.theme_option_dark_description)
                    ) {
                        scope.launch { repo.setTheme("dark") }
                        showThemeSheet = false
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        // Bottom-Sheet: Sprache auswählen
        if (showLanguageSheet) {
            ModalBottomSheet(
                onDismissRequest = { showLanguageSheet = false },
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(stringResource(R.string.language_picker_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))

                    LanguageOptionRow(
                        selected = s.language == "system",
                        icon = { Icon(Icons.Outlined.Smartphone, contentDescription = stringResource(R.string.icon_smartphone_description)) },
                        title = stringResource(R.string.language_option_system),
                        subtitle = stringResource(R.string.language_option_system_description)
                    ) {
                        scope.launch { repo.setLanguage("system") }
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                        showLanguageSheet = false
                        showLanguageRestartDialog = true
                    }
                    LanguageOptionRow(
                        selected = s.language == "en",
                        icon = { Icon(Icons.Outlined.Language, contentDescription = stringResource(R.string.icon_language_description)) },
                        title = stringResource(R.string.language_option_en),
                        subtitle = stringResource(R.string.language_option_en_description)
                    ) {
                        scope.launch { repo.setLanguage("en") }
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                        showLanguageSheet = false
                        showLanguageRestartDialog = true
                    }
                    LanguageOptionRow(
                        selected = s.language == "de",
                        icon = { Icon(Icons.Outlined.Language, contentDescription = stringResource(R.string.icon_language_description)) },
                        title = stringResource(R.string.language_option_de),
                        subtitle = stringResource(R.string.language_option_de_description)
                    ) {
                        scope.launch { repo.setLanguage("de") }
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("de"))
                        showLanguageSheet = false
                        showLanguageRestartDialog = true
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }

        // Dialog zur Bestätigung
        if (showRestoreDialog) {
            AlertDialog(
                onDismissRequest = { showRestoreDialog = false },
                title = { Text(stringResource(R.string.restore_dialog_title)) },
                text = { Text(stringResource(R.string.restore_dialog_text)) },
                confirmButton = {
                    TextButton(onClick = {
                        showRestoreDialog = false
                        openDocumentLauncher.launch(arrayOf("application/json"))
                    }) {
                        Text(stringResource(R.string.restore_dialog_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRestoreDialog = false }) {
                        Text(stringResource(R.string.restore_dialog_cancel))
                    }
                }
            )
        }

        // Dialog für Sprachwechsel
        if (showLanguageRestartDialog) {
            AlertDialog(
                onDismissRequest = { showLanguageRestartDialog = false },
                title = { Text(stringResource(R.string.language_restart_title)) },
                text = { Text(stringResource(R.string.language_restart_text)) },
                confirmButton = {
                    TextButton(onClick = { showLanguageRestartDialog = false }) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            )
        }
    }
}

/* ---------- Bausteine ---------- */

@Composable
private fun ThemeOptionRow(
    selected: Boolean,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onSelect: () -> Unit
) {
    ListItem(
        leadingContent = icon,
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            RadioButton(selected = selected, onClick = onSelect)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    )
}

@Composable
private fun LanguageOptionRow(
    selected: Boolean,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onSelect: () -> Unit
) {
    ListItem(
        leadingContent = icon,
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = {
            RadioButton(selected = selected, onClick = onSelect)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
    )
}

private fun displayTheme(key: String): Int = when (key) {
    "light" -> R.string.display_theme_light
    "dark" -> R.string.display_theme_dark
    else -> R.string.display_theme_system
}

private fun displayLanguage(key: String): Int = when (key) {
    "en" -> R.string.display_language_en
    "de" -> R.string.display_language_de
    else -> R.string.display_language_system
}
