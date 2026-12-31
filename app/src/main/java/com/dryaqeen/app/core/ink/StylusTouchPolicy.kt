package com.dryaqeen.app.core.ink

import androidx.ink.brush.InputToolType
import androidx.ink.strokes.StrokeInput
import com.dryaqeen.app.domain.model.InkRenderMode
import com.dryaqeen.app.domain.model.InputPolicy
import kotlin.math.PI

/**
 * Pure Kotlin stylus touch, palm rejection, pressure/tilt normalization, and front-buffer
 * safety policy helpers. 100% JVM unit-testable with zero Android framework dependencies.
 */
object StylusTouchPolicy {

    /**
     * Android MotionEvent tool type constants (mirrored here for pure JVM testing).
     * Matches `android.view.MotionEvent.TOOL_TYPE_*`.
     */
    const val TOOL_UNKNOWN = 0
    const val TOOL_FINGER = 1
    const val TOOL_STYLUS = 2
    const val TOOL_MOUSE = 3
    const val TOOL_ERASER = 4

    /**
     * Decides whether a pointer event should start/continue ink drawing or yield to
     * parent pan/zoom/scroll gestures (and palm rejection).
     */
    fun shouldAcceptPointerForDrawing(
        androidToolType: Int,
        inputPolicy: InputPolicy,
        pointerCount: Int,
    ): Boolean = when (inputPolicy) {
        InputPolicy.PAN_ONLY -> false
        InputPolicy.STYLUS_DRAW_FINGER_PAN ->
            androidToolType == TOOL_STYLUS || androidToolType == TOOL_MOUSE
        InputPolicy.BOTH_DRAW -> when (androidToolType) {
            TOOL_STYLUS, TOOL_MOUSE -> true
            TOOL_FINGER -> pointerCount == 1
            else -> false
        }
    }

    /**
     * Maps Android MotionEvent tool type to AndroidX Ink InputToolType.
     */
    fun toInkToolType(androidToolType: Int): InputToolType = when (androidToolType) {
        TOOL_STYLUS, TOOL_ERASER -> InputToolType.STYLUS
        TOOL_MOUSE -> InputToolType.MOUSE
        TOOL_FINGER -> InputToolType.TOUCH
        else -> InputToolType.UNKNOWN
    }

    /**
     * Guarantees monotonically non-decreasing non-negative `elapsedTimeMillis`
     * required by AndroidX Ink's StrokeInputBatch invariant.
     */
    fun normalizeElapsedTimeMs(
        eventTimeMs: Long,
        startEventTimeMs: Long,
        previousElapsedMs: Long,
    ): Long {
        val raw = (eventTimeMs - startEventTimeMs).coerceAtLeast(0L)
        return if (previousElapsedMs >= 0L && raw < previousElapsedMs) previousElapsedMs else raw
    }

    /** Normalizes stylus pressure cleanly into [0f, 1f], or StrokeInput.NO_PRESSURE if invalid. */
    fun extractPressure(rawPressure: Float, androidToolType: Int): Float {
        if (!rawPressure.isFinite() || rawPressure < 0f) return StrokeInput.NO_PRESSURE
        if (androidToolType == TOOL_FINGER && rawPressure == 0f) return 0.5f
        return rawPressure.coerceIn(0f, 1f)
    }

    /** Normalizes stylus tilt radians into [0f, PI/2], or StrokeInput.NO_TILT if invalid. */
    fun extractTiltRadians(rawTilt: Float): Float {
        if (!rawTilt.isFinite() || rawTilt < 0f) return StrokeInput.NO_TILT
        return rawTilt.coerceIn(0f, (PI / 2.0).toFloat())
    }

    /** Normalizes stylus orientation radians into [0f, 2*PI), or StrokeInput.NO_ORIENTATION if invalid. */
    fun extractOrientationRadians(rawOrientation: Float): Float {
        if (!rawOrientation.isFinite()) return StrokeInput.NO_ORIENTATION
        val twoPi = (PI * 2.0).toFloat()
        var wrapped = rawOrientation % twoPi
        if (wrapped < 0f) wrapped += twoPi
        return wrapped
    }

    /**
     * Central guardrail ensuring NO front-buffered SurfaceView (`InProgressStrokes`) EVER
     * overlaps an active Compose `graphicsLayer` zoom/pan/rotation transform or scroll container.
     *
     * Default `CANVAS_STABLE` ALWAYS returns `false`.
     */
    fun shouldUseFrontBuffer(
        renderMode: InkRenderMode,
        isTransformedOrScrollable: Boolean,
    ): Boolean = renderMode == InkRenderMode.LOW_LATENCY_FRONT_BUFFER && !isTransformedOrScrollable

    /** True when the reader page has any zoom, pan, or rotation transform applied. */
    fun isPageTransformed(
        zoomScale: Float,
        panX: Float,
        panY: Float,
        rotationDeg: Float,
    ): Boolean = zoomScale > 1.01f ||
        kotlin.math.abs(panX) > 1f ||
        kotlin.math.abs(panY) > 1f ||
        kotlin.math.abs(rotationDeg % 360f) > 0.5f
}
