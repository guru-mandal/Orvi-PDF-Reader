package app.orvi.pdfreader.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CallMerge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.orvi.pdfreader.pdf.PdfTools
import kotlinx.coroutines.launch

private enum class ActiveToolDialog {
    SPLIT,
    ROTATE,
    UNLOCK,
    PDF_TO_IMAGES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onOpenPdfUri: (Uri) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isBusy by remember { mutableStateOf(false) }
    var busyMessage by remember { mutableStateOf("") }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    var pendingMergeUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingImagesUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var activeDialog by remember { mutableStateOf<ActiveToolDialog?>(null) }
    var dialogInputUri by remember { mutableStateOf<Uri?>(null) }
    var dialogPageCount by remember { mutableIntStateOf(0) }
    var rangeInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var rotateDegrees by remember { mutableIntStateOf(90) }

    val saveMergedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { dest ->
        val inputs = pendingMergeUris
        if (dest != null && inputs.size >= 2) {
            isBusy = true
            busyMessage = "Merging ${inputs.size} PDFs..."
            scope.launch {
                PdfTools.mergePdfs(context, inputs, dest)
                    .onSuccess { count ->
                        statusBanner = "Merged PDF saved ($count pages)."
                        Toast.makeText(context, "Merged PDF saved!", Toast.LENGTH_LONG).show()
                        onOpenPdfUri(dest)
                    }
                    .onFailure { statusBanner = "Merge failed: ${it.localizedMessage}" }
                isBusy = false
            }
        }
    }

    val pickMergeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.size >= 2) {
            pendingMergeUris = uris
            saveMergedLauncher.launch("merged.pdf")
        } else if (uris.isNotEmpty()) {
            Toast.makeText(context, "Select at least 2 PDFs to merge.", Toast.LENGTH_SHORT).show()
        }
    }

    val saveImagesPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { dest ->
        val imgs = pendingImagesUris
        if (dest != null && imgs.isNotEmpty()) {
            isBusy = true
            busyMessage = "Converting ${imgs.size} image(s) to PDF..."
            scope.launch {
                PdfTools.imagesToPdf(context, imgs, dest)
                    .onSuccess { count ->
                        statusBanner = "Created PDF with $count page(s)."
                        Toast.makeText(context, "PDF created!", Toast.LENGTH_LONG).show()
                        onOpenPdfUri(dest)
                    }
                    .onFailure { statusBanner = "Conversion failed: ${it.localizedMessage}" }
                isBusy = false
            }
        }
    }

    val pickImagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pendingImagesUris = uris
            saveImagesPdfLauncher.launch("images.pdf")
        }
    }

    val saveSingleResultLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { dest ->
        val input = dialogInputUri ?: return@rememberLauncherForActivityResult
        val mode = activeDialog ?: return@rememberLauncherForActivityResult
        if (dest == null) return@rememberLauncherForActivityResult

        activeDialog = null
        isBusy = true
        scope.launch {
            val result = when (mode) {
                ActiveToolDialog.SPLIT -> {
                    busyMessage = "Extracting pages..."
                    PdfTools.splitPdf(context, input, rangeInput, dest)
                }
                ActiveToolDialog.ROTATE -> {
                    busyMessage = "Rotating pages by $rotateDegrees°..."
                    PdfTools.rotatePdf(context, input, rotateDegrees, rangeInput, dest)
                }
                ActiveToolDialog.UNLOCK -> {
                    busyMessage = "Unlocking PDF..."
                    PdfTools.unlockPdf(context, input, passwordInput, dest)
                }
                ActiveToolDialog.PDF_TO_IMAGES -> Result.success(0)
            }
            result.onSuccess { count ->
                statusBanner = "Saved PDF successfully ($count page${if (count == 1) "" else "s"})."
                Toast.makeText(context, "Saved PDF!", Toast.LENGTH_LONG).show()
                onOpenPdfUri(dest)
            }.onFailure { err ->
                statusBanner = "Failed: ${err.localizedMessage}"
                Toast.makeText(context, err.localizedMessage ?: "Operation failed", Toast.LENGTH_LONG).show()
            }
            isBusy = false
        }
    }

    val pickExportFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val input = dialogInputUri ?: return@rememberLauncherForActivityResult
        if (treeUri == null) return@rememberLauncherForActivityResult
        activeDialog = null
        isBusy = true
        busyMessage = "Exporting pages as PNG..."
        scope.launch {
            PdfTools.exportPagesToImages(context, input, rangeInput, treeUri)
                .onSuccess { count ->
                    statusBanner = "Exported $count PNG image${if (count == 1) "" else "s"}."
                    Toast.makeText(context, "Exported $count images!", Toast.LENGTH_LONG).show()
                }
                .onFailure { err ->
                    statusBanner = "Export failed: ${err.localizedMessage}"
                    Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_LONG).show()
                }
            isBusy = false
        }
    }

    var pendingPickMode by remember { mutableStateOf<ActiveToolDialog?>(null) }

    val pickSinglePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val mode = pendingPickMode ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        dialogInputUri = uri
        rangeInput = ""
        passwordInput = ""
        rotateDegrees = 90
        scope.launch {
            dialogPageCount = PdfTools.getPdfPageCount(context, uri)
            activeDialog = mode
        }
    }

    val launchToolPicker: (ActiveToolDialog) -> Unit = { mode ->
        pendingPickMode = mode
        pickSinglePdfLauncher.launch(arrayOf("application/pdf"))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "PDF Tools",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "100% offline • Files stay on your device",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding())
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                statusBanner?.let { banner ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    banner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { statusBanner = null }) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }

                item {
                    ToolCard(
                        icon = Icons.Outlined.CallMerge,
                        accentColor = Color(0xFF2563EB),
                        title = "Merge PDFs",
                        description = "Combine 2 or more PDF files into a single document.",
                        onClick = { pickMergeLauncher.launch(arrayOf("application/pdf")) }
                    )
                }
                item {
                    ToolCard(
                        icon = Icons.Outlined.CallSplit,
                        accentColor = Color(0xFF0D9488),
                        title = "Split / Extract Pages",
                        description = "Extract specific pages or ranges (e.g. 1-4, 7, 10-12) into a new PDF.",
                        onClick = { launchToolPicker(ActiveToolDialog.SPLIT) }
                    )
                }
                item {
                    ToolCard(
                        icon = Icons.Outlined.RotateRight,
                        accentColor = Color(0xFF7C3AED),
                        title = "Rotate Pages",
                        description = "Fix upside-down or sideways scans by rotating 90°, 180°, or 270°.",
                        onClick = { launchToolPicker(ActiveToolDialog.ROTATE) }
                    )
                }
                item {
                    ToolCard(
                        icon = Icons.Outlined.LockOpen,
                        accentColor = Color(0xFFD97706),
                        title = "Unlock Protected PDF",
                        description = "Remove password encryption when you know the document password.",
                        onClick = { launchToolPicker(ActiveToolDialog.UNLOCK) }
                    )
                }
                item {
                    ToolCard(
                        icon = Icons.Outlined.Image,
                        accentColor = Color(0xFFDC2626),
                        title = "PDF to Images (PNG)",
                        description = "Export pages as crisp high-resolution PNG images to any folder.",
                        onClick = { launchToolPicker(ActiveToolDialog.PDF_TO_IMAGES) }
                    )
                }
                item {
                    ToolCard(
                        icon = Icons.Outlined.Collections,
                        accentColor = Color(0xFF16A34A),
                        title = "Images to PDF",
                        description = "Convert photos or scanned images into a clean A4 PDF document.",
                        onClick = { pickImagesLauncher.launch(arrayOf("image/*")) }
                    )
                }
            }

            if (isBusy) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(enabled = false) {},
                    contentAlignment = Alignment.Center
                ) {
                    Card(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text(busyMessage, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }

    activeDialog?.let { mode ->
        when (mode) {
            ActiveToolDialog.SPLIT -> {
                AlertDialog(
                    onDismissRequest = { activeDialog = null },
                    title = { Text("Extract Pages") },
                    text = {
                        Column {
                            Text(
                                "Total pages: ${if (dialogPageCount > 0) dialogPageCount else "Unknown"}\nEnter pages or ranges (e.g. 1-3, 5, 8-10):",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = rangeInput,
                                onValueChange = { rangeInput = it },
                                placeholder = { Text("All pages if empty") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = { saveSingleResultLauncher.launch("extracted.pdf") }) {
                            Text("Choose Output")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { activeDialog = null }) { Text("Cancel") }
                    }
                )
            }
            ActiveToolDialog.ROTATE -> {
                AlertDialog(
                    onDismissRequest = { activeDialog = null },
                    title = { Text("Rotate Pages") },
                    text = {
                        Column {
                            Text("Rotation angle:", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(90, 180, 270).forEach { deg ->
                                    FilterChip(
                                        selected = rotateDegrees == deg,
                                        onClick = { rotateDegrees = deg },
                                        label = { Text("$deg°") }
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = rangeInput,
                                onValueChange = { rangeInput = it },
                                label = { Text("Pages (empty = all)") },
                                placeholder = { Text("e.g. 1, 3-5") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = { saveSingleResultLauncher.launch("rotated.pdf") }) {
                            Text("Choose Output")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { activeDialog = null }) { Text("Cancel") }
                    }
                )
            }
            ActiveToolDialog.UNLOCK -> {
                AlertDialog(
                    onDismissRequest = { activeDialog = null },
                    title = { Text("Unlock PDF") },
                    text = {
                        Column {
                            Text(
                                "Enter the PDF password to save an unencrypted copy:",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = passwordInput.isNotEmpty(),
                            onClick = { saveSingleResultLauncher.launch("unlocked.pdf") }
                        ) {
                            Text("Choose Output")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { activeDialog = null }) { Text("Cancel") }
                    }
                )
            }
            ActiveToolDialog.PDF_TO_IMAGES -> {
                AlertDialog(
                    onDismissRequest = { activeDialog = null },
                    title = { Text("Export Pages as PNG") },
                    text = {
                        Column {
                            Text(
                                "Total pages: ${if (dialogPageCount > 0) dialogPageCount else "Unknown"}\nLeave empty to export all pages:",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = rangeInput,
                                onValueChange = { rangeInput = it },
                                placeholder = { Text("e.g. 1-5") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = { pickExportFolderLauncher.launch(null) }) {
                            Text("Pick Folder")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { activeDialog = null }) { Text("Cancel") }
                    }
                )
            }
        }
    }
}

@Composable
private fun ToolCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
