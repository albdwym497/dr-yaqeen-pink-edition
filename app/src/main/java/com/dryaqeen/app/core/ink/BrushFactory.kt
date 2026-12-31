package com.dryaqeen.app.core.ink

import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.compose.createWithComposeColor
import com.dryaqeen.app.domain.model.StylusTool

/**
 * Factory creating verified AndroidX Ink 1.0.0 StockBrushes for Dr. Yaqeen's stylus tools.
 * Enforces the Ink invariant 0f < epsilon <= size and highlighter alpha preservation.
 */
object BrushFactory {
    const val HIGHLIGHTER_ALPHA = 0.32f
    const val PENCIL_ALPHA = 0.72f

    val pressurePenFamily: BrushFamily = StockBrushes.pressurePen()
    val markerFamily: BrushFamily = StockBrushes.marker()
    val highlighterFamily: BrushFamily = StockBrushes.highlighter(selfOverlap = SelfOverlap.ANY)
    val dashedFamily: BrushFamily = StockBrushes.dashedLine()

    fun createBrush(
        tool: StylusTool,
        color: Color,
        size: Float,
        opacityOverride: Float? = null,
    ): Brush {
        val safeSize = size.coerceIn(1.5f, 48f)
        val safeEpsilon = (safeSize * 0.04f).coerceIn(0.05f, minOf(0.4f, safeSize))

        return when (tool) {
            StylusTool.PEN -> Brush.createWithComposeColor(
                family = pressurePenFamily,
                color = color.copy(alpha = (opacityOverride ?: 1f).coerceIn(0.1f, 1f)),
                size = safeSize,
                epsilon = safeEpsilon,
            )
            StylusTool.BALLPOINT -> Brush.createWithComposeColor(
                family = markerFamily,
                color = color.copy(alpha = (opacityOverride ?: 1f).coerceIn(0.1f, 1f)),
                size = (safeSize * 0.78f).coerceAtLeast(1.5f),
                epsilon = (safeEpsilon * 0.8f).coerceIn(0.04f, minOf(0.4f, (safeSize * 0.78f).coerceAtLeast(1.5f))),
            )
            StylusTool.HIGHLIGHTER -> Brush.createWithComposeColor(
                family = highlighterFamily,
                color = color.copy(alpha = StylusTouchPolicy.normalizeHighlighterAlpha(opacityOverride ?: HIGHLIGHTER_ALPHA)),
                size = maxOf(safeSize * 2.8f, 16f).coerceAtMost(60f),
                epsilon = 0.25f,
            )
            StylusTool.PENCIL -> Brush.createWithComposeColor(
                family = pressurePenFamily,
                color = color.copy(alpha = (opacityOverride ?: PENCIL_ALPHA).coerceIn(0.25f, 0.9f)),
                size = (safeSize * 0.72f).coerceAtLeast(1.5f),
                epsilon = 0.08f,
            )
            StylusTool.LASER -> Brush.createWithComposeColor(
                family = markerFamily,
                color = Color(0xFFD93B3B).copy(alpha = 0.88f),
                size = 6f,
                epsilon = 0.1f,
            )
            else -> Brush.createWithComposeColor(
                family = pressurePenFamily,
                color = color.copy(alpha = 1f),
                size = safeSize,
                epsilon = safeEpsilon,
            )
        }
    }

    fun isHighlighter(brush: Brush): Boolean = brush.family == highlighterFamily
}
