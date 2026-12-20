package app.orvi.pdfreader.data

import kotlinx.serialization.Serializable

@Serializable
enum class ReadingMode(val label: String) {
    VERTICAL("Vertical Scroll"),
    HORIZONTAL("Horizontal Pages"),
    REFLOW("Text Reflow")
}

@Serializable
enum class ColorMode(val label: String) {
    NORMAL("Normal"),
    NIGHT("Night"),
    SEPIA("Sepia"),
    GRAYSCALE("Grayscale")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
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
    NAME("Name (A–Z)"),
    PROGRESS("Most Progress")
}

@Serializable
enum class ReflowFontFamily(val label: String) {
    SERIF("Serif"),
    SANS("Sans"),
    MONO("Mono")
}

@Serializable
enum class StrokeTool {
    PEN,
    HIGHLIGHTER
}

@Serializable
data class NormalizedPoint(
    val x: Float,
    val y: Float
)

@Serializable
data class AnnotationStroke(
    val id: String,
    val pageIndex: Int,
    val tool: StrokeTool,
    val colorArgb: Long,
    val widthRatio: Float,
    val points: List<NormalizedPoint>
)

@Serializable
data class StickyNote(
    val id: String,
    val pageIndex: Int,
    val x: Float,
    val y: Float,
    val text: String,
    val colorArgb: Long = 0xFFFFF59D,
    val createdAt: Long = System.currentTimeMillis()
)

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
    val colorMode: ColorMode? = null,
    val isFavorite: Boolean = false,
    val collection: String? = null,
    val totalReadingSeconds: Long = 0L,
    val marginCrop: Boolean? = null,
    val strokes: List<AnnotationStroke> = emptyList(),
    val stickyNotes: List<StickyNote> = emptyList()
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultReadingMode: ReadingMode = ReadingMode.VERTICAL,
    val defaultColorMode: ColorMode = ColorMode.NORMAL,
    val keepScreenOn: Boolean = true,
    val showPageNumberPill: Boolean = true,
    val dynamicColors: Boolean = true,
    val sortOrder: SortOrder = SortOrder.RECENT,
    val volumeKeyNavigation: Boolean = false,
    val defaultMarginCrop: Boolean = false,
    val dualPageInLandscape: Boolean = false,
    val reflowFontSizeSp: Float = 17f,
    val reflowFontFamily: ReflowFontFamily = ReflowFontFamily.SERIF,
    val autoScrollSpeed: Float = 1.0f,
    val ttsSpeed: Float = 1.0f,
    val collections: List<String> = listOf("Books", "Study", "Work")
)

data class ReadingStats(
    val totalDocuments: Int,
    val finishedDocuments: Int,
    val favoritesCount: Int,
    val totalPagesRead: Int,
    val totalReadingSeconds: Long,
    val totalBookmarks: Int,
    val totalAnnotations: Int
)
