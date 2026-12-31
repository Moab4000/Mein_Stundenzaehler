@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.meinstundenzhler.ui.notes

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.meinstundenzhler.R
import com.example.meinstundenzhler.utils.createTempCameraPhoto
import com.example.meinstundenzhler.utils.getFileProviderUri
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private fun startOfDayMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

@Composable
fun AddNoteScreen(
    existingCollections: List<String> = emptyList(),
    initialCollection: String = "",
    onCreateCollection: (name: String, colorHex: Long) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onSave: (title: String, dateMillis: Long, content: String, collection: String, attachmentUris: List<Uri>) -> Unit
) {
    val ctx = LocalContext.current

    // 0 = Note, 1 = Collection
    var selectedTab by remember { mutableIntStateOf(0) }

    // Note draft state
    val todayMillis = remember { startOfDayMillis(LocalDate.now()) }
    val yesterdayMillis = remember { startOfDayMillis(LocalDate.now().minusDays(1)) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var collection by remember(initialCollection) { mutableStateOf(initialCollection) }
    var pendingAttachmentUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var titleError by remember { mutableStateOf(false) }
    var dateMillis by remember { mutableLongStateOf(todayMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCollectionMenu by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingAttachmentUris = (pendingAttachmentUris + uris).distinct()
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingAttachmentUris = (pendingAttachmentUris + uris).distinct()
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val filePath = pendingCameraFilePath
        pendingCameraFilePath = null
        if (filePath != null) {
            val file = File(filePath)
            if (success && file.exists()) {
                val uri = getFileProviderUri(ctx, file)
                pendingAttachmentUris = (pendingAttachmentUris + uri).distinct()
            } else {
                runCatching { file.delete() }
            }
        }
    }

    // Collection draft state
    var newCollectionName by remember { mutableStateOf("") }
    var newCollectionColorHex by remember { mutableLongStateOf(0L) }
    var newCollectionError by remember { mutableStateOf(false) }

    val titleFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }

    val selectedLocalDate = remember(dateMillis) {
        Instant.ofEpochMilli(dateMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val isToday = selectedLocalDate == LocalDate.now()
    val isYesterday = selectedLocalDate == LocalDate.now().minusDays(1)

    val hasUnsavedNote = title.isNotBlank() || content.isNotBlank() || pendingAttachmentUris.isNotEmpty()
    val hasUnsavedCollection = newCollectionName.isNotBlank()

    val handleBack: () -> Unit = {
        if ((selectedTab == 0 && hasUnsavedNote) || (selectedTab == 1 && hasUnsavedCollection)) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 0) {
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    BackHandler { handleBack() }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.add_note_discard_title)) },
            text = { Text(stringResource(R.string.add_note_discard_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }) {
                    Text(
                        text = stringResource(R.string.add_note_discard_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.add_note_keep_editing))
                }
            }
        )
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.add_note_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.add_note_cancel))
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    val displayCollections = remember(existingCollections, collection) {
        if (collection.isNotBlank() && collection !in existingCollections) {
            (existingCollections + collection).sorted()
        } else {
            existingCollections
        }
    }

    val templateTitles = listOf(
        stringResource(R.string.add_note_template_overtime),
        stringResource(R.string.add_note_template_sick),
        stringResource(R.string.add_note_template_meeting),
        stringResource(R.string.add_note_template_reminder)
    )

    if (showAttachmentSheet) {
        AttachmentSourceSheet(
            onDismiss = { showAttachmentSheet = false },
            onTakePhoto = {
                try {
                    val tempPhoto = createTempCameraPhoto(ctx)
                    pendingCameraFilePath = tempPhoto.file.absolutePath
                    takePictureLauncher.launch(tempPhoto.uri)
                } catch (_: Exception) {
                    pendingCameraFilePath = null
                    Toast.makeText(
                        ctx,
                        ctx.getString(R.string.note_attachment_camera_error),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onPickFromGallery = {
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickDocument = {
                filePickerLauncher.launch(arrayOf("application/pdf", "image/*"))
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = if (selectedTab == 0) {
                            stringResource(R.string.add_note_title)
                        } else {
                            stringResource(R.string.notes_collection_dialog_title)
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = handleBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.add_note_back)
                        )
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = { showAttachmentSheet = true }) {
                            Icon(
                                Icons.Filled.AttachFile,
                                contentDescription = stringResource(R.string.note_attachment_add)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            // Segmented Note | Collection switcher
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) {
                    Text(stringResource(R.string.add_note_tab_note))
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp)) }
                ) {
                    Text(stringResource(R.string.add_note_tab_collection))
                }
            }

            if (selectedTab == 0) {
                // ---- NOTE TAB ----
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    // Compact quick-date & collection chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        FilterChip(
                            selected = isToday,
                            onClick = { dateMillis = todayMillis },
                            label = { Text(stringResource(R.string.add_note_today)) }
                        )
                        FilterChip(
                            selected = isYesterday,
                            onClick = { dateMillis = yesterdayMillis },
                            label = { Text(stringResource(R.string.add_note_yesterday)) }
                        )
                        FilterChip(
                            selected = !isToday && !isYesterday,
                            onClick = { showDatePicker = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (!isToday && !isYesterday) {
                                        NOTE_DATE_FORMATTER.format(Instant.ofEpochMilli(dateMillis))
                                    } else {
                                        stringResource(R.string.add_note_pick_date)
                                    }
                                )
                            }
                        )

                        Box {
                            FilterChip(
                                selected = collection.isNotBlank(),
                                onClick = { showCollectionMenu = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = collection.ifBlank {
                                            stringResource(R.string.notes_collection_none)
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                            DropdownMenu(
                                expanded = showCollectionMenu,
                                onDismissRequest = { showCollectionMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.notes_collection_none)) },
                                    onClick = {
                                        collection = ""
                                        showCollectionMenu = false
                                    }
                                )
                                displayCollections.forEach { name ->
                                    DropdownMenuItem(
                                        text = { Text(name) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Folder, contentDescription = null)
                                        },
                                        onClick = {
                                            collection = name
                                            showCollectionMenu = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.notes_collection_new),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showCollectionMenu = false
                                        selectedTab = 1
                                    }
                                )
                            }
                        }
                    }

                    // Pending attachments strip
                    if (pendingAttachmentUris.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        ) {
                            pendingAttachmentUris.forEach { uri ->
                                InputChip(
                                    selected = false,
                                    onClick = {
                                        pendingAttachmentUris = pendingAttachmentUris.filter { it != uri }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.AttachFile,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.note_attachment_remove),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = uri.lastPathSegment?.substringAfterLast('/') ?: "file",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Borderless title input matching NoteDetailScreen
                    TextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (titleError && it.isNotBlank()) titleError = false
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.add_note_title_placeholder),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        isError = titleError,
                        supportingText = if (titleError) {
                            { Text(stringResource(R.string.add_note_title_error)) }
                        } else {
                            null
                        },
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { contentFocusRequester.requestFocus() }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            errorContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            errorIndicatorColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .focusRequester(titleFocusRequester)
                    )

                    // Starter template chips (only when title is empty)
                    if (title.isBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                        ) {
                            templateTitles.forEach { template ->
                                AssistChip(
                                    onClick = {
                                        title = template
                                        titleError = false
                                        contentFocusRequester.requestFocus()
                                    },
                                    label = { Text(template) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    // Borderless full-height content editor
                    TextField(
                        value = content,
                        onValueChange = { content = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.note_detail_content_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyLarge,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                            .focusRequester(contentFocusRequester)
                    )
                }

                // Bottom bar with subtle character count + attachment count + Create Note button
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        if (content.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.add_note_char_count, content.length),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (pendingAttachmentUris.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.add_note_attachments_count,
                                    pendingAttachmentUris.size
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            val trimmedTitle = title.trim()
                            if (trimmedTitle.isEmpty()) {
                                titleError = true
                            } else {
                                onSave(
                                    trimmedTitle,
                                    dateMillis,
                                    content.trim(),
                                    collection.trim(),
                                    pendingAttachmentUris
                                )
                            }
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(stringResource(R.string.add_note_create_note))
                    }
                }
            } else {
                // ---- COLLECTION TAB ----
                val previewContainerColor = if (newCollectionColorHex != 0L) {
                    Color(newCollectionColorHex)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
                val previewIconColor = if (newCollectionColorHex != 0L) {
                    if (previewContainerColor.luminance() > 0.5f) Color.Black else Color.White
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live folder preview card
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = previewContainerColor,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = previewIconColor
                                    )
                                }
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = newCollectionName.trim()
                                        .ifBlank { stringResource(R.string.notes_collection_name_label) },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (newCollectionName.isBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.notes_folder_count_many, 0),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = newCollectionName,
                        onValueChange = {
                            newCollectionName = it
                            if (newCollectionError && it.isNotBlank()) newCollectionError = false
                        },
                        label = { Text(stringResource(R.string.notes_collection_name_label)) },
                        isError = newCollectionError,
                        supportingText = if (newCollectionError) {
                            { Text(stringResource(R.string.notes_collection_name_error)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.notes_folder_color_dialog_title),
                        style = MaterialTheme.typography.titleSmall
                    )

                    FolderColorSwatchGrid(
                        selectedColorHex = newCollectionColorHex,
                        onColorSelected = { newCollectionColorHex = it }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            val trimmed = newCollectionName.trim()
                            if (trimmed.isEmpty()) {
                                newCollectionError = true
                            } else {
                                onCreateCollection(trimmed, newCollectionColorHex)
                                collection = trimmed
                                newCollectionName = ""
                                newCollectionColorHex = 0L
                                Toast.makeText(
                                    ctx,
                                    ctx.getString(R.string.add_note_collection_created, trimmed),
                                    Toast.LENGTH_SHORT
                                ).show()
                                selectedTab = 0
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.notes_collection_dialog_title))
                    }
                }
            }
        }
    }
}
