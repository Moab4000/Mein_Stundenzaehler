@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.example.meinstundenzhler.ui.notes

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.meinstundenzhler.R
import com.example.meinstundenzhler.data.Note
import com.example.meinstundenzhler.data.NoteRepository
import com.example.meinstundenzhler.utils.cacheNotesPdf
import com.example.meinstundenzhler.utils.deleteAttachmentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal val NOTE_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter
    .ofPattern("dd. MMMM yyyy")
    .withZone(ZoneId.systemDefault())

private enum class NoteSortOrder {
    NEWEST_FIRST,
    OLDEST_FIRST,
    TITLE_ASC,
    RECENTLY_CREATED
}

@Composable
fun NotesScreen(
    noteRepository: NoteRepository,
    onBack: () -> Unit,
    onNoteClick: (Note) -> Unit,
    onAddNoteClick: (collection: String) -> Unit
) {
    val notes by noteRepository.getAllNotes().collectAsState(initial = emptyList())
    val collectionsState by noteRepository.getAllCollections().collectAsState(initial = null)
    val collections = collectionsState ?: emptyList()
    val collectionMetadata by noteRepository.getAllCollectionMetadata().collectAsState(initial = emptyList())
    val allAttachments by noteRepository.getAllAttachments().collectAsState(initial = emptyList())

    val folderColors = remember(collectionMetadata) {
        collectionMetadata.associate { it.name to it.colorHex }
    }
    val attachmentCounts = remember(allAttachments) {
        allAttachments.groupingBy { it.noteId }.eachCount()
    }
    val attachmentNamesByNoteId = remember(allAttachments) {
        allAttachments.groupBy({ it.noteId }, { it.displayName })
    }

    var folderToDelete by remember { mutableStateOf<String?>(null) }
    var folderToRename by remember { mutableStateOf<String?>(null) }
    var folderToColor by remember { mutableStateOf<String?>(null) }
    var notesToMove by remember { mutableStateOf<List<Note>?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var isSearchVisible by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(NoteSortOrder.NEWEST_FIRST) }
    var filterPinnedOnly by remember { mutableStateOf(false) }
    var filterWithAttachments by remember { mutableStateOf(false) }
    var isSortMenuExpanded by remember { mutableStateOf(false) }
    var isFolderGrid by rememberSaveable { mutableStateOf(true) }
    var openedFolder by rememberSaveable { mutableStateOf<String?>(null) }

    // Multi-select state
    var selectedNoteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val isSelectionMode = selectedNoteIds.isNotEmpty()

    // Drag-and-drop state: target key is folder name, or "" for "No collection"
    var draggingNote by remember { mutableStateOf<Note?>(null) }
    var dragPositionInRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredTarget by remember { mutableStateOf<String?>(null) }
    val dropTargetBounds = remember { mutableStateMapOf<String, Rect>() }
    val rootScrollState = rememberScrollState()
    val folderScrollState = rememberScrollState()
    var listTopInRoot by remember { mutableFloatStateOf(0f) }
    var listBottomInRoot by remember { mutableFloatStateOf(0f) }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val edgeThresholdPx = with(density) { 108.dp.toPx() }
    val maxScrollStepPx = with(density) { 24.dp.toPx() }
    val snackbarHostState = remember { SnackbarHostState() }

    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    fun findHoveredTarget(pos: Offset): String? {
        return dropTargetBounds.entries.firstOrNull { (_, rect) -> rect.contains(pos) }?.key
    }

    // Auto-scroll the root list when dragging near the top or bottom edge
    LaunchedEffect(draggingNote, openedFolder) {
        if (draggingNote == null || openedFolder != null) return@LaunchedEffect
        while (true) {
            val y = dragPositionInRoot.y
            val topDist = y - listTopInRoot
            val bottomDist = listBottomInRoot - y
            val scrollDelta = when {
                listBottomInRoot <= listTopInRoot -> 0f
                topDist < edgeThresholdPx -> {
                    val factor = ((edgeThresholdPx - topDist) / edgeThresholdPx).coerceIn(0f, 1.5f)
                    -maxScrollStepPx * factor
                }
                bottomDist < edgeThresholdPx -> {
                    val factor = ((edgeThresholdPx - bottomDist) / edgeThresholdPx).coerceIn(0f, 1.5f)
                    maxScrollStepPx * factor
                }
                else -> 0f
            }
            if (scrollDelta != 0f) {
                val consumed = rootScrollState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    hoveredTarget = findHoveredTarget(dragPositionInRoot)
                }
            }
            delay(16)
        }
    }

    LaunchedEffect(openedFolder) {
        dropTargetBounds.clear()
        hoveredTarget = null
        draggingNote = null
        selectedNoteIds = emptySet()
    }

    // If the currently open folder no longer exists (after DB loaded), return to root
    LaunchedEffect(collectionsState) {
        val loaded = collectionsState
        if (loaded != null && openedFolder != null && openedFolder !in loaded) {
            openedFolder = null
        }
    }

    val sortedFilteredNotes = remember(
        notes,
        sortOrder,
        filterPinnedOnly,
        filterWithAttachments,
        attachmentCounts
    ) {
        val filtered = notes.filter { note ->
            val okPinned = !filterPinnedOnly || note.isPinned
            val okAttachments = !filterWithAttachments || (attachmentCounts[note.id] ?: 0) > 0
            okPinned && okAttachments
        }
        val comparator: Comparator<Note> = when (sortOrder) {
            NoteSortOrder.NEWEST_FIRST -> compareByDescending<Note> { it.isPinned }.thenByDescending { it.dateMillis }
            NoteSortOrder.OLDEST_FIRST -> compareByDescending<Note> { it.isPinned }.thenBy { it.dateMillis }
            NoteSortOrder.TITLE_ASC -> compareByDescending<Note> { it.isPinned }.thenBy { it.title.lowercase() }
            NoteSortOrder.RECENTLY_CREATED -> compareByDescending<Note> { it.isPinned }.thenByDescending { it.createdAt }
        }
        filtered.sortedWith(comparator)
    }

    val folderCounts = remember(notes) {
        notes.filter { it.collection.isNotBlank() }
            .groupingBy { it.collection }
            .eachCount()
    }

    val trimmedQuery = searchQuery.trim()
    val isSearching = isSearchVisible && trimmedQuery.isNotEmpty()
    val hasActiveFilter = filterPinnedOnly || filterWithAttachments

    val notesInScope = remember(sortedFilteredNotes, openedFolder, trimmedQuery, attachmentNamesByNoteId) {
        val scoped = if (openedFolder != null) {
            sortedFilteredNotes.filter { it.collection == openedFolder }
        } else {
            sortedFilteredNotes
        }
        if (trimmedQuery.isEmpty()) {
            scoped
        } else {
            scoped.filter { note ->
                note.title.contains(trimmedQuery, ignoreCase = true) ||
                    note.content.contains(trimmedQuery, ignoreCase = true) ||
                    note.collection.contains(trimmedQuery, ignoreCase = true) ||
                    attachmentNamesByNoteId[note.id].orEmpty().any {
                        it.contains(trimmedQuery, ignoreCase = true)
                    }
            }
        }
    }

    val uncategorizedNotes = remember(sortedFilteredNotes) {
        sortedFilteredNotes.filter { it.collection.isBlank() }
    }

    val handleBack: () -> Unit = {
        when {
            isSelectionMode -> selectedNoteIds = emptySet()
            openedFolder != null -> openedFolder = null
            else -> onBack()
        }
    }

    BackHandler(enabled = isSelectionMode || openedFolder != null) {
        if (isSelectionMode) {
            selectedNoteIds = emptySet()
        } else {
            openedFolder = null
        }
    }

    fun toggleSelection(noteId: Long) {
        selectedNoteIds = if (noteId in selectedNoteIds) {
            selectedNoteIds - noteId
        } else {
            selectedNoteIds + noteId
        }
    }

    fun shareNote(note: Note) {
        val formattedDate = NOTE_DATE_FORMATTER.format(Instant.ofEpochMilli(note.dateMillis))
        val shareText = buildString {
            appendLine(note.title)
            appendLine(formattedDate)
            if (note.content.isNotBlank()) {
                appendLine()
                append(note.content)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        ctx.startActivity(Intent.createChooser(intent, null))
    }

    fun exportPdf(targetNotes: List<Note>) {
        scope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    cacheNotesPdf(ctx, targetNotes, attachmentNamesByNoteId)
                }
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                ctx.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(
                    ctx,
                    ctx.getString(R.string.could_not_open_pdf, e.message),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    fun deleteNotesWithUndo(targets: List<Note>) {
        if (targets.isEmpty()) return
        selectedNoteIds = emptySet()
        scope.launch {
            val savedByNote = targets.associateWith { noteRepository.getAttachmentsForNoteOnce(it.id) }
            targets.forEach { noteRepository.deleteNote(it) }
            val message = if (targets.size == 1) {
                ctx.getString(R.string.notes_deleted_snackbar)
            } else {
                ctx.getString(R.string.notes_deleted_many_snackbar, targets.size)
            }
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = ctx.getString(R.string.notes_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                savedByNote.forEach { (note, attachments) ->
                    noteRepository.addNote(note)
                    noteRepository.restoreAttachments(attachments)
                }
            } else {
                withContext(Dispatchers.IO) {
                    savedByNote.values.flatten().forEach { deleteAttachmentFile(ctx, it.fileName) }
                }
            }
        }
    }

    fun finishDrag() {
        val target = hoveredTarget
        val noteToMove = draggingNote
        draggingNote = null
        hoveredTarget = null
        if (target != null && noteToMove != null && target != noteToMove.collection) {
            scope.launch {
                noteRepository.updateNote(noteToMove.copy(collection = target))
                val message = if (target.isEmpty()) {
                    ctx.getString(R.string.notes_removed_from_folder)
                } else {
                    ctx.getString(R.string.notes_moved_to_folder, target)
                }
                Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Dialogs
    notesToMove?.let { targets ->
        MoveNotesToFolderDialog(
            collections = collections,
            folderColors = folderColors,
            onDismiss = { notesToMove = null },
            onFolderSelected = { destination ->
                notesToMove = null
                selectedNoteIds = emptySet()
                scope.launch {
                    targets.forEach { note ->
                        if (note.collection != destination) {
                            noteRepository.updateNote(note.copy(collection = destination))
                        }
                    }
                    val message = if (destination.isEmpty()) {
                        ctx.getString(R.string.notes_removed_from_folder)
                    } else {
                        ctx.getString(R.string.notes_moved_to_folder, destination)
                    }
                    Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    folderToRename?.let { oldName ->
        RenameFolderDialog(
            currentName = oldName,
            onDismiss = { folderToRename = null },
            onRename = { newName ->
                folderToRename = null
                scope.launch {
                    noteRepository.renameCollection(oldName, newName)
                    if (openedFolder == oldName) openedFolder = newName
                }
            }
        )
    }

    folderToDelete?.let { targetFolder ->
        DeleteFolderDialog(
            folderName = targetFolder,
            onDismiss = { folderToDelete = null },
            onDeleteFolderOnly = {
                folderToDelete = null
                scope.launch {
                    noteRepository.deleteCollectionOnly(targetFolder)
                }
            },
            onDeleteFolderAndNotes = {
                folderToDelete = null
                scope.launch {
                    val fileNames = noteRepository.getAttachmentFileNamesForCollection(targetFolder)
                    noteRepository.deleteCollectionWithNotes(targetFolder)
                    withContext(Dispatchers.IO) {
                        fileNames.forEach { deleteAttachmentFile(ctx, it) }
                    }
                }
            }
        )
    }

    folderToColor?.let { targetFolder ->
        FolderColorDialog(
            currentColorHex = folderColors[targetFolder] ?: 0L,
            onDismiss = { folderToColor = null },
            onColorSelected = { newColorHex ->
                folderToColor = null
                scope.launch {
                    noteRepository.setCollectionColor(targetFolder, newColorHex)
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (isSelectionMode) {
                val visibleList = if (openedFolder != null || isSearching || hasActiveFilter) {
                    notesInScope
                } else {
                    uncategorizedNotes
                }
                val selectedNotes = notes.filter { it.id in selectedNoteIds }
                TopAppBar(
                    title = {
                        Text(stringResource(R.string.notes_selected_count, selectedNoteIds.size))
                    },
                    navigationIcon = {
                        IconButton(onClick = { selectedNoteIds = emptySet() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.add_note_cancel))
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            selectedNoteIds = if (selectedNoteIds.size == visibleList.size) {
                                emptySet()
                            } else {
                                visibleList.map { it.id }.toSet()
                            }
                        }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.notes_select_all))
                        }
                        IconButton(onClick = {
                            val shouldPin = selectedNotes.any { !it.isPinned }
                            scope.launch {
                                selectedNotes.forEach {
                                    if (it.isPinned != shouldPin) {
                                        noteRepository.updateNote(it.copy(isPinned = shouldPin))
                                    }
                                }
                                selectedNoteIds = emptySet()
                            }
                        }) {
                            Icon(Icons.Filled.PushPin, contentDescription = stringResource(R.string.notes_pin))
                        }
                        IconButton(onClick = { notesToMove = selectedNotes }) {
                            Icon(
                                Icons.AutoMirrored.Filled.DriveFileMove,
                                contentDescription = stringResource(R.string.notes_move_to_folder)
                            )
                        }
                        IconButton(onClick = {
                            exportPdf(selectedNotes)
                            selectedNoteIds = emptySet()
                        }) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.pdf))
                        }
                        IconButton(onClick = { deleteNotesWithUndo(selectedNotes) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.notes_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )
            } else {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = openedFolder ?: stringResource(R.string.notes_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = handleBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.notes_back)
                            )
                        }
                    },
                    actions = {
                        if (notes.isNotEmpty()) {
                            IconButton(onClick = {
                                isSearchVisible = !isSearchVisible
                                if (!isSearchVisible) searchQuery = ""
                            }) {
                                Icon(
                                    if (isSearchVisible) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.notes_search_hint)
                                )
                            }
                        }

                        // Single overflow menu keeps the CenterAlignedTopAppBar title truly centered
                        Box {
                            IconButton(onClick = { isSortMenuExpanded = true }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = stringResource(R.string.notes_sort)
                                )
                            }
                            DropdownMenu(
                                expanded = isSortMenuExpanded,
                                onDismissRequest = { isSortMenuExpanded = false }
                            ) {
                                if (notes.isNotEmpty()) {
                                    SortMenuItem(
                                        label = stringResource(R.string.notes_sort_newest),
                                        selected = sortOrder == NoteSortOrder.NEWEST_FIRST,
                                        onClick = {
                                            sortOrder = NoteSortOrder.NEWEST_FIRST
                                            isSortMenuExpanded = false
                                        }
                                    )
                                    SortMenuItem(
                                        label = stringResource(R.string.notes_sort_oldest),
                                        selected = sortOrder == NoteSortOrder.OLDEST_FIRST,
                                        onClick = {
                                            sortOrder = NoteSortOrder.OLDEST_FIRST
                                            isSortMenuExpanded = false
                                        }
                                    )
                                    SortMenuItem(
                                        label = stringResource(R.string.notes_sort_title),
                                        selected = sortOrder == NoteSortOrder.TITLE_ASC,
                                        onClick = {
                                            sortOrder = NoteSortOrder.TITLE_ASC
                                            isSortMenuExpanded = false
                                        }
                                    )
                                    SortMenuItem(
                                        label = stringResource(R.string.notes_sort_created),
                                        selected = sortOrder == NoteSortOrder.RECENTLY_CREATED,
                                        onClick = {
                                            sortOrder = NoteSortOrder.RECENTLY_CREATED
                                            isSortMenuExpanded = false
                                        }
                                    )
                                    HorizontalDivider()
                                    SortMenuItem(
                                        label = stringResource(R.string.notes_filter_pinned),
                                        selected = filterPinnedOnly,
                                        onClick = {
                                            filterPinnedOnly = !filterPinnedOnly
                                            isSortMenuExpanded = false
                                        }
                                    )
                                    SortMenuItem(
                                        label = stringResource(R.string.notes_filter_attachments),
                                        selected = filterWithAttachments,
                                        onClick = {
                                            filterWithAttachments = !filterWithAttachments
                                            isSortMenuExpanded = false
                                        }
                                    )
                                }
                                if (openedFolder == null && collections.isNotEmpty() && !isSearching && !hasActiveFilter) {
                                    if (notes.isNotEmpty()) HorizontalDivider()
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(
                                                    if (isFolderGrid) R.string.notes_view_list else R.string.notes_view_grid
                                                )
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isFolderGrid) {
                                                    Icons.AutoMirrored.Filled.ViewList
                                                } else {
                                                    Icons.Filled.GridView
                                                },
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            isFolderGrid = !isFolderGrid
                                            isSortMenuExpanded = false
                                        }
                                    )
                                }
                                if (notesInScope.isNotEmpty()) {
                                    HorizontalDivider()
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(stringResource(id = R.string.pdf)) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                        },
                                        onClick = {
                                            isSortMenuExpanded = false
                                            exportPdf(notesInScope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                FloatingActionButton(onClick = { onAddNoteClick(openedFolder ?: "") }) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(R.string.notes_add)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (isSearchVisible && notes.isNotEmpty() && !isSelectionMode) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.notes_search_hint)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.notes_search_clear)
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                // Drop target bar shown when dragging a note inside a folder
                if (openedFolder != null && draggingNote != null) {
                    val otherFolders = collections.filter { it != openedFolder }
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            DropTargetPill(
                                label = stringResource(R.string.notes_collection_none),
                                icon = Icons.Filled.FolderOff,
                                colorHex = 0L,
                                isHighlighted = hoveredTarget == "",
                                onBoundsChanged = { dropTargetBounds[""] = it }
                            )
                            otherFolders.forEach { folderName ->
                                DropTargetPill(
                                    label = folderName,
                                    icon = Icons.Filled.Folder,
                                    colorHex = folderColors[folderName] ?: 0L,
                                    isHighlighted = hoveredTarget == folderName,
                                    onBoundsChanged = { dropTargetBounds[folderName] = it }
                                )
                            }
                        }
                    }
                }

                when {
                    notes.isEmpty() && collections.isEmpty() -> {
                        EmptyNotesState(
                            onAddNoteClick = { onAddNoteClick(openedFolder ?: "") },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    openedFolder != null && notesInScope.isEmpty() && !isSearching && !hasActiveFilter -> {
                        EmptyNotesState(
                            onAddNoteClick = { onAddNoteClick(openedFolder ?: "") },
                            folderName = openedFolder,
                            folderColorHex = folderColors[openedFolder] ?: 0L,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    (isSearching || hasActiveFilter) && notesInScope.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.notes_no_results),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    openedFolder != null || isSearching || hasActiveFilter -> {
                        val allowDragHere = openedFolder != null && !isSearching && !hasActiveFilter && !isSelectionMode
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(folderScrollState, enabled = draggingNote == null)
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp)
                        ) {
                            notesInScope.forEach { note ->
                                key(note.id) {
                                    DraggableNoteWrapper(
                                        note = note,
                                        enabled = allowDragHere,
                                        isBeingDragged = draggingNote?.id == note.id,
                                        onDragStart = { rootPos ->
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingNote = note
                                            dragPositionInRoot = rootPos
                                            hoveredTarget = findHoveredTarget(rootPos)
                                        },
                                        onDragDelta = { dragAmount ->
                                            dragPositionInRoot += dragAmount
                                            hoveredTarget = findHoveredTarget(dragPositionInRoot)
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = {
                                            draggingNote = null
                                            hoveredTarget = null
                                        }
                                    ) {
                                        NoteItem(
                                            note = note,
                                            showCollectionBadge = (isSearching || hasActiveFilter) && openedFolder == null,
                                            attachmentCount = attachmentCounts[note.id] ?: 0,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = note.id in selectedNoteIds,
                                            onTogglePin = {
                                                scope.launch {
                                                    noteRepository.updateNote(note.copy(isPinned = !note.isPinned))
                                                }
                                            },
                                            onMoveClick = { notesToMove = listOf(note) },
                                            onShareClick = { shareNote(note) },
                                            onSelectClick = { toggleSelection(note.id) },
                                            onDeleteClick = { deleteNotesWithUndo(listOf(note)) },
                                            onNoteClick = {
                                                if (isSelectionMode) {
                                                    toggleSelection(note.id)
                                                } else {
                                                    onNoteClick(note)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Root view: section headers + folder grid/list + draggable uncategorized notes
                        val canDragNotes = collections.isNotEmpty() && !isSelectionMode
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { coords ->
                                    val bounds = coords.boundsInRoot()
                                    listTopInRoot = bounds.top
                                    listBottomInRoot = bounds.bottom
                                }
                                .verticalScroll(rootScrollState, enabled = draggingNote == null)
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp)
                        ) {
                            if (collections.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.notes_section_folders, collections.size),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )

                                if (isFolderGrid) {
                                    collections.chunked(2).forEach { rowFolders ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            rowFolders.forEach { collectionName ->
                                                key("folder:$collectionName") {
                                                    CollectionFolderGridCard(
                                                        name = collectionName,
                                                        count = folderCounts[collectionName] ?: 0,
                                                        colorHex = folderColors[collectionName] ?: 0L,
                                                        isDropTarget = hoveredTarget == collectionName,
                                                        onBoundsChanged = { rect ->
                                                            dropTargetBounds[collectionName] = rect
                                                        },
                                                        onClick = { openedFolder = collectionName },
                                                        onRenameClick = { folderToRename = collectionName },
                                                        onChangeColorClick = { folderToColor = collectionName },
                                                        onDeleteClick = { folderToDelete = collectionName },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            if (rowFolders.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                } else {
                                    collections.forEach { collectionName ->
                                        key("folder:$collectionName") {
                                            CollectionFolderCard(
                                                name = collectionName,
                                                count = folderCounts[collectionName] ?: 0,
                                                colorHex = folderColors[collectionName] ?: 0L,
                                                isDropTarget = hoveredTarget == collectionName,
                                                onBoundsChanged = { rect ->
                                                    dropTargetBounds[collectionName] = rect
                                                },
                                                onClick = { openedFolder = collectionName },
                                                onRenameClick = { folderToRename = collectionName },
                                                onChangeColorClick = { folderToColor = collectionName },
                                                onDeleteClick = { folderToDelete = collectionName }
                                            )
                                        }
                                    }
                                }
                            }

                            if (uncategorizedNotes.isNotEmpty()) {
                                Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                                    Text(
                                        text = stringResource(R.string.notes_section_notes, uncategorizedNotes.size),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (canDragNotes) {
                                        Text(
                                            text = stringResource(R.string.notes_drag_hint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                }

                                uncategorizedNotes.forEach { note ->
                                    key(note.id) {
                                        DraggableNoteWrapper(
                                            note = note,
                                            enabled = canDragNotes,
                                            isBeingDragged = draggingNote?.id == note.id,
                                            onDragStart = { rootPos ->
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingNote = note
                                                dragPositionInRoot = rootPos
                                                hoveredTarget = findHoveredTarget(rootPos)
                                            },
                                            onDragDelta = { dragAmount ->
                                                dragPositionInRoot += dragAmount
                                                hoveredTarget = findHoveredTarget(dragPositionInRoot)
                                            },
                                            onDragEnd = { finishDrag() },
                                            onDragCancel = {
                                                draggingNote = null
                                                hoveredTarget = null
                                            }
                                        ) {
                                            NoteItem(
                                                note = note,
                                                showCollectionBadge = false,
                                                attachmentCount = attachmentCounts[note.id] ?: 0,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = note.id in selectedNoteIds,
                                                onTogglePin = {
                                                    scope.launch {
                                                        noteRepository.updateNote(note.copy(isPinned = !note.isPinned))
                                                    }
                                                },
                                                onMoveClick = { notesToMove = listOf(note) },
                                                onShareClick = { shareNote(note) },
                                                onSelectClick = { toggleSelection(note.id) },
                                                onDeleteClick = { deleteNotesWithUndo(listOf(note)) },
                                                onNoteClick = {
                                                    if (isSelectionMode) {
                                                        toggleSelection(note.id)
                                                    } else {
                                                        onNoteClick(note)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating drag preview card under the user's finger
            val currentDragNote = draggingNote
            if (currentDragNote != null) {
                var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            overlayOrigin = coords.positionInRoot()
                        }
                ) {
                    val localOffset = dragPositionInRoot - overlayOrigin
                    ElevatedCard(
                        modifier = Modifier
                            .zIndex(10f)
                            .offset {
                                IntOffset(
                                    x = (localOffset.x - 140f).toInt(),
                                    y = (localOffset.y - 40f).toInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = 1.03f
                                scaleY = 1.03f
                                alpha = 0.92f
                            }
                            .width(260.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = currentDragNote.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
