package app.orvi.pdfreader.data

import kotlinx.serialization.Serializable

@Serializable
enum class ReadingMode(val label: String) {
    VERTICAL("Vertical Scroll"),
    HORIZONTAL("Horizontal Pages")
}

@Serializable
enum class ColorMode(val label: String) {
    NORMAL("Normal"),
    NIGHT("Night (Inverted)"),
    SEPIA("Sepia"),
    GRAYSCALE("Grayscale")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

@Serializable
enum class OrientationMode(val label: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

@Serializable
enum class SortOrder(val label: String) {
    RECENT("Recently Opened"),
    NAME("Name (A–Z)")
}

@Serializable
data class PdfBookmark(
    val pageIndex: Int,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class PdfDocumentRecord(
    val uri: String,
    val displayName: String,
    val sizeBytes: Long = 0L,
    val pageCount: Int = 0,
    val lastPageIndex: Int = 0,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val bookmarks: List<PdfBookmark> = emptyList(),
    val readingMode: ReadingMode? = null,
    val colorMode: ColorMode? = null
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultReadingMode: ReadingMode = ReadingMode.VERTICAL,
    val defaultColorMode: ColorMode = ColorMode.NORMAL,
    val keepScreenOn: Boolean = true,
    val showPageNumberPill: Boolean = true,
    val dynamicColors: Boolean = true,
    val sortOrder: SortOrder = SortOrder.RECENT
)
