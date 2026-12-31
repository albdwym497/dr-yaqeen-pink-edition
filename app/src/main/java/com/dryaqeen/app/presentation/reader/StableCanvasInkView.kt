package com.dryaqeen.app.presentation.reader

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.view.MotionEvent
import android.view.View
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.ImmutableStrokeInputBatch
import androidx.ink.strokes.InProgressStroke
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import com.dryaqeen.app.core.ink.BrushFactory
import com.dryaqeen.app.core.ink.StylusTouchPolicy
import com.dryaqeen.app.domain.model.InputPolicy

/**
 * Tablet-safe, flicker-free wet-ink Android View rendering strictly with [CanvasStrokeRenderer]
 * and [InProgressStroke] — NO SurfaceView, NO GLFrontBufferedRenderer, NO compositor punch-hole!
 *
 * Eliminates vertical colored lines and GPU screen distortion caused by nesting front-buffered
 * SurfaceViews inside Compose `graphicsLayer` zoom/pan/rotation containers on tablet GPUs.
 *
 * Performance & fidelity features:
 * - Calls [requestUnbufferedDispatch] on ACTION_DOWN for ultra-low stylus latency without SurfaceView.
 * - Reads full batched historical samples preserving pressure, tilt, and orientation.
 * - Enforces palm rejection (STYLUS_DRAW_FINGER_PAN ignores finger touches for drawing so parent
 *   pinch-to-zoom/pan gestures run natively; cancels strokes cleanly on FLAG_CANCELED / ACTION_CANCEL).
 * - Multi-touch in BOTH_DRAW mode cancels an accidental finger dot and yields to pinch-to-zoom.
 * - Wraps highlighters in saveLayer + MULTIPLY so underlying medical text remains crisp.
 */
@SuppressLint("ViewConstructor")
class StableCanvasInkView(
    context: Context,
    private var strokeRenderer: CanvasStrokeRenderer,
) : View(context) {

    var inputPolicy: InputPolicy = InputPolicy.STYLUS_DRAW_FINGER_PAN
    var onGetNextBrush: () -> Brush = { BrushFactory.createBrush(com.dryaqeen.app.domain.model.StylusTool.PEN, androidx.compose.ui.graphics.Color(0xFF49313D), 4.5f) }
    var onStrokeFinished: (Stroke) -> Unit = {}

    private val inProgressStroke = InProgressStroke()
    private val emptyBatch = ImmutableStrokeInputBatch.EMPTY
    private val identityMatrix = Matrix()
    private val multiplyPaint = Paint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
    }

    private var isStrokeActive = false
    private var isCurrentHighlighter = false
    private var activePointerId = MotionEvent.INVALID_POINTER_ID
    private var activeAndroidToolType = StylusTouchPolicy.TOOL_UNKNOWN
    private var strokeStartEventTimeMs = 0L
    private var lastElapsedMs = -1L

    init {
        isClickable = false
        isFocusable = false
        setWillNotDraw(false)
    }

    fun updateRenderer(renderer: CanvasStrokeRenderer) {
        if (this.strokeRenderer !== renderer) {
            this.strokeRenderer = renderer
            invalidate()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val toolType = event.getToolType(0)
                if (!StylusTouchPolicy.shouldAcceptPointerForDrawing(toolType, inputPolicy, event.pointerCount)) {
                    parent?.requestDisallowInterceptTouchEvent(false)
                    return false
                }
                // Request direct unbuffered dispatch for lowest stylus latency WITHOUT SurfaceView!
                runCatching { requestUnbufferedDispatch(event) }
                parent?.requestDisallowInterceptTouchEvent(true)

                val brush = onGetNextBrush()
                isCurrentHighlighter = BrushFactory.isHighlighter(brush)
                activePointerId = event.getPointerId(0)
                activeAndroidToolType = toolType
                strokeStartEventTimeMs = event.eventTime
                lastElapsedMs = -1L

                val startedOk = runCatching {
                    inProgressStroke.clear()
                    inProgressStroke.start(brush)
                    enqueueSamplePoint(
                        toolType = toolType,
                        x = event.getX(0),
                        y = event.getY(0),
                        eventTimeMs = event.eventTime,
                        rawPressure = event.getPressure(0),
                        rawTilt = event.getAxisValue(MotionEvent.AXIS_TILT, 0),
                        rawOrientation = event.getAxisValue(MotionEvent.AXIS_ORIENTATION, 0),
                    )
                    inProgressStroke.updateShape(lastElapsedMs.coerceAtLeast(0L))
                }.isSuccess

                if (!startedOk) {
                    cancelActiveStroke()
                    return false
                }
                isStrokeActive = true
                invalidate()
                return true
            }

            MotionEvent.ACTION_POINTER_DOWN -> {
                if (!isStrokeActive) return false
                // In BOTH_DRAW mode, a 2nd finger cancels the finger stroke so pinch-to-zoom takes over!
                if (activeAndroidToolType == StylusTouchPolicy.TOOL_FINGER && inputPolicy == InputPolicy.BOTH_DRAW) {
                    cancelActiveStroke()
                    return false
                }
                // Palm rejection: while stylus is actively drawing, ignore accidental palm/finger contacts.
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isStrokeActive) return false
                if ((event.flags and MotionEvent.FLAG_CANCELED) != 0) {
                    cancelActiveStroke()
                    return true
                }
                val idx = event.findPointerIndex(activePointerId)
                if (idx < 0) {
                    cancelActiveStroke()
                    return false
                }
                val batch = MutableStrokeInputBatch()
                var addedCount = 0
                val toolType = event.getToolType(idx).takeIf { it != MotionEvent.TOOL_TYPE_UNKNOWN }
                    ?: activeAndroidToolType

                for (h in 0 until event.historySize) {
                    val elapsed = StylusTouchPolicy.normalizeElapsedTimeMs(
                        eventTimeMs = event.getHistoricalEventTime(h),
                        startEventTimeMs = strokeStartEventTimeMs,
                        previousElapsedMs = lastElapsedMs,
                    )
                    lastElapsedMs = elapsed
                    val ok = runCatching {
                        batch.add(
                            type = StylusTouchPolicy.toInkToolType(toolType),
                            x = event.getHistoricalX(idx, h),
                            y = event.getHistoricalY(idx, h),
                            elapsedTimeMillis = elapsed,
                            pressure = StylusTouchPolicy.extractPressure(event.getHistoricalPressure(idx, h), toolType),
                            tiltRadians = StylusTouchPolicy.extractTiltRadians(event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, idx, h)),
                            orientationRadians = StylusTouchPolicy.extractOrientationRadians(event.getHistoricalAxisValue(MotionEvent.AXIS_ORIENTATION, idx, h)),
                        )
                    }.isSuccess
                    if (ok) addedCount++
                }

                val currentElapsed = StylusTouchPolicy.normalizeElapsedTimeMs(
                    eventTimeMs = event.eventTime,
                    startEventTimeMs = strokeStartEventTimeMs,
                    previousElapsedMs = lastElapsedMs,
                )
                lastElapsedMs = currentElapsed
                val addedCurrent = runCatching {
                    batch.add(
                        type = StylusTouchPolicy.toInkToolType(toolType),
                        x = event.getX(idx),
                        y = event.getY(idx),
                        elapsedTimeMillis = currentElapsed,
                        pressure = StylusTouchPolicy.extractPressure(event.getPressure(idx), toolType),
                        tiltRadians = StylusTouchPolicy.extractTiltRadians(event.getAxisValue(MotionEvent.AXIS_TILT, idx)),
                        orientationRadians = StylusTouchPolicy.extractOrientationRadians(event.getAxisValue(MotionEvent.AXIS_ORIENTATION, idx)),
                    )
                }.isSuccess
                if (addedCurrent) addedCount++

                if (addedCount > 0) {
                    runCatching {
                        inProgressStroke.enqueueInputs(batch, emptyBatch)
                        inProgressStroke.updateShape(currentElapsed)
                    }
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_POINTER_UP -> {
                if (!isStrokeActive) return false
                val idx = event.actionIndex
                if (event.getPointerId(idx) == activePointerId) {
                    if ((event.flags and MotionEvent.FLAG_CANCELED) != 0) {
                        cancelActiveStroke()
                    } else {
                        finishActiveStroke(event, idx)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!isStrokeActive) return false
                if ((event.flags and MotionEvent.FLAG_CANCELED) != 0) {
                    cancelActiveStroke()
                } else {
                    val idx = event.findPointerIndex(activePointerId).takeIf { it >= 0 } ?: 0
                    finishActiveStroke(event, idx)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                if (isStrokeActive) {
                    cancelActiveStroke()
                    return true
                }
                return false
            }

            else -> return false
        }
    }

    private fun enqueueSamplePoint(
        toolType: Int,
        x: Float,
        y: Float,
        eventTimeMs: Long,
        rawPressure: Float,
        rawTilt: Float,
        rawOrientation: Float,
    ) {
        val elapsed = StylusTouchPolicy.normalizeElapsedTimeMs(
            eventTimeMs = eventTimeMs,
            startEventTimeMs = strokeStartEventTimeMs,
            previousElapsedMs = lastElapsedMs,
        )
        lastElapsedMs = elapsed
        val batch = MutableStrokeInputBatch()
        batch.add(
            type = StylusTouchPolicy.toInkToolType(toolType),
            x = x,
            y = y,
            elapsedTimeMillis = elapsed,
            pressure = StylusTouchPolicy.extractPressure(rawPressure, toolType),
            tiltRadians = StylusTouchPolicy.extractTiltRadians(rawTilt),
            orientationRadians = StylusTouchPolicy.extractOrientationRadians(rawOrientation),
        )
        inProgressStroke.enqueueInputs(batch, emptyBatch)
    }

    private fun finishActiveStroke(event: MotionEvent, pointerIndex: Int) {
        val completed: Stroke? = runCatching {
            val toolType = event.getToolType(pointerIndex).takeIf { it != MotionEvent.TOOL_TYPE_UNKNOWN }
                ?: activeAndroidToolType
            runCatching {
                enqueueSamplePoint(
                    toolType = toolType,
                    x = event.getX(pointerIndex),
                    y = event.getY(pointerIndex),
                    eventTimeMs = event.eventTime,
                    rawPressure = event.getPressure(pointerIndex),
                    rawTilt = event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex),
                    rawOrientation = event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex),
                )
            }
            inProgressStroke.finishInput()
            inProgressStroke.updateShape(lastElapsedMs.coerceAtLeast(0L))
            if (inProgressStroke.getInputCount() > 0) inProgressStroke.toImmutable() else null
        }.getOrNull()

        resetState()
        if (completed != null) {
            onStrokeFinished(completed)
        }
        invalidate()
    }

    private fun cancelActiveStroke() {
        resetState()
        invalidate()
    }

    private fun resetState() {
        runCatching { inProgressStroke.clear() }
        isStrokeActive = false
        isCurrentHighlighter = false
        activePointerId = MotionEvent.INVALID_POINTER_ID
        activeAndroidToolType = StylusTouchPolicy.TOOL_UNKNOWN
        lastElapsedMs = -1L
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isStrokeActive || inProgressStroke.getInputCount() <= 0) return

        if (isCurrentHighlighter) {
            val layerId = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), multiplyPaint)
            try {
                strokeRenderer.draw(
                    canvas = canvas,
                    inProgressStroke = inProgressStroke,
                    strokeToScreenTransform = identityMatrix,
                )
            } finally {
                canvas.restoreToCount(layerId)
            }
        } else {
            canvas.save()
            try {
                strokeRenderer.draw(
                    canvas = canvas,
                    inProgressStroke = inProgressStroke,
                    strokeToScreenTransform = identityMatrix,
                )
            } finally {
                canvas.restore()
            }
        }
    }

    override fun onDetachedFromWindow() {
        resetState()
        super.onDetachedFromWindow()
    }
}
