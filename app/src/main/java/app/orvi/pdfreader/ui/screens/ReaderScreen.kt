package app.orvi.pdfreader.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.orvi.pdfreader.data.AppSettings
import app.orvi.pdfreader.data.ColorMode
import app.orvi.pdfreader.data.LibraryRepository
import app.orvi.pdfreader.data.OrientationMode
import app.orvi.pdfreader.data.PdfBookmark
import app.orvi.pdfreader.data.PdfDocumentRecord
import app.orvi.pdfreader.data.ReadingMode
import app.orvi.pdfreader.pdf.PdfEngine
import app.orvi.pdfreader.pdf.PdfOpenResult
import app.orvi.pdfreader.ui.components.canvasBackgroundForMode
import app.orvi.pdfreader.ui.components.colorFilterForMode
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderScreen(
    uri: Uri,
    documentRecord: PdfDocumentRecord?,
    settings: AppSettings,
    repository: LibraryRepository,
    orientationMode: OrientationMode,
    keepScreenOn: Boolean,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onOrientationChange: (OrientationMode) -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriString = uri.toString()

    var engine by remember(uriString) { mutableStateOf<PdfEngine?>(null) }
    var loadError by remember(uriString) { mutableStateOf<String?>(null) }
    var isPasswordProtected by remember(uriString) { mutableStateOf(false) }
    var isLoading by remember(uriString) { mutableStateOf(true) }

    var controlsVisible by remember { mutableStateOf(true) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }

    var readingMode by remember(uriString) {
        mutableStateOf(documentRecord?.readingMode ?: settings.defaultReadingMode)
    }
    var colorMode by remember(uriString) {
        mutableStateOf(documentRecord?.colorMode ?: settings.defaultColorMode)
    }

    var currentPage by remember(uriString) {
        mutableIntStateOf(documentRecord?.lastPageIndex ?: 0)
    }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(uriString) {
        isLoading = true
        loadError = null
        isPasswordProtected = false
        when (val result = PdfEngine.open(context, uri)) {
            is PdfOpenResult.Success -> {
                val doc = result.document
                engine = doc
                val recorded = repository.recordOpened(uri, doc.pageCount)
                currentPage = recorded.lastPageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
                scope.launch {
                    doc.saveThumbnailIfMissing(repository.thumbnailFileFor(uriString))
                }
            }
            is PdfOpenResult.PasswordProtected -> {
                isPasswordProtected = true
            }
            is PdfOpenResult.Error -> {
                loadError = result.message
            }
        }
        isLoading = false
    }

    DisposableEffect(engine) {
        val current = engine
        onDispose {
            current?.let {
                repository.updateProgress(uriString, currentPage, it.pageCount)
                it.close()
            }
        }
    }

    val canvasBg = canvasBackgroundForMode(colorMode)
    val pageColorFilter = remember(colorMode) { colorFilterForMode(colorMode) }
    val bookmarks: List<PdfBookmark> = documentRecord?.bookmarks ?: emptyList()
    val isCurrentBookmarked = bookmarks.any { it.pageIndex == currentPage }
    val title = documentRecord?.displayName
        ?.removeSuffix(".pdf")
        ?.removeSuffix(".PDF")
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: "Document"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
    ) {
        when {
            isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Opening PDF...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (colorMode == ColorMode.NIGHT) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            isPasswordProtected -> {
                ReaderErrorState(
                    icon = Icons.Outlined.Lock,
                    title = "Password-Protected PDF",
                    message = "Android's built-in PDF renderer cannot decrypt password-protected files yet. Please unlock the PDF first and try again.",
                    onBack = onBack
                )
            }

            loadError != null -> {
                ReaderErrorState(
                    icon = Icons.Outlined.ErrorOutline,
                    title = "Unable to Open PDF",
                    message = loadError ?: "Unknown error.",
                    onBack = onBack
                )
            }

            engine != null -> {
                val doc = engine!!
                if (doc.pageCount == 0) {
                    ReaderErrorState(
                        icon = Icons.Outlined.ErrorOutline,
                        title = "Empty PDF",
                        message = "This PDF document contains no pages.",
                        onBack = onBack
                    )
                } else {
                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage)
                    val pagerState = rememberPagerState(
                        initialPage = currentPage.coerceIn(0, doc.pageCount - 1),
                        pageCount = { doc.pageCount }
                    )

                    // Sync current page when switching modes
                    LaunchedEffect(readingMode) {
                        zoomScale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        if (readingMode == ReadingMode.VERTICAL) {
                            listState.scrollToItem(currentPage.coerceIn(0, doc.pageCount - 1))
                        } else {
                            pagerState.scrollToPage(currentPage.coerceIn(0, doc.pageCount - 1))
                        }
                    }

                    // Track visible page in vertical mode
                    if (readingMode == ReadingMode.VERTICAL) {
                        val visibleIdx by remember {
                            derivedStateOf { listState.firstVisibleItemIndex }
                        }
                        LaunchedEffect(visibleIdx) {
                            if (visibleIdx != currentPage && visibleIdx in 0 until doc.pageCount) {
                                currentPage = visibleIdx
                                repository.updateProgress(uriString, currentPage, doc.pageCount)
                            }
                        }
                    } else {
                        LaunchedEffect(pagerState.currentPage) {
                            if (pagerState.currentPage != currentPage) {
                                currentPage = pagerState.currentPage
                                repository.updateProgress(uriString, currentPage, doc.pageCount)
                                zoomScale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    }

                    val goToPage: (Int) -> Unit = { target ->
                        val clamped = target.coerceIn(0, doc.pageCount - 1)
                        currentPage = clamped
                        repository.updateProgress(uriString, clamped, doc.pageCount)
                        zoomScale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        scope.launch {
                            if (readingMode == ReadingMode.VERTICAL) {
                                listState.scrollToItem(clamped)
                            } else {
                                pagerState.animateScrollToPage(clamped)
                            }
                        }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(readingMode) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        if (zoomScale > 1.05f) {
                                            zoomScale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            zoomScale = 2.25f
                                        }
                                    },
                                    onTap = { tapOffset ->
                                        if (readingMode == ReadingMode.HORIZONTAL && zoomScale <= 1.05f) {
                                            val width = size.width.toFloat()
                                            when {
                                                tapOffset.x < width * 0.22f && currentPage > 0 -> {
                                                    goToPage(currentPage - 1)
                                                }
                                                tapOffset.x > width * 0.78f && currentPage < doc.pageCount - 1 -> {
                                                    goToPage(currentPage + 1)
                                                }
                                                else -> controlsVisible = !controlsVisible
                                            }
                                        } else {
                                            controlsVisible = !controlsVisible
                                        }
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    do {
                                        val event = awaitPointerEvent()
                                        val pointerCount = event.changes.count { it.pressed }
                                        if (pointerCount >= 2 || zoomScale > 1.01f) {
                                            val zoomChange = event.calculateZoom()
                                            val panChange = event.calculatePan()
                                            if (zoomChange != 1f || (zoomScale > 1.01f && pointerCount == 1)) {
                                                val newScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                                                zoomScale = newScale
                                                if (newScale > 1.01f) {
                                                    val maxX = (size.width * (newScale - 1f)) / 2f
                                                    val maxY = (size.height * (newScale - 1f)) / 2f
                                                    offsetX = (offsetX + panChange.x).coerceIn(-maxX, maxX)
                                                    offsetY = (offsetY + panChange.y).coerceIn(-maxY, maxY)
                                                } else {
                                                    offsetX = 0f
                                                    offsetY = 0f
                                                }
                                                event.changes.forEach {
                                                    if (it.positionChanged()) it.consume()
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            }
                    ) {
                        val density = LocalDensity.current
                        val viewportWidthPx = with(density) { maxWidth.toPx().roundToInt().coerceAtLeast(360) }
                        val renderWidthPx = (viewportWidthPx * if (zoomScale > 1.8f) 1.75f else 1.25f)
                            .roundToInt()
                            .coerceIn(480, 2400)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                        ) {
                            if (readingMode == ReadingMode.VERTICAL) {
                                LazyColumn(
                                    state = listState,
                                    userScrollEnabled = zoomScale <= 1.05f,
                                    contentPadding = PaddingValues(vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        count = doc.pageCount,
                                        key = { it }
                                    ) { pageIndex ->
                                        PdfPageView(
                                            engine = doc,
                                            pageIndex = pageIndex,
                                            targetWidthPx = renderWidthPx,
                                            colorFilter = pageColorFilter,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp)
                                        )
                                    }
                                }
                            } else {
                                HorizontalPager(
                                    state = pagerState,
                                    userScrollEnabled = zoomScale <= 1.05f,
                                    modifier = Modifier.fillMaxSize()
                                ) { pageIndex ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PdfPageView(
                                            engine = doc,
                                            pageIndex = pageIndex,
                                            targetWidthPx = renderWidthPx,
                                            colorFilter = pageColorFilter,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        // Subtle floating page pill when controls are hidden
                        if (!controlsVisible && settings.showPageNumberPill) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.62f),
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .navigationBarsPadding()
                                    .padding(16.dp)
                                    .clickable { showJumpDialog = true }
                            ) {
                                Text(
                                    text = "${currentPage + 1} / ${doc.pageCount}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Top overlay bar
                        AnimatedVisibility(
                            visible = controlsVisible,
                            enter = fadeIn() + slideInVertically { -it },
                            exit = fadeOut() + slideOutVertically { -it },
                            modifier = Modifier.align(Alignment.TopCenter)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                shadowElevation = 4.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = onBack) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${colorMode.label} • ${readingMode.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(onClick = {
                                        repository.toggleBookmark(uriString, currentPage)
                                    }) {
                                        Icon(
                                            imageVector = if (isCurrentBookmarked) {
                                                Icons.Outlined.Bookmark
                                            } else {
                                                Icons.Outlined.BookmarkBorder
                                            },
                                            contentDescription = "Toggle bookmark",
                                            tint = if (isCurrentBookmarked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                    IconButton(onClick = { showBookmarksSheet = true }) {
                                        Icon(Icons.Outlined.Bookmarks, contentDescription = "Bookmarks")
                                    }
                                    IconButton(onClick = { showOptionsSheet = true }) {
                                        Icon(Icons.Outlined.Tune, contentDescription = "Reader options")
                                    }
                                }
                            }
                        }

                        // Bottom overlay bar
                        AnimatedVisibility(
                            visible = controlsVisible,
                            enter = fadeIn() + slideInVertically { it },
                            exit = fadeOut() + slideOutVertically { it },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                shadowElevation = 6.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { goToPage(currentPage - 1) },
                                        enabled = currentPage > 0
                                    ) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
                                    }

                                    if (doc.pageCount > 1) {
                                        Slider(
                                            value = currentPage.toFloat(),
                                            onValueChange = { goToPage(it.roundToInt()) },
                                            valueRange = 0f..(doc.pageCount - 1).toFloat(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }

                                    IconButton(
                                        onClick = { goToPage(currentPage + 1) },
                                        enabled = currentPage < doc.pageCount - 1
                                    ) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page")
                                    }

                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .clickable { showJumpDialog = true }
                                            .padding(end = 4.dp)
                                    ) {
                                        Text(
                                            text = "${currentPage + 1}/${doc.pageCount}",
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (showJumpDialog) {
                            JumpToPageDialog(
                                currentPage = currentPage,
                                pageCount = doc.pageCount,
                                onDismiss = { showJumpDialog = false },
                                onJump = { page ->
                                    showJumpDialog = false
                                    goToPage(page)
                                }
                            )
                        }

                        if (showBookmarksSheet) {
                            ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 24.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Bookmarks (${bookmarks.size})",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        TextButton(onClick = {
                                            repository.toggleBookmark(uriString, currentPage)
                                        }) {
                                            Text(if (isCurrentBookmarked) "Remove Page ${currentPage + 1}" else "Add Page ${currentPage + 1}")
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    if (bookmarks.isEmpty()) {
                                        Text(
                                            text = "No bookmarks yet. Tap the bookmark icon while reading to save a page.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 20.dp)
                                        )
                                    } else {
                                        bookmarks.forEach { bm ->
                                            ListItem(
                                                headlineContent = { Text(bm.label.ifBlank { "Page ${bm.pageIndex + 1}" }) },
                                                supportingContent = { Text("Page ${bm.pageIndex + 1} of ${doc.pageCount}") },
                                                leadingContent = {
                                                    Icon(Icons.Outlined.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                },
                                                trailingContent = {
                                                    IconButton(onClick = {
                                                        repository.removeBookmark(uriString, bm.pageIndex)
                                                    }) {
                                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete bookmark")
                                                    }
                                                },
                                                modifier = Modifier.clickable {
                                                    showBookmarksSheet = false
                                                    goToPage(bm.pageIndex)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (showOptionsSheet) {
                            ModalBottomSheet(onDismissRequest = { showOptionsSheet = false }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 28.dp)
                                ) {
                                    Text(
                                        text = "Display & Reading Options",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                    Spacer(Modifier.height(14.dp))

                                    Text("Layout", style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReadingMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = readingMode == mode,
                                                onClick = {
                                                    readingMode = mode
                                                    repository.updateDocumentReadingMode(uriString, mode)
                                                },
                                                label = { Text(mode.label) }
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Text("Color Filter", style = MaterialTheme.typography.labelLarge)
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ColorMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = colorMode == mode,
                                                onClick = {
                                                    colorMode = mode
                                                    repository.updateDocumentColorMode(uriString, mode)
                                                },
                                                label = { Text(mode.label) }
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))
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
                                    ListItem(
                                        headlineContent = { Text("Keep Screen On") },
                                        trailingContent = {
                                            Switch(
                                                checked = keepScreenOn,
                                                onCheckedChange = onKeepScreenOnChange
                                            )
                                        },
                                        modifier = Modifier.clickable { onKeepScreenOnChange(!keepScreenOn) }
                                    )
                                    ListItem(
                                        leadingContent = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        headlineContent = { Text("Share PDF") },
                                        modifier = Modifier.clickable {
                                            showOptionsSheet = false
                                            onShare()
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
}

@Composable
private fun PdfPageView(
    engine: PdfEngine,
    pageIndex: Int,
    targetWidthPx: Int,
    colorFilter: ColorFilter?,
    modifier: Modifier = Modifier
) {
    var aspectRatio by remember(engine, pageIndex) { mutableFloatStateOf(0.707f) }
    var bitmap by remember(engine, pageIndex, targetWidthPx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(engine, pageIndex, targetWidthPx) {
        val pageSize = engine.getPageSize(pageIndex)
        aspectRatio = pageSize.aspectRatio.coerceIn(0.35f, 3.0f)
        bitmap = engine.renderPage(pageIndex, targetWidthPx)
    }

    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .shadow(2.dp, RoundedCornerShape(2.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        val rendered = bitmap
        if (rendered != null && !rendered.isRecycled) {
            Image(
                bitmap = rendered.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                colorFilter = colorFilter,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun JumpToPageDialog(
    currentPage: Int,
    pageCount: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit
) {
    var text by remember { mutableStateOf("${currentPage + 1}") }
    val parsed = text.toIntOrNull()
    val isValid = parsed != null && parsed in 1..pageCount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to page") },
        text = {
            Column {
                Text(
                    text = "Enter a page number (1–$pageCount)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { input -> text = input.filter { it.isDigit() } },
                    singleLine = true,
                    isError = text.isNotEmpty() && !isValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = { onJump((parsed ?: 1) - 1) }
            ) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ReaderErrorState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(56.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBack) {
            Text("Back to Library")
        }
    }
}
