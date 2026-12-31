package com.dryaqeen.app.core.ink

import androidx.ink.brush.Brush
import androidx.ink.storage.decode
import androidx.ink.storage.encode
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInputBatch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64

@Serializable
enum class SerializedStockBrush {
    PressurePenLatest,
    MarkerLatest,
    HighlighterLatest,
    DashedLineLatest,
}

@Serializable
data class SerializedBrushPayload(
    val size: Float,
    val colorLong: Long,
    val epsilon: Float,
    val stockBrush: SerializedStockBrush,
    val toolType: String = "PEN",
)

@Serializable
data class SerializedStrokePayload(
    val inputsBase64: String,
    val brush: SerializedBrushPayload,
    val refWidth: Float = 1000f,
    val refHeight: Float = 1400f,
    val audioAnchorId: Long? = null,
    val groupId: String = "",
)

/**
 * Compact, lossless serialization of AndroidX Ink [Stroke] objects using
 * official [StrokeInputBatch.encode] / [StrokeInputBatch.decode] streams.
 * Preserves vector geometry, pressure, tilt, orientation, and brush metadata
 * without ever rasterizing strokes to bitmaps.
 */
object InkSerializer {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun familyToEnum(brush: Brush): SerializedStockBrush = when (brush.family) {
        BrushFactory.highlighterFamily -> SerializedStockBrush.HighlighterLatest
        BrushFactory.markerFamily -> SerializedStockBrush.MarkerLatest
        BrushFactory.dashedFamily -> SerializedStockBrush.DashedLineLatest
        else -> SerializedStockBrush.PressurePenLatest
    }

    private fun enumToFamily(kind: SerializedStockBrush) = when (kind) {
        SerializedStockBrush.HighlighterLatest -> BrushFactory.highlighterFamily
        SerializedStockBrush.MarkerLatest -> BrushFactory.markerFamily
        SerializedStockBrush.DashedLineLatest -> BrushFactory.dashedFamily
        SerializedStockBrush.PressurePenLatest -> BrushFactory.pressurePenFamily
    }

    fun serialize(
        stroke: Stroke,
        toolType: String,
        refWidth: Float,
        refHeight: Float,
        audioAnchorId: Long? = null,
        groupId: String = "",
    ): String {
        val rawBytes = ByteArrayOutputStream().use { out ->
            stroke.inputs.encode(out)
            out.toByteArray()
        }
        val b64 = Base64.getEncoder().encodeToString(rawBytes)
        val payload = SerializedStrokePayload(
            inputsBase64 = b64,
            brush = SerializedBrushPayload(
                size = stroke.brush.size,
                colorLong = stroke.brush.colorLong,
                epsilon = stroke.brush.epsilon,
                stockBrush = familyToEnum(stroke.brush),
                toolType = toolType,
            ),
            refWidth = refWidth,
            refHeight = refHeight,
            audioAnchorId = audioAnchorId,
            groupId = groupId,
        )
        return json.encodeToString(payload)
    }

    data class DeserializedStroke(
        val stroke: Stroke,
        val toolType: String,
        val refWidth: Float,
        val refHeight: Float,
        val audioAnchorId: Long?,
        val groupId: String,
    )

    fun deserialize(data: String): DeserializedStroke? = runCatching {
        val payload = json.decodeFromString<SerializedStrokePayload>(data)
        val bytes = Base64.getDecoder().decode(payload.inputsBase64)
        val inputs = ByteArrayInputStream(bytes).use { input ->
            StrokeInputBatch.decode(input)
        }
        val safeSize = payload.brush.size.coerceAtLeast(0.5f)
        val safeEpsilon = payload.brush.epsilon.coerceIn(0.01f, safeSize)
        val brush = Brush.createWithColorLong(
            family = enumToFamily(payload.brush.stockBrush),
            colorLong = payload.brush.colorLong,
            size = safeSize,
            epsilon = safeEpsilon,
        )
        DeserializedStroke(
            stroke = Stroke(brush = brush, inputs = inputs),
            toolType = payload.brush.toolType,
            refWidth = payload.refWidth.coerceAtLeast(1f),
            refHeight = payload.refHeight.coerceAtLeast(1f),
            audioAnchorId = payload.audioAnchorId,
            groupId = payload.groupId,
        )
    }.getOrNull()
}
