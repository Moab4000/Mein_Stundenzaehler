package com.example.meinstundenzhler

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.os.LocaleListCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.meinstundenzhler.data.*
import com.example.meinstundenzhler.settings.SettingsRepo
import com.example.meinstundenzhler.ui.notes.AddNoteScreen
import com.example.meinstundenzhler.ui.notes.NoteDetailScreen
import com.example.meinstundenzhler.ui.notes.NotesScreen
import com.example.meinstundenzhler.ui.tips.TipsScreen
import com.example.meinstundenzhler.ui.theme.WorkBaseTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var settingsRepo: SettingsRepo

    override fun attachBaseContext(newBase: Context) {
        settingsRepo = SettingsRepo(newBase)
        val lang = runBlocking {
            settingsRepo.flow.first().language
        }
        val locale = if (lang != "system") {
            Locale.forLanguageTag(lang)
        } else {
            Locale.getDefault()
        }
        val localeList = LocaleListCompat.create(locale)
        AppCompatDelegate.setApplicationLocales(localeList)

        val config = newBase.resources.configuration
        config.setLocale(locale)
        val updatedContext = newBase.createConfigurationContext(config)
        super.attachBaseContext(updatedContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (android.os.Build.VERSION.SDK_INT < 31) {
            setTheme(R.style.Theme_WorkBase)
        }

        enableEdgeToEdge()
        setContent {
            val themePref by settingsRepo.themeFlow.collectAsState(initial = "system")

            val themePrefDark = stringResource(id = R.string.theme_pref_dark)
            val themePrefLight = stringResource(id = R.string.theme_pref_light)

            val useDark = when (themePref) {
                themePrefDark -> true
                themePrefLight -> false
                else -> isSystemInDarkTheme()
            }

            DisposableEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            WorkBaseTheme(useDarkTheme = useDark) {

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNav(settingsRepo)
                }
            }
        }
    }
}

@Composable
fun AppNav(settingsRepo: SettingsRepo) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    val db = remember(ctx) { AppDatabase.getInstance(ctx) }
    val monthlyRepo = remember { MonthlyListRepository(db.monthlyListDao()) }
    val shiftRepo = remember { ShiftRepository(db.shiftDao()) }
    val noteRepo = remember { NoteRepository(db.noteDao()) }

    val navRouteHome = stringResource(id = R.string.nav_route_home)
    val navRouteStart = stringResource(id = R.string.nav_route_start)
    val navRouteLists = stringResource(id = R.string.nav_route_lists)
    val navRouteAddNote = stringResource(id = R.string.nav_route_add_note)
    val navRouteNotes = stringResource(id = R.string.nav_route_notes)
    val navRouteSettings = stringResource(id = R.string.nav_route_settings)
    val navRouteTips = stringResource(id = R.string.nav_route_tips)
    val navRouteNoteDetail = stringResource(id = R.string.nav_route_note_detail)
    val navArgId = stringResource(id = R.string.nav_arg_id)
    val navRouteDetail = stringResource(id = R.string.nav_route_detail)

    var pendingNoteCollection by remember { mutableStateOf("") }

    NavHost(navController = nav, startDestination = navRouteHome) {
        composable(navRouteHome) {
            val allLists by monthlyRepo.getAll().collectAsState(initial = emptyList())
            val allNotes by noteRepo.getAllNotes().collectAsState(initial = emptyList())
            HomeScreen(
                onStartClick = { nav.navigate(navRouteStart) },
                onListsClick = { nav.navigate(navRouteLists) },
                onAddNoteClick = {
                    pendingNoteCollection = ""
                    nav.navigate(navRouteAddNote)
                },
                onMyNotesClick = { nav.navigate(navRouteNotes) },
                onSettingsClick = { nav.navigate(navRouteSettings) },
                onTipsClick = { nav.navigate(navRouteTips) },
                listsCount = allLists.size,
                notesCount = allNotes.size,
                pinnedNotesCount = allNotes.count { it.isPinned }
            )
        }
        composable(navRouteNotes) {
            NotesScreen(
                noteRepository = noteRepo,
                onBack = { nav.popBackStack() },
                onNoteClick = { note -> nav.navigate("note_detail/${note.id}") },
                onAddNoteClick = { folder ->
                    pendingNoteCollection = folder
                    nav.navigate(navRouteAddNote)
                }
            )
        }
        composable(navRouteNoteDetail) { backStack ->
            val id = backStack.arguments?.getString(navArgId)!!.toLong()
            NoteDetailScreen(
                noteId = id,
                noteRepository = noteRepo,
                onBack = { nav.popBackStack() },
                saveScope = scope
            )
        }
        composable(navRouteAddNote) {
            val collections by noteRepo.getAllCollections().collectAsState(initial = emptyList())
            AddNoteScreen(
                existingCollections = collections,
                initialCollection = pendingNoteCollection,
                onCreateCollection = { name, colorHex ->
                    scope.launch {
                        if (colorHex != 0L) {
                            noteRepo.setCollectionColor(name, colorHex)
                        } else {
                            noteRepo.createCollection(name)
                        }
                    }
                },
                onBack = { nav.popBackStack() },
                onSave = { title, dateMillis, content, collection, attachmentUris ->
                    scope.launch {
                        if (collection.isNotBlank()) {
                            noteRepo.createCollection(collection)
                        }
                        val noteId = noteRepo.addNote(
                            Note(
                                title = title,
                                dateMillis = dateMillis,
                                content = content,
                                collection = collection
                            )
                        )
                        if (attachmentUris.isNotEmpty()) {
                            attachmentUris.forEach { uri ->
                                val copied = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    com.example.meinstundenzhler.utils.copyUriToAttachments(ctx, uri)
                                }
                                if (copied != null) {
                                    noteRepo.addAttachment(
                                        NoteAttachment(
                                            noteId = noteId,
                                            displayName = copied.displayName,
                                            fileName = copied.fileName,
                                            mimeType = copied.mimeType
                                        )
                                    )
                                }
                            }
                        }
                        nav.popBackStack()
                    }
                }
            )
        }
        composable(navRouteTips) {
            TipsScreen(onBack = { nav.popBackStack() })
        }
        composable(navRouteStart) {
            StartScreen(
                onBack = { nav.popBackStack() },
                repository = monthlyRepo,
                onSaved = { nav.navigate(navRouteLists) }
            )
        }
        composable(navRouteLists) {
            ListsScreen(
                onBack = { nav.popBackStack() },
                monthlyRepo = monthlyRepo,
                shiftRepo = shiftRepo,
                onOpenDetail = { id -> nav.navigate("detail/$id") }
            )
        }
        composable(navRouteDetail) { backStack ->
            val id = backStack.arguments?.getString(navArgId)!!.toLong()
            ListDetailScreen(
                listId = id,
                monthlyRepo = monthlyRepo,
                shiftRepo = shiftRepo,
                onBack = { nav.popBackStack() }
            )
        }
        composable(navRouteSettings) {
            com.example.meinstundenzhler.ui.settings.SettingsScreen(
                db = db,
                repo = settingsRepo,
                onBack = { nav.popBackStack() }
            )
        }
    }
}
