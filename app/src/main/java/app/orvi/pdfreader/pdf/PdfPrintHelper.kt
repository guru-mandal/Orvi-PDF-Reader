package app.orvi.pdfreader.pdf

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfPrintHelper {

    fun printPdf(
        context: Context,
        uri: Uri,
        jobName: String,
        backingFile: File? = null
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobName.ifBlank { "document.pdf" })
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Invalid print destination.")
                    return
                }
                runCatching {
                    val input = if (backingFile != null && backingFile.exists()) {
                        FileInputStream(backingFile)
                    } else {
                        context.contentResolver.openInputStream(uri)
                            ?: throw IllegalStateException("Cannot read PDF stream.")
                    }
                    input.use { inStream ->
                        FileOutputStream(destination.fileDescriptor).use { outStream ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback?.onWriteCancelled()
                                    return
                                }
                                val read = inStream.read(buffer)
                                if (read <= 0) break
                                outStream.write(buffer, 0, read)
                            }
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure { err ->
                    callback?.onWriteFailed(err.localizedMessage ?: "Print failed.")
                }
            }
        }

        printManager.print(jobName.ifBlank { "Orvi PDF Document" }, adapter, PrintAttributes.Builder().build())
    }
}
