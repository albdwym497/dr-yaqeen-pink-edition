package com.dryaqeen.app

import androidx.ink.brush.InputToolType
import androidx.ink.strokes.StrokeInput
import com.dryaqeen.app.core.ink.StylusTouchPolicy
import com.dryaqeen.app.domain.model.InkRenderMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class StylusTouchPolicyTest {

    @Test
    fun defaultRenderMode_isCanvasStable_withoutSurfaceView() {
        assertEquals(InkRenderMode.CANVAS_STABLE, UserSettings().inkRenderMode)
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.CANVAS_STABLE, isTransformedOrScrollable = false))
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.CANVAS_STABLE, isTransformedOrScrollable = true))
    }

    @Test
    fun frontBufferMode_neverOverlapsTransformedOrScrollableContainers() {
        assertTrue(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.LOW_LATENCY_FRONT_BUFFER, isTransformedOrScrollable = false))
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.LOW_LATENCY_FRONT_BUFFER, isTransformedOrScrollable = true))
        assertFalse(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 1.25f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 12f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 0f, panY = 0f, rotationDeg = 90f))
        assertFalse(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 0f, panY = 0f, rotationDeg = 360f))
    }

    @Test
    fun palmRejection_andMultiTouchZoom_followInputPolicy() {
        // STYLUS_DRAW_FINGER_PAN: stylus draws, finger/palm yield to zoom/pan
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.STYLUS_DRAW_FINGER_PAN, 1))
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.STYLUS_DRAW_FINGER_PAN, 2))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.STYLUS_DRAW_FINGER_PAN, 1))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_UNKNOWN, InputPolicy.STYLUS_DRAW_FINGER_PAN, 1))

        // BOTH_DRAW: single finger draws, 2+ fingers yield to pinch-to-zoom
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.BOTH_DRAW, 1))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.BOTH_DRAW, 2))
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.BOTH_DRAW, 2))

        // PAN_ONLY: nothing draws
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.PAN_ONLY, 1))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.PAN_ONLY, 1))
    }

    @Test
    fun normalizeElapsedTimeMs_isAlwaysMonotonicAndNonNegative() {
        assertEquals(0L, StylusTouchPolicy.normalizeElapsedTimeMs(95L, 100L, -1L))
        assertEquals(10L, StylusTouchPolicy.normalizeElapsedTimeMs(110L, 100L, 0L))
        // Out-of-order historical timestamp clamps cleanly instead of crashing Ink
        assertEquals(10L, StylusTouchPolicy.normalizeElapsedTimeMs(105L, 100L, 10L))
    }

    @Test
    fun pressureTiltAndOrientation_areSafelyNormalized() {
        assertEquals(0.75f, StylusTouchPolicy.extractPressure(0.75f, StylusTouchPolicy.TOOL_STYLUS), 0.001f)
        assertEquals(1.0f, StylusTouchPolicy.extractPressure(1.4f, StylusTouchPolicy.TOOL_STYLUS), 0.001f)
        assertEquals(StrokeInput.NO_PRESSURE, StylusTouchPolicy.extractPressure(Float.NaN, StylusTouchPolicy.TOOL_STYLUS), 0.001f)
        assertEquals(0.5f, StylusTouchPolicy.extractPressure(0f, StylusTouchPolicy.TOOL_FINGER), 0.001f)

        assertEquals(0.6f, StylusTouchPolicy.extractTiltRadians(0.6f), 0.001f)
        assertEquals((PI / 2.0).toFloat(), StylusTouchPolicy.extractTiltRadians(3.0f), 0.001f)
        assertEquals(StrokeInput.NO_TILT, StylusTouchPolicy.extractTiltRadians(-1f), 0.001f)

        assertEquals(0.5f, StylusTouchPolicy.extractOrientationRadians(0.5f), 0.001f)
        val wrapped = StylusTouchPolicy.extractOrientationRadians(-0.5f)
        assertTrue(wrapped >= 0f && wrapped < (PI * 2.0).toFloat())
        assertEquals(StrokeInput.NO_ORIENTATION, StylusTouchPolicy.extractOrientationRadians(Float.NaN), 0.001f)
    }

    @Test
    fun toInkToolType_mapsAllAndroidToolTypesCorrectly() {
        assertEquals(InputToolType.STYLUS, StylusTouchPolicy.toInkToolType(StylusTouchPolicy.TOOL_STYLUS))
        assertEquals(InputToolType.STYLUS, StylusTouchPolicy.toInkToolType(StylusTouchPolicy.TOOL_ERASER))
        assertEquals(InputToolType.TOUCH, StylusTouchPolicy.toInkToolType(StylusTouchPolicy.TOOL_FINGER))
        assertEquals(InputToolType.MOUSE, StylusTouchPolicy.toInkToolType(StylusTouchPolicy.TOOL_MOUSE))
        assertEquals(InputToolType.UNKNOWN, StylusTouchPolicy.toInkToolType(StylusTouchPolicy.TOOL_UNKNOWN))
    }
}
