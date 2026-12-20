package app.orvi.pdfreader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * Minimal, compact, Material You-aware slider with:
 * - Thin, fully rounded active & inactive tracks
 * - Small circular thumb with fluid spring scale + halo while dragging
 * - Floating value indicator pill above the thumb during drag
 */
@Composable
fun PremiumSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trackHeight: Dp = 4.dp,
    onValueChangeFinished: (() -> Unit)? = null,
    valueLabel: ((Float) -> String)? = null
) {
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var isPressing by remember { mutableStateOf(false) }
    var bubbleWidthPx by remember { mutableStateOf(0) }

    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentRange by rememberUpdatedState(valueRange)

    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val rawFraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    // Use instant fraction during drag for crisp response, smooth animation otherwise
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (isDragging) Spring.StiffnessHigh else Spring.StiffnessMediumLow
        ),
        label = "slider_fraction"
    )
    val active = isDragging || isPressing

    val thumbRadius by animateDpAsState(
        targetValue = if (active) 9.dp else 7.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "slider_thumb_radius"
    )
    val haloRadius by animateDpAsState(
        targetValue = if (active) 17.dp else 7.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "slider_halo_radius"
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (active) 0.20f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "slider_halo_alpha"
    )
    val trackHeightAnimated by animateDpAsState(
        targetValue = if (active) trackHeight + 1.dp else trackHeight,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "slider_track_height"
    )

    val activeColor = if (enabled) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
    }
    val inactiveColor = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    }
    val thumbColor = activeColor
    val thumbRingColor = MaterialTheme.colorScheme.surface
    val indicatorBg = MaterialTheme.colorScheme.primaryContainer
    val indicatorFg = MaterialTheme.colorScheme.onPrimaryContainer

    val horizontalPad = 10.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = { offset ->
                        isPressing = true
                        val padPx = with(density) { horizontalPad.toPx() }
                        val usable = (size.width - 2f * padPx).coerceAtLeast(1f)
                        val f = ((offset.x - padPx) / usable).coerceIn(0f, 1f)
                        val next = currentRange.start + f * (currentRange.endInclusive - currentRange.start)
                        currentOnValueChange(next)
                        tryAwaitRelease()
                        isPressing = false
                        currentOnFinished?.invoke()
                    }
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val padPx = with(density) { horizontalPad.toPx() }
                        val usable = (size.width - 2f * padPx).coerceAtLeast(1f)
                        val f = ((offset.x - padPx) / usable).coerceIn(0f, 1f)
                        val next = currentRange.start + f * (currentRange.endInclusive - currentRange.start)
                        currentOnValueChange(next)
                    },
                    onDragEnd = {
                        isDragging = false
                        currentOnFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                        currentOnFinished?.invoke()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val padPx = with(density) { horizontalPad.toPx() }
                        val usable = (size.width - 2f * padPx).coerceAtLeast(1f)
                        val f = ((change.position.x - padPx) / usable).coerceIn(0f, 1f)
                        val next = currentRange.start + f * (currentRange.endInclusive - currentRange.start)
                        currentOnValueChange(next)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val totalWidthPx = with(density) { maxWidth.toPx() }
        val padPx = with(density) { horizontalPad.toPx() }
        val usableWidthPx = (totalWidthPx - 2f * padPx).coerceAtLeast(1f)
        val thumbCenterXPx = padPx + usableWidthPx * animatedFraction

        // Track + Halo + Small Circular Thumb
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
        ) {
            val centerY = size.height / 2f
            val tHeight = trackHeightAnimated.toPx()
            val corner = CornerRadius(tHeight / 2f, tHeight / 2f)
            val startX = padPx
            val endX = size.width - padPx
            val activeEndX = startX + (endX - startX) * animatedFraction

            // Subtle inactive track (fully rounded)
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(startX, centerY - tHeight / 2f),
                size = Size((endX - startX).coerceAtLeast(0f), tHeight),
                cornerRadius = corner
            )

            // Smooth accent-colored active progress track
            val activeWidth = (activeEndX - startX).coerceAtLeast(0f)
            if (activeWidth > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(startX, centerY - tHeight / 2f),
                    size = Size(activeWidth, tHeight),
                    cornerRadius = corner
                )
            }

            // Soft drag halo
            if (haloAlpha > 0.01f) {
                drawCircle(
                    color = activeColor.copy(alpha = haloAlpha),
                    radius = haloRadius.toPx(),
                    center = Offset(activeEndX, centerY)
                )
            }

            // Crisp surface ring behind thumb for subtle separation
            val r = thumbRadius.toPx()
            drawCircle(
                color = thumbRingColor,
                radius = r + 1.5.dp.toPx(),
                center = Offset(activeEndX, centerY)
            )
            // Small circular accent thumb
            drawCircle(
                color = thumbColor,
                radius = r,
                center = Offset(activeEndX, centerY)
            )
        }

        // Floating value indicator bubble above thumb while dragging/pressing
        if (valueLabel != null) {
            val labelText = valueLabel(value)
            val minBubbleX = 0f
            val maxBubbleX = (totalWidthPx - bubbleWidthPx).coerceAtLeast(0f)
            val desiredX = (thumbCenterXPx - bubbleWidthPx / 2f).coerceIn(minBubbleX, maxBubbleX)
            val offsetYPx = with(density) { (-38).dp.roundToPx() }

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(10f)
                    .offset { IntOffset(desiredX.roundToInt(), offsetYPx) }
                    .onSizeChanged { bubbleWidthPx = it.width }
            ) {
                AnimatedVisibility(
                    visible = active,
                    enter = fadeIn(spring(stiffness = Spring.StiffnessHigh)) +
                        scaleIn(
                            initialScale = 0.72f,
                            transformOrigin = TransformOrigin(0.5f, 1f),
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ),
                    exit = fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                        scaleOut(
                            targetScale = 0.72f,
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        )
                ) {
                    Surface(
                        color = indicatorBg,
                        shape = CircleShape,
                        shadowElevation = 4.dp,
                        modifier = Modifier.wrapContentSize()
                    ) {
                        Text(
                            text = labelText,
                            color = indicatorFg,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
