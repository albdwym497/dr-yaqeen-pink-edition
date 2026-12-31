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
    fun pureComposeCanvas_neverUsesFrontBufferedSurfaceView() {
        assertEquals(InkRenderMode.CANVAS_STABLE, UserSettings().inkRenderMode)
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.CANVAS_STABLE, isTransformedOrScrollable = false))
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.CANVAS_STABLE, isTransformedOrScrollable = true))
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.LOW_LATENCY_FRONT_BUFFER, isTransformedOrScrollable = false))
        assertFalse(StylusTouchPolicy.shouldUseFrontBuffer(InkRenderMode.LOW_LATENCY_FRONT_BUFFER, isTransformedOrScrollable = true))
    }

    @Test
    fun highlighterAlpha_alwaysStaysTranslucentIn30To35PercentRange() {
        assertEquals(0.30f, StylusTouchPolicy.normalizeHighlighterAlpha(0.05f), 0.001f)
        assertEquals(0.30f, StylusTouchPolicy.normalizeHighlighterAlpha(0.30f), 0.001f)
        assertEquals(0.32f, StylusTouchPolicy.normalizeHighlighterAlpha(0.32f), 0.001f)
        assertEquals(0.35f, StylusTouchPolicy.normalizeHighlighterAlpha(0.95f), 0.001f)
        assertEquals(0.32f, StylusTouchPolicy.normalizeHighlighterAlpha(Float.NaN), 0.001f)
    }

    @Test
    fun coordinateTransform_roundTripsAccuratelyAcrossAllZoomLevelsAndRotations() {
        val zooms = listOf(0.50f, 0.75f, 1.00f, 1.25f, 1.50f, 2.00f, 2.50f, 3.00f)
        val rotations = listOf(0f, 90f, 180f, 270f)
        val pageW = 1200f
        val pageH = 1600f
        val testPoints = listOf(
            40f to 40f,          // near top-left edge
            600f to 800f,        // center
            1160f to 1560f,      // near bottom-right edge
            312.5f to 987.25f,   // arbitrary text line
        )
        for (zoom in zooms) {
            for (rot in rotations) {
                for ((px, py) in testPoints) {
                    val (sx, sy) = StylusTouchPolicy.pageToScreen(px, py, pageW, pageH, zoom, panX = 120f, panY = -85f, rotationDeg = rot)
                    val (backX, backY) = StylusTouchPolicy.screenToPage(sx, sy, pageW, pageH, zoom, panX = 120f, panY = -85f, rotationDeg = rot)
                    assertEquals("X drift at zoom=$zoom rot=$rot", px, backX, 0.05f)
                    assertEquals("Y drift at zoom=$zoom rot=$rot", py, backY, 0.05f)
                }
            }
        }
    }

    @Test
    fun isPageTransformed_detectsZoomInOutPanAndRotation() {
        assertFalse(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 0.50f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 0.75f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 1.25f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 3.00f, panX = 0f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 12f, panY = 0f, rotationDeg = 0f))
        assertTrue(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 0f, panY = 0f, rotationDeg = 90f))
        assertFalse(StylusTouchPolicy.isPageTransformed(zoomScale = 1.0f, panX = 0f, panY = 0f, rotationDeg = 360f))
    }

    @Test
    fun palmRejection_andMultiTouchZoom_followInputPolicy() {
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.STYLUS_DRAW_FINGER_PAN, 1))
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.STYLUS_DRAW_FINGER_PAN, 2))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.STYLUS_DRAW_FINGER_PAN, 1))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_UNKNOWN, InputPolicy.STYLUS_DRAW_FINGER_PAN, 1))

        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.BOTH_DRAW, 1))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.BOTH_DRAW, 2))
        assertTrue(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.BOTH_DRAW, 2))

        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_STYLUS, InputPolicy.PAN_ONLY, 1))
        assertFalse(StylusTouchPolicy.shouldAcceptPointerForDrawing(StylusTouchPolicy.TOOL_FINGER, InputPolicy.PAN_ONLY, 1))
    }

    @Test
    fun normalizeElapsedTimeMs_isAlwaysMonotonicAndNonNegative() {
        assertEquals(0L, StylusTouchPolicy.normalizeElapsedTimeMs(95L, 100L, -1L))
        assertEquals(10L, StylusTouchPolicy.normalizeElapsedTimeMs(110L, 100L, 0L))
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
