package app.orvi.pdfreader.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.FolderSpecial
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orvi.pdfreader.data.LibraryRepository
import app.orvi.pdfreader.data.PdfDocumentRecord
import app.orvi.pdfreader.data.ReadingStats
import app.orvi.pdfreader.data.SortOrder
import app.orvi.pdfreader.pdf.PdfEngine
import app.orvi.pdfreader.pdf.PdfPrintHelper
import app.orvi.pdfreader.ui.components.formatDuration
import app.orvi.pdfreader.ui.components.formatFileSize
import app.orvi.pdfreader.ui.components.formatRelativeTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    title: String,
    favoritesOnly: Boolean,
    documents: List<PdfDocumentRecord>,
    collections: List<String>,
    sortOrder: SortOrder,
    stats: ReadingStats,
    repository: LibraryRepository,
    hasStoragePermission: Boolean = true,
    isScanning: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onRequestStoragePermission: () -> Unit = {},
    onRescanStorage: () -> Unit = {},
    onOpenPicker: () -> Unit,
    onOpenDocument: (PdfDocumentRecord) -> Unit,
    onCycleSortOrder: () -> Unit,
    onShareDocument: (PdfDocumentRecord) -> Unit,
    onRemoveDocument: (PdfDocumentRecord) -> Unit
) {
    val context = LocalContext.current
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCollection by remember { mutableStateOf<String?>(null) }
    var infoDocument by remember { mutableStateOf<PdfDocumentRecord?>(null) }
    var assignDoc by remember { mutableStateOf<PdfDocumentRecord?>(null) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }

    val baseDocs = remember(documents, favoritesOnly, selectedCollection, searchQuery, sortOrder) {
        var list = if (favoritesOnly) documents.filter { it.isFavorite } else documents
        if (selectedCollection != null && !favoritesOnly) {
            list = list.filter { it.collection == selectedCollection }
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter { it.displayName.lowercase().contains(q) }
        }
        when (sortOrder) {
            SortOrder.RECENT -> list.sortedByDescending { it.lastOpenedAt }
            SortOrder.NAME -> list.sortedBy { it.displayName.lowercase() }
            SortOrder.PROGRESS -> list.sortedByDescending {
                if (it.pageCount > 0) (it.lastPageIndex + 1).toFloat() / it.pageCount else 0f
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        val count = if (favoritesOnly) documents.count { it.isFavorite } else documents.size
                        if (count > 0) {
                            Text(
                                text = "$count document${if (count == 1) "" else "s"} • ${sortOrder.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    if (!favoritesOnly && hasStoragePermission) {
                        IconButton(onClick = onRescanStorage, enabled = !isScanning) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Scan phone storage")
                            }
                        }
                    }
                    if (documents.isNotEmpty()) {
                        IconButton(onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) searchQuery = ""
                        }) {
                            Icon(
                                if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                                contentDescription = "Search"
                            )
                        }
                        IconButton(onClick = onCycleSortOrder) {
                            Icon(
                                Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = "Sort order"
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (!favoritesOnly && documents.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onOpenPicker,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Open PDF") },
                    modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding())
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding())
        ) {
            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter PDFs by name...") },
                    singleLine = true,
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (!favoritesOnly && !hasStoragePermission && documents.isNotEmpty()) {
                StoragePermissionBanner(
                    onAllowClick = onRequestStoragePermission,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            if (!favoritesOnly && documents.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedCollection == null,
                        onClick = { selectedCollection = null },
                        label = { Text("All") }
                    )
                    collections.forEach { col ->
                        FilterChip(
                            selected = selectedCollection == col,
                            onClick = { selectedCollection = if (selectedCollection == col) null else col },
                            label = { Text(col) }
                        )
                    }
                    IconButton(onClick = { showNewCollectionDialog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New collection")
                    }
                }
            }

            when {
                favoritesOnly && baseDocs.isEmpty() -> {
                    EmptyStateCard(
                        icon = Icons.Outlined.StarBorder,
                        title = "No favorite PDFs yet",
                        subtitle = "Tap the star icon on any document or inside the reader to keep your important PDFs here.",
                        ctaLabel = null,
                        onCta = null
                    )
                }
                documents.isEmpty() -> {
                    EmptyStateCard(
                        icon = Icons.Outlined.PictureAsPdf,
                        title = if (isScanning) "Scanning phone storage..." else "Your reading library is empty",
                        subtitle = if (hasStoragePermission) {
                            "No PDFs were found yet. Tap the refresh icon to rescan or open a PDF file manually."
                        } else {
                            "Allow storage access to automatically show all PDFs from your phone right here, or pick a file manually."
                        },
                        ctaLabel = if (hasStoragePermission) "Choose PDF File" else "Allow Storage Access",
                        onCta = if (hasStoragePermission) onOpenPicker else onRequestStoragePermission
                    )
                }
                baseDocs.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No matching documents found.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!favoritesOnly && selectedCollection == null && searchQuery.isBlank()) {
                            item(key = "stats_card") {
                                ReadingStatsCard(stats = stats)
                            }
                        }

                        items(baseDocs, key = { it.uri }) { record ->
                            DocumentCard(
                                record = record,
                                repository = repository,
                                onClick = { onOpenDocument(record) },
                                onToggleFavorite = { repository.toggleFavorite(record.uri) },
                                onAssignCollection = { assignDoc = record },
                                onPrint = {
                                    PdfPrintHelper.printPdf(
                                        context = context,
                                        uri = Uri.parse(record.uri),
                                        jobName = record.displayName
                                    )
                                },
                                onShare = { onShareDocument(record) },
                                onInfo = { infoDocument = record },
                                onRemove = { onRemoveDocument(record) }
                            )
                        }
                    }
                }
            }
        }
    }

    infoDocument?.let { doc ->
        AlertDialog(
            onDismissRequest = { infoDocument = null },
            title = { Text(doc.displayName, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow("Size", formatFileSize(doc.sizeBytes))
                    InfoRow("Pages", if (doc.pageCount > 0) "${doc.pageCount}" else "Unknown")
                    InfoRow(
                        "Progress",
                        if (doc.pageCount > 0) "Page ${doc.lastPageIndex + 1} of ${doc.pageCount}" else "Not started"
                    )
                    InfoRow("Reading Time", formatDuration(doc.totalReadingSeconds))
                    InfoRow("Collection", doc.collection ?: "None")
                    InfoRow("Bookmarks", "${doc.bookmarks.size}")
                    InfoRow("Annotations", "${doc.strokes.size + doc.stickyNotes.size}")
                    InfoRow("Last Opened", formatRelativeTime(doc.lastOpenedAt))
                }
            },
            confirmButton = {
                TextButton(onClick = { infoDocument = null }) { Text("Close") }
            }
        )
    }

    assignDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { assignDoc = null },
            title = { Text("Move to Collection") },
            text = {
                Column {
                    ListItem(
                        headlineContent = { Text("None") },
                        modifier = Modifier.clickable {
                            repository.assignCollection(doc.uri, null)
                            assignDoc = null
                        }
                    )
                    collections.forEach { col ->
                        ListItem(
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.FolderSpecial,
                                    contentDescription = null,
                                    tint = if (doc.collection == col) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            headlineContent = { Text(col) },
                            modifier = Modifier.clickable {
                                repository.assignCollection(doc.uri, col)
                                assignDoc = null
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    assignDoc = null
                    showNewCollectionDialog = true
                }) { Text("+ New Collection") }
            },
            dismissButton = {
                TextButton(onClick = { assignDoc = null }) { Text("Close") }
            }
        )
    }

    if (showNewCollectionDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text("New Collection") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        repository.addCollection(name)
                        showNewCollectionDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCollectionDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StoragePermissionBanner(
    onAllowClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.SdStorage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-show all phone PDFs",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "Allow storage access to list all PDF files automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f)
                )
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onAllowClick) {
                Text("Allow", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ReadingStatsCard(stats: ReadingStats) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            StatPill("Pages", "${stats.totalPagesRead}")
            StatPill("Read Time", formatDuration(stats.totalReadingSeconds))
            StatPill("Finished", "${stats.finishedDocuments}/${stats.totalDocuments}")
            StatPill("Bookmarks", "${stats.totalBookmarks}")
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
        )
    }
}

@Composable
private fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    ctaLabel: String?,
    onCta: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(46.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (ctaLabel != null && onCta != null) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onCta,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(ctaLabel)
            }
        }
    }
}

@Composable
private fun DocumentCard(
    record: PdfDocumentRecord,
    repository: LibraryRepository,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAssignCollection: () -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    var thumbnail by remember(record.uri) { mutableStateOf<Bitmap?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(record.uri) {
        val destFile = repository.thumbnailFileFor(record.uri)
        thumbnail = PdfEngine.loadOrCreateThumbnail(context, Uri.parse(record.uri), destFile)
    }

    val progress = if (record.pageCount > 0) {
        ((record.lastPageIndex + 1).toFloat() / record.pageCount.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .aspectRatio(0.72f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbnail
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = record.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.displayName.removeSuffix(".pdf").removeSuffix(".PDF"),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(formatFileSize(record.sizeBytes))
                        val rel = formatRelativeTime(record.lastOpenedAt)
                        if (rel.isNotEmpty()) {
                            append(" • ")
                            append(rel)
                        }
                        if (!record.collection.isNullOrBlank()) {
                            append(" • ")
                            append(record.collection)
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (record.pageCount > 0) {
                        Text(
                            text = "p.${record.lastPageIndex + 1}/${record.pageCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (record.bookmarks.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Outlined.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "${record.bookmarks.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    val annCount = record.strokes.size + record.stickyNotes.size
                    if (annCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Outlined.Draw,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            "$annCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB45309)
                        )
                    }
                }
                if (record.pageCount > 0) {
                    Spacer(Modifier.height(5.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = if (record.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (record.isFavorite) Color(0xFFEAB308) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More options", modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Collection") },
                            leadingIcon = { Icon(Icons.Outlined.FolderSpecial, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAssignCollection()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Print") },
                            leadingIcon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPrint()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Details") },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onInfo()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove from list", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
        )
    }
}
