package com.example.model

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

object GeometryMath {

    fun toPixel(point: NormalizedPoint, widthPx: Float, heightPx: Float): Offset =
        Offset(point.x * widthPx, point.y * heightPx)

    fun toNormalized(offset: Offset, widthPx: Float, heightPx: Float): NormalizedPoint =
        NormalizedPoint(
            x = (offset.x / max(widthPx, 1f)).coerceIn(0f, 1f),
            y = (offset.y / max(heightPx, 1f)).coerceIn(0f, 1f),
        )

    /**
     * Returns the acute angle in degrees [0..90] between the line segment and horizontal.
     */
    fun lineSlopeAngleDegrees(
        p1: NormalizedPoint,
        p2: NormalizedPoint,
        widthPx: Float,
        heightPx: Float,
    ): Float {
        val dx = abs((p2.x - p1.x) * widthPx)
        val dy = abs((p2.y - p1.y) * heightPx)
        if (dx < 0.001f && dy < 0.001f) return 0f
        return (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
    }

    /**
     * Returns the interior angle in degrees [0..180] formed by armA -> vertex -> armB.
     */
    fun threePointAngleDegrees(
        armA: NormalizedPoint,
        vertex: NormalizedPoint,
        armB: NormalizedPoint,
        widthPx: Float,
        heightPx: Float,
    ): Float {
        val v1x = (armA.x - vertex.x) * widthPx
        val v1y = (armA.y - vertex.y) * heightPx
        val v2x = (armB.x - vertex.x) * widthPx
        val v2y = (armB.y - vertex.y) * heightPx
        val mag1 = hypot(v1x.toDouble(), v1y.toDouble())
        val mag2 = hypot(v2x.toDouble(), v2y.toDouble())
        if (mag1 < 1e-4 || mag2 < 1e-4) return 0f
        val cosTheta = ((v1x * v2x + v1y * v2y) / (mag1 * mag2)).coerceIn(-1.0, 1.0)
        return (acos(cosTheta) * 180.0 / PI).toFloat()
    }

    /**
     * Computes sweep parameters (startAngleDeg, sweepAngleDeg) for drawing an interior arc wedge.
     */
    fun angleArcSweep(
        armA: NormalizedPoint,
        vertex: NormalizedPoint,
        armB: NormalizedPoint,
        widthPx: Float,
        heightPx: Float,
    ): Pair<Float, Float> {
        val a1 = atan2(
            ((armA.y - vertex.y) * heightPx).toDouble(),
            ((armA.x - vertex.x) * widthPx).toDouble(),
        ) * 180.0 / PI
        val a2 = atan2(
            ((armB.y - vertex.y) * heightPx).toDouble(),
            ((armB.x - vertex.x) * widthPx).toDouble(),
        ) * 180.0 / PI
        var diff = a2 - a1
        while (diff <= -180.0) diff += 360.0
        while (diff > 180.0) diff -= 360.0
        return a1.toFloat() to diff.toFloat()
    }

    fun snapPlumbEnd(
        start: NormalizedPoint,
        current: NormalizedPoint,
        widthPx: Float,
        heightPx: Float,
    ): NormalizedPoint {
        val dx = abs((current.x - start.x) * widthPx)
        val dy = abs((current.y - start.y) * heightPx)
        return if (dy >= dx) {
            NormalizedPoint(start.x, current.y)
        } else {
            NormalizedPoint(current.x, start.y)
        }
    }

    fun distancePointToSegment(p: Offset, a: Offset, b: Offset): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lenSq = abx * abx + aby * aby
        if (lenSq < 1e-4f) return hypot((p.x - a.x).toDouble(), (p.y - a.y).toDouble()).toFloat()
        val t = (((p.x - a.x) * abx + (p.y - a.y) * aby) / lenSq).coerceIn(0f, 1f)
        val projX = a.x + t * abx
        val projY = a.y + t * aby
        return hypot((p.x - projX).toDouble(), (p.y - projY).toDouble()).toFloat()
    }

    /**
     * Checks if a touch point hits any draggable control handle of the selected annotation.
     * Returns the index of the handle point or -1.
     */
    fun hitTestHandle(
        annotation: AnnotationItem,
        touchPx: Offset,
        widthPx: Float,
        heightPx: Float,
        tolerancePx: Float,
    ): Int {
        if (annotation.type == AnnotationType.FREEHAND) return -1
        var bestIndex = -1
        var bestDist = tolerancePx
        annotation.points.forEachIndexed { idx, pt ->
            val px = toPixel(pt, widthPx, heightPx)
            val dist = hypot((touchPx.x - px.x).toDouble(), (touchPx.y - px.y).toDouble()).toFloat()
            if (dist <= bestDist) {
                bestDist = dist
                bestIndex = idx
            }
        }
        return bestIndex
    }

    /**
     * Finds the topmost annotation near [touchPx] within [tolerancePx].
     */
    fun hitTestAnnotation(
        annotations: List<AnnotationItem>,
        touchPx: Offset,
        widthPx: Float,
        heightPx: Float,
        tolerancePx: Float,
    ): AnnotationItem? {
        for (item in annotations.asReversed()) {
            val hit = when (item.type) {
                AnnotationType.LINE, AnnotationType.PLUMB -> {
                    if (item.points.size >= 2) {
                        val a = toPixel(item.points[0], widthPx, heightPx)
                        val b = toPixel(item.points[1], widthPx, heightPx)
                        distancePointToSegment(touchPx, a, b) <= tolerancePx
                    } else false
                }
                AnnotationType.ANGLE -> {
                    if (item.points.size >= 3) {
                        val a = toPixel(item.points[0], widthPx, heightPx)
                        val v = toPixel(item.points[1], widthPx, heightPx)
                        val b = toPixel(item.points[2], widthPx, heightPx)
                        distancePointToSegment(touchPx, a, v) <= tolerancePx ||
                            distancePointToSegment(touchPx, v, b) <= tolerancePx
                    } else false
                }
                AnnotationType.CIRCLE -> {
                    if (item.points.size >= 2) {
                        val center = toPixel(item.points[0], widthPx, heightPx)
                        val edge = toPixel(item.points[1], widthPx, heightPx)
                        val radius = hypot((edge.x - center.x).toDouble(), (edge.y - center.y).toDouble()).toFloat()
                        val touchDist = hypot((touchPx.x - center.x).toDouble(), (touchPx.y - center.y).toDouble()).toFloat()
                        abs(touchDist - radius) <= tolerancePx || touchDist <= tolerancePx
                    } else false
                }
                AnnotationType.BOX -> {
                    if (item.points.size >= 2) {
                        val p1 = toPixel(item.points[0], widthPx, heightPx)
                        val p2 = toPixel(item.points[1], widthPx, heightPx)
                        val left = min(p1.x, p2.x)
                        val right = max(p1.x, p2.x)
                        val top = min(p1.y, p2.y)
                        val bottom = max(p1.y, p2.y)
                        val tl = Offset(left, top)
                        val tr = Offset(right, top)
                        val bl = Offset(left, bottom)
                        val br = Offset(right, bottom)
                        distancePointToSegment(touchPx, tl, tr) <= tolerancePx ||
                            distancePointToSegment(touchPx, tr, br) <= tolerancePx ||
                            distancePointToSegment(touchPx, br, bl) <= tolerancePx ||
                            distancePointToSegment(touchPx, bl, tl) <= tolerancePx
                    } else false
                }
                AnnotationType.FREEHAND -> {
                    item.points.zipWithNext().any { (p1, p2) ->
                        distancePointToSegment(
                            touchPx,
                            toPixel(p1, widthPx, heightPx),
                            toPixel(p2, widthPx, heightPx),
                        ) <= tolerancePx
                    }
                }
            }
            if (hit) return item
        }
        return null
    }

    fun translateAnnotation(
        item: AnnotationItem,
        deltaNormalizedX: Float,
        deltaNormalizedY: Float,
    ): AnnotationItem {
        val moved = item.points.map { pt ->
            NormalizedPoint(
                x = (pt.x + deltaNormalizedX).coerceIn(0.01f, 0.99f),
                y = (pt.y + deltaNormalizedY).coerceIn(0.01f, 0.99f),
            )
        }
        return item.copy(points = moved)
    }

    fun formatTimecode(positionMs: Long): String {
        val clamped = max(0L, positionMs)
        val totalSeconds = clamped / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val hundredths = (clamped % 1000L) / 10L
        return "%02d:%02d.%02d".format(minutes, seconds, hundredths)
    }
}
