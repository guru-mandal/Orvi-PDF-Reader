package app.orvi.pdfreader

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.orvi.pdfreader.data.LibraryRepository
import app.orvi.pdfreader.data.OrientationMode
import app.orvi.pdfreader.data.SortOrder
import app.orvi.pdfreader.ui.screens.LibraryScreen
import app.orvi.pdfreader.ui.screens.ReaderScreen
import app.orvi.pdfreader.ui.screens.SettingsScreen
import app.orvi.pdfreader.ui.theme.OrviPdfTheme

private sealed class Screen {
    data object Library : Screen()
    data class Reader(val uri: Uri) : Screen()
    data object Settings : Screen()
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: LibraryRepository
    private var currentScreen by mutableStateOf<Screen>(Screen.Library)
    private var orientationMode by mutableStateOf(OrientationMode.AUTO)
    private var activeKeepScreenOn by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = LibraryRepository(applicationContext)
        activeKeepScreenOn = repository.settings.value.keepScreenOn

        handleIncomingIntent(intent)

        setContent {
            val documents by repository.documents.collectAsState()
            val settings by repository.settings.collectAsState()

            LaunchedEffect(currentScreen, activeKeepScreenOn) {
                if (currentScreen is Screen.Reader && activeKeepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            LaunchedEffect(currentScreen, orientationMode) {
                requestedOrientation = if (currentScreen is Screen.Reader) {
                    when (orientationMode) {
                        OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        OrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    }
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            val openPdfLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    tryPersistReadPermission(uri)
                    repository.recordOpened(uri)
                    currentScreen = Screen.Reader(uri)
                }
            }

            OrviPdfTheme(
                themeMode = settings.themeMode,
                dynamicColors = settings.dynamicColors
            ) {
                BackHandler(enabled = currentScreen !is Screen.Library) {
                    currentScreen = Screen.Library
                }

                when (val screen = currentScreen) {
                    is Screen.Library -> {
                        LibraryScreen(
                            documents = documents,
                            sortOrder = settings.sortOrder,
                            repository = repository,
                            onOpenPicker = {
                                openPdfLauncher.launch(arrayOf("application/pdf"))
                            },
                            onOpenDocument = { record ->
                                currentScreen = Screen.Reader(Uri.parse(record.uri))
                            },
                            onToggleSortOrder = {
                                repository.updateSettings {
                                    it.copy(
                                        sortOrder = if (it.sortOrder == SortOrder.RECENT) {
                                            SortOrder.NAME
                                        } else {
                                            SortOrder.RECENT
                                        }
                                    )
                                }
                            },
                            onShareDocument = { record ->
                                sharePdf(Uri.parse(record.uri), record.displayName)
                            },
                            onRemoveDocument = { record ->
                                repository.removeDocument(record.uri)
                            },
                            onOpenSettings = {
                                currentScreen = Screen.Settings
                            }
                        )
                    }

                    is Screen.Reader -> {
                        val record = documents.firstOrNull { it.uri == screen.uri.toString() }
                        ReaderScreen(
                            uri = screen.uri,
                            documentRecord = record,
                            settings = settings,
                            repository = repository,
                            orientationMode = orientationMode,
                            keepScreenOn = activeKeepScreenOn,
                            onKeepScreenOnChange = { enabled ->
                                activeKeepScreenOn = enabled
                                repository.updateSettings { it.copy(keepScreenOn = enabled) }
                            },
                            onOrientationChange = { mode ->
                                orientationMode = mode
                            },
                            onShare = {
                                sharePdf(screen.uri, record?.displayName ?: "document.pdf")
                            },
                            onBack = {
                                currentScreen = Screen.Library
                            }
                        )
                    }

                    is Screen.Settings -> {
                        SettingsScreen(
                            settings = settings,
                            onUpdateSettings = { transform ->
                                repository.updateSettings(transform)
                                activeKeepScreenOn = repository.settings.value.keepScreenOn
                            },
                            onClearCache = { repository.clearThumbnailCache() },
                            onClearHistory = { repository.clearHistory() },
                            onBack = { currentScreen = Screen.Library }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            tryPersistReadPermission(uri)
            repository.recordOpened(uri)
            currentScreen = Screen.Reader(uri)
        }
    }

    private fun tryPersistReadPermission(uri: Uri) {
        runCatching {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun sharePdf(uri: Uri, title: String) {
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Share PDF"))
        }.onFailure {
            Toast.makeText(this, "Unable to share this file.", Toast.LENGTH_SHORT).show()
        }
    }
}
