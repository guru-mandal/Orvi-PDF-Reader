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

    fun updateProgress(uri: String, pageIndex: Int, pageCount: Int) {
        val current = _documents.value.toMutableList()
        val idx = current.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            val existing = current[idx]
            current[idx] = existing.copy(
                lastPageIndex = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                pageCount = pageCount,
                lastOpenedAt = System.currentTimeMillis()
            )
            saveDocuments(current)
        }
    }

    fun updateDocumentColorMode(uri: String, colorMode: ColorMode) {
        val current = _documents.value.toMutableList()
        val idx = current.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            current[idx] = current[idx].copy(colorMode = colorMode)
            saveDocuments(current)
        }
    }

    fun updateDocumentReadingMode(uri: String, readingMode: ReadingMode) {
        val current = _documents.value.toMutableList()
        val idx = current.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            current[idx] = current[idx].copy(readingMode = readingMode)
            saveDocuments(current)
        }
    }

    fun toggleBookmark(uri: String, pageIndex: Int, label: String = "") {
        val current = _documents.value.toMutableList()
        val idx = current.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            val existing = current[idx]
            val hasBookmark = existing.bookmarks.any { it.pageIndex == pageIndex }
            val updatedBookmarks = if (hasBookmark) {
                existing.bookmarks.filterNot { it.pageIndex == pageIndex }
            } else {
                (existing.bookmarks + PdfBookmark(
                    pageIndex = pageIndex,
                    label = label.ifBlank { "Page ${pageIndex + 1}" }
                )).sortedBy { it.pageIndex }
            }
            current[idx] = existing.copy(bookmarks = updatedBookmarks)
            saveDocuments(current)
        }
    }

    fun removeBookmark(uri: String, pageIndex: Int) {
        val current = _documents.value.toMutableList()
        val idx = current.indexOfFirst { it.uri == uri }
        if (idx >= 0) {
            val existing = current[idx]
            current[idx] = existing.copy(
                bookmarks = existing.bookmarks.filterNot { it.pageIndex == pageIndex }
            )
            saveDocuments(current)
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
    }

    fun thumbnailDir(): File = File(context.cacheDir, "thumbnails").apply { mkdirs() }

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
