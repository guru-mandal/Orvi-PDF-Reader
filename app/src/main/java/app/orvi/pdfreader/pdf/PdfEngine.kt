package app.orvi.pdfreader.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream

sealed class PdfOpenResult {
    data class Success(val document: PdfEngine) : PdfOpenResult()
    data object PasswordProtected : PdfOpenResult()
    data class Error(val message: String) : PdfOpenResult()
}

data class PageSize(val width: Int, val height: Int) {
    val aspectRatio: Float
        get() = if (height > 0) width.toFloat() / height.toFloat() else 0.707f
}

/**
 * Thread-safe wrapper around Android's native [PdfRenderer].
 * Only one page can be open on a [PdfRenderer] instance at a time, so all renderer
 * calls are serialized via [renderMutex].
 */
class PdfEngine private constructor(
    private val fileDescriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val uri: Uri
) : Closeable {

    val pageCount: Int = renderer.pageCount

    private val renderMutex = Mutex()
    private val pageSizeCache = mutableMapOf<Int, PageSize>()
    private var isClosed = false

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(8 * 1024)
    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun getPageSize(pageIndex: Int): PageSize = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext PageSize(595, 842)
        renderMutex.withLock {
            if (isClosed) return@withLock PageSize(595, 842)
            pageSizeCache[pageIndex]?.let { return@withLock it }
            val page = renderer.openPage(pageIndex)
            try {
                val size = PageSize(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1))
                pageSizeCache[pageIndex] = size
                size
            } finally {
                page.close()
            }
        }
    }

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext null
        val clampedWidth = targetWidthPx.coerceIn(240, 2600)
        // Quantize width buckets to reuse cached bitmaps smoothly across minor layout changes
        val bucketWidth = ((clampedWidth + 63) / 64) * 64
        val cacheKey = "${pageIndex}_$bucketWidth"

        bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        renderMutex.withLock {
            if (isClosed) return@withLock null
            bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withLock it }

            val page = renderer.openPage(pageIndex)
            try {
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val renderWidth = bucketWidth
                val renderHeight = (renderWidth * aspect).toInt().coerceIn(1, 4200)

                val bitmap = Bitmap.createBitmap(renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                pageSizeCache[pageIndex] = PageSize(page.width, page.height)
                bitmapCache.put(cacheKey, bitmap)
                bitmap
            } catch (_: OutOfMemoryError) {
                bitmapCache.evictAll()
                null
            } finally {
                page.close()
            }
        }
    }

    suspend fun saveThumbnailIfMissing(destFile: File) = withContext(Dispatchers.IO) {
        if (destFile.exists() && destFile.length() > 0L) return@withContext
        val bmp = renderPage(0, 320) ?: return@withContext
        runCatching {
            FileOutputStream(destFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        }
    }

    override fun close() {
        if (isClosed) return
        isClosed = true
        bitmapCache.evictAll()
        runCatching { renderer.close() }
        runCatching { fileDescriptor.close() }
    }

    companion object {
        suspend fun open(context: Context, uri: Uri): PdfOpenResult = withContext(Dispatchers.IO) {
            try {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: return@withContext PdfOpenResult.Error("Unable to access the selected PDF file.")
                try {
                    val renderer = PdfRenderer(pfd)
                    PdfOpenResult.Success(PdfEngine(pfd, renderer, uri))
                } catch (_: SecurityException) {
                    runCatching { pfd.close() }
                    PdfOpenResult.PasswordProtected
                } catch (e: Exception) {
                    runCatching { pfd.close() }
                    PdfOpenResult.Error(e.localizedMessage ?: "Failed to open PDF document.")
                }
            } catch (e: SecurityException) {
                PdfOpenResult.Error("Permission denied. Please pick this file again.")
            } catch (e: Exception) {
                PdfOpenResult.Error(e.localizedMessage ?: "Could not read file descriptor.")
            }
        }

        suspend fun loadOrCreateThumbnail(
            context: Context,
            uri: Uri,
            destFile: File
        ): Bitmap? = withContext(Dispatchers.IO) {
            if (destFile.exists() && destFile.length() > 0L) {
                BitmapFactory.decodeFile(destFile.absolutePath)?.let { return@withContext it }
            }
            when (val result = open(context, uri)) {
                is PdfOpenResult.Success -> {
                    result.document.use { engine ->
                        val bmp = engine.renderPage(0, 300) ?: return@withContext null
                        runCatching {
                            FileOutputStream(destFile).use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                            }
                        }
                        bmp
                    }
                }
                else -> null
            }
        }
    }
}
