package com.example.meinstundenzhler

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import com.example.meinstundenzhler.ui.theme.MeinStundenzählerTheme
import com.google.accompanist.systemuicontroller.rememberSystemUiController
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
            setTheme(R.style.Theme_MeinStundenzähler)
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

            MeinStundenzählerTheme(useDarkTheme = useDark) {
                val systemUi = rememberSystemUiController()
                val statusBarColor = MaterialTheme.colorScheme.surface
                SideEffect {
                    systemUi.setStatusBarColor(statusBarColor, darkIcons = !useDark)
                    systemUi.setNavigationBarColor(
                        Color.Transparent,
                        darkIcons = !useDark,
                        navigationBarContrastEnforced = false
                    )
                }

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

    NavHost(navController = nav, startDestination = navRouteHome) {
        composable(navRouteHome) {
            HomeScreen(
                onStartClick = { nav.navigate(navRouteStart) },
                onListsClick = { nav.navigate(navRouteLists) },
                onAddNoteClick = { nav.navigate(navRouteAddNote) },
                onMyNotesClick = { nav.navigate(navRouteNotes) },
                onSettingsClick = { nav.navigate(navRouteSettings) },
                onTipsClick = { nav.navigate(navRouteTips) }
            )
        }
        composable(navRouteNotes) {
            NotesScreen(
                noteRepository = noteRepo,
                onBack = { nav.popBackStack() },
                onNoteClick = { note -> nav.navigate("note_detail/${note.id}") }
            )
        }
        composable(navRouteNoteDetail) { backStack ->
            val id = backStack.arguments?.getString(navArgId)!!.toLong()
            NoteDetailScreen(
                noteId = id,
                noteRepository = noteRepo,
                onBack = { nav.popBackStack() }
            )
        }
        composable(navRouteAddNote) {
            AddNoteScreen(
                onBack = { nav.popBackStack() },
                onSave = { title, dateMillis ->
                    scope.launch {
                        noteRepo.addNote(Note(title = title, dateMillis = dateMillis))
                    }
                    nav.popBackStack()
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
