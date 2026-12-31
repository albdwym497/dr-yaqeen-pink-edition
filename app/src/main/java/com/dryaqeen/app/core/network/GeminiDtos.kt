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
    /** Gemini 2.5+ marks internal reasoning tokens with thought=true; ignore them when reading final output. */
    val thought: Boolean? = null,
)

@Serializable
data class GeminiInlineData(
    val mimeType: String,
    val data: String,
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Float? = null,
    val maxOutputTokens: Int? = null,
    /** Pass "application/json" explicitly ONLY for structured JSON calls; null for plain text. */
    val responseMimeType: String? = null,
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
data class GeminiErrorEnvelope(
    val error: GeminiErrorBody? = null,
)

@Serializable
data class GeminiErrorBody(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null,
    val details: List<GeminiErrorDetail> = emptyList(),
)

@Serializable
data class GeminiErrorDetail(
    val reason: String? = null,
    val domain: String? = null,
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

@Serializable
data class GeminiFlashcardItemPayload(
    val topic: String = "",
    val front: String = "",
    val back: String = "",
    val hint: String = "",
)

@Serializable
data class GeminiFlashcardListPayload(
    val flashcards: List<GeminiFlashcardItemPayload> = emptyList(),
)

@Serializable
data class GeminiModelsListResponse(
    val models: List<GeminiModelInfo> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable
data class GeminiModelInfo(
    val name: String = "",
    val baseModelId: String? = null,
    val version: String? = null,
    val displayName: String? = null,
    val description: String? = null,
    val inputTokenLimit: Int? = null,
    val outputTokenLimit: Int? = null,
    val supportedGenerationMethods: List<String> = emptyList(),
)

