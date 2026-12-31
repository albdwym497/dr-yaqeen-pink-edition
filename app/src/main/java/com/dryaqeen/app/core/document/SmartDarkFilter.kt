package com.dryaqeen.app.core.document

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorMatrix
import com.dryaqeen.app.domain.model.NightModePreset
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Medical-grade Smart Dark Mode & Warm Paper Mode processor.
 *
 * Unlike naive full-screen inversion that destroys Histology (H&E pink/purple),
 * anatomy atlases, and X-ray polarity, [processBitmapSmartDark] inspects local
 * color saturation and luminance blocks to invert white paper/text regions while
 * preserving photographic and colorful medical imagery with comfortable dimmed brightness.
 */
object SmartDarkFilter {

    /**
     * Generates a lightweight Compose/Android ColorMatrix for instant preview
     * when rendering Warm Paper or gentle brightness dimming.
     */
    fun warmPaperColorMatrix(intensity: Float = 0.85f): ColorMatrix {
        val t = intensity.coerceIn(0.2f, 1f)
        return ColorMatrix(
            floatArrayOf(
                1.00f, 0f, 0f, 0f, 6f * t,
                0f, 0.96f - 0.04f * t, 0f, 0f, 2f * t,
                0f, 0f, 0.88f - 0.08f * t, 0f, -6f * t,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    /**
     * Applies [preset] onto a mutable copy of [source].
     * For [NightModePreset.SMART_DARK]:
     * - Detects saturated medical image tiles (e.g., Histology H&E, color diagrams)
     *   and dark X-ray tiles; keeps their original hues intact with gentle dimming.
     * - Converts neutral white paper backgrounds into comfortable slate-teal dark surfaces
     *   and lifts dark text to soft off-white for high legibility without glare.
     */
    fun applyPreset(
        source: Bitmap,
        preset: NightModePreset,
        intensity: Float = 0.85f,
        preserveMedicalImages: Boolean = true,
    ): Bitmap {
        if (preset == NightModePreset.ORIGINAL) return source

        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val clamped = intensity.coerceIn(0.35f, 1f)
        when (preset) {
            NightModePreset.WARM_PAPER -> applyWarmPaperPixels(pixels, clamped)
            NightModePreset.SMART_DARK -> {
                val preserveMask = if (preserveMedicalImages) {
                    buildMedicalImageMask(pixels, width, height)
                } else {
                    BooleanArray(pixels.size)
                }
                applySmartDarkPixels(pixels, preserveMask, clamped)
            }
            NightModePreset.ORIGINAL -> Unit
        }

        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    /**
     * Divides the page into coarse tiles (e.g. 24×24 px) and marks tiles that resemble
     * color medical photos (Histology, colorful anatomical illustrations) or dark radiographs
     * (X-ray / MRI / CT) so their colors and polarity are preserved.
     */
    private fun buildMedicalImageMask(
        pixels: IntArray,
        width: Int,
        height: Int,
        tileSize: Int = 24,
    ): BooleanArray {
        val cols = (width + tileSize - 1) / tileSize
        val rows = (height + tileSize - 1) / tileSize
        val tileIsMedia = BooleanArray(cols * rows)

        for (ty in 0 until rows) {
            val yStart = ty * tileSize
            val yEnd = min(yStart + tileSize, height)
            for (tx in 0 until cols) {
                val xStart = tx * tileSize
                val xEnd = min(xStart + tileSize, width)
                var saturatedCount = 0
                var darkGrayCount = 0
                var total = 0
                var minLum = 255
                var maxLum = 0

                var y = yStart
                while (y < yEnd) {
                    val rowOffset = y * width
                    var x = xStart
                    while (x < xEnd) {
                        val c = pixels[rowOffset + x]
                        val r = Color.red(c)
                        val g = Color.green(c)
                        val b = Color.blue(c)
                        val mx = max(r, max(g, b))
                        val mn = min(r, min(g, b))
                        val lum = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt()
                        if (lum < minLum) minLum = lum
                        if (lum > maxLum) maxLum = lum

                        val sat = if (mx == 0) 0f else (mx - mn).toFloat() / mx.toFloat()
                        if (sat > 0.22f && mx > 45) saturatedCount++
                        if (lum < 75 && sat < 0.12f) darkGrayCount++
                        total++
                        x += 2
                    }
                    y += 2
                }
                if (total > 0) {
                    val satRatio = saturatedCount.toFloat() / total
                    val darkRatio = darkGrayCount.toFloat() / total
                    val midTonePhoto = darkRatio > 0.35f && (maxLum - minLum) > 55
                    if (satRatio > 0.14f || midTonePhoto) {
                        tileIsMedia[ty * cols + tx] = true
                    }
                }
            }
        }

        // Expand media mask by 1 tile border to avoid harsh seams around Histology photos / X-rays
        val expanded = BooleanArray(cols * rows)
        for (ty in 0 until rows) {
            for (tx in 0 until cols) {
                var preserve = tileIsMedia[ty * cols + tx]
                if (!preserve) {
                    var dy = -1
                    while (dy <= 1 && !preserve) {
                        var dx = -1
                        while (dx <= 1 && !preserve) {
                            val ny = ty + dy
                            val nx = tx + dx
                            if (ny in 0 until rows && nx in 0 until cols && tileIsMedia[ny * cols + nx]) {
                                preserve = true
                            }
                            dx++
                        }
                        dy++
                    }
                }
                expanded[ty * cols + tx] = preserve
            }
        }

        val pixelMask = BooleanArray(pixels.size)
        for (y in 0 until height) {
            val ty = y / tileSize
            val rowOffset = y * width
            for (x in 0 until width) {
                val tx = x / tileSize
                pixelMask[rowOffset + x] = expanded[ty * cols + tx]
            }
        }
        return pixelMask
    }

    private fun applyWarmPaperPixels(pixels: IntArray, intensity: Float) {
        val factorR = 0.99f
        val factorG = 0.95f - 0.04f * intensity
        val factorB = 0.87f - 0.09f * intensity
        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            val r = (Color.red(c) * factorR).roundToInt().coerceIn(0, 255)
            val g = (Color.green(c) * factorG).roundToInt().coerceIn(0, 255)
            val b = (Color.blue(c) * factorB).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.argb(a, r, g, b)
        }
    }

    private fun applySmartDarkPixels(
        pixels: IntArray,
        preserveMask: BooleanArray,
        intensity: Float,
    ) {
        val bgR = (20 + (1f - intensity) * 28).roundToInt()
        val bgG = (28 + (1f - intensity) * 30).roundToInt()
        val bgB = (30 + (1f - intensity) * 32).roundToInt()
        val mediaDim = 0.86f + (1f - intensity) * 0.12f

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)

            if (preserveMask[i]) {
                // Keep original hue and X-ray polarity; dim only gently to reduce eye strain
                val nr = (r * mediaDim).roundToInt().coerceIn(0, 255)
                val ng = (g * mediaDim).roundToInt().coerceIn(0, 255)
                val nb = (b * mediaDim).roundToInt().coerceIn(0, 255)
                pixels[i] = Color.argb(a, nr, ng, nb)
            } else {
                val invR = 255 - r
                val invG = 255 - g
                val invB = 255 - b
                val t = invR * 0.299f + invG * 0.587f + invB * 0.114f
                val lumNorm = (t / 255f).coerceIn(0f, 1f)
                // Soft dark teal-charcoal background (#141C1E) -> warm soft white text (#E8ECEB)
                val nr = (bgR + (232 - bgR) * lumNorm).roundToInt().coerceIn(0, 255)
                val ng = (bgG + (236 - bgG) * lumNorm).roundToInt().coerceIn(0, 255)
                val nb = (bgB + (235 - bgB) * lumNorm).roundToInt().coerceIn(0, 255)
                pixels[i] = Color.argb(a, nr, ng, nb)
            }
        }
    }
}
