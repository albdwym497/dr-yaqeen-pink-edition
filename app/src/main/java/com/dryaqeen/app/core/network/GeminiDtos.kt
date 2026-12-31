package com.dryaqeen.app.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GeminiRequest(
    @SerialName("system_instruction") val systemInstruction: GeminiContent? = null,
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig? = null,
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>,
)

@Serializable
data class GeminiPart(
    val text: String? = null,
    val inlineData: GeminiInlineData? = null,
)

@Serializable
data class GeminiInlineData(
    val mimeType: String,
    val data: String,
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Float = 0.25f,
    val maxOutputTokens: Int = 2048,
    val responseMimeType: String? = "application/json",
)

@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val error: GeminiErrorBody? = null,
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null,
)

@Serializable
data class GeminiErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
)

@Serializable
data class GeminiExplanationPayload(
    @SerialName("medical_explanation_ar") val medicalExplanationAr: String = "",
    @SerialName("clinical_correlation_ar") val clinicalCorrelationAr: String = "",
    @SerialName("certainty_note_ar") val certaintyNoteAr: String = "",
    val references: List<String> = emptyList(),
    @SerialName("diagram_title") val diagramTitle: String = "",
    @SerialName("diagram_type") val diagramType: String = "flowchart",
    val svg: String? = null,
)

@Serializable
data class GeminiMcqItemPayload(
    val vignette: String = "",
    val options: List<String> = emptyList(),
    @SerialName("correct_indices") val correctIndices: List<Int> = emptyList(),
    @SerialName("correct_explanation") val correctExplanation: String = "",
    @SerialName("distractors_explanation") val distractorsExplanation: List<String> = emptyList(),
    @SerialName("key_takeaway") val keyTakeaway: String = "",
    @SerialName("source_citation") val sourceCitation: String = "",
)

@Serializable
data class GeminiMcqListPayload(
    val questions: List<GeminiMcqItemPayload> = emptyList(),
)
