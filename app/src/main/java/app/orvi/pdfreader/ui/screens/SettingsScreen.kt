package app.orvi.pdfreader.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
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
import app.orvi.pdfreader.data.ReflowFontFamily
import app.orvi.pdfreader.data.ThemeMode
import app.orvi.pdfreader.ui.components.PremiumSlider

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onRemoveCollection: (String) -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit
) {
    var confirmClearHistory by remember { mutableStateOf(false) }
    var cacheClearedBanner by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Settings",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
        ) {
            SectionHeader("Appearance")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("App Theme", style = MaterialTheme.typography.bodyLarge)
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

            SettingSwitch(
                title = "Dynamic Colors",
                subtitle = "Match system wallpaper accent colors (Android 12+)",
                checked = settings.dynamicColors,
                onCheckedChange = { c -> onUpdateSettings { it.copy(dynamicColors = c) } }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Reading Defaults")

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Default Layout", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Text("Default Color Filter", style = MaterialTheme.typography.bodyLarge)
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

            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text("Reflow Font (${settings.reflowFontSizeSp.toInt()}sp)", style = MaterialTheme.typography.bodyLarge)
                PremiumSlider(
                    value = settings.reflowFontSizeSp,
                    onValueChange = { sz -> onUpdateSettings { it.copy(reflowFontSizeSp = sz) } },
                    valueRange = 13f..28f,
                    valueLabel = { "${it.toInt()}sp" }
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReflowFontFamily.entries.forEach { fam ->
                        FilterChip(
                            selected = settings.reflowFontFamily == fam,
                            onClick = { onUpdateSettings { it.copy(reflowFontFamily = fam) } },
                            label = { Text(fam.label) }
                        )
                    }
                }
            }

            SettingSwitch(
                title = "Auto Margin Crop",
                subtitle = "Trim blank borders by default when opening PDFs",
                checked = settings.defaultMarginCrop,
                onCheckedChange = { c -> onUpdateSettings { it.copy(defaultMarginCrop = c) } }
            )
            SettingSwitch(
                title = "Dual-Page in Landscape",
                subtitle = "Display 2 pages side-by-side when device is rotated",
                checked = settings.dualPageInLandscape,
                onCheckedChange = { c -> onUpdateSettings { it.copy(dualPageInLandscape = c) } }
            )
            SettingSwitch(
                title = "Volume Key Page Turn",
                subtitle = "Flip pages using hardware volume up/down buttons",
                checked = settings.volumeKeyNavigation,
                onCheckedChange = { c -> onUpdateSettings { it.copy(volumeKeyNavigation = c) } }
            )
            SettingSwitch(
                title = "Keep Screen On",
                subtitle = "Prevent screen timeout while reading",
                checked = settings.keepScreenOn,
                onCheckedChange = { c -> onUpdateSettings { it.copy(keepScreenOn = c) } }
            )
            SettingSwitch(
                title = "Show Page Indicator Pill",
                subtitle = "Display current page badge while controls are hidden",
                checked = settings.showPageNumberPill,
                onCheckedChange = { c -> onUpdateSettings { it.copy(showPageNumberPill = c) } }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Collections")
            if (settings.collections.isEmpty()) {
                Text(
                    "No collections yet. Tap the folder+ icon in Library to create one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    settings.collections.forEach { col ->
                        InputChip(
                            selected = false,
                            onClick = { onRemoveCollection(col) },
                            label = { Text(col) },
                            trailingIcon = { Icon(Icons.Outlined.Close, contentDescription = "Remove $col") }
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("Storage & History")

            ListItem(
                leadingContent = { Icon(Icons.Outlined.CleaningServices, contentDescription = null) },
                headlineContent = { Text("Clear Cache & Temp Files") },
                supportingContent = {
                    Text(if (cacheClearedBanner) "Cache cleared" else "Remove cached cover previews and decrypted temp files")
                },
                modifier = Modifier.clickable {
                    onClearCache()
                    cacheClearedBanner = true
                }
            )
            ListItem(
                leadingContent = {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                },
                headlineContent = { Text("Clear Reading History", color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text("Clears recents, bookmarks, stats & annotations (PDF files stay safe)") },
                modifier = Modifier.clickable { confirmClearHistory = true }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader("About")

            ListItem(
                leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
                headlineContent = { Text("Orvi PDF Reader v${BuildConfig.VERSION_NAME}") },
                supportingContent = {
                    Text("MIT License • 100% offline • Zero ads • Zero trackers\nPowered by Android PdfRenderer & Apache PDFBox-Android (Apache-2.0)")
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
                Text("This clears your recent documents list, reading stats, bookmarks, and annotations. Your original PDF files are not deleted.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearHistory()
                    confirmClearHistory = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
    )
}
