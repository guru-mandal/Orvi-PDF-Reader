package app.orvi.pdfreader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.orvi.pdfreader.data.AnnotationStroke
import app.orvi.pdfreader.data.NormalizedPoint
import app.orvi.pdfreader.data.StickyNote
import app.orvi.pdfreader.data.StrokeTool
import java.util.UUID
import kotlin.math.roundToInt

enum class ActiveAnnotationTool {
    NONE,
    PEN,
    HIGHLIGHTER,
    NOTE
}

@Composable
fun AnnotationOverlay(
    pageIndex: Int,
    strokes: List<AnnotationStroke>,
    notes: List<StickyNote>,
    activeTool: ActiveAnnotationTool,
    activeColorArgb: Long,
    activeWidthRatio: Float,
    onAddStroke: (AnnotationStroke) -> Unit,
    onRequestAddNote: (pageIndex: Int, x: Float, y: Float) -> Unit,
    onTapNote: (StickyNote) -> Unit,
    modifier: Modifier = Modifier
) {
    val draftPoints = remember(pageIndex) { mutableStateListOf<NormalizedPoint>() }
    var isDrawing by remember(pageIndex) { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier) {
        val drawModifier = when (activeTool) {
            ActiveAnnotationTool.PEN, ActiveAnnotationTool.HIGHLIGHTER -> {
                Modifier.pointerInput(pageIndex, activeTool, activeColorArgb, activeWidthRatio) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            draftPoints.clear()
                            val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            draftPoints.add(NormalizedPoint(nx, ny))
                            isDrawing = true
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            draftPoints.add(NormalizedPoint(nx, ny))
                        },
                        onDragEnd = {
                            if (draftPoints.size >= 2) {
                                val tool = if (activeTool == ActiveAnnotationTool.HIGHLIGHTER) {
                                    StrokeTool.HIGHLIGHTER
                                } else {
                                    StrokeTool.PEN
                                }
                                onAddStroke(
                                    AnnotationStroke(
                                        id = UUID.randomUUID().toString(),
                                        pageIndex = pageIndex,
                                        tool = tool,
                                        colorArgb = activeColorArgb,
                                        widthRatio = activeWidthRatio,
                                        points = draftPoints.toList()
                                    )
                                )
                            }
                            draftPoints.clear()
                            isDrawing = false
                        },
                        onDragCancel = {
                            draftPoints.clear()
                            isDrawing = false
                        }
                    )
                }
            }
            ActiveAnnotationTool.NOTE -> {
                Modifier.pointerInput(pageIndex) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.04f, 0.96f)
                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0.04f, 0.96f)
                        onRequestAddNote(pageIndex, nx, ny)
                    }
                }
            }
            ActiveAnnotationTool.NONE -> Modifier
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(drawModifier)
        ) {
            val w = size.width
            val h = size.height

            for (stroke in strokes) {
                if (stroke.points.size < 2) continue
                val path = Path().apply {
                    moveTo(stroke.points.first().x * w, stroke.points.first().y * h)
                    for (i in 1 until stroke.points.size) {
                        lineTo(stroke.points[i].x * w, stroke.points[i].y * h)
                    }
                }
                val alpha = if (stroke.tool == StrokeTool.HIGHLIGHTER) 0.36f else 1f
                drawPath(
                    path = path,
                    color = Color(stroke.colorArgb.toInt()).copy(alpha = alpha),
                    style = Stroke(
                        width = (stroke.widthRatio * w).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            if (isDrawing && draftPoints.size >= 2) {
                val path = Path().apply {
                    moveTo(draftPoints.first().x * w, draftPoints.first().y * h)
                    for (i in 1 until draftPoints.size) {
                        lineTo(draftPoints[i].x * w, draftPoints[i].y * h)
                    }
                }
                val alpha = if (activeTool == ActiveAnnotationTool.HIGHLIGHTER) 0.36f else 1f
                drawPath(
                    path = path,
                    color = Color(activeColorArgb.toInt()).copy(alpha = alpha),
                    style = Stroke(
                        width = (activeWidthRatio * w).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        notes.forEach { note ->
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (note.x * widthPx).roundToInt() - 14.dp.roundToPx(),
                            (note.y * heightPx).roundToInt() - 14.dp.roundToPx()
                        )
                    }
                    .size(28.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(note.colorArgb.toInt()))
                    .border(1.5.dp, Color(0xFFB45309), CircleShape)
                    .clickable { onTapNote(note) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.StickyNote2,
                    contentDescription = "Note: ${note.text}",
                    tint = Color(0xFF78350F),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
