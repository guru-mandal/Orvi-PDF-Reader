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
 * Normalized (0..1) crop box for trimming whitespace margins on a page.
 */
data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val isFullPage: Boolean
        get() = left <= 0.01f && top <= 0.01f && right >= 0.99f && bottom >= 0.99f
}

/**
 * Thread-safe wrapper around Android's native [PdfRenderer].
 * Supports optional automatic whitespace margin cropping and LRU bitmap caching.
 */
class PdfEngine private constructor(
    private val fileDescriptor: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val uri: Uri,
    val backingFile: File? = null
) : Closeable {

    val pageCount: Int = renderer.pageCount

    private val renderMutex = Mutex()
    private val pageSizeCache = mutableMapOf<Int, PageSize>()
    private val cropCache = mutableMapOf<Int, NormalizedCropRect>()
    private var isClosed = false

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(8 * 1024)
    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun getPageSize(pageIndex: Int, marginCrop: Boolean = false): PageSize = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext PageSize(595, 842)
        val base = renderMutex.withLock {
            if (isClosed) return@withLock PageSize(595, 842)
            pageSizeCache[pageIndex]?.let { return@withLock it }
            val page = renderer.openPage(pageIndex)
            try {
                PageSize(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1)).also {
                    pageSizeCache[pageIndex] = it
                }
            } finally {
                page.close()
            }
        }
        if (!marginCrop) return@withContext base
        val crop = cropCache[pageIndex] ?: return@withContext base
        val w = (base.width * (crop.right - crop.left)).toInt().coerceAtLeast(1)
        val h = (base.height * (crop.bottom - crop.top)).toInt().coerceAtLeast(1)
        PageSize(w, h)
    }

    suspend fun renderPage(
        pageIndex: Int,
        targetWidthPx: Int,
        marginCrop: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (pageIndex !in 0 until pageCount) return@withContext null
        val clampedWidth = targetWidthPx.coerceIn(140, 2600)
        val bucketWidth = ((clampedWidth + 63) / 64) * 64
        val cacheKey = "${pageIndex}_${bucketWidth}_$marginCrop"

        bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        renderMutex.withLock {
            if (isClosed) return@withLock null
            bitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withLock it }

            val page = renderer.openPage(pageIndex)
            try {
                val aspect = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                val renderWidth = bucketWidth
                val renderHeight = (renderWidth * aspect).toInt().coerceIn(1, 4200)

                val fullBitmap = Bitmap.createBitmap(renderWidth, renderHeight, Bitmap.Config.ARGB_8888)
                Canvas(fullBitmap).drawColor(Color.WHITE)
                page.render(fullBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                pageSizeCache[pageIndex] = PageSize(page.width.coerceAtLeast(1), page.height.coerceAtLeast(1))

                val result = if (marginCrop && renderWidth >= 300) {
                    val crop = cropCache[pageIndex] ?: detectContentBounds(fullBitmap).also {
                        cropCache[pageIndex] = it
                    }
                    if (!crop.isFullPage) {
                        val x = (crop.left * fullBitmap.width).toInt().coerceIn(0, fullBitmap.width - 2)
                        val y = (crop.top * fullBitmap.height).toInt().coerceIn(0, fullBitmap.height - 2)
                        val w = ((crop.right - crop.left) * fullBitmap.width).toInt().coerceIn(1, fullBitmap.width - x)
                        val h = ((crop.bottom - crop.top) * fullBitmap.height).toInt().coerceIn(1, fullBitmap.height - y)
                        Bitmap.createBitmap(fullBitmap, x, y, w, h).also {
                            if (it !== fullBitmap) fullBitmap.recycle()
                        }
                    } else {
                        fullBitmap
                    }
                } else {
                    fullBitmap
                }

                bitmapCache.put(cacheKey, result)
                result
            } catch (_: OutOfMemoryError) {
                bitmapCache.evictAll()
                null
            } finally {
                page.close()
            }
        }
    }

    suspend fun renderThumbnail(pageIndex: Int, widthPx: Int = 220): Bitmap? =
        renderPage(pageIndex, widthPx, marginCrop = false)

    suspend fun saveThumbnailIfMissing(destFile: File) = withContext(Dispatchers.IO) {
        if (destFile.exists() && destFile.length() > 0L) return@withContext
        val bmp = renderPage(0, 320, marginCrop = false) ?: return@withContext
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

    private fun detectContentBounds(bitmap: Bitmap): NormalizedCropRect {
        val w = bitmap.width
        val h = bitmap.height
        val step = (minOf(w, h) / 180).coerceAtLeast(2)
        val threshold = 242 // Near-white

        var minX = w
        var minY = h
        var maxX = 0
        var maxY = 0
        var found = false

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                if (r < threshold || g < threshold || b < threshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                    found = true
                }
                x += step
            }
            y += step
        }

        if (!found) return NormalizedCropRect()

        // Add subtle 2.5% breathing margin around detected text/graphics
        val padX = (w * 0.025f).toInt()
        val padY = (h * 0.025f).toInt()
        val left = ((minX - padX).coerceAtLeast(0)).toFloat() / w
        val top = ((minY - padY).coerceAtLeast(0)).toFloat() / h
        val right = ((maxX + padX).coerceAtMost(w)).toFloat() / w
        val bottom = ((maxY + padY).coerceAtMost(h)).toFloat() / h

        // Avoid absurdly tiny crops
        return if ((right - left) < 0.25f || (bottom - top) < 0.25f) {
            NormalizedCropRect()
        } else {
            NormalizedCropRect(left, top, right, bottom)
        }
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

        suspend fun openFile(file: File, originalUri: Uri): PdfOpenResult = withContext(Dispatchers.IO) {
            try {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                PdfOpenResult.Success(PdfEngine(pfd, renderer, originalUri, backingFile = file))
            } catch (e: Exception) {
                PdfOpenResult.Error(e.localizedMessage ?: "Failed to open decrypted PDF.")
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
