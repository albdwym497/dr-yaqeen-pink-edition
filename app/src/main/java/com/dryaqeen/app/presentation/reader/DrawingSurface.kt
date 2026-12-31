package com.dryaqeen.app.presentation.reader

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as ComposeStroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toComposeRect
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.viewinterop.AndroidView
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dryaqeen.app.core.ink.AppTextureBitmapStore
import com.dryaqeen.app.core.ink.BrushFactory
import com.dryaqeen.app.core.ink.StylusTouchPolicy
import com.dryaqeen.app.domain.model.InkRenderMode
import com.dryaqeen.app.domain.model.InputPolicy
import com.dryaqeen.app.domain.model.StylusTool
import kotlin.math.abs

/**
 * Flicker-free AndroidX Ink 1.0.0 drawing surface designed for tablet stability.
 *
 * Implements the two-phase Wet Ink / Dry Ink pipeline:
 * - Dry ink: Compose [Canvas] rendering immutable [Stroke] objects via [CanvasStrokeRenderer.draw],
 *   wrapping highlighter strokes in [BlendMode.Multiply] inside `withSaveLayer`.
 * - Wet ink (DEFAULT — [InkRenderMode.CANVAS_STABLE]): Regular Android [StableCanvasInkView]
 *   rendering [androidx.ink.strokes.InProgressStroke] via [CanvasStrokeRenderer] with
 *   `requestUnbufferedDispatch` — ZERO SurfaceView, ZERO GLFrontBufferedRenderer!
 * - Optional low-latency mode ([InkRenderMode.LOW_LATENCY_FRONT_BUFFER]): enabled ONLY when the
 *   user explicitly opts in AND `isTransformedOrScrollable == false`, preventing any SurfaceView
 *   from ever overlapping a Compose `graphicsLayer` zoom/pan/rotation or scroll container.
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

    // Synchronous handoff buffer preventing 1-frame wet-to-dry flicker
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

    val identityMatrix = remember { Matrix() }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }

    val lassoPoints = remember { mutableStateListOf<Offset>() }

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

    val useFrontBuffer = StylusTouchPolicy.shouldUseFrontBuffer(
        renderMode = inkRenderMode,
        isTransformedOrScrollable = isTransformedOrScrollable,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged(onCanvasSizeChanged),
    ) {
        // Layer 1: Dry ink rendered strictly via CanvasStrokeRenderer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val nativeCanvas = drawContext.canvas.nativeCanvas
            val bounds = Rect(Offset.Zero, size)
            strokesToDraw.fastForEach { stroke ->
                val isHighlighter = BrushFactory.isHighlighter(stroke.brush)
                if (isHighlighter) {
                    drawContext.canvas.withSaveLayer(bounds, multiplyPaint) {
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

            // Ephemeral Laser Pointer trail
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
                )
                drawPath(
                    path = laserPath,
                    color = Color(0xFFC84F82),
                    style = ComposeStroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            // Lasso selection outline preview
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
                )
                drawPath(
                    path = lassoPath,
                    color = Color(0xFFD96B98),
                    style = ComposeStroke(
                        width = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                    ),
                )
            }
        }

        // Layer 2: Mode-specific interactive handler (never keeps InProgressStrokes active during Eraser!)
        when {
            activeTool == StylusTool.ERASER -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { latestOnEraseStart() },
                                onDragEnd = { latestOnEraseEnd() },
                                onDragCancel = { latestOnEraseEnd() },
                                onDrag = { change, _ ->
                                    latestOnErase(change.position.x, change.position.y)
                                    change.consume()
                                },
                            )
                        },
                )
            }

            activeTool == StylusTool.LASER -> {
                val points = remember { mutableListOf<Offset>() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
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
                        },
                )
            }

            activeTool == StylusTool.LASSO -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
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
                        },
                )
            }

            activeTool == StylusTool.POINTER -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { offset -> latestOnPointerTap(offset) },
                                onLongPress = { offset -> latestOnPointExplain(offset) },
                            )
                        },
                )
            }

            canInk -> {
                if (useFrontBuffer) {
                    // Optional user-selected low-latency front-buffered SurfaceView mode.
                    // Guarded by StylusTouchPolicy.shouldUseFrontBuffer so it is NEVER mounted
                    // over zoomed/panned/rotated graphicsLayer or scrollable containers.
                    key(cacheGen) {
                        InProgressStrokes(
                            defaultBrush = currentBrush,
                            nextBrush = latestOnGetNextBrush,
                            textureBitmapStore = textureStore,
                            onStrokesFinished = { newStrokes ->
                                if (newStrokes.isNotEmpty()) {
                                    pendingStrokes = pendingStrokes + newStrokes
                                    latestOnFinished(newStrokes)
                                }
                            },
                        )
                    }
                } else {
                    // DEFAULT (Tablet-safe): Regular Android View + CanvasStrokeRenderer +
                    // InProgressStroke + requestUnbufferedDispatch. ZERO SurfaceView!
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            StableCanvasInkView(ctx, renderer).apply {
                                this.inputPolicy = latestInputPolicy
                                this.onGetNextBrush = { latestOnGetNextBrush() }
                                this.onStrokeFinished = { completed ->
                                    pendingStrokes = pendingStrokes + completed
                                    latestOnFinished(listOf(completed))
                                }
                            }
                        },
                        update = { view ->
                            view.updateRenderer(renderer)
                            view.inputPolicy = latestInputPolicy
                            view.onGetNextBrush = { latestOnGetNextBrush() }
                            view.onStrokeFinished = { completed ->
                                pendingStrokes = pendingStrokes + completed
                                latestOnFinished(listOf(completed))
                            }
                        },
                    )
                }
            }
        }
    }
}
