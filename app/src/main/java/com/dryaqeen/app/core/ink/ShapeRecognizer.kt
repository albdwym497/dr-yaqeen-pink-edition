package com.dryaqeen.app.core.ink

import com.dryaqeen.app.domain.model.ShapeType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class Point2D(val x: Float, val y: Float)

data class RecognizedShape(
    val type: ShapeType,
    val vertices: List<Point2D>,
    val confidence: Float,
)

/**
 * Pure Kotlin geometric shape recognizer converting freehand stylus strokes into
 * straight lines, arrows, circles, rectangles, or triangles.
 * Preserves the original stroke so the student can accept or revert to hand-drawn ink.
 */
object ShapeRecognizer {

    fun recognize(rawPoints: List<Point2D>): RecognizedShape? {
        if (rawPoints.size < 4) return null

        val minX = rawPoints.minOf { it.x }
        val maxX = rawPoints.maxOf { it.x }
        val minY = rawPoints.minOf { it.y }
        val maxY = rawPoints.maxOf { it.y }
        val width = maxX - minX
        val height = maxY - minY
        val diag = hypot(width, height)
        if (diag < 28f) return null

        val start = rawPoints.first()
        val end = rawPoints.last()
        val pathLength = polylineLength(rawPoints)
        val endToEnd = hypot(end.x - start.x, end.y - start.y)

        // 1. Straight Line or Arrow (open stroke with low perpendicular deviation)
        if (pathLength > 0f && endToEnd / pathLength > 0.86f) {
            val maxDev = rawPoints.maxOf {
                PartialStrokeEraser.pointToSegmentDistance(it.x, it.y, start.x, start.y, end.x, end.y)
            }
            if (maxDev / diag < 0.10f) {
                return RecognizedShape(
                    type = ShapeType.LINE,
                    vertices = listOf(start, end),
                    confidence = 1f - (maxDev / diag),
                )
            }
        }

        // Check for Arrow (mostly straight shaft + small hook near the end)
        if (rawPoints.size >= 8 && endToEnd > diag * 0.55f) {
            val splitIdx = (rawPoints.size * 0.72f).toInt().coerceIn(2, rawPoints.size - 2)
            val shaft = rawPoints.subList(0, splitIdx)
            val tip = shaft.last()
            val shaftLen = polylineLength(shaft)
            val shaftDirect = hypot(tip.x - start.x, tip.y - start.y)
            if (shaftLen > 0f && shaftDirect / shaftLen > 0.88f) {
                val tailLen = polylineLength(rawPoints.subList(splitIdx, rawPoints.size))
                if (tailLen in (diag * 0.08f)..(diag * 0.45f)) {
                    return RecognizedShape(
                        type = ShapeType.ARROW,
                        vertices = buildArrowPoints(start, tip, headSize = (diag * 0.10f).coerceIn(14f, 36f)),
                        confidence = 0.82f,
                    )
                }
            }
        }

        // Closed shape candidates
        val isClosed = endToEnd <= diag * 0.34f
        if (!isClosed) return null

        // 2. Circle / Ellipse
        val cx = (minX + maxX) / 2f
        val cy = (minY + maxY) / 2f
        val rx = max(width / 2f, 1f)
        val ry = max(height / 2f, 1f)
        val radialError = rawPoints.map { pt ->
            val nx = (pt.x - cx) / rx
            val ny = (pt.y - cy) / ry
            abs(hypot(nx, ny) - 1f)
        }.average().toFloat()

        if (radialError < 0.16f) {
            val circlePts = (0..36).map { i ->
                val angle = (2.0 * PI * i / 36.0).toFloat()
                Point2D(cx + rx * cos(angle), cy + ry * sin(angle))
            }
            return RecognizedShape(
                type = ShapeType.CIRCLE,
                vertices = circlePts,
                confidence = (1f - radialError).coerceIn(0f, 1f),
            )
        }

        // 3. Simplify closed polyline for Triangle vs Rectangle detection
        val simplified = ramerDouglasPeucker(rawPoints, epsilon = diag * 0.075f)
        val cornerCount = if (simplified.size > 2 &&
            hypot(simplified.first().x - simplified.last().x, simplified.first().y - simplified.last().y) < diag * 0.2f
        ) {
            simplified.size - 1
        } else {
            simplified.size
        }

        return when (cornerCount) {
            3 -> {
                val tri = simplified.take(3) + simplified.first()
                RecognizedShape(ShapeType.TRIANGLE, tri, 0.84f)
            }
            4 -> {
                val rect = listOf(
                    Point2D(minX, minY),
                    Point2D(maxX, minY),
                    Point2D(maxX, maxY),
                    Point2D(minX, maxY),
                    Point2D(minX, minY),
                )
                RecognizedShape(ShapeType.RECTANGLE, rect, 0.86f)
            }
            else -> null
        }
    }

    private fun buildArrowPoints(start: Point2D, end: Point2D, headSize: Float): List<Point2D> {
        val angle = atan2(end.y - start.y, end.x - start.x)
        val wing1 = Point2D(
            end.x - headSize * cos(angle - 0.5f),
            end.y - headSize * sin(angle - 0.5f),
        )
        val wing2 = Point2D(
            end.x - headSize * cos(angle + 0.5f),
            end.y - headSize * sin(angle + 0.5f),
        )
        return listOf(start, end, wing1, end, wing2)
    }

    private fun polylineLength(pts: List<Point2D>): Float {
        var total = 0f
        for (i in 1 until pts.size) {
            total += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        }
        return total
    }

    private fun ramerDouglasPeucker(points: List<Point2D>, epsilon: Float): List<Point2D> {
        if (points.size < 3) return points
        var maxDist = 0f
        var index = 0
        val first = points.first()
        val last = points.last()
        for (i in 1 until points.lastIndex) {
            val d = PartialStrokeEraser.pointToSegmentDistance(
                points[i].x, points[i].y, first.x, first.y, last.x, last.y,
            )
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }
        return if (maxDist > epsilon) {
            val left = ramerDouglasPeucker(points.subList(0, index + 1), epsilon)
            val right = ramerDouglasPeucker(points.subList(index, points.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }
}
