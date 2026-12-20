package app.orvi.pdfreader.ui.screens

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orvi.pdfreader.data.AnnotationStroke
import app.orvi.pdfreader.data.AppSettings
import app.orvi.pdfreader.data.ColorMode
import app.orvi.pdfreader.data.LibraryRepository
import app.orvi.pdfreader.data.OrientationMode
import app.orvi.pdfreader.data.PdfBookmark
import app.orvi.pdfreader.data.PdfDocumentRecord
import app.orvi.pdfreader.data.ReadingMode
import app.orvi.pdfreader.data.ReflowFontFamily
import app.orvi.pdfreader.data.StickyNote
import app.orvi.pdfreader.pdf.PdfContentHelper
import app.orvi.pdfreader.pdf.PdfEngine
import app.orvi.pdfreader.pdf.PdfOpenResult
import app.orvi.pdfreader.pdf.PdfPrintHelper
import app.orvi.pdfreader.pdf.PdfTools
import app.orvi.pdfreader.pdf.SearchMatch
import app.orvi.pdfreader.pdf.TocEntry
import app.orvi.pdfreader.pdf.TtsReaderController
import app.orvi.pdfreader.ui.components.ActiveAnnotationTool
import app.orvi.pdfreader.ui.components.AnnotationOverlay
import app.orvi.pdfreader.ui.components.BookmarkLabelDialog
import app.orvi.pdfreader.ui.components.NavigationSheet
import app.orvi.pdfreader.ui.components.PasswordUnlockDialog
import app.orvi.pdfreader.ui.components.PremiumSlider
import app.orvi.pdfreader.ui.components.ReaderOptionsSheet
import app.orvi.pdfreader.ui.components.SearchSheet
import app.orvi.pdfreader.ui.components.StickyNoteDialog
import app.orvi.pdfreader.ui.components.ThumbnailGridSheet
import app.orvi.pdfreader.ui.components.TtsControlBar
import app.orvi.pdfreader.ui.components.AnnotationToolbar
import app.orvi.pdfreader.ui.components.canvasBackgroundForMode
import app.orvi.pdfreader.ui.components.colorFilterForMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.roundToInt

private data class PendingNoteDraft(
    val pageIndex: Int,
    val x: Float,
    val y: Float,
    val existing: StickyNote? = null
)

@Composable
fun ReaderScreen(
    uri: Uri,
    documentRecord: PdfDocumentRecord?,
    settings: AppSettings,
    repository: LibraryRepository,
    orientationMode: OrientationMode,
    keepScreenOn: Boolean,
    volumeTurnSignal: Int,
    onKeepScreenOnChange: (Boolean) -> Unit,
    onOrientationChange: (OrientationMode) -> Unit,
    onShare: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val uriString = uri.toString()

    var engine by remember(uriString) { mutableStateOf<PdfEngine?>(null) }
    var contentHelper by remember(uriString) { mutableStateOf<PdfContentHelper?>(null) }
    var tocEntries by remember(uriString) { mutableStateOf<List<TocEntry>>(emptyList()) }
    var loadError by remember(uriString) { mutableStateOf<String?>(null) }
    var needsPassword by remember(uriString) { mutableStateOf(false) }
    var passwordError by remember(uriString) { mutableStateOf<String?>(null) }
    var isUnlocking by remember(uriString) { mutableStateOf(false) }
    var isLoading by remember(uriString) { mutableStateOf(true) }

    var controlsVisible by remember { mutableStateOf(true) }
    var showNavSheet by remember { mutableStateOf(false) }
    var showOptionsSheet by remember { mutableStateOf(false) }
    var showGridSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var showAnnotationBar by remember { mutableStateOf(false) }
    var showTtsBar by remember { mutableStateOf(false) }
    var ttsAutoAdvanceTick by remember { mutableIntStateOf(0) }

    var activeTool by remember { mutableStateOf(ActiveAnnotationTool.NONE) }
    var activeColorArgb by remember { mutableStateOf(0xFFE11D48L) }
    var pendingNote by remember { mutableStateOf<PendingNoteDraft?>(null) }

    var searchQuery by remember(uriString) { mutableStateOf("") }
    var isSearching by remember(uriString) { mutableStateOf(false) }
    var searchProgress by remember(uriString) { mutableFloatStateOf(0f) }
    var searchResults by remember(uriString) { mutableStateOf<List<SearchMatch>>(emptyList()) }
    var hasSearched by remember(uriString) { mutableStateOf(false) }

    var readingMode by remember(uriString) {
        mutableStateOf(documentRecord?.readingMode ?: settings.defaultReadingMode)
    }
    var colorMode by remember(uriString) {
        mutableStateOf(documentRecord?.colorMode ?: settings.defaultColorMode)
    }
    var marginCrop by remember(uriString) {
        mutableStateOf(documentRecord?.marginCrop ?: settings.defaultMarginCrop)
    }
    var brightness by remember { mutableFloatStateOf(-1f) }
    var autoScrollEnabled by remember { mutableStateOf(false) }
    var autoScrollSpeed by remember { mutableFloatStateOf(settings.autoScrollSpeed) }

    var currentPage by remember(uriString) {
        mutableIntStateOf(documentRecord?.lastPageIndex ?: 0)
    }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    // Apply in-app screen brightness when slider is active and restore on exit
    DisposableEffect(brightness) {
        val window = (context as? Activity)?.window
        val attrs = window?.attributes
        if (attrs != null) {
            attrs.screenBrightness = brightness
            window.attributes = attrs
        }
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose {
            val window = (context as? Activity)?.window
            val attrs = window?.attributes
            if (attrs != null) {
                attrs.screenBrightness = -1f
                window.attributes = attrs
            }
        }
    }

    // Track reading time in 5-second ticks while open
    LaunchedEffect(uriString, engine) {
        if (engine != null) {
            while (true) {
                delay(5000L)
                repository.addReadingSeconds(uriString, 5L)
            }
        }
    }

    // TTS controller
    val ttsController = remember(uriString) {
        TtsReaderController(
            context = context,
            initialSpeed = settings.ttsSpeed,
            onPageFinished = {
                scope.launch(Dispatchers.Main) {
                    val doc = engine ?: return@launch
                    if (showTtsBar && currentPage < doc.pageCount - 1) {
                        ttsAutoAdvanceTick++
                    }
                }
            }
        )
    }
    val ttsSpeaking by ttsController.isSpeaking.collectAsState()
    val ttsSpeed by ttsController.speed.collectAsState()
    val ttsStatus by ttsController.statusText.collectAsState()

    LaunchedEffect(ttsAutoAdvanceTick) {
        if (ttsAutoAdvanceTick > 0 && showTtsBar) {
            val doc = engine ?: return@LaunchedEffect
            if (currentPage < doc.pageCount - 1) {
                val next = currentPage + 1
                currentPage = next
                repository.updateProgress(uriString, next, doc.pageCount)
                val nextText = contentHelper?.getPageText(next).orEmpty()
                if (nextText.isNotBlank()) {
                    ttsController.speakText(nextText)
                }
            }
        }
    }

    DisposableEffect(ttsController) {
        onDispose { ttsController.release() }
    }

    val openPdfContent: (PdfEngine, String?) -> Unit = { doc, pwd ->
        engine = doc
        val recorded = repository.recordOpened(uri, doc.pageCount)
        currentPage = recorded.lastPageIndex.coerceIn(0, (doc.pageCount - 1).coerceAtLeast(0))
        scope.launch {
            doc.saveThumbnailIfMissing(repository.thumbnailFileFor(uriString))
        }
        scope.launch {
            val helper = PdfContentHelper.open(context, uri, doc.backingFile, pwd)
            contentHelper = helper
            if (helper != null) {
                tocEntries = helper.extractTableOfContents()
            }
        }
    }

    LaunchedEffect(uriString) {
        isLoading = true
        loadError = null
        needsPassword = false
        passwordError = null
        when (val result = PdfEngine.open(context, uri)) {
            is PdfOpenResult.Success -> openPdfContent(result.document, null)
            is PdfOpenResult.PasswordProtected -> needsPassword = true
            is PdfOpenResult.Error -> loadError = result.message
        }
        isLoading = false
    }

    DisposableEffect(engine, contentHelper) {
        val curEngine = engine
        val curHelper = contentHelper
        onDispose {
            curEngine?.let {
                repository.updateProgress(uriString, currentPage, it.pageCount)
                it.close()
            }
            curHelper?.close()
        }
    }

    // Export annotated PDF launcher
    val exportAnnotatedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri: Uri? ->
        val doc = engine ?: return@rememberLauncherForActivityResult
        if (destUri != null) {
            scope.launch {
                val rec = repository.getDocument(uriString)
                Toast.makeText(context, "Exporting annotated PDF...", Toast.LENGTH_SHORT).show()
                PdfTools.exportAnnotatedPdf(
                    context = context,
                    engine = doc,
                    strokes = rec?.strokes.orEmpty(),
                    notes = rec?.stickyNotes.orEmpty(),
                    outputUri = destUri
                ).onSuccess { pages ->
                    Toast.makeText(context, "Saved annotated PDF ($pages pages)!", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val canvasBg = canvasBackgroundForMode(colorMode)
    val pageColorFilter = remember(colorMode) { colorFilterForMode(colorMode) }
    val bookmarks: List<PdfBookmark> = documentRecord?.bookmarks ?: emptyList()
    val allStrokes: List<AnnotationStroke> = documentRecord?.strokes ?: emptyList()
    val allNotes: List<StickyNote> = documentRecord?.stickyNotes ?: emptyList()
    val isCurrentBookmarked = bookmarks.any { it.pageIndex == currentPage }
    val isFavorite = documentRecord?.isFavorite == true
    val title = documentRecord?.displayName
        ?.removeSuffix(".pdf")
        ?.removeSuffix(".PDF")
        ?: uri.lastPathSegment?.substringAfterLast('/')
        ?: "Document"

    val startExportAnnotated: () -> Unit = {
        val suggested = "${title}_annotated.pdf".replace(Regex("[^a-zA-Z0-9._-]"), "_")
        exportAnnotatedLauncher.launch(suggested)
    }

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

            needsPassword -> {
                PasswordUnlockDialog(
                    errorMessage = passwordError,
                    isUnlocking = isUnlocking,
                    onUnlock = { password ->
                        isUnlocking = true
                        passwordError = null
                        scope.launch {
                            runCatching {
                                val unlocked = PdfContentHelper.unlockToTempFile(
                                    context, uri, password, repository.unlockedTempDir()
                                )
                                PdfEngine.openFile(unlocked, uri)
                            }.onSuccess { result ->
                                isUnlocking = false
                                when (result) {
                                    is PdfOpenResult.Success -> {
                                        needsPassword = false
                                        openPdfContent(result.document, null)
                                    }
                                    is PdfOpenResult.Error -> passwordError = result.message
                                    else -> passwordError = "Could not open unlocked file."
                                }
                            }.onFailure {
                                isUnlocking = false
                                passwordError = "Incorrect password or unreadable PDF."
                            }
                        }
                    },
                    onCancel = onBack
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
                    val dualSpread = settings.dualPageInLandscape && isLandscape && readingMode == ReadingMode.HORIZONTAL
                    val pagerItemCount = if (dualSpread) ceil(doc.pageCount / 2.0).toInt() else doc.pageCount
                    val initialPagerItem = if (dualSpread) (currentPage / 2) else currentPage

                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage.coerceIn(0, doc.pageCount - 1))
                    val pagerState = rememberPagerState(
                        initialPage = initialPagerItem.coerceIn(0, (pagerItemCount - 1).coerceAtLeast(0)),
                        pageCount = { pagerItemCount }
                    )

                    val goToPage: (Int) -> Unit = { target ->
                        val clamped = target.coerceIn(0, doc.pageCount - 1)
                        currentPage = clamped
                        repository.updateProgress(uriString, clamped, doc.pageCount)
                        zoomScale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        scope.launch {
                            when (readingMode) {
                                ReadingMode.VERTICAL -> listState.scrollToItem(clamped)
                                ReadingMode.HORIZONTAL -> {
                                    val pagerTarget = if (dualSpread) clamped / 2 else clamped
                                    pagerState.animateScrollToPage(pagerTarget.coerceIn(0, (pagerItemCount - 1).coerceAtLeast(0)))
                                }
                                ReadingMode.REFLOW -> Unit
                            }
                        }
                    }

                    // React to hardware volume key turn signals
                    LaunchedEffect(volumeTurnSignal) {
                        if (volumeTurnSignal != 0) {
                            val delta = if (volumeTurnSignal > 0) 1 else -1
                            goToPage(currentPage + delta)
                        }
                    }

                    // Auto-scroll loop for Vertical mode
                    LaunchedEffect(autoScrollEnabled, autoScrollSpeed, readingMode, showAnnotationBar) {
                        if (autoScrollEnabled && readingMode == ReadingMode.VERTICAL && !showAnnotationBar) {
                            while (true) {
                                val stepPx = 1.6f * autoScrollSpeed
                                listState.scrollBy(stepPx)
                                delay(16L)
                            }
                        }
                    }

                    LaunchedEffect(readingMode, dualSpread) {
                        zoomScale = 1f
                        offsetX = 0f
                        offsetY = 0f
                        if (readingMode == ReadingMode.VERTICAL) {
                            listState.scrollToItem(currentPage.coerceIn(0, doc.pageCount - 1))
                        } else if (readingMode == ReadingMode.HORIZONTAL) {
                            val pagerTarget = if (dualSpread) currentPage / 2 else currentPage
                            pagerState.scrollToPage(pagerTarget.coerceIn(0, (pagerItemCount - 1).coerceAtLeast(0)))
                        }
                    }

                    if (readingMode == ReadingMode.VERTICAL) {
                        val visibleIdx by remember { derivedStateOf { listState.firstVisibleItemIndex } }
                        LaunchedEffect(visibleIdx) {
                            if (visibleIdx != currentPage && visibleIdx in 0 until doc.pageCount) {
                                currentPage = visibleIdx
                                repository.updateProgress(uriString, currentPage, doc.pageCount)
                            }
                        }
                    } else if (readingMode == ReadingMode.HORIZONTAL) {
                        LaunchedEffect(pagerState.currentPage, dualSpread) {
                            val mappedPage = if (dualSpread) pagerState.currentPage * 2 else pagerState.currentPage
                            if (mappedPage != currentPage && mappedPage in 0 until doc.pageCount) {
                                currentPage = mappedPage
                                repository.updateProgress(uriString, currentPage, doc.pageCount)
                                zoomScale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    }

                    val isAnnotating = showAnnotationBar && activeTool != ActiveAnnotationTool.NONE

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (!isAnnotating && readingMode != ReadingMode.REFLOW) {
                                    Modifier
                                        .pointerInput(readingMode, dualSpread) {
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
                                                        val step = if (dualSpread) 2 else 1
                                                        when {
                                                            tapOffset.x < width * 0.22f && currentPage > 0 -> {
                                                                goToPage(currentPage - step)
                                                            }
                                                            tapOffset.x > width * 0.78f && currentPage < doc.pageCount - 1 -> {
                                                                goToPage(currentPage + step)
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
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        val density = LocalDensity.current
                        val viewportWidthPx = with(density) { maxWidth.toPx().roundToInt().coerceAtLeast(360) }
                        val renderWidthPx = (viewportWidthPx * if (dualSpread) 0.65f else if (zoomScale > 1.8f) 1.75f else 1.25f)
                            .roundToInt()
                            .coerceIn(480, 2400)

                        when (readingMode) {
                            ReadingMode.REFLOW -> {
                                ReflowPageView(
                                    contentHelper = contentHelper,
                                    pageIndex = currentPage,
                                    pageCount = doc.pageCount,
                                    colorMode = colorMode,
                                    fontSizeSp = settings.reflowFontSizeSp,
                                    fontFamily = settings.reflowFontFamily,
                                    onTapCenter = { controlsVisible = !controlsVisible },
                                    onPrevPage = { if (currentPage > 0) goToPage(currentPage - 1) },
                                    onNextPage = { if (currentPage < doc.pageCount - 1) goToPage(currentPage + 1) }
                                )
                            }

                            ReadingMode.VERTICAL -> {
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
                                    LazyColumn(
                                        state = listState,
                                        userScrollEnabled = zoomScale <= 1.05f && !isAnnotating,
                                        contentPadding = PaddingValues(vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(count = doc.pageCount, key = { it }) { pageIndex ->
                                            PdfPageWithAnnotations(
                                                engine = doc,
                                                pageIndex = pageIndex,
                                                targetWidthPx = renderWidthPx,
                                                marginCrop = marginCrop,
                                                colorFilter = pageColorFilter,
                                                strokes = allStrokes.filter { it.pageIndex == pageIndex },
                                                notes = allNotes.filter { it.pageIndex == pageIndex },
                                                activeTool = if (showAnnotationBar) activeTool else ActiveAnnotationTool.NONE,
                                                activeColorArgb = activeColorArgb,
                                                onAddStroke = { repository.addStroke(uriString, it) },
                                                onRequestAddNote = { p, x, y ->
                                                    pendingNote = PendingNoteDraft(p, x, y, null)
                                                },
                                                onTapNote = { note ->
                                                    pendingNote = PendingNoteDraft(note.pageIndex, note.x, note.y, note)
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            ReadingMode.HORIZONTAL -> {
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
                                    HorizontalPager(
                                        state = pagerState,
                                        userScrollEnabled = zoomScale <= 1.05f && !isAnnotating,
                                        modifier = Modifier.fillMaxSize()
                                    ) { pagerIdx ->
                                        if (dualSpread) {
                                            val leftIdx = pagerIdx * 2
                                            val rightIdx = leftIdx + 1
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PdfPageWithAnnotations(
                                                    engine = doc,
                                                    pageIndex = leftIdx,
                                                    targetWidthPx = renderWidthPx,
                                                    marginCrop = marginCrop,
                                                    colorFilter = pageColorFilter,
                                                    strokes = allStrokes.filter { it.pageIndex == leftIdx },
                                                    notes = allNotes.filter { it.pageIndex == leftIdx },
                                                    activeTool = if (showAnnotationBar) activeTool else ActiveAnnotationTool.NONE,
                                                    activeColorArgb = activeColorArgb,
                                                    onAddStroke = { repository.addStroke(uriString, it) },
                                                    onRequestAddNote = { p, x, y -> pendingNote = PendingNoteDraft(p, x, y, null) },
                                                    onTapNote = { note -> pendingNote = PendingNoteDraft(note.pageIndex, note.x, note.y, note) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (rightIdx < doc.pageCount) {
                                                    PdfPageWithAnnotations(
                                                        engine = doc,
                                                        pageIndex = rightIdx,
                                                        targetWidthPx = renderWidthPx,
                                                        marginCrop = marginCrop,
                                                        colorFilter = pageColorFilter,
                                                        strokes = allStrokes.filter { it.pageIndex == rightIdx },
                                                        notes = allNotes.filter { it.pageIndex == rightIdx },
                                                        activeTool = if (showAnnotationBar) activeTool else ActiveAnnotationTool.NONE,
                                                        activeColorArgb = activeColorArgb,
                                                        onAddStroke = { repository.addStroke(uriString, it) },
                                                        onRequestAddNote = { p, x, y -> pendingNote = PendingNoteDraft(p, x, y, null) },
                                                        onTapNote = { note -> pendingNote = PendingNoteDraft(note.pageIndex, note.x, note.y, note) },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                } else {
                                                    Spacer(Modifier.weight(1f))
                                                }
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 6.dp, vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                PdfPageWithAnnotations(
                                                    engine = doc,
                                                    pageIndex = pagerIdx,
                                                    targetWidthPx = renderWidthPx,
                                                    marginCrop = marginCrop,
                                                    colorFilter = pageColorFilter,
                                                    strokes = allStrokes.filter { it.pageIndex == pagerIdx },
                                                    notes = allNotes.filter { it.pageIndex == pagerIdx },
                                                    activeTool = if (showAnnotationBar) activeTool else ActiveAnnotationTool.NONE,
                                                    activeColorArgb = activeColorArgb,
                                                    onAddStroke = { repository.addStroke(uriString, it) },
                                                    onRequestAddNote = { p, x, y -> pendingNote = PendingNoteDraft(p, x, y, null) },
                                                    onTapNote = { note -> pendingNote = PendingNoteDraft(note.pageIndex, note.x, note.y, note) },
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Floating page pill when controls hidden
                        if (!controlsVisible && settings.showPageNumberPill && !showTtsBar && !showAnnotationBar) {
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
                                        .padding(horizontal = 2.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = onBack) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${colorMode.label} • ${readingMode.label}" + if (marginCrop) " • Crop" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(onClick = { showSearchSheet = true }) {
                                        Icon(Icons.Outlined.Search, contentDescription = "Search")
                                    }
                                    IconButton(onClick = {
                                        showAnnotationBar = !showAnnotationBar
                                        if (showAnnotationBar && activeTool == ActiveAnnotationTool.NONE) {
                                            activeTool = ActiveAnnotationTool.PEN
                                        }
                                        if (!showAnnotationBar) {
                                            activeTool = ActiveAnnotationTool.NONE
                                        }
                                    }) {
                                        Icon(
                                            Icons.Outlined.Draw,
                                            contentDescription = "Annotate",
                                            tint = if (showAnnotationBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(onClick = { showBookmarkDialog = true }) {
                                        Icon(
                                            if (isCurrentBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                            contentDescription = "Bookmark",
                                            tint = if (isCurrentBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(onClick = { repository.toggleFavorite(uriString) }) {
                                        Icon(
                                            if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
                                            contentDescription = "Favorite",
                                            tint = if (isFavorite) Color(0xFFEAB308) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(onClick = { showOptionsSheet = true }) {
                                        Icon(Icons.Outlined.Tune, contentDescription = "Display options")
                                    }
                                }
                            }
                        }

                        // Annotation Toolbar
                        AnimatedVisibility(
                            visible = showAnnotationBar,
                            enter = fadeIn() + slideInVertically { it },
                            exit = fadeOut() + slideOutVertically { it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = if (controlsVisible) 104.dp else 12.dp)
                        ) {
                            AnnotationToolbar(
                                activeTool = activeTool,
                                activeColorArgb = activeColorArgb,
                                onSelectTool = { activeTool = it },
                                onSelectColor = { activeColorArgb = it },
                                onUndo = { repository.removeLastStrokeOnPage(uriString, currentPage) },
                                onClearPage = { repository.clearStrokesOnPage(uriString, currentPage) },
                                onExportAnnotated = startExportAnnotated,
                                onClose = {
                                    showAnnotationBar = false
                                    activeTool = ActiveAnnotationTool.NONE
                                }
                            )
                        }

                        // TTS Floating Control Bar
                        AnimatedVisibility(
                            visible = showTtsBar && !showAnnotationBar,
                            enter = fadeIn() + slideInVertically { it },
                            exit = fadeOut() + slideOutVertically { it },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = if (controlsVisible) 104.dp else 12.dp)
                        ) {
                            TtsControlBar(
                                isSpeaking = ttsSpeaking,
                                speed = ttsSpeed,
                                statusText = ttsStatus,
                                currentPage = currentPage,
                                pageCount = doc.pageCount,
                                onPrevPage = {
                                    if (currentPage > 0) {
                                        val prev = currentPage - 1
                                        goToPage(prev)
                                        scope.launch {
                                            val text = contentHelper?.getPageText(prev).orEmpty()
                                            ttsController.speakText(text)
                                        }
                                    }
                                },
                                onPlayPause = {
                                    if (ttsSpeaking) {
                                        ttsController.stop()
                                    } else {
                                        scope.launch {
                                            val text = contentHelper?.getPageText(currentPage).orEmpty()
                                            ttsController.speakText(text)
                                        }
                                    }
                                },
                                onNextPage = {
                                    if (currentPage < doc.pageCount - 1) {
                                        val next = currentPage + 1
                                        goToPage(next)
                                        scope.launch {
                                            val text = contentHelper?.getPageText(next).orEmpty()
                                            ttsController.speakText(text)
                                        }
                                    }
                                },
                                onCycleSpeed = {
                                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                                    val next = speeds.firstOrNull { it > ttsSpeed + 0.05f } ?: speeds.first()
                                    ttsController.setSpeed(next)
                                    repository.updateSettings { it.copy(ttsSpeed = next) }
                                },
                                onClose = {
                                    ttsController.stop()
                                    showTtsBar = false
                                }
                            )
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
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { goToPage(currentPage - 1) },
                                            enabled = currentPage > 0
                                        ) {
                                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
                                        }

                                        if (doc.pageCount > 1) {
                                            PremiumSlider(
                                                value = currentPage.toFloat(),
                                                onValueChange = { goToPage(it.roundToInt()) },
                                                valueRange = 0f..(doc.pageCount - 1).toFloat(),
                                                valueLabel = { "Page ${it.roundToInt() + 1}" },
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
                                                .padding(end = 6.dp)
                                        ) {
                                            Text(
                                                text = "${currentPage + 1}/${doc.pageCount}",
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    // Compact quick-action row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        QuickActionTextButton(
                                            icon = Icons.Outlined.GridView,
                                            label = "Pages",
                                            onClick = { showGridSheet = true }
                                        )
                                        QuickActionTextButton(
                                            icon = Icons.Outlined.Bookmarks,
                                            label = "Contents",
                                            onClick = { showNavSheet = true }
                                        )
                                        QuickActionTextButton(
                                            icon = Icons.Outlined.RecordVoiceOver,
                                            label = "Listen",
                                            active = showTtsBar,
                                            onClick = {
                                                showTtsBar = !showTtsBar
                                                if (showTtsBar) {
                                                    showAnnotationBar = false
                                                    activeTool = ActiveAnnotationTool.NONE
                                                    scope.launch {
                                                        val text = contentHelper?.getPageText(currentPage).orEmpty()
                                                        ttsController.speakText(text)
                                                    }
                                                } else {
                                                    ttsController.stop()
                                                }
                                            }
                                        )
                                        QuickActionTextButton(
                                            icon = Icons.Outlined.Draw,
                                            label = "Annotate",
                                            active = showAnnotationBar,
                                            onClick = {
                                                showAnnotationBar = !showAnnotationBar
                                                if (showAnnotationBar) {
                                                    showTtsBar = false
                                                    ttsController.stop()
                                                    activeTool = ActiveAnnotationTool.PEN
                                                } else {
                                                    activeTool = ActiveAnnotationTool.NONE
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (showGridSheet) {
                            ThumbnailGridSheet(
                                engine = doc,
                                currentPage = currentPage,
                                bookmarkedPages = bookmarks.map { it.pageIndex }.toSet(),
                                onSelectPage = { goToPage(it) },
                                onDismiss = { showGridSheet = false }
                            )
                        }

                        if (showNavSheet) {
                            NavigationSheet(
                                pageCount = doc.pageCount,
                                currentPage = currentPage,
                                bookmarks = bookmarks,
                                tocEntries = tocEntries,
                                notes = allNotes,
                                isCurrentBookmarked = isCurrentBookmarked,
                                onAddOrEditBookmark = {
                                    showNavSheet = false
                                    showBookmarkDialog = true
                                },
                                onRemoveBookmark = { repository.removeBookmark(uriString, it) },
                                onRemoveNote = { repository.removeStickyNote(uriString, it) },
                                onSelectPage = { goToPage(it) },
                                onDismiss = { showNavSheet = false }
                            )
                        }

                        if (showSearchSheet) {
                            SearchSheet(
                                query = searchQuery,
                                isSearching = isSearching,
                                progress = searchProgress,
                                results = searchResults,
                                hasSearched = hasSearched,
                                onQueryChange = { searchQuery = it },
                                onRunSearch = {
                                    val helper = contentHelper
                                    if (helper == null) {
                                        Toast.makeText(context, "Text index still loading...", Toast.LENGTH_SHORT).show()
                                    } else {
                                        scope.launch {
                                            isSearching = true
                                            searchProgress = 0f
                                            hasSearched = true
                                            searchResults = helper.search(searchQuery) { p ->
                                                searchProgress = p
                                            }
                                            isSearching = false
                                        }
                                    }
                                },
                                onSelectPage = { goToPage(it) },
                                onDismiss = { showSearchSheet = false }
                            )
                        }

                        if (showOptionsSheet) {
                            ReaderOptionsSheet(
                                readingMode = readingMode,
                                colorMode = colorMode,
                                orientationMode = orientationMode,
                                marginCrop = marginCrop,
                                dualPageLandscape = settings.dualPageInLandscape,
                                keepScreenOn = keepScreenOn,
                                volumeKeyNav = settings.volumeKeyNavigation,
                                autoScrollEnabled = autoScrollEnabled,
                                autoScrollSpeed = autoScrollSpeed,
                                brightness = brightness,
                                reflowFontSizeSp = settings.reflowFontSizeSp,
                                reflowFontFamily = settings.reflowFontFamily,
                                onReadingModeChange = {
                                    readingMode = it
                                    repository.updateDocumentReadingMode(uriString, it)
                                },
                                onColorModeChange = {
                                    colorMode = it
                                    repository.updateDocumentColorMode(uriString, it)
                                },
                                onOrientationChange = onOrientationChange,
                                onMarginCropChange = {
                                    marginCrop = it
                                    repository.updateDocumentMarginCrop(uriString, it)
                                },
                                onDualPageChange = { enabled ->
                                    repository.updateSettings { it.copy(dualPageInLandscape = enabled) }
                                },
                                onKeepScreenOnChange = onKeepScreenOnChange,
                                onVolumeKeyNavChange = { enabled ->
                                    repository.updateSettings { it.copy(volumeKeyNavigation = enabled) }
                                },
                                onAutoScrollToggle = { autoScrollEnabled = it },
                                onAutoScrollSpeedChange = { sp ->
                                    autoScrollSpeed = sp
                                    repository.updateSettings { it.copy(autoScrollSpeed = sp) }
                                },
                                onBrightnessChange = { brightness = it },
                                onReflowFontSizeChange = { sz ->
                                    repository.updateSettings { it.copy(reflowFontSizeSp = sz) }
                                },
                                onReflowFontFamilyChange = { fam ->
                                    repository.updateSettings { it.copy(reflowFontFamily = fam) }
                                },
                                onPrint = {
                                    PdfPrintHelper.printPdf(
                                        context = context,
                                        uri = uri,
                                        jobName = "$title.pdf",
                                        backingFile = doc.backingFile
                                    )
                                },
                                onShare = onShare,
                                onExportAnnotated = startExportAnnotated,
                                onDismiss = { showOptionsSheet = false }
                            )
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

                        if (showBookmarkDialog) {
                            val existing = bookmarks.firstOrNull { it.pageIndex == currentPage }
                            BookmarkLabelDialog(
                                pageIndex = currentPage,
                                initialLabel = existing?.label.orEmpty(),
                                isExisting = existing != null,
                                onSave = { label ->
                                    repository.addOrUpdateBookmark(uriString, currentPage, label)
                                    showBookmarkDialog = false
                                },
                                onRemove = if (existing != null) {
                                    {
                                        repository.removeBookmark(uriString, currentPage)
                                        showBookmarkDialog = false
                                    }
                                } else null,
                                onDismiss = { showBookmarkDialog = false }
                            )
                        }

                        pendingNote?.let { draft ->
                            StickyNoteDialog(
                                initialText = draft.existing?.text.orEmpty(),
                                isExisting = draft.existing != null,
                                onSave = { noteText ->
                                    val updated = draft.existing?.copy(text = noteText)
                                        ?: StickyNote(
                                            id = UUID.randomUUID().toString(),
                                            pageIndex = draft.pageIndex,
                                            x = draft.x,
                                            y = draft.y,
                                            text = noteText
                                        )
                                    repository.addOrUpdateStickyNote(uriString, updated)
                                    pendingNote = null
                                },
                                onDelete = if (draft.existing != null) {
                                    {
                                        repository.removeStickyNote(uriString, draft.existing.id)
                                        pendingNote = null
                                    }
                                } else null,
                                onDismiss = { pendingNote = null }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTextButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
private fun PdfPageWithAnnotations(
    engine: PdfEngine,
    pageIndex: Int,
    targetWidthPx: Int,
    marginCrop: Boolean,
    colorFilter: ColorFilter?,
    strokes: List<AnnotationStroke>,
    notes: List<StickyNote>,
    activeTool: ActiveAnnotationTool,
    activeColorArgb: Long,
    onAddStroke: (AnnotationStroke) -> Unit,
    onRequestAddNote: (pageIndex: Int, x: Float, y: Float) -> Unit,
    onTapNote: (StickyNote) -> Unit,
    modifier: Modifier = Modifier
) {
    var aspectRatio by remember(engine, pageIndex, marginCrop) { mutableFloatStateOf(0.707f) }
    var bitmap by remember(engine, pageIndex, targetWidthPx, marginCrop) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(engine, pageIndex, targetWidthPx, marginCrop) {
        val rendered = engine.renderPage(pageIndex, targetWidthPx, marginCrop = marginCrop)
        if (rendered != null) {
            aspectRatio = (rendered.width.toFloat() / rendered.height.coerceAtLeast(1).toFloat())
                .coerceIn(0.35f, 3.0f)
            bitmap = rendered
        } else {
            val pageSize = engine.getPageSize(pageIndex, marginCrop = marginCrop)
            aspectRatio = pageSize.aspectRatio.coerceIn(0.35f, 3.0f)
        }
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
            AnnotationOverlay(
                pageIndex = pageIndex,
                strokes = strokes,
                notes = notes,
                activeTool = activeTool,
                activeColorArgb = activeColorArgb,
                activeWidthRatio = if (activeTool == ActiveAnnotationTool.HIGHLIGHTER) 0.032f else 0.0055f,
                onAddStroke = onAddStroke,
                onRequestAddNote = onRequestAddNote,
                onTapNote = onTapNote,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun ReflowPageView(
    contentHelper: PdfContentHelper?,
    pageIndex: Int,
    pageCount: Int,
    colorMode: ColorMode,
    fontSizeSp: Float,
    fontFamily: ReflowFontFamily,
    onTapCenter: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit
) {
    var pageText by remember(contentHelper, pageIndex) { mutableStateOf<String?>(null) }

    LaunchedEffect(contentHelper, pageIndex) {
        pageText = contentHelper?.getPageText(pageIndex)
    }

    val bgColor = when (colorMode) {
        ColorMode.NIGHT -> Color(0xFF0E0E12)
        ColorMode.SEPIA -> Color(0xFFF4ECD8)
        ColorMode.GRAYSCALE -> Color(0xFFF3F4F6)
        ColorMode.NORMAL -> Color(0xFFFFFEFA)
    }
    val textColor = when (colorMode) {
        ColorMode.NIGHT -> Color(0xFFE5E7EB)
        ColorMode.SEPIA -> Color(0xFF3E2F1C)
        else -> Color(0xFF1F2937)
    }
    val composeFont = when (fontFamily) {
        ReflowFontFamily.SERIF -> FontFamily.Serif
        ReflowFontFamily.SANS -> FontFamily.SansSerif
        ReflowFontFamily.MONO -> FontFamily.Monospace
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(onClick = onTapCenter)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 68.dp)
        ) {
            Text(
                text = "Page ${pageIndex + 1} of $pageCount",
                style = MaterialTheme.typography.labelMedium,
                color = textColor.copy(alpha = 0.55f)
            )
            Spacer(Modifier.height(14.dp))
            when {
                contentHelper == null || pageText == null -> {
                    CircularProgressIndicator(modifier = Modifier.padding(top = 24.dp))
                }
                pageText.isNullOrBlank() -> {
                    Text(
                        text = "No selectable text found on this page (it may be a scanned image). Switch to Vertical or Horizontal mode to view it.",
                        color = textColor.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                else -> {
                    Text(
                        text = pageText.orEmpty(),
                        color = textColor,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.55f).sp,
                        fontFamily = composeFont
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onPrevPage, enabled = pageIndex > 0) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                    Text("Previous")
                }
                TextButton(onClick = onNextPage, enabled = pageIndex < pageCount - 1) {
                    Text("Next")
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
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
            TextButton(enabled = isValid, onClick = { onJump((parsed ?: 1) - 1) }) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ReaderErrorState(
    icon: ImageVector,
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
        Button(onClick = onBack) { Text("Back to Library") }
    }
}
