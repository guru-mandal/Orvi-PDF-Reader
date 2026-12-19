package app.orvi.pdfreader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.orvi.pdfreader.BuildConfig
import app.orvi.pdfreader.data.AppSettings
import app.orvi.pdfreader.data.ColorMode
import app.orvi.pdfreader.data.ReadingMode
import app.orvi.pdfreader.data.ThemeMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    var confirmClearHistory by remember { mutableStateOf(false) }
    var cacheClearedBanner by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Appearance")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(
                    text = "App Theme",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            ListItem(
                headlineContent = { Text("Dynamic Colors") },
                supportingContent = { Text("Match system wallpaper accent colors (Android 12+)") },
                trailingContent = {
                    Switch(
                        checked = settings.dynamicColors,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(dynamicColors = checked) }
                        }
                    )
                },
                modifier = Modifier.clickable {
                    onUpdateSettings { it.copy(dynamicColors = !it.dynamicColors) }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Reading Defaults")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(
                    text = "Default Layout",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultReadingMode == mode,
                            onClick = { onUpdateSettings { it.copy(defaultReadingMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(
                    text = "Default Color Filter",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultColorMode == mode,
                            onClick = { onUpdateSettings { it.copy(defaultColorMode = mode) } },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            ListItem(
                headlineContent = { Text("Keep Screen On") },
                supportingContent = { Text("Prevent screen timeout while reading a PDF") },
                trailingContent = {
                    Switch(
                        checked = settings.keepScreenOn,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(keepScreenOn = checked) }
                        }
                    )
                },
                modifier = Modifier.clickable {
                    onUpdateSettings { it.copy(keepScreenOn = !it.keepScreenOn) }
                }
            )

            ListItem(
                headlineContent = { Text("Show Page Indicator") },
                supportingContent = { Text("Display current page number badge while controls are hidden") },
                trailingContent = {
                    Switch(
                        checked = settings.showPageNumberPill,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(showPageNumberPill = checked) }
                        }
                    )
                },
                modifier = Modifier.clickable {
                    onUpdateSettings { it.copy(showPageNumberPill = !it.showPageNumberPill) }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Storage & History")

            ListItem(
                leadingContent = { Icon(Icons.Outlined.CleaningServices, contentDescription = null) },
                headlineContent = { Text("Clear Thumbnail Cache") },
                supportingContent = {
                    Text(if (cacheClearedBanner) "Cache cleared" else "Remove cached cover previews to free space")
                },
                modifier = Modifier.clickable {
                    onClearCache()
                    cacheClearedBanner = true
                }
            )

            ListItem(
                leadingContent = {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                headlineContent = {
                    Text("Clear Reading History", color = MaterialTheme.colorScheme.error)
                },
                supportingContent = { Text("Removes recent list and saved bookmarks (does not delete PDF files)") },
                modifier = Modifier.clickable { confirmClearHistory = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("About")

            ListItem(
                leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
                headlineContent = { Text("Orvi PDF Reader") },
                supportingContent = {
                    Text("Version ${BuildConfig.VERSION_NAME} • Open Source (MIT License)\n100% offline • Zero ads • Zero trackers")
                }
            )

            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            title = { Text("Clear Reading History?") },
            text = {
                Text("This clears your recent documents list, reading positions, and bookmarks. Your original PDF files stay untouched.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearHistory()
                        confirmClearHistory = false
                    }
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
    )
}
