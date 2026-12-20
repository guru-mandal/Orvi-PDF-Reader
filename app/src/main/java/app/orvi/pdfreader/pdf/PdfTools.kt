package app.orvi.pdfreader.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import app.orvi.pdfreader.data.AnnotationStroke
import app.orvi.pdfreader.data.StickyNote
import app.orvi.pdfreader.data.StrokeTool
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PdfTools {

    /**
     * Parses strings like "1-3, 5, 8-10" into sorted, unique 0-based page indices.
     */
    fun parsePageRanges(input: String, maxPages: Int): List<Int> {
        if (maxPages <= 0) return emptyList()
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return (0 until maxPages).toList()

        val result = linkedSetOf<Int>()
        for (part in trimmed.split(",")) {
            val token = part.trim()
            if (token.isEmpty()) continue
            if (token.contains("-")) {
                val bounds = token.split("-", limit = 2)
                val start = bounds[0].trim().toIntOrNull() ?: continue
                val end = bounds[1].trim().toIntOrNull() ?: continue
                val lo = minOf(start, end).coerceIn(1, maxPages)
                val hi = maxOf(start, end).coerceIn(1, maxPages)
                for (p in lo..hi) result.add(p - 1)
            } else {
                val page = token.toIntOrNull() ?: continue
                if (page in 1..maxPages) result.add(page - 1)
            }
        }
        return result.toList()
    }

    suspend fun getPdfPageCount(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        when (val opened = PdfEngine.open(context, uri)) {
            is PdfOpenResult.Success -> opened.document.use { it.pageCount }
            else -> 0
        }
    }

    suspend fun mergePdfs(
        context: Context,
        inputUris: List<Uri>,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(inputUris.size >= 2) { "Select at least 2 PDF files to merge." }
            val merger = PDFMergerUtility()
            val outStream = context.contentResolver.openOutputStream(outputUri)
                ?: throw IllegalStateException("Could not open destination file.")
            val streams = mutableListOf<java.io.InputStream>()
            try {
                for (uri in inputUris) {
                    val s = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not read one of the selected PDFs.")
                    streams.add(s)
                    merger.addSource(s)
                }
                merger.destinationStream = outStream
                merger.mergeDocuments(null)
            } finally {
                streams.forEach { runCatching { it.close() } }
                runCatching { outStream.close() }
            }
            getPdfPageCount(context, outputUri)
        }
    }

    suspend fun splitPdf(
        context: Context,
        inputUri: Uri,
        rangeText: String,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val inStream = context.contentResolver.openInputStream(inputUri)
                ?: throw IllegalStateException("Could not read input PDF.")
            val source = inStream.use { PDDocument.load(it) }
            val target = PDDocument()
            source.use { src ->
                target.use { dst ->
                    val indices = parsePageRanges(rangeText, src.numberOfPages)
                    require(indices.isNotEmpty()) { "No valid pages found in range (1–${src.numberOfPages})." }
                    for (idx in indices) {
                        dst.importPage(src.getPage(idx))
                    }
                    val outStream = context.contentResolver.openOutputStream(outputUri)
                        ?: throw IllegalStateException("Could not open output file.")
                    outStream.use { dst.save(it) }
                    indices.size
                }
            }
        }
    }

    suspend fun rotatePdf(
        context: Context,
        inputUri: Uri,
        degrees: Int,
        rangeText: String,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val inStream = context.contentResolver.openInputStream(inputUri)
                ?: throw IllegalStateException("Could not read input PDF.")
            val doc = inStream.use { PDDocument.load(it) }
            doc.use { pd ->
                val indices = parsePageRanges(rangeText, pd.numberOfPages)
                require(indices.isNotEmpty()) { "Invalid page range." }
                for (idx in indices) {
                    val page = pd.getPage(idx)
                    page.rotation = (page.rotation + degrees) % 360
                }
                val outStream = context.contentResolver.openOutputStream(outputUri)
                    ?: throw IllegalStateException("Could not open output file.")
                outStream.use { pd.save(it) }
                indices.size
            }
        }
    }

    suspend fun unlockPdf(
        context: Context,
        inputUri: Uri,
        password: String,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val inStream = context.contentResolver.openInputStream(inputUri)
                ?: throw IllegalStateException("Could not read input PDF.")
            val doc = inStream.use { PDDocument.load(it, password) }
            doc.use { pd ->
                pd.isAllSecurityToBeRemoved = true
                val outStream = context.contentResolver.openOutputStream(outputUri)
                    ?: throw IllegalStateException("Could not open output file.")
                outStream.use { pd.save(it) }
                pd.numberOfPages
            }
        }
    }

    suspend fun exportPagesToImages(
        context: Context,
        inputUri: Uri,
        rangeText: String,
        outputTreeUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val folder = DocumentFile.fromTreeUri(context, outputTreeUri)
                ?: throw IllegalStateException("Could not access target folder.")
            val opened = PdfEngine.open(context, inputUri)
            val engine = (opened as? PdfOpenResult.Success)?.document
                ?: throw IllegalStateException("Could not open PDF (password-protected files must be unlocked first).")
            engine.use { doc ->
                val indices = parsePageRanges(rangeText, doc.pageCount)
                require(indices.isNotEmpty()) { "No valid pages in range (1–${doc.pageCount})." }
                val baseName = (inputUri.lastPathSegment?.substringAfterLast('/') ?: "page")
                    .removeSuffix(".pdf")
                    .removeSuffix(".PDF")
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                var exported = 0
                for (idx in indices) {
                    val bmp = doc.renderPage(idx, 1600, marginCrop = false) ?: continue
                    val file = folder.createFile("image/png", "${baseName}_p${idx + 1}.png") ?: continue
                    context.contentResolver.openOutputStream(file.uri)?.use { out ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        exported++
                    }
                }
                exported
            }
        }
    }

    suspend fun imagesToPdf(
        context: Context,
        imageUris: List<Uri>,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(imageUris.isNotEmpty()) { "Select at least 1 image." }
            val doc = PDDocument()
            doc.use { pd ->
                var added = 0
                for (uri in imageUris) {
                    val bmp = decodeScaledBitmap(context, uri, maxSide = 2000) ?: continue
                    try {
                        val pageRect = if (bmp.width > bmp.height) {
                            PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                        } else {
                            PDRectangle.A4
                        }
                        val page = PDPage(pageRect)
                        pd.addPage(page)

                        val img = JPEGFactory.createFromImage(pd, bmp, 0.88f)
                        val scale = minOf(pageRect.width / bmp.width, pageRect.height / bmp.height)
                        val drawW = bmp.width * scale
                        val drawH = bmp.height * scale
                        val x = (pageRect.width - drawW) / 2f
                        val y = (pageRect.height - drawH) / 2f

                        PDPageContentStream(pd, page).use { cs ->
                            cs.drawImage(img, x, y, drawW, drawH)
                        }
                        added++
                    } finally {
                        bmp.recycle()
                    }
                }
                require(added > 0) { "No readable images found." }
                val outStream = context.contentResolver.openOutputStream(outputUri)
                    ?: throw IllegalStateException("Could not open output file.")
                outStream.use { pd.save(it) }
                added
            }
        }
    }

    /**
     * Flattens pages + vector annotation strokes + sticky note indicators into a brand-new PDF.
     */
    suspend fun exportAnnotatedPdf(
        context: Context,
        engine: PdfEngine,
        strokes: List<AnnotationStroke>,
        notes: List<StickyNote>,
        outputUri: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val outDoc = PdfDocument()
            try {
                for (pageIndex in 0 until engine.pageCount) {
                    val size = engine.getPageSize(pageIndex, marginCrop = false)
                    val info = PdfDocument.PageInfo.Builder(size.width, size.height, pageIndex + 1).create()
                    val pdfPage = outDoc.startPage(info)
                    val canvas = pdfPage.canvas

                    val bmp = engine.renderPage(pageIndex, 1400, marginCrop = false)
                    if (bmp != null) {
                        canvas.drawBitmap(bmp, null, RectF(0f, 0f, size.width.toFloat(), size.height.toFloat()), null)
                    } else {
                        canvas.drawColor(Color.WHITE)
                    }

                    // Draw strokes
                    strokes.filter { it.pageIndex == pageIndex }.forEach { stroke ->
                        drawStrokeOnCanvas(canvas, stroke, size.width.toFloat(), size.height.toFloat())
                    }

                    // Draw sticky note markers
                    notes.filter { it.pageIndex == pageIndex }.forEach { note ->
                        val cx = note.x * size.width
                        val cy = note.y * size.height
                        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = note.colorArgb.toInt()
                            style = Paint.Style.FILL
                        }
                        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.parseColor("#B45309")
                            style = Paint.Style.STROKE
                            strokeWidth = 2f
                        }
                        canvas.drawCircle(cx, cy, 10f, badgePaint)
                        canvas.drawCircle(cx, cy, 10f, borderPaint)
                    }

                    outDoc.finishPage(pdfPage)
                }

                val outStream = context.contentResolver.openOutputStream(outputUri)
                    ?: throw IllegalStateException("Could not open destination file.")
                outStream.use { outDoc.writeTo(it) }
                engine.pageCount
            } finally {
                outDoc.close()
            }
        }
    }

    private fun drawStrokeOnCanvas(canvas: Canvas, stroke: AnnotationStroke, width: Float, height: Float) {
        if (stroke.points.size < 2) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = stroke.colorArgb.toInt()
            alpha = if (stroke.tool == StrokeTool.HIGHLIGHTER) 96 else 255
            strokeWidth = (stroke.widthRatio * width).coerceAtLeast(1.5f)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(stroke.points.first().x * width, stroke.points.first().y * height)
            for (i in 1 until stroke.points.size) {
                lineTo(stroke.points[i].x * width, stroke.points[i].y * height)
            }
        }
        canvas.drawPath(path, paint)
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        var sample = 1
        val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (largest / sample > maxSide) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        }
    }
}
