package app.orvi.pdfreader.pdf

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class TocEntry(
    val title: String,
    val pageIndex: Int,
    val level: Int
)

data class SearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val matchCountOnPage: Int
)

/**
 * Provides text extraction, full-text search, table of contents (outline) parsing,
 * and password decryption via Apache-2.0 PDFBox-Android.
 */
class PdfContentHelper private constructor(
    private val document: PDDocument
) : Closeable {

    private val mutex = Mutex()
    private val textCache = mutableMapOf<Int, String>()
    private var isClosed = false

    val pageCount: Int = document.numberOfPages

    suspend fun getPageText(pageIndex: Int): String = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext ""
        mutex.withLock {
            if (isClosed) return@withLock ""
            textCache[pageIndex]?.let { return@withLock it }
            val text = runCatching {
                PDFTextStripper().apply {
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                    sortByPosition = true
                }.getText(document)
                    .replace("\r\n", "\n")
                    .replace(Regex("[ \t]+"), " ")
                    .trim()
            }.getOrDefault("")
            textCache[pageIndex] = text
            text
        }
    }

    suspend fun search(
        query: String,
        maxResults: Int = 80,
        onProgress: (Float) -> Unit = {}
    ): List<SearchMatch> = withContext(Dispatchers.IO) {
        val needle = query.trim()
        if (needle.isEmpty() || pageCount == 0) return@withContext emptyList()
        val needleLower = needle.lowercase()
        val matches = mutableListOf<SearchMatch>()

        for (i in 0 until pageCount) {
            if (isClosed || matches.size >= maxResults) break
            val text = getPageText(i)
            if (text.isNotEmpty()) {
                val lower = text.lowercase()
                val firstIdx = lower.indexOf(needleLower)
                if (firstIdx >= 0) {
                    var count = 0
                    var pos = firstIdx
                    while (pos >= 0) {
                        count++
                        pos = lower.indexOf(needleLower, pos + needleLower.length)
                    }
                    val start = (firstIdx - 42).coerceAtLeast(0)
                    val end = (firstIdx + needle.length + 58).coerceAtMost(text.length)
                    val rawSnippet = text.substring(start, end).replace('\n', ' ').trim()
                    val snippet = buildString {
                        if (start > 0) append("…")
                        append(rawSnippet)
                        if (end < text.length) append("…")
                    }
                    matches.add(SearchMatch(i, snippet, count))
                }
            }
            if (i % 3 == 0 || i == pageCount - 1) {
                onProgress((i + 1).toFloat() / pageCount.toFloat())
            }
        }
        matches
    }

    suspend fun extractTableOfContents(): List<TocEntry> = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (isClosed) return@withLock emptyList()
            runCatching {
                val outline = document.documentCatalog?.documentOutline ?: return@runCatching emptyList()
                val entries = mutableListOf<TocEntry>()
                walkOutline(outline, level = 0, out = entries, limit = 300)
                entries
            }.getOrDefault(emptyList())
        }
    }

    private fun walkOutline(
        node: PDOutlineNode,
        level: Int,
        out: MutableList<TocEntry>,
        limit: Int
    ) {
        var current: PDOutlineItem? = node.firstChild
        while (current != null && out.size < limit) {
            val title = current.title?.trim().orEmpty()
            val pageObj = runCatching { current.findDestinationPage(document) }.getOrNull()
            val pageIdx = if (pageObj != null) document.pages.indexOf(pageObj) else -1
            if (title.isNotEmpty() && pageIdx >= 0) {
                out.add(TocEntry(title = title, pageIndex = pageIdx, level = level.coerceAtMost(4)))
            }
            if (current.hasChildren()) {
                walkOutline(current, level + 1, out, limit)
            }
            current = current.nextSibling
        }
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        textCache.clear()
        runCatching { document.close() }
    }

    companion object {
        suspend fun open(
            context: Context,
            uri: Uri,
            backingFile: File? = null,
            password: String? = null
        ): PdfContentHelper? = withContext(Dispatchers.IO) {
            runCatching {
                val doc = if (backingFile != null && backingFile.exists()) {
                    FileInputStream(backingFile).use { PDDocument.load(it) }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        if (password != null) PDDocument.load(stream, password)
                        else PDDocument.load(stream)
                    } ?: return@withContext null
                }
                PdfContentHelper(doc)
            }.getOrNull()
        }

        /**
         * Decrypts a password-protected PDF into a temp file inside [outputDir].
         * Returns the unlocked file on success, or throws an exception on wrong password / error.
         */
        suspend fun unlockToTempFile(
            context: Context,
            uri: Uri,
            password: String,
            outputDir: File
        ): File = withContext(Dispatchers.IO) {
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Cannot open file stream.")
            val doc = stream.use { PDDocument.load(it, password) }
            doc.use {
                it.isAllSecurityToBeRemoved = true
                val hash = MessageDigest.getInstance("SHA-256")
                    .digest(uri.toString().toByteArray())
                    .joinToString("") { b -> "%02x".format(b) }
                    .take(18)
                outputDir.mkdirs()
                val outFile = File(outputDir, "unlocked_$hash.pdf")
                it.save(outFile)
                outFile
            }
        }
    }
}
