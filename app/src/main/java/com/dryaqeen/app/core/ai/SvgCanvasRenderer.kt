package com.dryaqeen.app.core.ai

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import kotlin.math.min

/**
 * Safe, zero-WebView vector renderer for sanitized SVG diagrams onto Android Canvas.
 * Supports <svg viewBox>, <g>, <rect>, <circle>, <ellipse>, <line>, <polyline>, <polygon>,
 * <path> (M/L/H/V/Q/C/Z), and <text>.
 */
object SvgCanvasRenderer {

    fun draw(canvas: Canvas, sanitizedSvg: String, width: Float, height: Float) {
        if (sanitizedSvg.isBlank() || width <= 0f || height <= 0f) return
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(sanitizedSvg))

        var vbX = 0f
        var vbY = 0f
        var vbW = 600f
        var vbH = 320f
        var didTransform = false

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var textPendingX = 0f
        var textPendingY = 0f
        var textFill = Color.parseColor("#49313D")
        var textSize = 14f
        var textAnchor = Paint.Align.LEFT
        var textBold = false
        var inText = false
        val textBuffer = StringBuilder()

        runCatching {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase() ?: ""
                        when (tag) {
                            "svg" -> {
                                val vb = parser.getAttributeValue(null, "viewbox")
                                    ?: parser.getAttributeValue(null, "viewBox")
                                if (vb != null) {
                                    val parts = vb.trim().split(Regex("[\\s,]+")).mapNotNull { it.toFloatOrNull() }
                                    if (parts.size == 4 && parts[2] > 0f && parts[3] > 0f) {
                                        vbX = parts[0]; vbY = parts[1]; vbW = parts[2]; vbH = parts[3]
                                    }
                                }
                                val scale = min(width / vbW, height / vbH)
                                val dx = (width - vbW * scale) / 2f - vbX * scale
                                val dy = (height - vbH * scale) / 2f - vbY * scale
                                canvas.save()
                                canvas.translate(dx, dy)
                                canvas.scale(scale, scale)
                                didTransform = true
                            }
                            "rect" -> {
                                val x = parser.floatAttr("x", 0f)
                                val y = parser.floatAttr("y", 0f)
                                val w = parser.floatAttr("width", 0f)
                                val h = parser.floatAttr("height", 0f)
                                val rx = parser.floatAttr("rx", 0f)
                                val ry = parser.floatAttr("ry", rx)
                                val rect = RectF(x, y, x + w, y + h)
                                drawWithFillAndStroke(canvas, parser, paint) {
                                    canvas.drawRoundRect(rect, rx, ry, paint)
                                }
                            }
                            "circle" -> {
                                val cx = parser.floatAttr("cx", 0f)
                                val cy = parser.floatAttr("cy", 0f)
                                val r = parser.floatAttr("r", 0f)
                                drawWithFillAndStroke(canvas, parser, paint) {
                                    canvas.drawCircle(cx, cy, r, paint)
                                }
                            }
                            "ellipse" -> {
                                val cx = parser.floatAttr("cx", 0f)
                                val cy = parser.floatAttr("cy", 0f)
                                val rx = parser.floatAttr("rx", 0f)
                                val ry = parser.floatAttr("ry", 0f)
                                val rect = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
                                drawWithFillAndStroke(canvas, parser, paint) {
                                    canvas.drawOval(rect, paint)
                                }
                            }
                            "line" -> {
                                val x1 = parser.floatAttr("x1", 0f)
                                val y1 = parser.floatAttr("y1", 0f)
                                val x2 = parser.floatAttr("x2", 0f)
                                val y2 = parser.floatAttr("y2", 0f)
                                paint.style = Paint.Style.STROKE
                                paint.color = parseColor(parser.getAttributeValue(null, "stroke")) ?: Color.parseColor("#D96B98")
                                paint.strokeWidth = parser.floatAttr("stroke-width", 2f)
                                paint.strokeCap = Paint.Cap.ROUND
                                canvas.drawLine(x1, y1, x2, y2, paint)
                            }
                            "polyline", "polygon" -> {
                                val pts = parser.getAttributeValue(null, "points")
                                    ?.trim()?.split(Regex("[\\s,]+"))?.mapNotNull { it.toFloatOrNull() }.orEmpty()
                                if (pts.size >= 4) {
                                    val path = Path()
                                    path.moveTo(pts[0], pts[1])
                                    var i = 2
                                    while (i + 1 < pts.size) {
                                        path.lineTo(pts[i], pts[i + 1])
                                        i += 2
                                    }
                                    if (tag == "polygon") path.close()
                                    drawWithFillAndStroke(canvas, parser, paint, defaultFill = tag == "polygon") {
                                        canvas.drawPath(path, paint)
                                    }
                                }
                            }
                            "path" -> {
                                val d = parser.getAttributeValue(null, "d").orEmpty()
                                val path = parseSvgPath(d)
                                drawWithFillAndStroke(canvas, parser, paint, defaultFill = false) {
                                    canvas.drawPath(path, paint)
                                }
                            }
                            "text" -> {
                                inText = true
                                textBuffer.setLength(0)
                                textPendingX = parser.floatAttr("x", 0f)
                                textPendingY = parser.floatAttr("y", 0f)
                                textFill = parseColor(parser.getAttributeValue(null, "fill")) ?: Color.parseColor("#49313D")
                                textSize = parser.floatAttr("font-size", 14f).coerceIn(8f, 48f)
                                textAnchor = when (parser.getAttributeValue(null, "text-anchor")) {
                                    "middle" -> Paint.Align.CENTER
                                    "end" -> Paint.Align.RIGHT
                                    else -> Paint.Align.LEFT
                                }
                                textBold = (parser.getAttributeValue(null, "font-weight") ?: "").contains("bold", true)
                            }
                        }
                    }
                    XmlPullParser.TEXT -> if (inText) {
                        textBuffer.append(parser.text.orEmpty())
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name?.lowercase() == "text" && inText) {
                            inText = false
                            val label = textBuffer.toString().trim()
                            if (label.isNotEmpty()) {
                                paint.style = Paint.Style.FILL
                                paint.color = textFill
                                paint.textSize = textSize
                                paint.textAlign = textAnchor
                                paint.typeface = if (textBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                                canvas.drawText(label, textPendingX, textPendingY, paint)
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        if (didTransform) canvas.restore()
    }

    private fun drawWithFillAndStroke(
        canvas: Canvas,
        parser: XmlPullParser,
        paint: Paint,
        defaultFill: Boolean = true,
        drawOp: () -> Unit,
    ) {
        val fillAttr = parser.getAttributeValue(null, "fill")
        val fillColor = when {
            fillAttr.equals("none", true) -> null
            fillAttr != null -> parseColor(fillAttr)
            defaultFill -> Color.parseColor("#FCE8F0")
            else -> null
        }
        if (fillColor != null) {
            paint.style = Paint.Style.FILL
            paint.color = fillColor
            val opacity = parser.floatAttr("fill-opacity", parser.floatAttr("opacity", 1f)).coerceIn(0f, 1f)
            paint.alpha = (Color.alpha(fillColor) * opacity).toInt()
            drawOp()
        }

        val strokeAttr = parser.getAttributeValue(null, "stroke")
        val strokeColor = if (strokeAttr.equals("none", true)) null else parseColor(strokeAttr)
        if (strokeColor != null) {
            paint.style = Paint.Style.STROKE
            paint.color = strokeColor
            paint.strokeWidth = parser.floatAttr("stroke-width", 2f)
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            drawOp()
        }
    }

    private fun XmlPullParser.floatAttr(name: String, fallback: Float): Float {
        val raw = getAttributeValue(null, name) ?: return fallback
        return raw.removeSuffix("px").removeSuffix("pt").trim().toFloatOrNull() ?: fallback
    }

    private fun parseColor(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val c = raw.trim().lowercase()
        return when (c) {
            "white" -> Color.WHITE
            "black" -> Color.BLACK
            "teal" -> Color.parseColor("#2C6E75")
            "green" -> Color.parseColor("#6C9A8B")
            "gray", "grey" -> Color.parseColor("#6B747D")
            "red" -> Color.parseColor("#B84A4A")
            "blue" -> Color.parseColor("#3E6B89")
            "orange" -> Color.parseColor("#C47D3B")
            "yellow" -> Color.parseColor("#E6C25A")
            "none", "transparent" -> null
            else -> runCatching { Color.parseColor(raw.trim()) }.getOrNull()
        }
    }

    private fun parseSvgPath(d: String): Path {
        val path = Path()
        val tokens = Regex("""[MmLlHhVvQqCcZz]|-?\d*\.?\d+""").findAll(d).map { it.value }.toList()
        var idx = 0
        var cmd = ' '
        var curX = 0f
        var curY = 0f
        while (idx < tokens.size) {
            val tok = tokens[idx]
            if (tok.length == 1 && tok[0].isLetter()) {
                cmd = tok[0]
                idx++
            }
            fun nextNum(): Float = tokens.getOrNull(idx++)?.toFloatOrNull() ?: 0f
            when (cmd) {
                'M' -> { curX = nextNum(); curY = nextNum(); path.moveTo(curX, curY); cmd = 'L' }
                'm' -> { curX += nextNum(); curY += nextNum(); path.moveTo(curX, curY); cmd = 'l' }
                'L' -> { curX = nextNum(); curY = nextNum(); path.lineTo(curX, curY) }
                'l' -> { curX += nextNum(); curY += nextNum(); path.lineTo(curX, curY) }
                'H' -> { curX = nextNum(); path.lineTo(curX, curY) }
                'h' -> { curX += nextNum(); path.lineTo(curX, curY) }
                'V' -> { curY = nextNum(); path.lineTo(curX, curY) }
                'v' -> { curY += nextNum(); path.lineTo(curX, curY) }
                'Q' -> {
                    val x1 = nextNum(); val y1 = nextNum()
                    curX = nextNum(); curY = nextNum()
                    path.quadTo(x1, y1, curX, curY)
                }
                'C' -> {
                    val x1 = nextNum(); val y1 = nextNum()
                    val x2 = nextNum(); val y2 = nextNum()
                    curX = nextNum(); curY = nextNum()
                    path.cubicTo(x1, y1, x2, y2, curX, curY)
                }
                'Z', 'z' -> path.close()
                else -> idx++
            }
        }
        return path
    }
}
