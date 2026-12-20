package app.orvi.pdfreader

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.orvi.pdfreader.data.DevicePdfScanner
import app.orvi.pdfreader.data.LibraryRepository
import app.orvi.pdfreader.data.OrientationMode
import app.orvi.pdfreader.data.SortOrder
import app.orvi.pdfreader.ui.screens.LibraryScreen
import app.orvi.pdfreader.ui.screens.ReaderScreen
import app.orvi.pdfreader.ui.screens.SettingsScreen
import app.orvi.pdfreader.ui.screens.ToolsScreen
import app.orvi.pdfreader.ui.theme.OrviPdfTheme
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

private enum class HomeTab(val label: String) {
    LIBRARY("Library"),
    FAVORITES("Favorites"),
    TOOLS("Tools"),
    SETTINGS("Settings")
}

private sealed class Screen {
    data object Home : Screen()
    data class Reader(val uri: Uri) : Screen()
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: LibraryRepository
    private var currentScreen by mutableStateOf<Screen>(Screen.Home)
    private var activeTab by mutableStateOf(HomeTab.LIBRARY)
    private var orientationMode by mutableStateOf(OrientationMode.AUTO)
    private var activeKeepScreenOn by mutableStateOf(true)
    private var volumeTurnSignal by mutableIntStateOf(0)
    private var hasStoragePermission by mutableStateOf(false)
    private var isScanningStorage by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PDFBoxResourceLoader.init(applicationContext)

        repository = LibraryRepository(applicationContext)
        activeKeepScreenOn = repository.settings.value.keepScreenOn
        hasStoragePermission = DevicePdfScanner.hasStoragePermission(applicationContext)

        if (hasStoragePermission) {
            triggerStorageScan(showToast = false)
        }

        handleIncomingIntent(intent)

        setContent {
            val documents by repository.documents.collectAsState()
            val settings by repository.settings.collectAsState()
            val stats = remember(documents) { repository.computeStats() }
            val lifecycleOwner = LocalLifecycleOwner.current

            val legacyPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasStoragePermission = granted || DevicePdfScanner.hasStoragePermission(applicationContext)
                if (hasStoragePermission) {
                    triggerStorageScan(showToast = true)
                }
            }

            // Re-check storage permission when user returns from system settings
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val granted = DevicePdfScanner.hasStoragePermission(applicationContext)
                        if (granted && !hasStoragePermission) {
                            hasStoragePermission = true
                            triggerStorageScan(showToast = true)
                        } else {
                            hasStoragePermission = granted
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val requestStoragePermission: () -> Unit = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching {
                        startActivity(DevicePdfScanner.buildManageAllFilesIntent(this@MainActivity))
                    }.onFailure {
                        Toast.makeText(
                            this@MainActivity,
                            "Please enable All files access in App Settings.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                } else {
                    legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }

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

            val openReader: (Uri) -> Unit = { uri ->
                tryPersistReadPermission(uri)
                repository.recordOpened(uri)
                currentScreen = Screen.Reader(uri)
            }

            OrviPdfTheme(
                themeMode = settings.themeMode,
                dynamicColors = settings.dynamicColors
            ) {
                BackHandler(enabled = currentScreen is Screen.Reader || activeTab != HomeTab.LIBRARY) {
                    if (currentScreen is Screen.Reader) {
                        currentScreen = Screen.Home
                    } else {
                        activeTab = HomeTab.LIBRARY
                    }
                }

                when (val screen = currentScreen) {
                    is Screen.Home -> {
                        Scaffold(
                            bottomBar = {
                                NavigationBar {
                                    HomeTab.entries.forEach { tab ->
                                        val selected = activeTab == tab
                                        val icon = when (tab) {
                                            HomeTab.LIBRARY -> if (selected) Icons.Rounded.LibraryBooks else Icons.Outlined.LibraryBooks
                                            HomeTab.FAVORITES -> if (selected) Icons.Rounded.Star else Icons.Outlined.StarOutline
                                            HomeTab.TOOLS -> if (selected) Icons.Rounded.Build else Icons.Outlined.Build
                                            HomeTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            icon = { Icon(icon, contentDescription = tab.label) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                            }
                        ) { navPadding ->
                            Crossfade(targetState = activeTab, label = "home_tab") { tab ->
                                when (tab) {
                                    HomeTab.LIBRARY -> LibraryScreen(
                                        title = "Orvi PDF Reader",
                                        favoritesOnly = false,
                                        documents = documents,
                                        collections = settings.collections,
                                        sortOrder = settings.sortOrder,
                                        stats = stats,
                                        repository = repository,
                                        hasStoragePermission = hasStoragePermission,
                                        isScanning = isScanningStorage,
                                        contentPadding = navPadding,
                                        onRequestStoragePermission = requestStoragePermission,
                                        onRescanStorage = { triggerStorageScan(showToast = true) },
                                        onOpenPicker = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                        onOpenDocument = { record -> currentScreen = Screen.Reader(Uri.parse(record.uri)) },
                                        onCycleSortOrder = {
                                            val next = when (settings.sortOrder) {
                                                SortOrder.RECENT -> SortOrder.NAME
                                                SortOrder.NAME -> SortOrder.PROGRESS
                                                SortOrder.PROGRESS -> SortOrder.RECENT
                                            }
                                            repository.updateSettings { it.copy(sortOrder = next) }
                                        },
                                        onShareDocument = { record ->
                                            sharePdf(Uri.parse(record.uri), record.displayName)
                                        },
                                        onRemoveDocument = { record -> repository.removeDocument(record.uri) }
                                    )

                                    HomeTab.FAVORITES -> LibraryScreen(
                                        title = "Favorites",
                                        favoritesOnly = true,
                                        documents = documents,
                                        collections = settings.collections,
                                        sortOrder = settings.sortOrder,
                                        stats = stats,
                                        repository = repository,
                                        contentPadding = navPadding,
                                        onOpenPicker = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                                        onOpenDocument = { record -> currentScreen = Screen.Reader(Uri.parse(record.uri)) },
                                        onCycleSortOrder = {
                                            val next = when (settings.sortOrder) {
                                                SortOrder.RECENT -> SortOrder.NAME
                                                SortOrder.NAME -> SortOrder.PROGRESS
                                                SortOrder.PROGRESS -> SortOrder.RECENT
                                            }
                                            repository.updateSettings { it.copy(sortOrder = next) }
                                        },
                                        onShareDocument = { record ->
                                            sharePdf(Uri.parse(record.uri), record.displayName)
                                        },
                                        onRemoveDocument = { record -> repository.removeDocument(record.uri) }
                                    )

                                    HomeTab.TOOLS -> ToolsScreen(
                                        contentPadding = navPadding,
                                        onOpenPdfUri = openReader
                                    )

                                    HomeTab.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        contentPadding = navPadding,
                                        onUpdateSettings = { transform ->
                                            repository.updateSettings(transform)
                                            activeKeepScreenOn = repository.settings.value.keepScreenOn
                                        },
                                        onRemoveCollection = { repository.removeCollection(it) },
                                        onClearCache = { repository.clearThumbnailCache() },
                                        onClearHistory = { repository.clearHistory() }
                                    )
                                }
                            }
                        }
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
                            volumeTurnSignal = volumeTurnSignal,
                            onKeepScreenOnChange = { enabled ->
                                activeKeepScreenOn = enabled
                                repository.updateSettings { it.copy(keepScreenOn = enabled) }
                            },
                            onOrientationChange = { mode -> orientationMode = mode },
                            onShare = {
                                sharePdf(screen.uri, record?.displayName ?: "document.pdf")
                            },
                            onBack = {
                                currentScreen = Screen.Home
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (currentScreen is Screen.Reader && repository.settings.value.volumeKeyNavigation) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                volumeTurnSignal = if (volumeTurnSignal > 0) volumeTurnSignal + 1 else 1
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                volumeTurnSignal = if (volumeTurnSignal < 0) volumeTurnSignal - 1 else -1
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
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

    private fun triggerStorageScan(showToast: Boolean) {
        if (isScanningStorage) return
        if (!DevicePdfScanner.hasStoragePermission(applicationContext)) return
        isScanningStorage = true
        lifecycleScope.launch {
            runCatching {
                val found = DevicePdfScanner.scanAllPdfs(applicationContext)
                val added = repository.mergeScannedDocuments(found)
                if (showToast) {
                    val msg = if (added > 0) {
                        "Found $added new PDF${if (added == 1) "" else "s"} (${found.size} total)"
                    } else {
                        "Library up to date (${found.size} PDF${if (found.size == 1) "" else "s"} found)"
                    }
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }.onFailure {
                if (showToast) {
                    Toast.makeText(this@MainActivity, "Could not scan storage.", Toast.LENGTH_SHORT).show()
                }
            }
            isScanningStorage = false
        }
    }

    private fun sharePdf(uri: Uri, title: String) {
        runCatching {
            val shareUri = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                FileProvider.getUriForFile(
                    this,
                    "${packageName}.fileprovider",
                    File(uri.path!!)
                )
            } else {
                uri
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Share PDF"))
        }.onFailure {
            Toast.makeText(this, "Unable to share this file.", Toast.LENGTH_SHORT).show()
        }
    }
}
