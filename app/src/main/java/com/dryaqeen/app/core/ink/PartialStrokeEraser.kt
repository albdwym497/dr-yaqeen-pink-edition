package com.dryaqeen.app.core.ink

import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import kotlin.math.hypot

/**
 * Supports both Stroke Eraser (whole-stroke geometry intersection using AndroidX Ink's
 * PartitionedMesh) and Segment/Partial Eraser (splits intersecting strokes along the
 * swept eraser segment and rebuilds surviving input fragments with preserved pressure/tilt).
 */
object PartialStrokeEraser {

    fun eraseWholeStrokes(
        strokes: List<Stroke>,
        prevX: Float,
        prevY: Float,
        currX: Float,
        currY: Float,
        padding: Float = 26f,
    ): List<Stroke> {
        val shape = buildSweep(prevX, prevY, currX, currY, padding)
        return strokes.filterNot { stroke ->
            stroke.shape.intersects(shape, AffineTransform.IDENTITY)
        }
    }

    fun eraseSegments(
        strokes: List<Stroke>,
        prevX: Float,
        prevY: Float,
        currX: Float,
        currY: Float,
        radius: Float = 22f,
    ): List<Stroke> {
        val sweep = buildSweep(prevX, prevY, currX, currY, radius)
        val result = mutableListOf<Stroke>()
        var changed = false

        for (stroke in strokes) {
            if (!stroke.shape.intersects(sweep, AffineTransform.IDENTITY)) {
                result += stroke
                continue
            }
            changed = true
            val fragments = splitStrokeOutsideEraser(stroke, prevX, prevY, currX, currY, radius)
            result.addAll(fragments)
        }

        return if (changed) result else strokes
    }

    private fun buildSweep(x0: Float, y0: Float, x1: Float, y1: Float, padding: Float): MutableParallelogram {
        val segment = MutableSegment(MutableVec(x0, y0), MutableVec(x1, y1))
        return MutableParallelogram().populateFromSegmentAndPadding(segment, padding)
    }

    private fun splitStrokeOutsideEraser(
        stroke: Stroke,
        ex0: Float,
        ey0: Float,
        ex1: Float,
        ey1: Float,
        radius: Float,
    ): List<Stroke> {
        val inputs = stroke.inputs
        val count = inputs.size
        if (count == 0) return emptyList()

        val scratch = StrokeInput()
        val segmentsOut = mutableListOf<MutableList<StrokeInputSnapshot>>()
        var active = mutableListOf<StrokeInputSnapshot>()

        for (i in 0 until count) {
            inputs.populate(i, scratch)
            val snap = StrokeInputSnapshot(
                x = scratch.x,
                y = scratch.y,
                elapsedTimeMillis = scratch.elapsedTimeMillis,
                pressure = scratch.pressure,
                tiltRadians = scratch.tiltRadians,
                orientationRadians = scratch.orientationRadians,
                toolType = scratch.toolType,
            )
            val inside = pointToSegmentDistance(snap.x, snap.y, ex0, ey0, ex1, ey1) <= radius
            if (inside) {
                if (active.size >= 2) {
                    segmentsOut += active
                }
                active = mutableListOf()
            } else {
                active += snap
            }
        }
        if (active.size >= 2) {
            segmentsOut += active
        }

        return segmentsOut.mapNotNull { list ->
            runCatching {
                val batch = MutableStrokeInputBatch()
                val baseTime = list.first().elapsedTimeMillis
                list.forEach { pt ->
                    batch.add(
                        type = pt.toolType,
                        x = pt.x,
                        y = pt.y,
                        elapsedTimeMillis = (pt.elapsedTimeMillis - baseTime).coerceAtLeast(0L),
                        pressure = pt.pressure,
                        tiltRadians = pt.tiltRadians,
                        orientationRadians = pt.orientationRadians,
                    )
                }
                Stroke(brush = stroke.brush, inputs = batch.toImmutable())
            }.getOrNull()
        }
    }

    private data class StrokeInputSnapshot(
        val x: Float,
        val y: Float,
        val elapsedTimeMillis: Long,
        val pressure: Float,
        val tiltRadians: Float,
        val orientationRadians: Float,
        val toolType: androidx.ink.brush.InputToolType,
    )

    internal fun pointToSegmentDistance(
        px: Float,
        py: Float,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
    ): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-6f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot(px - projX, py - projY)
    }
}
