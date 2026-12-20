package app.orvi.pdfreader.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ScannedPdf(
    val filePath: String,
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long
)

object DevicePdfScanner {

    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun buildManageAllFilesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        }
    }

    suspend fun scanAllPdfs(context: Context): List<ScannedPdf> = withContext(Dispatchers.IO) {
        if (!hasStoragePermission(context)) return@withContext emptyList()

        val foundByPath = linkedMapOf<String, ScannedPdf>()

        // 1. Fast MediaStore scan
        runCatching {
            val collection = MediaStore.Files.getContentUri("external")
            val projection = arrayOf(
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.DATE_MODIFIED
            )
            val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} = ? OR " +
                "LOWER(${MediaStore.Files.FileColumns.DISPLAY_NAME}) LIKE ?"
            val selectionArgs = arrayOf("application/pdf", "%.pdf")

            context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val dataIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)

                while (cursor.moveToNext()) {
                    val path = if (dataIdx >= 0 && !cursor.isNull(dataIdx)) cursor.getString(dataIdx) else continue
                    if (path.isNullOrBlank()) continue
                    val file = File(path)
                    if (!file.exists() || !file.isFile || file.length() <= 0L) continue
                    val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                    if (canonical !in foundByPath) {
                        val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else file.name
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else file.length()
                        val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) * 1000L else file.lastModified()
                        foundByPath[canonical] = ScannedPdf(
                            filePath = canonical,
                            uriString = Uri.fromFile(file).toString(),
                            displayName = name.ifBlank { file.name },
                            sizeBytes = if (size > 0L) size else file.length(),
                            lastModifiedMs = if (mod > 0L) mod else file.lastModified()
                        )
                    }
                }
            }
        }

        // 2. Recursive filesystem walk (catches PDFs not yet indexed by MediaStore)
        runCatching {
            val root = Environment.getExternalStorageDirectory()
            if (root != null && root.exists()) {
                scanDirectory(root, foundByPath, depth = 0, maxDepth = 7)
            }
        }

        foundByPath.values.sortedByDescending { it.lastModifiedMs }
    }

    private fun scanDirectory(
        dir: File,
        found: MutableMap<String, ScannedPdf>,
        depth: Int,
        maxDepth: Int
    ) {
        if (depth > maxDepth) return
        val name = dir.name
        if (depth > 0 && name.startsWith(".")) return
        if (name.equals("Android", ignoreCase = true) && depth == 1) {
            // Only inspect Android/media (WhatsApp, Telegram etc.); skip Android/data & obb
            val mediaDir = File(dir, "media")
            if (mediaDir.exists() && mediaDir.isDirectory) {
                scanDirectory(mediaDir, found, depth + 1, maxDepth)
            }
            return
        }

        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.isDirectory) {
                scanDirectory(child, found, depth + 1, maxDepth)
            } else if (child.isFile && child.name.endsWith(".pdf", ignoreCase = true) && child.length() > 0L) {
                val canonical = runCatching { child.canonicalPath }.getOrDefault(child.absolutePath)
                if (canonical !in found) {
                    found[canonical] = ScannedPdf(
                        filePath = canonical,
                        uriString = Uri.fromFile(child).toString(),
                        displayName = child.name,
                        sizeBytes = child.length(),
                        lastModifiedMs = child.lastModified()
                    )
                }
            }
        }
    }
}
