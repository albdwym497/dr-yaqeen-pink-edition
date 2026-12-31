package com.dryaqeen.app.core.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses and downscales images before Base64.NO_WRAP encoding to stay comfortably
 * under Gemini Developer API inline payload limits and prevent OutOfMemoryError on tablets/phones.
 */
object ImagePayloadEncoder {
    const val DEFAULT_MAX_DIMENSION_PX = 1280
    const val DEFAULT_JPEG_QUALITY = 78

    data class EncodedImage(
        val mimeType: String,
        val base64Data: String,
        val compressedSizeBytes: Int,
        val width: Int,
        val height: Int,
    )

    /** Pure JVM math helper computing target scaled dimensions preserving aspect ratio. */
    fun computeScaledDimensions(
        srcWidth: Int,
        srcHeight: Int,
        maxDimension: Int = DEFAULT_MAX_DIMENSION_PX,
    ): Pair<Int, Int> {
        if (srcWidth <= 0 || srcHeight <= 0) return 0 to 0
        val longest = max(srcWidth, srcHeight)
        if (longest <= maxDimension) return srcWidth to srcHeight
        val scale = maxDimension.toFloat() / longest.toFloat()
        val dstW = (srcWidth * scale).roundToInt().coerceAtLeast(1)
        val dstH = (srcHeight * scale).roundToInt().coerceAtLeast(1)
        return dstW to dstH
    }

    /** Pure JVM helper computing power-of-two inSampleSize for safe BitmapFactory decoding. */
    fun computeInSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        maxDimension: Int = DEFAULT_MAX_DIMENSION_PX,
    ): Int {
        var sample = 1
        val longest = max(srcWidth, srcHeight)
        while ((longest / sample) > (maxDimension * 2)) {
            sample *= 2
        }
        return sample
    }

    /** Encodes raw bytes with NO_WRAP flag (falls back to java.util.Base64 in JVM unit tests). */
    fun encodeBase64NoWrap(bytes: ByteArray): String {
        val androidEncoded = runCatching {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        }.getOrNull()
        return if (!androidEncoded.isNullOrEmpty()) {
            androidEncoded
        } else {
            // Standard RFC 4648 single-line Base64 (equivalent to Android Base64.NO_WRAP)
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }

    /**
     * Safely decodes, downscales to <= maxDimension px, JPEG-compresses, and encodes
     * an image byte array using Base64.NO_WRAP. If Android Bitmap APIs are unavailable
     * (e.g., plain JVM unit tests), encodes the raw bytes cleanly without crashing.
     */
    fun prepareForGemini(
        rawBytes: ByteArray,
        maxDimension: Int = DEFAULT_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY,
    ): EncodedImage {
        if (rawBytes.isEmpty()) {
            return EncodedImage("image/jpeg", "", 0, 0, 0)
        }
        val compressed = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@runCatching null
            }

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return@runCatching null

            val (targetW, targetH) = computeScaledDimensions(decoded.width, decoded.height, maxDimension)
            val scaled = if (targetW < decoded.width || targetH < decoded.height) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(40, 95), out)
            val jpegBytes = out.toByteArray()
            val finalW = scaled.width
            val finalH = scaled.height
            scaled.recycle()

            EncodedImage(
                mimeType = "image/jpeg",
                base64Data = encodeBase64NoWrap(jpegBytes),
                compressedSizeBytes = jpegBytes.size,
                width = finalW,
                height = finalH,
            )
        }.getOrNull()

        return compressed ?: EncodedImage(
            mimeType = "image/png",
            base64Data = encodeBase64NoWrap(rawBytes),
            compressedSizeBytes = rawBytes.size,
            width = 0,
            height = 0,
        )
    }
}
