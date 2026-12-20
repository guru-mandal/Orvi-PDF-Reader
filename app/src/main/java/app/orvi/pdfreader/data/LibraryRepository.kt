package app.orvi.pdfreader.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

class LibraryRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _documents = MutableStateFlow(loadDocuments())
    val documents: StateFlow<List<PdfDocumentRecord>> = _documents.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadDocuments(): List<PdfDocumentRecord> {
        val raw = prefs.getString(KEY_DOCUMENTS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<PdfDocumentRecord>>(raw) }
            .getOrDefault(emptyList())
    }

    private fun saveDocuments(list: List<PdfDocumentRecord>) {
        _documents.value = list
        prefs.edit { putString(KEY_DOCUMENTS, json.encodeToString(list)) }
    }

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrDefault(AppSettings())
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit { putString(KEY_SETTINGS, json.encodeToString(updated)) }
    }

    private fun updateDocument(uri: String, transform: (PdfDocumentRecord) -> PdfDocumentRecord) {
        val current = _documents.value.toMutableList()
        val idx = current.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            current[idx] = transform(current[idx])
            saveDocuments(current)
        }
    }

    fun computeStats(): ReadingStats {
        val docs = _documents.value
        val finished = docs.count { it.pageCount > 0 && it.lastPageIndex >= it.pageCount - 1 }
        val pagesRead = docs.sumOf { doc ->
            if (doc.pageCount > 0) (doc.lastPageIndex + 1).coerceAtMost(doc.pageCount) else 0
        }
        return ReadingStats(
            totalDocuments = docs.size,
            finishedDocuments = finished,
            favoritesCount = docs.count { it.isFavorite },
            totalPagesRead = pagesRead,
            totalReadingSeconds = docs.sumOf { it.totalReadingSeconds },
            totalBookmarks = docs.sumOf { it.bookmarks.size },
            totalAnnotations = docs.sumOf { it.strokes.size + it.stickyNotes.size }
        )
    }

    fun queryFileMetadata(uri: Uri): Pair<String, Long> {
        var displayName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Document.pdf" }
            ?: "Document.pdf"
        var sizeBytes = 0L

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return displayName to sizeBytes
    }

    fun recordOpened(uri: Uri, pageCount: Int? = null): PdfDocumentRecord {
        val uriStr = uri.toString()
        val (name, size) = queryFileMetadata(uri)
        val current = _documents.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.uri == uriStr }
        val now = System.currentTimeMillis()

        val record = if (existingIdx >= 0) {
            val existing = current.removeAt(existingIdx)
            existing.copy(
                displayName = if (name.isNotBlank()) name else existing.displayName,
                sizeBytes = if (size > 0L) size else existing.sizeBytes,
                pageCount = pageCount ?: existing.pageCount,
                lastOpenedAt = now
            )
        } else {
            PdfDocumentRecord(
                uri = uriStr,
                displayName = name,
                sizeBytes = size,
                pageCount = pageCount ?: 0,
                lastPageIndex = 0,
                lastOpenedAt = now
            )
        }
        current.add(0, record)
        saveDocuments(current)
        return record
    }

    /**
     * Merges PDFs discovered on device storage with existing library entries,
     * preserving reading progress, bookmarks, favorites, collections, and annotations.
     * Returns the count of newly added documents.
     */
    fun mergeScannedDocuments(scanned: List<ScannedPdf>): Int {
        if (scanned.isEmpty()) return 0
        val current = _documents.value.toMutableList()
        val existingUris = current.mapTo(mutableSetOf()) { it.uri }
        val existingContentKeys = current
            .filter { !it.uri.startsWith("file://") }
            .mapTo(mutableSetOf()) { "${it.displayName.lowercase()}|${it.sizeBytes}" }

        var added = 0
        for (item in scanned) {
            val contentKey = "${item.displayName.lowercase()}|${item.sizeBytes}"
            if (item.uriString in existingUris || contentKey in existingContentKeys) continue
            current.add(
                PdfDocumentRecord(
                    uri = item.uriString,
                    displayName = item.displayName,
                    sizeBytes = item.sizeBytes,
                    pageCount = 0,
                    lastPageIndex = 0,
                    lastOpenedAt = item.lastModifiedMs
                )
            )
            existingUris.add(item.uriString)
            added++
        }

        if (added > 0) {
            saveDocuments(current)
        }
        return added
    }

    fun updateProgress(uri: String, pageIndex: Int, pageCount: Int) {
        updateDocument(uri) { existing ->
            existing.copy(
                lastPageIndex = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                pageCount = pageCount,
                lastOpenedAt = System.currentTimeMillis()
            )
        }
    }

    fun addReadingSeconds(uri: String, deltaSeconds: Long) {
        if (deltaSeconds <= 0L) return
        updateDocument(uri) { it.copy(totalReadingSeconds = it.totalReadingSeconds + deltaSeconds) }
    }

    fun updateDocumentColorMode(uri: String, colorMode: ColorMode) {
        updateDocument(uri) { it.copy(colorMode = colorMode) }
    }

    fun updateDocumentReadingMode(uri: String, readingMode: ReadingMode) {
        updateDocument(uri) { it.copy(readingMode = readingMode) }
    }

    fun updateDocumentMarginCrop(uri: String, enabled: Boolean) {
        updateDocument(uri) { it.copy(marginCrop = enabled) }
    }

    fun toggleFavorite(uri: String) {
        updateDocument(uri) { it.copy(isFavorite = !it.isFavorite) }
    }

    fun assignCollection(uri: String, collection: String?) {
        updateDocument(uri) { it.copy(collection = collection) }
    }

    fun addCollection(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        updateSettings { s ->
            if (s.collections.any { it.equals(trimmed, ignoreCase = true) }) s
            else s.copy(collections = s.collections + trimmed)
        }
    }

    fun removeCollection(name: String) {
        updateSettings { s -> s.copy(collections = s.collections.filterNot { it == name }) }
        val updated = _documents.value.map { doc ->
            if (doc.collection == name) doc.copy(collection = null) else doc
        }
        saveDocuments(updated)
    }

    fun toggleBookmark(uri: String, pageIndex: Int, label: String = "") {
        updateDocument(uri) { existing ->
            val hasBookmark = existing.bookmarks.any { it.pageIndex == pageIndex }
            val updatedBookmarks = if (hasBookmark) {
                existing.bookmarks.filterNot { it.pageIndex == pageIndex }
            } else {
                (existing.bookmarks + PdfBookmark(
                    pageIndex = pageIndex,
                    label = label.ifBlank { "Page ${pageIndex + 1}" }
                )).sortedBy { it.pageIndex }
            }
            existing.copy(bookmarks = updatedBookmarks)
        }
    }

    fun addOrUpdateBookmark(uri: String, pageIndex: Int, label: String) {
        updateDocument(uri) { existing ->
            val without = existing.bookmarks.filterNot { it.pageIndex == pageIndex }
            val entry = PdfBookmark(
                pageIndex = pageIndex,
                label = label.ifBlank { "Page ${pageIndex + 1}" }
            )
            existing.copy(bookmarks = (without + entry).sortedBy { it.pageIndex })
        }
    }

    fun removeBookmark(uri: String, pageIndex: Int) {
        updateDocument(uri) { existing ->
            existing.copy(bookmarks = existing.bookmarks.filterNot { it.pageIndex == pageIndex })
        }
    }

    fun addStroke(uri: String, stroke: AnnotationStroke) {
        updateDocument(uri) { existing ->
            existing.copy(strokes = existing.strokes + stroke)
        }
    }

    fun removeLastStrokeOnPage(uri: String, pageIndex: Int): AnnotationStroke? {
        val doc = getDocument(uri) ?: return null
        val target = doc.strokes.lastOrNull { it.pageIndex == pageIndex } ?: return null
        updateDocument(uri) { existing ->
            existing.copy(strokes = existing.strokes.filterNot { it.id == target.id })
        }
        return target
    }

    fun clearStrokesOnPage(uri: String, pageIndex: Int) {
        updateDocument(uri) { existing ->
            existing.copy(strokes = existing.strokes.filterNot { it.pageIndex == pageIndex })
        }
    }

    fun addOrUpdateStickyNote(uri: String, note: StickyNote) {
        updateDocument(uri) { existing ->
            val others = existing.stickyNotes.filterNot { it.id == note.id }
            existing.copy(stickyNotes = others + note)
        }
    }

    fun removeStickyNote(uri: String, noteId: String) {
        updateDocument(uri) { existing ->
            existing.copy(stickyNotes = existing.stickyNotes.filterNot { it.id == noteId })
        }
    }

    fun removeDocument(uri: String) {
        val updated = _documents.value.filterNot { it.uri == uri }
        saveDocuments(updated)
        thumbnailFileFor(uri).delete()
    }

    fun clearHistory() {
        saveDocuments(emptyList())
        clearThumbnailCache()
    }

    fun clearThumbnailCache() {
        thumbnailDir().listFiles()?.forEach { it.delete() }
        unlockedTempDir().listFiles()?.forEach { it.delete() }
    }

    fun thumbnailDir(): File = File(context.cacheDir, "thumbnails").apply { mkdirs() }

    fun unlockedTempDir(): File = File(context.cacheDir, "unlocked").apply { mkdirs() }

    fun thumbnailFileFor(uri: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
        return File(thumbnailDir(), "$hex.jpg")
    }

    fun getDocument(uri: String): PdfDocumentRecord? =
        _documents.value.firstOrNull { it.uri == uri }

    companion object {
        private const val PREFS_NAME = "orvi_pdf_reader_prefs"
        private const val KEY_DOCUMENTS = "recent_documents_json"
        private const val KEY_SETTINGS = "app_settings_json"
    }
}
