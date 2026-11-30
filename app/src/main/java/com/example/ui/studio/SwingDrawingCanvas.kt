package com.example.ui.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnnotationItem
import com.example.model.AnnotationType
import com.example.model.DrawingTool
import com.example.model.GeometryMath
import com.example.model.NormalizedPoint
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

@Composable
fun SwingDrawingCanvas(
    annotations: List<AnnotationItem>,
    overlaysVisible: Boolean,
    activeTool: DrawingTool,
    activeColorArgb: Long,
    activeStrokeWidthDp: Float,
    activeDashed: Boolean,
    selectedAnnotationId: String?,
    pendingAnglePoints: List<NormalizedPoint>,
    onAddAnnotation: (AnnotationItem) -> Unit,
    onUpdateAnnotation: (AnnotationItem, Boolean) -> Unit,
    onSelectAnnotation: (String?) -> Unit,
    onAnglePointTapped: (NormalizedPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val hitTolerancePx = with(density) { 28.dp.toPx() }

    val latestAnnotations by rememberUpdatedState(annotations)
    val latestTool by rememberUpdatedState(activeTool)
    val latestColor by rememberUpdatedState(activeColorArgb)
    val latestStroke by rememberUpdatedState(activeStrokeWidthDp)
    val latestDashed by rememberUpdatedState(activeDashed)
    val latestSelectedId by rememberUpdatedState(selectedAnnotationId)

    var draftAnnotation by remember { mutableStateOf<AnnotationItem?>(null) }
    var dragTargetId by remember { mutableStateOf<String?>(null) }
    var dragHandleIndex by remember { mutableStateOf(-1) }
    var dragWorkingCopy by remember { mutableStateOf<AnnotationItem?>(null) }
    var lastDragPx by remember { mutableStateOf(Offset.Zero) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("swing_drawing_canvas")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val norm = GeometryMath.toNormalized(offset, w, h)
                    when (latestTool) {
                        DrawingTool.ANGLE -> {
                            onAnglePointTapped(norm)
                        }
                        DrawingTool.PLUMB -> {
                            // Single tap drops a crisp full-height vertical plumb line at x
                            onAddAnnotation(
                                AnnotationItem(
                                    type = AnnotationType.PLUMB,
                                    points = listOf(
                                        NormalizedPoint(norm.x, 0.14f),
                                        NormalizedPoint(norm.x, 0.88f),
                                    ),
                                    colorArgb = latestColor,
                                    strokeWidthDp = latestStroke,
                                    dashed = true,
                                    showMeasurement = false,
                                ),
                            )
                        }
                        DrawingTool.SELECT -> {
                            val hit = GeometryMath.hitTestAnnotation(
                                annotations = latestAnnotations,
                                touchPx = offset,
                                widthPx = w,
                                heightPx = h,
                                tolerancePx = hitTolerancePx,
                            )
                            onSelectAnnotation(hit?.id)
                        }
                        else -> Unit
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val startNorm = GeometryMath.toNormalized(startOffset, w, h)
                        lastDragPx = startOffset

                        when (latestTool) {
                            DrawingTool.SELECT -> {
                                // First check handles on currently selected annotation
                                val selected = latestAnnotations.find { it.id == latestSelectedId }
                                val handleIdx = selected?.let {
                                    GeometryMath.hitTestHandle(it, startOffset, w, h, hitTolerancePx)
                                } ?: -1

                                if (selected != null && handleIdx >= 0) {
                                    dragTargetId = selected.id
                                    dragHandleIndex = handleIdx
                                    dragWorkingCopy = selected
                                } else {
                                    val hit = GeometryMath.hitTestAnnotation(
                                        annotations = latestAnnotations,
                                        touchPx = startOffset,
                                        widthPx = w,
                                        heightPx = h,
                                        tolerancePx = hitTolerancePx,
                                    )
                                    if (hit != null) {
                                        onSelectAnnotation(hit.id)
                                        val hitHandle = GeometryMath.hitTestHandle(hit, startOffset, w, h, hitTolerancePx)
                                        dragTargetId = hit.id
                                        dragHandleIndex = hitHandle
                                        dragWorkingCopy = hit
                                    } else {
                                        onSelectAnnotation(null)
                                        dragTargetId = null
                                        dragHandleIndex = -1
                                        dragWorkingCopy = null
                                    }
                                }
                            }
                            DrawingTool.LINE -> {
                                draftAnnotation = AnnotationItem(
                                    type = AnnotationType.LINE,
                                    points = listOf(startNorm, startNorm),
                                    colorArgb = latestColor,
                                    strokeWidthDp = latestStroke,
                                    dashed = latestDashed,
                                )
                            }
                            DrawingTool.CIRCLE -> {
                                draftAnnotation = AnnotationItem(
                                    type = AnnotationType.CIRCLE,
                                    points = listOf(startNorm, startNorm),
                                    colorArgb = latestColor,
                                    strokeWidthDp = latestStroke,
                                    dashed = latestDashed,
                                    showMeasurement = false,
                                )
                            }
                            DrawingTool.BOX -> {
                                draftAnnotation = AnnotationItem(
                                    type = AnnotationType.BOX,
                                    points = listOf(startNorm, startNorm),
                                    colorArgb = latestColor,
                                    strokeWidthDp = latestStroke,
                                    dashed = latestDashed,
                                    showMeasurement = false,
                                )
                            }
                            DrawingTool.PLUMB -> {
                                draftAnnotation = AnnotationItem(
                                    type = AnnotationType.PLUMB,
                                    points = listOf(startNorm, startNorm),
                                    colorArgb = latestColor,
                                    strokeWidthDp = latestStroke,
                                    dashed = true,
                                    showMeasurement = false,
                                )
                            }
                            DrawingTool.FREEHAND -> {
                                draftAnnotation = AnnotationItem(
                                    type = AnnotationType.FREEHAND,
                                    points = listOf(startNorm),
                                    colorArgb = latestColor,
                                    strokeWidthDp = latestStroke,
                                    dashed = false,
                                    showMeasurement = false,
                                )
                            }
                            DrawingTool.ANGLE -> Unit
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val currentPx = change.position
                        val currentNorm = GeometryMath.toNormalized(currentPx, w, h)

                        if (latestTool == DrawingTool.SELECT) {
                            val working = dragWorkingCopy ?: return@detectDragGestures
                            val updated = if (dragHandleIndex >= 0 && dragHandleIndex < working.points.size) {
                                val mutablePts = working.points.toMutableList()
                                if (working.type == AnnotationType.PLUMB && working.points.size == 2) {
                                    val anchor = working.points[1 - dragHandleIndex]
                                    mutablePts[dragHandleIndex] = GeometryMath.snapPlumbEnd(anchor, currentNorm, w, h)
                                } else {
                                    mutablePts[dragHandleIndex] = currentNorm
                                }
                                working.copy(points = mutablePts)
                            } else {
                                GeometryMath.translateAnnotation(
                                    item = working,
                                    deltaNormalizedX = dragAmount.x / w,
                                    deltaNormalizedY = dragAmount.y / h,
                                )
                            }
                            dragWorkingCopy = updated
                            onUpdateAnnotation(updated, false)
                            lastDragPx = currentPx
                        } else {
                            val draft = draftAnnotation ?: return@detectDragGestures
                            draftAnnotation = when (draft.type) {
                                AnnotationType.LINE, AnnotationType.CIRCLE, AnnotationType.BOX -> {
                                    draft.copy(points = listOf(draft.points.first(), currentNorm))
                                }
                                AnnotationType.PLUMB -> {
                                    val snapped = GeometryMath.snapPlumbEnd(draft.points.first(), currentNorm, w, h)
                                    draft.copy(points = listOf(draft.points.first(), snapped))
                                }
                                AnnotationType.FREEHAND -> {
                                    val lastPt = draft.points.last()
                                    val lastPx = GeometryMath.toPixel(lastPt, w, h)
                                    val dist = hypot((currentPx.x - lastPx.x).toDouble(), (currentPx.y - lastPx.y).toDouble())
                                    if (dist >= 6.0) {
                                        draft.copy(points = draft.points + currentNorm)
                                    } else {
                                        draft
                                    }
                                }
                                AnnotationType.ANGLE -> draft
                            }
                        }
                    },
                    onDragEnd = {
                        if (latestTool == DrawingTool.SELECT) {
                            dragWorkingCopy?.let { onUpdateAnnotation(it, true) }
                            dragTargetId = null
                            dragHandleIndex = -1
                            dragWorkingCopy = null
                        } else {
                            val finished = draftAnnotation
                            draftAnnotation = null
                            if (finished != null && isValidFinishedShape(finished, size)) {
                                onAddAnnotation(finished)
                            }
                        }
                    },
                    onDragCancel = {
                        draftAnnotation = null
                        dragTargetId = null
                        dragHandleIndex = -1
                        dragWorkingCopy = null
                    },
                )
            },
    ) {
        if (!overlaysVisible) return@Canvas

        // Draw committed annotations
        annotations.forEach { item ->
            val isSelected = item.id == selectedAnnotationId
            drawAnnotationItem(
                item = item,
                isSelected = isSelected,
                textMeasurer = textMeasurer,
            )
        }

        // Draw live drag preview
        draftAnnotation?.let { draft ->
            drawAnnotationItem(
                item = draft,
                isSelected = true,
                textMeasurer = textMeasurer,
            )
        }

        // Draw in-progress 3-point angle taps
        if (pendingAnglePoints.isNotEmpty()) {
            val activeColor = Color(activeColorArgb)
            val strokePx = activeStrokeWidthDp.dp.toPx()
            val pts = pendingAnglePoints.map { GeometryMath.toPixel(it, size.width, size.height) }
            if (pts.size >= 2) {
                drawLine(
                    color = activeColor,
                    start = pts[0],
                    end = pts[1],
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }
            pts.forEachIndexed { index, px ->
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = 16.dp.toPx(),
                    center = px,
                )
                drawCircle(
                    color = Color.White,
                    radius = 6.dp.toPx(),
                    center = px,
                )
                drawCircle(
                    color = activeColor,
                    radius = 4.dp.toPx(),
                    center = px,
                )
                val tag = if (index == 0) "A" else "V"
                drawTelemetryPill(
                    center = Offset(px.x, px.y - 20.dp.toPx()),
                    text = tag,
                    accentColor = activeColor,
                    textMeasurer = textMeasurer,
                )
            }
        }
    }
}

private fun isValidFinishedShape(item: AnnotationItem, canvasSize: IntSize): Boolean {
    val w = canvasSize.width.toFloat().coerceAtLeast(1f)
    val h = canvasSize.height.toFloat().coerceAtLeast(1f)
    return when (item.type) {
        AnnotationType.FREEHAND -> item.points.size >= 3
        AnnotationType.ANGLE -> item.points.size >= 3
        else -> {
            if (item.points.size < 2) return false
            val p1 = GeometryMath.toPixel(item.points[0], w, h)
            val p2 = GeometryMath.toPixel(item.points[1], w, h)
            hypot((p2.x - p1.x).toDouble(), (p2.y - p1.y).toDouble()) >= 14.0
        }
    }
}

private fun DrawScope.drawAnnotationItem(
    item: AnnotationItem,
    isSelected: Boolean,
    textMeasurer: TextMeasurer,
) {
    val color = Color(item.colorArgb)
    val strokePx = item.strokeWidthDp.dp.toPx()
    val dashEffect = if (item.dashed) {
        PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx()), 0f)
    } else {
        null
    }
    val glowColor = color.copy(alpha = if (isSelected) 0.42f else 0.18f)

    when (item.type) {
        AnnotationType.LINE, AnnotationType.PLUMB -> {
            if (item.points.size < 2) return
            val a = GeometryMath.toPixel(item.points[0], size.width, size.height)
            val b = GeometryMath.toPixel(item.points[1], size.width, size.height)

            // Outer laser halo
            drawLine(
                color = glowColor,
                start = a,
                end = b,
                strokeWidth = strokePx * 2.8f,
                cap = StrokeCap.Round,
            )
            // Crisp laser core
            drawLine(
                color = color,
                start = a,
                end = b,
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
                pathEffect = dashEffect,
            )

            // Subtle endpoint ticks
            drawCircle(color, radius = strokePx * 1.15f, center = a)
            drawCircle(color, radius = strokePx * 1.15f, center = b)

            // Measurement / label badge
            if (item.type == AnnotationType.LINE && item.showMeasurement) {
                val deg = GeometryMath.lineSlopeAngleDegrees(item.points[0], item.points[1], size.width, size.height)
                val badgeText = item.label?.let { "$it · ${"%.1f".format(deg)}°" } ?: "${"%.1f".format(deg)}°"
                drawTelemetryPill(
                    center = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f - 16.dp.toPx()),
                    text = badgeText,
                    accentColor = color,
                    textMeasurer = textMeasurer,
                )
            } else if (!item.label.isNullOrBlank()) {
                drawTelemetryPill(
                    center = Offset((a.x + b.x) / 2f, min(a.y, b.y) - 14.dp.toPx()),
                    text = item.label,
                    accentColor = color,
                    textMeasurer = textMeasurer,
                )
            }
        }

        AnnotationType.ANGLE -> {
            if (item.points.size < 3) return
            val a = GeometryMath.toPixel(item.points[0], size.width, size.height)
            val v = GeometryMath.toPixel(item.points[1], size.width, size.height)
            val b = GeometryMath.toPixel(item.points[2], size.width, size.height)

            val (startDeg, sweepDeg) = GeometryMath.angleArcSweep(
                item.points[0], item.points[1], item.points[2], size.width, size.height,
            )
            val arm1Len = hypot((a.x - v.x).toDouble(), (a.y - v.y).toDouble()).toFloat()
            val arm2Len = hypot((b.x - v.x).toDouble(), (b.y - v.y).toDouble()).toFloat()
            val arcRadius = min(arm1Len, arm2Len).coerceIn(24.dp.toPx(), 54.dp.toPx())

            // Shaded angle sector wedge
            drawArc(
                color = color.copy(alpha = 0.22f),
                startAngle = startDeg,
                sweepAngle = sweepDeg,
                useCenter = true,
                topLeft = Offset(v.x - arcRadius, v.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
            )
            drawArc(
                color = color,
                startAngle = startDeg,
                sweepAngle = sweepDeg,
                useCenter = false,
                topLeft = Offset(v.x - arcRadius, v.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = strokePx * 0.75f, cap = StrokeCap.Round),
            )

            // Arms
            drawLine(glowColor, a, v, strokeWidth = strokePx * 2.5f, cap = StrokeCap.Round)
            drawLine(glowColor, v, b, strokeWidth = strokePx * 2.5f, cap = StrokeCap.Round)
            drawLine(color, a, v, strokeWidth = strokePx, cap = StrokeCap.Round, pathEffect = dashEffect)
            drawLine(color, v, b, strokeWidth = strokePx, cap = StrokeCap.Round, pathEffect = dashEffect)

            drawCircle(Color.White, radius = strokePx * 1.4f, center = v)
            drawCircle(color, radius = strokePx * 0.9f, center = v)

            val angleDeg = GeometryMath.threePointAngleDegrees(
                item.points[0], item.points[1], item.points[2], size.width, size.height,
            )
            val labelText = item.label?.let { "$it · ${"%.1f".format(angleDeg)}°" } ?: "${"%.1f".format(angleDeg)}°"
            drawTelemetryPill(
                center = Offset(v.x, v.y - arcRadius - 14.dp.toPx()),
                text = labelText,
                accentColor = color,
                textMeasurer = textMeasurer,
            )
        }

        AnnotationType.CIRCLE -> {
            if (item.points.size < 2) return
            val center = GeometryMath.toPixel(item.points[0], size.width, size.height)
            val edge = GeometryMath.toPixel(item.points[1], size.width, size.height)
            val radius = hypot((edge.x - center.x).toDouble(), (edge.y - center.y).toDouble()).toFloat()

            drawCircle(
                color = color.copy(alpha = 0.08f),
                radius = radius,
                center = center,
            )
            drawCircle(
                color = glowColor,
                radius = radius,
                center = center,
                style = Stroke(width = strokePx * 2.4f),
            )
            drawCircle(
                color = color,
                radius = radius,
                center = center,
                style = Stroke(width = strokePx, pathEffect = dashEffect),
            )
            // Tiny center crosshair
            val cross = 5.dp.toPx()
            drawLine(color.copy(alpha = 0.65f), Offset(center.x - cross, center.y), Offset(center.x + cross, center.y), 1.5.dp.toPx())
            drawLine(color.copy(alpha = 0.65f), Offset(center.x, center.y - cross), Offset(center.x, center.y + cross), 1.5.dp.toPx())

            if (!item.label.isNullOrBlank()) {
                drawTelemetryPill(
                    center = Offset(center.x, center.y - radius - 14.dp.toPx()),
                    text = item.label,
                    accentColor = color,
                    textMeasurer = textMeasurer,
                )
            }
        }

        AnnotationType.BOX -> {
            if (item.points.size < 2) return
            val p1 = GeometryMath.toPixel(item.points[0], size.width, size.height)
            val p2 = GeometryMath.toPixel(item.points[1], size.width, size.height)
            val left = min(p1.x, p2.x)
            val top = min(p1.y, p2.y)
            val rectSize = Size(max(1f, max(p1.x, p2.x) - left), max(1f, max(p1.y, p2.y) - top))

            drawRect(
                color = color.copy(alpha = 0.08f),
                topLeft = Offset(left, top),
                size = rectSize,
            )
            drawRect(
                color = glowColor,
                topLeft = Offset(left, top),
                size = rectSize,
                style = Stroke(width = strokePx * 2.2f),
            )
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = rectSize,
                style = Stroke(width = strokePx, pathEffect = dashEffect),
            )

            if (!item.label.isNullOrBlank()) {
                drawTelemetryPill(
                    center = Offset(left + rectSize.width / 2f, top - 14.dp.toPx()),
                    text = item.label,
                    accentColor = color,
                    textMeasurer = textMeasurer,
                )
            }
        }

        AnnotationType.FREEHAND -> {
            if (item.points.size < 2) return
            val path = Path()
            val first = GeometryMath.toPixel(item.points.first(), size.width, size.height)
            path.moveTo(first.x, first.y)
            for (i in 1 until item.points.size) {
                val prev = GeometryMath.toPixel(item.points[i - 1], size.width, size.height)
                val curr = GeometryMath.toPixel(item.points[i], size.width, size.height)
                val mid = Offset((prev.x + curr.x) / 2f, (prev.y + curr.y) / 2f)
                path.quadraticTo(prev.x, prev.y, mid.x, mid.y)
            }
            val last = GeometryMath.toPixel(item.points.last(), size.width, size.height)
            path.lineTo(last.x, last.y)

            drawPath(
                path = path,
                color = glowColor,
                style = Stroke(width = strokePx * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }

    // Draw interactive circular grab handles when selected
    if (isSelected && item.type != AnnotationType.FREEHAND) {
        item.points.forEach { pt ->
            val px = GeometryMath.toPixel(pt, size.width, size.height)
            drawCircle(color = color.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = px)
            drawCircle(color = Color.White, radius = 7.dp.toPx(), center = px)
            drawCircle(color = color, radius = 4.5.dp.toPx(), center = px)
        }
    }
}

private fun DrawScope.drawTelemetryPill(
    center: Offset,
    text: String,
    accentColor: Color,
    textMeasurer: TextMeasurer,
) {
    val style = TextStyle(
        color = Color(0xFFF4F8F5),
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
    )
    val layout = textMeasurer.measure(text = text, style = style)
    val padH = 7.dp.toPx()
    val padV = 3.5.dp.toPx()
    val pillW = layout.size.width + padH * 2f
    val pillH = layout.size.height + padV * 2f

    val clampedX = center.x.coerceIn(pillW / 2f + 6.dp.toPx(), size.width - pillW / 2f - 6.dp.toPx())
    val clampedY = center.y.coerceIn(pillH / 2f + 6.dp.toPx(), size.height - pillH / 2f - 6.dp.toPx())
    val topLeft = Offset(clampedX - pillW / 2f, clampedY - pillH / 2f)

    drawRoundRect(
        color = Color(0xD90A110E),
        topLeft = topLeft,
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
    )
    drawRoundRect(
        color = accentColor.copy(alpha = 0.85f),
        topLeft = topLeft,
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
        style = Stroke(width = 1.2.dp.toPx()),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(topLeft.x + padH, topLeft.y + padV),
    )
}
