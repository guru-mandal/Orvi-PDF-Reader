package app.orvi.pdfreader.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orvi.pdfreader.data.ColorMode
import app.orvi.pdfreader.data.OrientationMode
import app.orvi.pdfreader.data.PdfBookmark
import app.orvi.pdfreader.data.ReadingMode
import app.orvi.pdfreader.data.ReflowFontFamily
import app.orvi.pdfreader.data.StickyNote
import app.orvi.pdfreader.pdf.PdfEngine
import app.orvi.pdfreader.pdf.SearchMatch
import app.orvi.pdfreader.pdf.TocEntry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThumbnailGridSheet(
    engine: PdfEngine,
    currentPage: Int,
    bookmarkedPages: Set<Int>,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "All Pages (${engine.pageCount})",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(bottom = 12.dp)
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(engine.pageCount, key = { it }) { pageIdx ->
                    PageThumbCell(
                        engine = engine,
                        pageIndex = pageIdx,
                        isCurrent = pageIdx == currentPage,
                        isBookmarked = pageIdx in bookmarkedPages,
                        onClick = {
                            onSelectPage(pageIdx)
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PageThumbCell(
    engine: PdfEngine,
    pageIndex: Int,
    isCurrent: Boolean,
    isBookmarked: Boolean,
    onClick: () -> Unit
) {
    var bmp by remember(engine, pageIndex) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(engine, pageIndex) {
        bmp = engine.renderThumbnail(pageIndex, 200)
    }

    val borderColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val borderWidth = if (isCurrent) 2.5.dp else 1.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .border(borderWidth, borderColor, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            val rendered = bmp
            if (rendered != null && !rendered.isRecycled) {
                Image(
                    bitmap = rendered.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CircularProgressIndicator(strokeWidth = 1.5.dp, modifier = Modifier.size(18.dp))
            }
            if (isBookmarked) {
                Icon(
                    imageVector = Icons.Outlined.Bookmark,
                    contentDescription = "Bookmarked",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${pageIndex + 1}",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationSheet(
    pageCount: Int,
    currentPage: Int,
    bookmarks: List<PdfBookmark>,
    tocEntries: List<TocEntry>,
    notes: List<StickyNote>,
    isCurrentBookmarked: Boolean,
    onAddOrEditBookmark: () -> Unit,
    onRemoveBookmark: (Int) -> Unit,
    onRemoveNote: (String) -> Unit,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Bookmarks", "Contents", "Notes")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(bottom = 20.dp)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    val count = when (idx) {
                        0 -> bookmarks.size
                        1 -> tocEntries.size
                        else -> notes.size
                    }
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text("$label ($count)", maxLines = 1) }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Saved pages", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = onAddOrEditBookmark) {
                            Text(if (isCurrentBookmarked) "Edit Page ${currentPage + 1}" else "+ Bookmark Page ${currentPage + 1}")
                        }
                    }
                    if (bookmarks.isEmpty()) {
                        EmptySheetNote("No bookmarks yet. Save any page with a custom label.")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(bookmarks, key = { it.pageIndex }) { bm ->
                                ListItem(
                                    headlineContent = { Text(bm.label.ifBlank { "Page ${bm.pageIndex + 1}" }) },
                                    supportingContent = { Text("Page ${bm.pageIndex + 1} of $pageCount") },
                                    leadingContent = {
                                        Icon(Icons.Outlined.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { onRemoveBookmark(bm.pageIndex) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove")
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        onSelectPage(bm.pageIndex)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
                1 -> {
                    if (tocEntries.isEmpty()) {
                        EmptySheetNote("This PDF does not contain an embedded Table of Contents.")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(tocEntries) { entry ->
                                ListItem(
                                    headlineContent = {
                                        Text(
                                            text = entry.title,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = (entry.level * 14).dp)
                                        )
                                    },
                                    trailingContent = {
                                        Text(
                                            text = "p.${entry.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    modifier = Modifier.clickable {
                                        onSelectPage(entry.pageIndex)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }
                else -> {
                    if (notes.isEmpty()) {
                        EmptySheetNote("No sticky notes yet. Open the Annotate toolbar to add notes anywhere on a page.")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(notes.sortedBy { it.pageIndex }, key = { it.id }) { note ->
                                ListItem(
                                    headlineContent = { Text(note.text, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                    supportingContent = { Text("Page ${note.pageIndex + 1}") },
                                    leadingContent = {
                                        Icon(Icons.Outlined.StickyNote2, contentDescription = null, tint = Color(0xFFB45309))
                                    },
                                    trailingContent = {
                                        IconButton(onClick = { onRemoveNote(note.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note")
                                        }
                                    },
                                    modifier = Modifier.clickable {
                                        onSelectPage(note.pageIndex)
                                        onDismiss()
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

@Composable
private fun EmptySheetNote(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 28.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(
    query: String,
    isSearching: Boolean,
    progress: Float,
    results: List<SearchMatch>,
    hasSearched: Boolean,
    onQueryChange: (String) -> Unit,
    onRunSearch: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Search in PDF",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search text...") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onRunSearch() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onRunSearch,
                    enabled = query.isNotBlank() && !isSearching
                ) {
                    Text("Find")
                }
            }

            if (isSearching) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Searching ${(progress * 100).toInt()}%...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else if (hasSearched) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (results.isEmpty()) "No matches found."
                    else "${results.size} matching page${if (results.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(results) { match ->
                        ListItem(
                            headlineContent = {
                                Text(
                                    "Page ${match.pageIndex + 1} (${match.matchCountOnPage} hit${if (match.matchCountOnPage == 1) "" else "s"})",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            supportingContent = {
                                Text(
                                    match.snippet,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.clickable {
                                onSelectPage(match.pageIndex)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AnnotationToolbar(
    activeTool: ActiveAnnotationTool,
    activeColorArgb: Long,
    onSelectTool: (ActiveAnnotationTool) -> Unit,
    onSelectColor: (Long) -> Unit,
    onUndo: () -> Unit,
    onClearPage: () -> Unit,
    onExportAnnotated: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val swatches = listOf(
        0xFFE11D48L, // Rose Red
        0xFF2563EBL, // Blue
        0xFF16A34AL, // Green
        0xFFFACC15L, // Yellow
        0xFFEA580CL, // Orange
        0xFF111827L  // Ink Black
    )

    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.padding(horizontal = 10.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToolChipButton(
                        selected = activeTool == ActiveAnnotationTool.PEN,
                        icon = Icons.Outlined.Draw,
                        label = "Pen",
                        onClick = { onSelectTool(ActiveAnnotationTool.PEN) }
                    )
                    ToolChipButton(
                        selected = activeTool == ActiveAnnotationTool.HIGHLIGHTER,
                        icon = Icons.Outlined.Highlight,
                        label = "Mark",
                        onClick = { onSelectTool(ActiveAnnotationTool.HIGHLIGHTER) }
                    )
                    ToolChipButton(
                        selected = activeTool == ActiveAnnotationTool.NOTE,
                        icon = Icons.Outlined.StickyNote2,
                        label = "Note",
                        onClick = { onSelectTool(ActiveAnnotationTool.NOTE) }
                    )
                }
                Row {
                    IconButton(onClick = onUndo) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = onClearPage) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear page strokes")
                    }
                    IconButton(onClick = onExportAnnotated) {
                        Icon(Icons.Outlined.SaveAlt, contentDescription = "Export annotated PDF")
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "Done")
                    }
                }
            }
            if (activeTool == ActiveAnnotationTool.PEN || activeTool == ActiveAnnotationTool.HIGHLIGHTER) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)
                ) {
                    swatches.forEach { argb ->
                        val selected = argb == activeColorArgb
                        Box(
                            modifier = Modifier
                                .size(if (selected) 28.dp else 24.dp)
                                .clip(CircleShape)
                                .background(Color(argb.toInt()))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectColor(argb) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolChipButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun TtsControlBar(
    isSpeaking: Boolean,
    speed: Float,
    statusText: String,
    currentPage: Int,
    pageCount: Int,
    onPrevPage: () -> Unit,
    onPlayPause: () -> Unit,
    onNextPage: () -> Unit,
    onCycleSpeed: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(
                Icons.Rounded.RecordVoiceOver,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isSpeaking) "Reading page ${currentPage + 1}/$pageCount" else "Read Aloud (p.${currentPage + 1})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1
                )
                if (statusText.isNotEmpty()) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                        maxLines = 1
                    )
                }
            }
            TextButton(onClick = onCycleSpeed) {
                Text("${String.format("%.2g", speed)}x")
            }
            IconButton(onClick = onPrevPage, enabled = currentPage > 0) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
            }
            IconButton(onClick = onPlayPause) {
                Icon(
                    if (isSpeaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isSpeaking) "Pause" else "Play"
                )
            }
            IconButton(onClick = onNextPage, enabled = currentPage < pageCount - 1) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Stop, contentDescription = "Stop & close")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderOptionsSheet(
    readingMode: ReadingMode,
    colorMode: ColorMode,
    orientationMode: OrientationMode,
    marginCrop: Boolean,
    dualPageLandscape: Boolean,
    keepScreenOn: Boolean,
    volumeKeyNav: Boolean,
    autoScrollEnabled: Boolean,
    autoScrollSpeed: Float,
    brightness: Float,
    reflowFontSizeSp: Float,
    reflowFontFamily: ReflowFontFamily,
    onReadingModeChange: (ReadingMode) -> Unit,
    onColorModeChange: (ColorMode) -> Unit,
    onOrientationChange: (OrientationMode) -> Unit,
    onMarginCropChange: (Boolean) -> Unit,
    onDualPageChange: (Boolean) -> Unit,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onVolumeKeyNavChange: (Boolean) -> Unit,
    onAutoScrollToggle: (Boolean) -> Unit,
    onAutoScrollSpeedChange: (Float) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onReflowFontSizeChange: (Float) -> Unit,
    onReflowFontFamilyChange: (ReflowFontFamily) -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onExportAnnotated: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "Display & Reading Options",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.height(14.dp))

            Text("Reading Mode", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = readingMode == mode,
                        onClick = { onReadingModeChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            if (readingMode == ReadingMode.REFLOW) {
                Spacer(Modifier.height(10.dp))
                Text("Reflow Text Size: ${reflowFontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelLarge)
                PremiumSlider(
                    value = reflowFontSizeSp,
                    onValueChange = onReflowFontSizeChange,
                    valueRange = 13f..28f,
                    valueLabel = { "${it.toInt()}sp" }
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReflowFontFamily.entries.forEach { fam ->
                        FilterChip(
                            selected = reflowFontFamily == fam,
                            onClick = { onReflowFontFamilyChange(fam) },
                            label = { Text(fam.label) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("Color Filter", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorMode.entries.forEach { mode ->
                    FilterChip(
                        selected = colorMode == mode,
                        onClick = { onColorModeChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Brightness6, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (brightness < 0f) "Brightness: System" else "Brightness: ${(brightness * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                if (brightness >= 0f) {
                    TextButton(onClick = { onBrightnessChange(-1f) }) { Text("Auto") }
                }
            }
            PremiumSlider(
                value = if (brightness < 0f) 0.5f else brightness,
                onValueChange = onBrightnessChange,
                valueRange = 0.05f..1f,
                valueLabel = { "${(it * 100).toInt()}%" }
            )

            Spacer(Modifier.height(8.dp))
            Text("Orientation", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrientationMode.entries.forEach { mode ->
                    FilterChip(
                        selected = orientationMode == mode,
                        onClick = { onOrientationChange(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()

            SwitchRow(
                title = "Auto Margin Crop",
                subtitle = "Trim blank white borders for larger text",
                icon = Icons.Outlined.Crop,
                checked = marginCrop,
                onCheckedChange = onMarginCropChange
            )
            SwitchRow(
                title = "Dual-Page in Landscape",
                subtitle = "Show 2 pages side-by-side in Horizontal mode",
                checked = dualPageLandscape,
                onCheckedChange = onDualPageChange
            )
            SwitchRow(
                title = "Auto-Scroll (Vertical Mode)",
                subtitle = if (autoScrollEnabled) "Speed ${String.format("%.1f", autoScrollSpeed)}x" else "Smooth hands-free reading",
                checked = autoScrollEnabled,
                onCheckedChange = onAutoScrollToggle
            )
            if (autoScrollEnabled) {
                PremiumSlider(
                    value = autoScrollSpeed,
                    onValueChange = onAutoScrollSpeedChange,
                    valueRange = 0.5f..3.0f,
                    valueLabel = { "${String.format("%.1f", it)}x" },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            SwitchRow(
                title = "Volume Key Page Turn",
                subtitle = "Use hardware volume buttons to flip pages",
                checked = volumeKeyNav,
                onCheckedChange = onVolumeKeyNavChange
            )
            SwitchRow(
                title = "Keep Screen On",
                subtitle = "Prevent sleep while reading",
                checked = keepScreenOn,
                onCheckedChange = onKeepScreenOnChange
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            ListItem(
                leadingContent = { Icon(Icons.Outlined.SaveAlt, contentDescription = null) },
                headlineContent = { Text("Export Annotated PDF") },
                supportingContent = { Text("Save copy with drawings & note markers") },
                modifier = Modifier.clickable {
                    onDismiss()
                    onExportAnnotated()
                }
            )
            ListItem(
                leadingContent = { Icon(Icons.Outlined.Print, contentDescription = null) },
                headlineContent = { Text("Print PDF") },
                modifier = Modifier.clickable {
                    onDismiss()
                    onPrint()
                }
            )
            ListItem(
                leadingContent = { Icon(Icons.Outlined.Share, contentDescription = null) },
                headlineContent = { Text("Share PDF") },
                modifier = Modifier.clickable {
                    onDismiss()
                    onShare()
                }
            )
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        leadingContent = if (icon != null) {
            { Icon(icon, contentDescription = null) }
        } else null,
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else null,
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    )
}

@Composable
fun StickyNoteDialog(
    initialText: String,
    isExisting: Boolean,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExisting) "Edit Note" else "Add Sticky Note") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("Write a note for this page...") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onSave(text.trim()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun BookmarkLabelDialog(
    pageIndex: Int,
    initialLabel: String,
    isExisting: Boolean,
    onSave: (String) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf(initialLabel.ifBlank { "Page ${pageIndex + 1}" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExisting) "Edit Bookmark" else "Add Bookmark") },
        text = {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Bookmark label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(label.trim()) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onRemove != null) {
                    TextButton(onClick = onRemove) {
                        Text("Remove", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun PasswordUnlockDialog(
    errorMessage: String?,
    isUnlocking: Boolean,
    onUnlock: (String) -> Unit,
    onCancel: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
        title = { Text("Protected PDF") },
        text = {
            Column {
                Text(
                    "Enter the password to unlock and read this document.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (password.isNotEmpty() && !isUnlocking) onUnlock(password) }),
                    isError = errorMessage != null,
                    supportingText = if (errorMessage != null) {
                        { Text(errorMessage) }
                    } else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = password.isNotEmpty() && !isUnlocking,
                onClick = { onUnlock(password) }
            ) {
                Text(if (isUnlocking) "Unlocking..." else "Unlock")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onCancel) { Text("Back") }
        }
    )
}
