package com.example.meinstundenzhler.ui.notes

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.meinstundenzhler.R
import com.example.meinstundenzhler.data.Note
import com.example.meinstundenzhler.data.NoteAttachment
import com.example.meinstundenzhler.data.NoteRepository
import com.example.meinstundenzhler.utils.copyUriToAttachments
import com.example.meinstundenzhler.utils.createTempCameraPhoto
import com.example.meinstundenzhler.utils.deleteAttachmentFile
import com.example.meinstundenzhler.utils.getFileProviderUri
import com.example.meinstundenzhler.utils.loadImageThumbnail
import com.example.meinstundenzhler.utils.openAttachment
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteDetailScreen(
    noteId: Long,
    noteRepository: NoteRepository,
    onBack: () -> Unit,
    saveScope: CoroutineScope = rememberCoroutineScope()
) {
    val ctx = LocalContext.current
    val existingCollections by noteRepository.getAllCollections().collectAsState(initial = emptyList())
    val attachments by noteRepository.getAttachmentsForNote(noteId).collectAsState(initial = emptyList())

    var note by remember { mutableStateOf<Note?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var title by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var collection by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var hasSavedOnce by remember { mutableStateOf(false) }
    var isDeleted by remember { mutableStateOf(false) }

    var showEditDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var previewImageAttachment by remember { mutableStateOf<NoteAttachment?>(null) }

    fun attachUri(uri: android.net.Uri, tempFileToDelete: File? = null) {
        saveScope.launch {
            val copied = withContext(Dispatchers.IO) {
                try {
                    copyUriToAttachments(ctx, uri)
                } finally {
                    tempFileToDelete?.let { runCatching { it.delete() } }
                }
            }
            if (copied != null) {
                noteRepository.addAttachment(
                    NoteAttachment(
                        noteId = noteId,
                        displayName = copied.displayName,
                        fileName = copied.fileName,
                        mimeType = copied.mimeType
                    )
                )
            } else {
                Toast.makeText(
                    ctx,
                    ctx.getString(R.string.note_attachment_add_error),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) attachUri(uri)
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        uris.forEach { uri -> attachUri(uri) }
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
                attachUri(uri, tempFileToDelete = file)
            } else {
                runCatching { file.delete() }
            }
        }
    }

    val latestNote by rememberUpdatedState(note)
    val latestTitle by rememberUpdatedState(title)
    val latestDateMillis by rememberUpdatedState(dateMillis)
    val latestCollection by rememberUpdatedState(collection)
    val latestContent by rememberUpdatedState(content)
    val latestIsPinned by rememberUpdatedState(isPinned)
    val latestIsDeleted by rememberUpdatedState(isDeleted)
    val latestOnBack by rememberUpdatedState(onBack)

    fun saveNow(navigateBackAfter: Boolean = false) {
        if (latestIsDeleted) {
            if (navigateBackAfter) latestOnBack()
            return
        }
        val currentNote = latestNote ?: run {
            if (navigateBackAfter) latestOnBack()
            return
        }
        val trimmedTitle = latestTitle.trim()
        val trimmedContent = latestContent.trim()
        val trimmedCollection = latestCollection.trim()
        val currentDateMillis = latestDateMillis
        val currentPinned = latestIsPinned

        if (trimmedTitle.isEmpty()) {
            if (navigateBackAfter) latestOnBack()
            return
        }

        if (trimmedTitle == currentNote.title &&
            trimmedContent == currentNote.content &&
            trimmedCollection == currentNote.collection &&
            currentDateMillis == currentNote.dateMillis &&
            currentPinned == currentNote.isPinned
        ) {
            if (navigateBackAfter) latestOnBack()
            return
        }

        val updated = currentNote.copy(
            title = trimmedTitle,
            content = trimmedContent,
            collection = trimmedCollection,
            dateMillis = currentDateMillis,
            isPinned = currentPinned
        )
        note = updated
        isSaving = true
        saveScope.launch {
            noteRepository.updateNote(updated)
            isSaving = false
            hasSavedOnce = true
            if (navigateBackAfter) latestOnBack()
        }
    }

    LaunchedEffect(noteId) {
        isLoading = true
        val loaded = noteRepository.getNoteById(noteId)
        note = loaded
        if (loaded != null) {
            title = loaded.title
            dateMillis = loaded.dateMillis
            collection = loaded.collection
            content = loaded.content
            isPinned = loaded.isPinned
        }
        isLoading = false
    }

    // Debounced autosave while typing
    LaunchedEffect(note?.id, title, dateMillis, collection, content, isPinned) {
        if (isDeleted) return@LaunchedEffect
        val currentNote = note ?: return@LaunchedEffect
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        val trimmedCollection = collection.trim()

        if (trimmedTitle.isEmpty()) return@LaunchedEffect
        if (trimmedTitle == currentNote.title &&
            trimmedContent == currentNote.content &&
            trimmedCollection == currentNote.collection &&
            dateMillis == currentNote.dateMillis &&
            isPinned == currentNote.isPinned
        ) {
            return@LaunchedEffect
        }

        delay(500)
        val updated = currentNote.copy(
            title = trimmedTitle,
            content = trimmedContent,
            collection = trimmedCollection,
            dateMillis = dateMillis,
            isPinned = isPinned
        )
        note = updated
        isSaving = true
        noteRepository.updateNote(updated)
        isSaving = false
        hasSavedOnce = true
    }

    // Flush pending edits when app goes to background or screen is disposed
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                saveNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            saveNow()
        }
    }

    BackHandler {
        saveNow(navigateBackAfter = true)
    }

    // In-app fullscreen image preview with pinch-to-zoom
    previewImageAttachment?.let { attachment ->
        FullscreenImagePreviewDialog(
            attachment = attachment,
            onDismiss = { previewImageAttachment = null },
            onOpenExternally = { openAttachment(ctx, attachment) }
        )
    }

    if (showDeleteDialog && note != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.notes_delete_dialog_title)) },
            text = { Text(stringResource(R.string.notes_delete_dialog_text)) },
            confirmButton = {
                TextButton(onClick = {
                    val target = note
                    showDeleteDialog = false
                    if (target != null) {
                        isDeleted = true
                        saveScope.launch {
                            val fileNames = noteRepository.getAttachmentFileNamesForNote(target.id)
                            noteRepository.deleteNote(target)
                            withContext(Dispatchers.IO) {
                                fileNames.forEach { deleteAttachmentFile(ctx, it) }
                            }
                            onBack()
                        }
                    }
                }) {
                    Text(
                        text = stringResource(R.string.notes_delete_dialog_confirm),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.notes_delete_dialog_cancel))
                }
            }
        )
    }

    if (showEditDialog && note != null) {
        EditNoteMetaDialog(
            initialTitle = title,
            initialDateMillis = dateMillis,
            initialCollection = collection,
            existingCollections = existingCollections,
            onCreateCollection = { name, colorHex ->
                saveScope.launch {
                    if (colorHex != 0L) {
                        noteRepository.setCollectionColor(name, colorHex)
                    } else {
                        noteRepository.createCollection(name)
                    }
                }
            },
            onDismiss = { showEditDialog = false },
            onConfirm = { newTitle, newDateMillis, newCollection ->
                title = newTitle
                dateMillis = newDateMillis
                collection = newCollection
                showEditDialog = false
                saveNow()
            }
        )
    }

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
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { saveNow(navigateBackAfter = true) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.note_detail_back)
                        )
                    }
                },
                actions = {
                    if (note != null) {
                        IconButton(onClick = { showAttachmentSheet = true }) {
                            Icon(
                                Icons.Default.AttachFile,
                                contentDescription = stringResource(R.string.note_attachment_add)
                            )
                        }
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = stringResource(R.string.note_detail_edit)
                            )
                        }
                        Box {
                            IconButton(onClick = { showMoreMenu = true }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.note_more_options)
                                )
                            }
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                if (isPinned) R.string.notes_unpin else R.string.notes_pin
                                            )
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.PushPin,
                                            contentDescription = null,
                                            tint = if (isPinned) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        isPinned = !isPinned
                                        saveNow()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.notes_share)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.Share, contentDescription = null)
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        val formattedDate = NOTE_DATE_FORMATTER.format(
                                            Instant.ofEpochMilli(dateMillis)
                                        )
                                        val shareText = buildString {
                                            appendLine(title.trim())
                                            appendLine(formattedDate)
                                            if (content.isNotBlank()) {
                                                appendLine()
                                                append(content.trim())
                                            }
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, title.trim())
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        ctx.startActivity(Intent.createChooser(intent, null))
                                    }
                                )
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.notes_delete),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showMoreMenu = false
                                        showDeleteDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            note == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.note_detail_not_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                        .imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = NOTE_DATE_FORMATTER.format(Instant.ofEpochMilli(dateMillis)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (collection.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = collection,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (isSaving || hasSavedOnce) {
                            Text(
                                text = stringResource(
                                    if (isSaving) R.string.note_detail_saving else R.string.note_detail_saved
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (attachments.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(attachments, key = { it.id }) { attachment ->
                                AttachmentChipCard(
                                    attachment = attachment,
                                    onOpen = {
                                        if (attachment.mimeType.startsWith("image/")) {
                                            previewImageAttachment = attachment
                                        } else {
                                            openAttachment(ctx, attachment)
                                        }
                                    },
                                    onRemove = {
                                        saveScope.launch {
                                            noteRepository.deleteAttachment(attachment)
                                            withContext(Dispatchers.IO) {
                                                deleteAttachmentFile(ctx, attachment.fileName)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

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
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FullscreenImagePreviewDialog(
    attachment: NoteAttachment,
    onDismiss: () -> Unit,
    onOpenExternally: () -> Unit
) {
    val ctx = LocalContext.current
    var bitmap by remember(attachment.fileName) { mutableStateOf<ImageBitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(attachment.fileName) {
        bitmap = withContext(Dispatchers.IO) {
            loadImageThumbnail(ctx, attachment.fileName, maxSizePx = 1600)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                }
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded,
                    contentDescription = attachment.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            } else {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 16.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.notes_back),
                        tint = Color.White
                    )
                }
                Text(
                    text = attachment.displayName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenExternally) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = stringResource(R.string.note_open_externally),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentChipCard(
    attachment: NoteAttachment,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val ctx = LocalContext.current
    val isImage = attachment.mimeType.startsWith("image/")

    Box {
        if (isImage) {
            var thumbnail by remember(attachment.fileName) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(attachment.fileName) {
                thumbnail = withContext(Dispatchers.IO) {
                    loadImageThumbnail(ctx, attachment.fileName)
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .size(84.dp)
                    .clickable(onClick = onOpen)
            ) {
                val bitmap = thumbnail
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = attachment.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = attachment.displayName,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .height(84.dp)
                    .width(148.dp)
                    .clickable(onClick = onOpen)
            ) {
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = attachment.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Remove button badge
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f))
                .clickable(onClick = onRemove)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.note_attachment_remove),
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditNoteMetaDialog(
    initialTitle: String,
    initialDateMillis: Long,
    initialCollection: String,
    existingCollections: List<String>,
    onCreateCollection: (name: String, colorHex: Long) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (title: String, dateMillis: Long, collection: String) -> Unit
) {
    var draftTitle by remember { mutableStateOf(initialTitle) }
    var draftDateMillis by remember { mutableLongStateOf(initialDateMillis) }
    var draftCollection by remember { mutableStateOf(initialCollection) }
    var titleError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = draftDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { draftDateMillis = it }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.note_detail_edit_dialog_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = draftTitle,
                    onValueChange = {
                        draftTitle = it
                        if (titleError && it.isNotBlank()) titleError = false
                    },
                    label = { Text(stringResource(R.string.note_detail_title_label)) },
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text(stringResource(R.string.add_note_title_error)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                Box {
                    OutlinedTextField(
                        value = NOTE_DATE_FORMATTER.format(Instant.ofEpochMilli(draftDateMillis)),
                        onValueChange = {},
                        enabled = false,
                        label = { Text(stringResource(R.string.add_note_date_label)) },
                        trailingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { showDatePicker = true }
                    )
                }

                Spacer(Modifier.height(12.dp))

                CollectionPickerField(
                    selectedCollection = draftCollection,
                    existingCollections = existingCollections,
                    onCollectionSelected = { draftCollection = it },
                    onCreateCollection = onCreateCollection,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmed = draftTitle.trim()
                if (trimmed.isEmpty()) {
                    titleError = true
                } else {
                    onConfirm(trimmed, draftDateMillis, draftCollection.trim())
                }
            }) {
                Text(stringResource(R.string.note_detail_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.add_note_cancel))
            }
        }
    )
}
