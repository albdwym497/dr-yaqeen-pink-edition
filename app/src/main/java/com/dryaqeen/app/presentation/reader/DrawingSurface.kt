package com.dryaqeen.app.presentation.reader

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastForEach
import androidx.ink.brush.Brush
import androidx.ink.brush.InputToolType
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.core.ink.AppTextureBitmapStore
import com.dryaqeen.app.core.ink.BrushFactory
import com.dryaqeen.app.core.ink.StylusTouchPolicy
import com.dryaqeen.app.domain.model.InkRenderMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.StylusTool
import kotlin.math.abs

private data class LiveInkPoint(
    val x: Float,
    val y: Float,
    val elapsedMs: Long,
    val pressure: Float,
    val toolType: InputToolType,
)

/**
 * 100% transparent, pure Jetpack Compose Canvas drawing surface above PDF pages.
 *
 * Root-cause fixes implemented here:
 * 1) ZERO SurfaceView, ZERO InProgressStrokesView, ZERO InProgressStrokes, ZERO AndroidView!
 * 2) ZERO saveLayer / withSaveLayer / CompositingStrategy.Offscreen!
 * 3) ZERO BlendMode.Multiply / BlendMode.Clear! All highlighter paths render with
 *    BlendMode.SrcOver and translucent alpha in [0.30f, 0.35f] directly on the path color so
 *    underlying PDF text, images, and the pink reader backdrop remain 100% visible at all times.
 * 4) Single transparent Canvas draws BOTH saved dry strokes and the active live wet stroke.
 * 5) Live pointer points mutate an isolated buffer read inside the Canvas draw phase only —
 *    dragging the stylus NEVER recomposes or reloads the PDF page bitmap.
 * 6) Full Stylus vs Finger separation: in STYLUS_DRAW_FINGER_PAN mode, finger touches are
 *    NEVER consumed so pinch-to-zoom (50%–350%) and panning run smoothly even while writing.
 * 7) Coordinate lock: mounted directly inside the PDF page's graphicsLayer box so Compose
 *    maps every pointer event directly into original page-local coordinates across all zoom,
 *    pan, rotation, and screen size changes.
 */
@Composable
fun InkDrawingSurface(
    strokes: List<Stroke>,
    textureStore: AppTextureBitmapStore,
    currentBrush: Brush,
    onGetNextBrush: () -> Brush,
    activeTool: StylusTool,
    inputPolicy: InputPolicy,
    laserTrail: List<Offset>,
    onStrokesFinished: (List<Stroke>) -> Unit,
    onEraseStart: () -> Unit,
    onErase: (Float, Float) -> Unit,
    onEraseEnd: () -> Unit,
    onLassoComplete: (Rect) -> Unit,
    onPointExplainTap: (Offset) -> Unit,
    onPointerTapStroke: (Offset) -> Unit,
    onLaserPoints: (List<Offset>) -> Unit,
    onCanvasSizeChanged: (IntSize) -> Unit = {},
    inkRenderMode: InkRenderMode = InkRenderMode.CANVAS_STABLE,
    isTransformedOrScrollable: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cacheGen by textureStore.generation.collectAsStateWithLifecycle()
    val renderer = remember(textureStore, cacheGen) {
        CanvasStrokeRenderer.create(textureStore)
    }

    // Synchronous handoff buffer preventing 1-frame wet-to-dry flicker on pen lift
    var pendingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }
    SideEffect {
        if (pendingStrokes.isNotEmpty()) {
            pendingStrokes = if (strokes.isEmpty()) {
                emptyList()
            } else {
                pendingStrokes.filter { p -> strokes.none { it === p } }
            }
        }
    }

    val strokesToDraw = remember(strokes, pendingStrokes) {
        if (pendingStrokes.isEmpty()) strokes
        else strokes + pendingStrokes.filter { p -> strokes.none { it === p } }
    }

    // Isolated live-stroke state read ONLY inside Canvas draw lambda (zero PDF recomposition!)
    val livePoints = remember { ArrayList<LiveInkPoint>(256) }
    var liveBrush by remember { mutableStateOf<Brush?>(null) }
    var liveDrawTick by remember { mutableIntStateOf(0) }

    val lassoPoints = remember { mutableStateListOf<Offset>() }
    val identityMatrix = remember { Matrix() }
    val scratchInput = remember { StrokeInput() }

    val latestOnFinished by rememberUpdatedState(onStrokesFinished)
    val latestOnGetNextBrush by rememberUpdatedState(onGetNextBrush)
    val latestOnEraseStart by rememberUpdatedState(onEraseStart)
    val latestOnErase by rememberUpdatedState(onErase)
    val latestOnEraseEnd by rememberUpdatedState(onEraseEnd)
    val latestOnLasso by rememberUpdatedState(onLassoComplete)
    val latestOnPointExplain by rememberUpdatedState(onPointExplainTap)
    val latestOnPointerTap by rememberUpdatedState(onPointerTapStroke)
    val latestOnLaser by rememberUpdatedState(onLaserPoints)
    val latestInputPolicy by rememberUpdatedState(inputPolicy)

    val canInk = activeTool in setOf(
        StylusTool.PEN,
        StylusTool.BALLPOINT,
        StylusTool.HIGHLIGHTER,
        StylusTool.PENCIL,
    ) && inputPolicy != InputPolicy.PAN_ONLY

    val interactionModifier = when {
        activeTool == StylusTool.ERASER -> Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { latestOnEraseStart() },
                onDragEnd = { latestOnEraseEnd() },
                onDragCancel = { latestOnEraseEnd() },
                onDrag = { change, _ ->
                    latestOnErase(change.position.x, change.position.y)
                    change.consume()
                },
            )
        }

        activeTool == StylusTool.LASER -> {
            val points = remember { mutableListOf<Offset>() }
            Modifier.pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        points.clear()
                        points.add(offset)
                        latestOnLaser(points.toList())
                    },
                    onDrag = { change, _ ->
                        points.add(change.position)
                        latestOnLaser(points.toList())
                        change.consume()
                    },
                    onDragEnd = { latestOnLaser(points.toList()) },
                    onDragCancel = { latestOnLaser(emptyList()) },
                )
            }
        }

        activeTool == StylusTool.LASSO -> Modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { offset ->
                    lassoPoints.clear()
                    lassoPoints.add(offset)
                },
                onDrag = { change, _ ->
                    lassoPoints.add(change.position)
                    change.consume()
                },
                onDragEnd = {
                    if (lassoPoints.size >= 3) {
                        val minX = lassoPoints.minOf { it.x }
                        val maxX = lassoPoints.maxOf { it.x }
                        val minY = lassoPoints.minOf { it.y }
                        val maxY = lassoPoints.maxOf { it.y }
                        if (abs(maxX - minX) > 20f && abs(maxY - minY) > 20f) {
                            latestOnLasso(Rect(minX, minY, maxX, maxY))
                        }
                    }
                    lassoPoints.clear()
                },
                onDragCancel = { lassoPoints.clear() },
            )
        }

        activeTool == StylusTool.POINTER -> Modifier.pointerInput(Unit) {
            detectTapGestures(
                onTap = { offset -> latestOnPointerTap(offset) },
                onLongPress = { offset -> latestOnPointExplain(offset) },
            )
        }

        canInk -> Modifier.pointerInput(activeTool, inputPolicy) {
            awaitEachGesture {
                // Do NOT require unconsumed so we inspect pointer type cleanly across all zoom levels.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val androidToolType = pointerTypeToAndroid(down.type)
                val policy = latestInputPolicy
                val currentPointers = currentEvent.changes.count { it.pressed }

                // Palm rejection + finger pan separation:
                // NEVER consume finger touches in STYLUS_DRAW_FINGER_PAN mode!
                if (!StylusTouchPolicy.shouldAcceptPointerForDrawing(androidToolType, policy, currentPointers)) {
                    return@awaitEachGesture
                }

                // Commit pointer down immediately for drawing
                down.consume()
                val activePointerId = down.id
                val inkToolType = StylusTouchPolicy.toInkToolType(androidToolType)
                val startTimeMs = down.uptimeMillis
                var lastElapsedMs = 0L

                val strokeBrush = latestOnGetNextBrush()
                liveBrush = strokeBrush
                livePoints.clear()
                livePoints.add(
                    LiveInkPoint(
                        x = down.position.x,
                        y = down.position.y,
                        elapsedMs = 0L,
                        pressure = StylusTouchPolicy.extractPressure(down.pressure, androidToolType),
                        toolType = inkToolType,
                    ),
                )
                liveDrawTick++

                var canceled = false
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Main)
                    val pressedCount = event.changes.count { it.pressed }

                    // In BOTH_DRAW mode, a 2nd finger cancels the finger stroke so pinch-to-zoom works smoothly!
                    if (down.type == PointerType.Touch && policy == InputPolicy.BOTH_DRAW && pressedCount >= 2) {
                        canceled = true
                        break
                    }

                    val change = event.changes.firstOrNull { it.id == activePointerId } ?: break
                    if (!change.pressed) {
                        // Capture final lift coordinates safely
                        val liftElapsed = StylusTouchPolicy.normalizeElapsedTimeMs(
                            eventTimeMs = change.uptimeMillis,
                            startEventTimeMs = startTimeMs,
                            previousElapsedMs = lastElapsedMs,
                        )
                        val prev = livePoints.lastOrNull()
                        if (prev == null || abs(change.position.x - prev.x) > 0.25f || abs(change.position.y - prev.y) > 0.25f) {
                            livePoints.add(
                                LiveInkPoint(
                                    x = change.position.x,
                                    y = change.position.y,
                                    elapsedMs = liftElapsed,
                                    pressure = StylusTouchPolicy.extractPressure(change.pressure, androidToolType),
                                    toolType = inkToolType,
                                ),
                            )
                        }
                        change.consume()
                        break
                    }

                    // Consume all historical intermediate points for silky-smooth unbroken curves
                    change.historical.fastForEach { hist ->
                        val hElapsed = StylusTouchPolicy.normalizeElapsedTimeMs(
                            eventTimeMs = hist.uptimeMillis,
                            startEventTimeMs = startTimeMs,
                            previousElapsedMs = lastElapsedMs,
                        )
                        lastElapsedMs = hElapsed
                        livePoints.add(
                            LiveInkPoint(
                                x = hist.position.x,
                                y = hist.position.y,
                                elapsedMs = hElapsed,
                                pressure = StylusTouchPolicy.extractPressure(change.pressure, androidToolType),
                                toolType = inkToolType,
                            ),
                        )
                    }

                    val elapsed = StylusTouchPolicy.normalizeElapsedTimeMs(
                        eventTimeMs = change.uptimeMillis,
                        startEventTimeMs = startTimeMs,
                        previousElapsedMs = lastElapsedMs,
                    )
                    lastElapsedMs = elapsed
                    livePoints.add(
                        LiveInkPoint(
                            x = change.position.x,
                            y = change.position.y,
                            elapsedMs = elapsed,
                            pressure = StylusTouchPolicy.extractPressure(change.pressure, androidToolType),
                            toolType = inkToolType,
                        ),
                    )
                    change.consume()
                    liveDrawTick++
                }

                if (!canceled && livePoints.isNotEmpty()) {
                    val completed = buildImmutableStroke(strokeBrush, livePoints)
                    if (completed != null) {
                        // Synchronous snapshot handoff eliminates 1-frame flicker on pen lift!
                        pendingStrokes = pendingStrokes + completed
                        latestOnFinished(listOf(completed))
                    }
                }
                livePoints.clear()
                liveBrush = null
                liveDrawTick++
            }
        }

        else -> Modifier
    }

    // Single 100% transparent pure Jetpack Compose Canvas overlay (NO SurfaceView, NO AndroidView, NO saveLayer!)
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged(onCanvasSizeChanged),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(interactionModifier),
        ) {
            // Read tick so Compose invalidates ONLY this draw scope on pointer move (never PDF Image!)
            @Suppress("UNUSED_VARIABLE")
            val tick = liveDrawTick
            val nativeCanvas = drawContext.canvas.nativeCanvas

            // 1) Render saved dry strokes
            strokesToDraw.fastForEach { stroke ->
                if (BrushFactory.isHighlighter(stroke.brush)) {
                    // PURE SrcOver translucent highlighter — ZERO saveLayer, ZERO Multiply, ZERO black screen!
                    drawHighlighterStrokeSrcOver(
                        stroke = stroke,
                        scratch = scratchInput,
                    )
                } else {
                    nativeCanvas.save()
                    try {
                        renderer.draw(
                            canvas = nativeCanvas,
                            stroke = stroke,
                            strokeToScreenTransform = identityMatrix,
                        )
                    } finally {
                        nativeCanvas.restore()
                    }
                }
            }

            // 2) Render active in-progress wet stroke directly inside the SAME transparent Canvas!
            val activeBrush = liveBrush
            if (activeBrush != null && livePoints.isNotEmpty()) {
                drawLivePointsSrcOver(activeBrush, livePoints)
            }

            // 3) Ephemeral Laser Pointer trail
            if (laserTrail.size >= 2) {
                val laserPath = Path().apply {
                    moveTo(laserTrail.first().x, laserTrail.first().y)
                    for (i in 1 until laserTrail.size) {
                        lineTo(laserTrail[i].x, laserTrail[i].y)
                    }
                }
                drawPath(
                    path = laserPath,
                    color = Color(0x55D96B98),
                    style = ComposeStroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    blendMode = BlendMode.SrcOver,
                )
                drawPath(
                    path = laserPath,
                    color = Color(0xFFC84F82),
                    style = ComposeStroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    blendMode = BlendMode.SrcOver,
                )
            }

            // 4) Lasso selection outline preview
            if (lassoPoints.size >= 2) {
                val lassoPath = Path().apply {
                    moveTo(lassoPoints.first().x, lassoPoints.first().y)
                    for (i in 1 until lassoPoints.size) {
                        lineTo(lassoPoints[i].x, lassoPoints[i].y)
                    }
                    close()
                }
                drawPath(
                    path = lassoPath,
                    color = Color(0x22D96B98),
                    blendMode = BlendMode.SrcOver,
                )
                drawPath(
                    path = lassoPath,
                    color = Color(0xFFD96B98),
                    style = ComposeStroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    ),
                    blendMode = BlendMode.SrcOver,
                )
            }
        }
    }
}

private fun pointerTypeToAndroid(type: PointerType): Int = when (type) {
    PointerType.Stylus -> StylusTouchPolicy.TOOL_STYLUS
    PointerType.Eraser -> StylusTouchPolicy.TOOL_ERASER
    PointerType.Mouse -> StylusTouchPolicy.TOOL_MOUSE
    PointerType.Touch -> StylusTouchPolicy.TOOL_FINGER
    else -> StylusTouchPolicy.TOOL_UNKNOWN
}

private fun brushToComposeColor(brush: Brush, isHighlighter: Boolean): Color {
    val raw = Color(brush.colorIntArgb)
    return if (isHighlighter) {
        raw.copy(alpha = StylusTouchPolicy.normalizeHighlighterAlpha(raw.alpha))
    } else {
        raw
    }
}

private fun DrawScope.drawHighlighterStrokeSrcOver(
    stroke: Stroke,
    scratch: StrokeInput,
) {
    val count = stroke.inputs.size
    if (count == 0) return
    val baseColor = Color(stroke.brush.colorIntArgb)
    val safeColor = baseColor.copy(alpha = StylusTouchPolicy.normalizeHighlighterAlpha(baseColor.alpha))
    val width = stroke.brush.size.coerceIn(10f, 64f)

    if (count == 1) {
        stroke.inputs.populate(0, scratch)
        drawCircle(
            color = safeColor,
            radius = width * 0.5f,
            center = Offset(scratch.x, scratch.y),
            blendMode = BlendMode.SrcOver,
        )
        return
    }

    val path = Path()
    stroke.inputs.populate(0, scratch)
    path.moveTo(scratch.x, scratch.y)
    var prevX = scratch.x
    var prevY = scratch.y
    for (i in 1 until count) {
        stroke.inputs.populate(i, scratch)
        val midX = (prevX + scratch.x) * 0.5f
        val midY = (prevY + scratch.y) * 0.5f
        path.quadraticTo(prevX, prevY, midX, midY)
        prevX = scratch.x
        prevY = scratch.y
    }
    path.lineTo(prevX, prevY)

    drawPath(
        path = path,
        color = safeColor,
        style = ComposeStroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.SrcOver,
    )
}

private fun DrawScope.drawLivePointsSrcOver(
    brush: Brush,
    points: List<LiveInkPoint>,
) {
    val isHighlighter = BrushFactory.isHighlighter(brush)
    val color = brushToComposeColor(brush, isHighlighter)
    val baseWidth = brush.size.coerceIn(1.5f, 64f)

    if (points.size == 1) {
        val p = points.first()
        val r = (baseWidth * (if (isHighlighter) 0.5f else (0.35f + p.pressure.coerceIn(0f, 1f) * 0.3f))).coerceAtLeast(1f)
        drawCircle(
            color = color,
            radius = r,
            center = Offset(p.x, p.y),
            blendMode = BlendMode.SrcOver,
        )
        return
    }

    if (isHighlighter) {
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            var prev = points.first()
            for (i in 1 until points.size) {
                val cur = points[i]
                quadraticTo(prev.x, prev.y, (prev.x + cur.x) * 0.5f, (prev.y + cur.y) * 0.5f)
                prev = cur
            }
            lineTo(points.last().x, points.last().y)
        }
        drawPath(
            path = path,
            color = color,
            style = ComposeStroke(width = baseWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.SrcOver,
        )
    } else {
        // Variable-pressure smooth segments drawn directly with SrcOver (zero offscreen layer!)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val p = if (cur.pressure.isFinite() && cur.pressure > 0f) cur.pressure.coerceIn(0.15f, 1f) else 0.5f
            val w = (baseWidth * (0.60f + p * 0.70f)).coerceIn(1.2f, 48f)
            drawLine(
                color = color,
                start = Offset(prev.x, prev.y),
                end = Offset(cur.x, cur.y),
                strokeWidth = w,
                cap = StrokeCap.Round,
                blendMode = BlendMode.SrcOver,
            )
        }
    }
}

private fun buildImmutableStroke(
    brush: Brush,
    points: List<LiveInkPoint>,
): Stroke? = runCatching {
    val batch = MutableStrokeInputBatch()
    val first = points.first()
    var lastT = -1L
    points.forEach { pt ->
        val safeT = if (lastT >= 0L && pt.elapsedMs < lastT) lastT else pt.elapsedMs.coerceAtLeast(0L)
        lastT = safeT
        runCatching {
            batch.add(
                type = pt.toolType,
                x = pt.x,
                y = pt.y,
                elapsedTimeMillis = safeT,
                pressure = if (pt.pressure.isFinite() && pt.pressure >= 0f) pt.pressure.coerceIn(0f, 1f) else 0.5f,
            )
        }
    }
    if (batch.size == 0) {
        batch.add(
            type = first.toolType,
            x = first.x,
            y = first.y,
            elapsedTimeMillis = 0L,
            pressure = 0.5f,
        )
    }
    Stroke(brush = brush, inputs = batch.toImmutable())
}.getOrNull()
