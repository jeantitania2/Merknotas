package com.example.merknotas

import android.Manifest
import android.os.Bundle
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.merknotas.data.AppDatabase
import com.example.merknotas.data.Note
import com.example.merknotas.ui.screens.NoteDetailScreen
import com.example.merknotas.ui.screens.NoteEditScreen
import com.example.merknotas.ui.screens.NotesListScreen
import com.example.merknotas.ui.screens.NotesScreen
import com.example.merknotas.ui.screens.WelcomeScreen
import com.example.merknotas.ui.theme.MerknotasTheme
import com.example.merknotas.ui.viewmodel.NotesViewModel
import com.example.merknotas.ui.viewmodel.NotesViewModelFactory
import com.example.merknotas.util.downloadNoteToDocuments

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getDatabase(applicationContext)
        val viewModelFactory = NotesViewModelFactory(database.noteDao())

        setContent {
            MerknotasTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MerknotasApp(viewModelFactory = viewModelFactory)
                }
            }
        }
    }
}

@Composable
fun MerknotasApp(viewModelFactory: NotesViewModelFactory) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val notesViewModel: NotesViewModel = viewModel(factory = viewModelFactory)

    var hasStoragePermission by remember { mutableStateOf(false) }
    var pendingNoteForDownload by remember { mutableStateOf<Note?>(null) }
    var isDownloading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasStoragePermission = isGranted
        if (isGranted && pendingNoteForDownload != null) {
            val note = pendingNoteForDownload!!
            pendingNoteForDownload = null
            isDownloading = true
            downloadNoteToDocuments(
                context = context,
                title = note.title,
                content = note.content,
                onSuccess = { path ->
                    isDownloading = false
                    Toast.makeText(context, "Archivo guardado en $path", Toast.LENGTH_LONG).show()
                },
                onError = { error ->
                    isDownloading = false
                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                }
            )
        } else if (!isGranted) {
            Toast.makeText(context, "Se necesita permiso para guardar en Documents", Toast.LENGTH_LONG).show()
        }
    }

    fun handleDownloadClick(note: Note) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            isDownloading = true
            downloadNoteToDocuments(
                context = context,
                title = note.title,
                content = note.content,
                onSuccess = { path ->
                    isDownloading = false
                    Toast.makeText(context, "Archivo guardado en $path", Toast.LENGTH_LONG).show()
                },
                onError = { error ->
                    isDownloading = false
                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                }
            )
        } else {
            if (hasStoragePermission) {
                isDownloading = true
                downloadNoteToDocuments(
                    context = context,
                    title = note.title,
                    content = note.content,
                    onSuccess = { path ->
                        isDownloading = false
                        Toast.makeText(context, "Archivo guardado en $path", Toast.LENGTH_LONG).show()
                    },
                    onError = { error ->
                        isDownloading = false
                        Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                    }
                )
            } else {
                pendingNoteForDownload = note
                permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = "welcome"
    ) {
        composable("welcome") {
            WelcomeScreen(
                onNavigateToNotes = {
                    navController.navigate("notes") {
                        popUpTo("welcome") { inclusive = true }
                    }
                },
                onNavigateToNotesView = {
                    navController.navigate("notesView") {
                        popUpTo("welcome") { inclusive = true }
                    }
                }
            )
        }

        composable("notes") {
            NotesScreen(
                viewModel = notesViewModel,
                onAddNote = { navController.navigate("note/new") },
                onNoteClick = { note -> navController.navigate("note/${note.id}") }
            )
        }

        composable("notesView") {
            NotesListScreen(
                viewModel = notesViewModel,
                onNoteClick = { note -> navController.navigate("noteDetail/${note.id}") }
            )
        }

        composable(
            route = "noteDetail/{noteId}",
            arguments = listOf(navArgument("noteId") { type = NavType.StringType })
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getString("noteId")

            NoteDetailScreen(
                noteId = noteId,
                viewModel = notesViewModel,
                isDownloading = isDownloading,
                onBack = { navController.popBackStack() },
                onDownloadClick = { note -> handleDownloadClick(note) }
            )
        }

        composable(
            route = "note/{noteId}",
            arguments = listOf(navArgument("noteId") { type = NavType.StringType })
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getString("noteId") ?: "new"
            val isNewNote = noteId == "new"

            NoteEditScreen(
                noteId = noteId,
                viewModel = notesViewModel,
                onSave = { title, content, existingNote ->
                    if (isNewNote) {
                        notesViewModel.insertNote(title, content)
                    } else {
                        noteId.toLongOrNull()?.let { id ->
                            notesViewModel.updateNote(
                                Note(
                                    id = id,
                                    title = title,
                                    content = content,
                                    createdAt = existingNote?.createdAt ?: System.currentTimeMillis()
                                )
                            )
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}
