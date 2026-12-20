package app.orvi.pdfreader.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import app.orvi.pdfreader.data.ColorMode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = bytes.toDouble()
    var unitIdx = 0
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return "${DecimalFormat("#,##0.#").format(value)} ${units[unitIdx]}"
}

fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val diff = System.currentTimeMillis() - timestampMs
    val minutes = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L

    return when {
        abs(minutes) < 1L -> "Just now"
        minutes in 1L..59L -> "${minutes}m ago"
        hours in 1L..23L -> "${hours}h ago"
        days == 1L -> "Yesterday"
        days in 2L..6L -> "${days}d ago"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestampMs))
    }
}

fun formatDuration(seconds: Long): String {
    if (seconds < 60L) return "${seconds}s"
    val mins = seconds / 60L
    val hours = mins / 60L
    val remMins = mins % 60L
    return when {
        hours <= 0L -> "${mins}m"
        remMins == 0L -> "${hours}h"
        else -> "${hours}h ${remMins}m"
    }
}

fun colorFilterForMode(mode: ColorMode): ColorFilter? = when (mode) {
    ColorMode.NORMAL -> null
    ColorMode.NIGHT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.88f, 0f, 0f, 0f, 232f,
                0f, -0.88f, 0f, 0f, 232f,
                0f, 0f, -0.84f, 0f, 224f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    ColorMode.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.96f, 0f, 0f, 0f, 10f,
                0f, 0.90f, 0f, 0f, 4f,
                0f, 0f, 0.76f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    ColorMode.GRAYSCALE -> ColorFilter.colorMatrix(
        ColorMatrix().apply { setToSaturation(0f) }
    )
}

fun canvasBackgroundForMode(mode: ColorMode): Color = when (mode) {
    ColorMode.NORMAL -> Color(0xFFE2E8F0)
    ColorMode.NIGHT -> Color(0xFF0A0A0D)
    ColorMode.SEPIA -> Color(0xFFE6D9BC)
    ColorMode.GRAYSCALE -> Color(0xFFDFDFDF)
}
