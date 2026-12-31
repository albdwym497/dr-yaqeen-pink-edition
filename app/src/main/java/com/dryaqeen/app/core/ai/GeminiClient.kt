package com.dryaqeen.app.core.ai

import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.core.network.GeminiContent
import com.dryaqeen.app.core.network.GeminiExplanationPayload
import com.dryaqeen.app.core.network.GeminiGenerationConfig
import com.dryaqeen.app.core.network.GeminiInlineData
import com.dryaqeen.app.core.network.GeminiMcqListPayload
import com.dryaqeen.app.core.network.GeminiPart
import com.dryaqeen.app.core.network.GeminiRequest
import com.dryaqeen.app.domain.model.AiConnectionMode
import com.dryaqeen.app.domain.model.AiExplanation
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.MedicalDiagram
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Isolated AI engine responsible for building Gemini requests, retrying transient failures,
 * mapping HTTP/auth/quota/network errors cleanly, sanitizing SVG diagrams, and parsing JSON.
 * Zero ViewModel or Compose coupling.
 */
@Singleton
class GeminiClient @Inject constructor(
    private val api: GeminiApiService,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun buildEndpointUrl(settings: UserSettings): AppResult<String> {
        val model = settings.aiModel.trim().ifBlank { "gemini-2.5-flash" }
        return when (settings.aiConnectionMode) {
            AiConnectionMode.BYOK_DIRECT ->
                AppResult.Success("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            AiConnectionMode.BACKEND_PROXY -> {
                val base = settings.proxyBaseUrl.trim().trimEnd('/')
                if (base.isEmpty() || !base.startsWith("https://")) {
                    AppResult.Error(
                        "رابط الخادم الوسيط (Proxy) يجب أن يبدأ بـ https://.",
                        code = ErrorCode.INVALID_FORMAT,
                    )
                } else {
                    AppResult.Success("$base/v1beta/models/$model:generateContent")
                }
            }
        }
    }

    suspend fun testConnection(apiKey: String?, settings: UserSettings): AppResult<String> {
        val key = apiKey.orEmpty().trim()
        if (settings.aiConnectionMode == AiConnectionMode.BYOK_DIRECT && key.isEmpty()) {
            return AppResult.Error("لم يتم إدخال مفتاح Gemini API بعد.", code = ErrorCode.MISSING_API_KEY)
        }
        val urlResult = buildEndpointUrl(settings)
        if (urlResult is AppResult.Error) return urlResult
        val url = (urlResult as AppResult.Success).value

        val request = GeminiRequest(
            contents = listOf(GeminiContent(role = "user", parts = listOf(GeminiPart(text = "Reply strictly with {\"status\":\"ok\"}")))),
            generationConfig = GeminiGenerationConfig(temperature = 0f, maxOutputTokens = 32),
        )
        return executeWithRetry(url, key, request).let { result ->
            when (result) {
                is AppResult.Success -> AppResult.Success("تم الاتصال بنجاح بالنموذج ${settings.aiModel}.")
                is AppResult.Error -> result
            }
        }
    }

    suspend fun explainSelection(
        apiKey: String?,
        settings: UserSettings,
        selectedText: String,
        imagePngBytes: ByteArray?,
        documentTitle: String,
        pageIndex: Int,
        pageId: Long?,
        subjectId: Long?,
    ): AppResult<AiExplanation> {
        val key = apiKey.orEmpty().trim()
        if (settings.aiConnectionMode == AiConnectionMode.BYOK_DIRECT && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API من الإعدادات أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val urlResult = buildEndpointUrl(settings)
        if (urlResult is AppResult.Error) return urlResult
        val url = (urlResult as AppResult.Success).value

        val parts = mutableListOf<GeminiPart>()
        val contextPrompt = buildString {
            appendLine("Lecture: $documentTitle (Page ${pageIndex + 1})")
            if (selectedText.isNotBlank()) {
                appendLine("Selected text:")
                appendLine(selectedText.take(3500))
            } else {
                appendLine("No text layer extracted; carefully analyze the attached cropped lecture snippet image.")
            }
            appendLine("Produce a clear Arabic medical explanation preserving exact English medical terms, clinical correlation, certainty note, verifiable references if known, and a clean schematic SVG diagram.")
        }
        parts += GeminiPart(text = contextPrompt)
        if (imagePngBytes != null && imagePngBytes.isNotEmpty()) {
            parts += GeminiPart(
                inlineData = GeminiInlineData(
                    mimeType = "image/png",
                    data = Base64.getEncoder().encodeToString(imagePngBytes),
                ),
            )
        }

        val request = GeminiRequest(
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = MedicalSystemPrompt.POINT_TO_EXPLAIN_SYSTEM))),
            contents = listOf(GeminiContent(role = "user", parts = parts)),
            generationConfig = GeminiGenerationConfig(temperature = 0.25f, maxOutputTokens = 2048),
        )

        return when (val raw = executeWithRetry(url, key, request)) {
            is AppResult.Error -> raw
            is AppResult.Success -> parseExplanation(
                rawText = raw.value,
                selectedText = selectedText,
                documentTitle = documentTitle,
                pageIndex = pageIndex,
                pageId = pageId,
                subjectId = subjectId,
            )
        }
    }

    suspend fun generateClinicalMcqs(
        apiKey: String?,
        settings: UserSettings,
        sourceText: String,
        subjectId: Long,
        documentId: Long?,
        documentTitle: String,
        count: Int,
    ): AppResult<List<McqQuestion>> {
        val key = apiKey.orEmpty().trim()
        if (settings.aiConnectionMode == AiConnectionMode.BYOK_DIRECT && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API من الإعدادات أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val urlResult = buildEndpointUrl(settings)
        if (urlResult is AppResult.Error) return urlResult
        val url = (urlResult as AppResult.Success).value

        val safeCount = count.coerceIn(1, 5)
        val request = GeminiRequest(
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = MedicalSystemPrompt.MCQ_GENERATOR_SYSTEM))),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(
                        GeminiPart(
                            text = "Generate $safeCount USMLE-style clinical vignette MCQ(s) grounded strictly in this excerpt from \"$documentTitle\":\n\n${sourceText.take(6000)}",
                        ),
                    ),
                ),
            ),
            generationConfig = GeminiGenerationConfig(temperature = 0.3f, maxOutputTokens = 2500),
        )

        return when (val raw = executeWithRetry(url, key, request)) {
            is AppResult.Error -> raw
            is AppResult.Success -> parseMcqs(raw.value, subjectId, documentId)
        }
    }

    suspend fun generateMnemonic(
        apiKey: String?,
        settings: UserSettings,
        topic: String,
        itemsText: String,
        language: String,
    ): AppResult<String> {
        val key = apiKey.orEmpty().trim()
        if (settings.aiConnectionMode == AiConnectionMode.BYOK_DIRECT && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API من الإعدادات أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val urlResult = buildEndpointUrl(settings)
        if (urlResult is AppResult.Error) return urlResult
        val url = (urlResult as AppResult.Success).value

        val langLabel = if (language == "ar") "Arabic" else "English"
        val request = GeminiRequest(
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = MedicalSystemPrompt.MNEMONIC_SYSTEM))),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(
                        GeminiPart(text = "Topic: $topic\nLanguage: $langLabel\nItems (preserve ALL):\n${itemsText.take(3000)}"),
                    ),
                ),
            ),
            generationConfig = GeminiGenerationConfig(temperature = 0.45f, maxOutputTokens = 1024),
        )

        return executeWithRetry(url, key, request)
    }

    internal fun parseExplanation(
        rawText: String,
        selectedText: String,
        documentTitle: String,
        pageIndex: Int,
        pageId: Long?,
        subjectId: Long?,
    ): AppResult<AiExplanation> {
        val cleaned = stripCodeFences(rawText)
        return runCatching {
            val dto = json.decodeFromString<GeminiExplanationPayload>(cleaned)
            if (dto.medicalExplanationAr.isBlank()) {
                return AppResult.Error("استجابة النموذج غير مكتملة ولا تحتوي على شرح طبي.", code = ErrorCode.INVALID_RESPONSE)
            }
            val sanitizedSvg = SvgSanitizer.sanitize(dto.svg)
            val diagram = sanitizedSvg.svg?.let { safeSvg ->
                MedicalDiagram(
                    explanationId = 0,
                    diagramType = dto.diagramType.ifBlank { "flowchart" },
                    title = dto.diagramTitle.ifBlank { "مخطط تعليمي" },
                    svgContent = safeSvg,
                )
            }
            AppResult.Success(
                AiExplanation(
                    pageId = pageId,
                    subjectId = subjectId,
                    documentTitle = documentTitle,
                    pageNumber = pageIndex + 1,
                    selectedText = selectedText,
                    medicalExplanationAr = dto.medicalExplanationAr.trim(),
                    clinicalCorrelationAr = dto.clinicalCorrelationAr.trim(),
                    certaintyNoteAr = dto.certaintyNoteAr.trim(),
                    references = dto.references.filter { it.isNotBlank() },
                    diagram = diagram,
                ),
            )
        }.getOrElse {
            AppResult.Error(
                "تعذر تحليل استجابة Gemini بصيغة JSON منظمة. حاولي إعادة الطلب.",
                cause = it,
                code = ErrorCode.INVALID_RESPONSE,
            )
        }
    }

    internal fun parseMcqs(
        rawText: String,
        subjectId: Long,
        documentId: Long?,
    ): AppResult<List<McqQuestion>> {
        val cleaned = stripCodeFences(rawText)
        return runCatching {
            val dto = json.decodeFromString<GeminiMcqListPayload>(cleaned)
            val valid = dto.questions.mapNotNull { q ->
                if (q.vignette.isBlank() || q.options.size < 2 || q.correctIndices.isEmpty()) {
                    null
                } else {
                    val safeIndices = q.correctIndices.filter { it in q.options.indices }.ifEmpty { listOf(0) }
                    McqQuestion(
                        subjectId = subjectId,
                        documentId = documentId,
                        vignette = q.vignette.trim(),
                        options = q.options.map { it.trim() },
                        correctIndices = safeIndices,
                        correctExplanation = q.correctExplanation.trim(),
                        distractorsExplanation = q.distractorsExplanation.map { it.trim() },
                        keyTakeaway = q.keyTakeaway.trim(),
                        sourceCitation = q.sourceCitation.trim(),
                    )
                }
            }
            if (valid.isEmpty()) {
                AppResult.Error("لم ينتج النموذج أسئلة سريرية صالحة من هذا المحتوى.", code = ErrorCode.INVALID_RESPONSE)
            } else {
                AppResult.Success(valid)
            }
        }.getOrElse {
            AppResult.Error("تعذر تحليل الأسئلة المولّدة بصيغة JSON صالحة.", it, ErrorCode.INVALID_RESPONSE)
        }
    }

    internal fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("```")) {
            trimmed
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            trimmed
        }
    }

    private suspend fun executeWithRetry(
        url: String,
        apiKey: String,
        request: GeminiRequest,
        maxAttempts: Int = 2,
    ): AppResult<String> {
        var lastError: AppResult.Error = AppResult.Error("تعذر الاتصال بخدمة الذكاء الاصطناعي.", code = ErrorCode.NETWORK_UNAVAILABLE)

        for (attempt in 1..maxAttempts) {
            try {
                val response = api.generateContent(url, apiKey, request)
                if (response.isSuccessful) {
                    val text = response.body()?.candidates?.firstOrNull()?.content?.parts
                        ?.firstOrNull { !it.text.isNullOrBlank() }?.text
                    return if (!text.isNullOrBlank()) {
                        AppResult.Success(text)
                    } else {
                        AppResult.Error("عاد الخادم باستجابة فارغة.", code = ErrorCode.INVALID_RESPONSE)
                    }
                }

                val code = response.code()
                return when (code) {
                    401, 403 -> AppResult.Error("مفتاح API غير صالح أو لا يملك الصلاحية المطلوبة ($code).", code = ErrorCode.AUTH_FAILED)
                    404 -> AppResult.Error("النموذج المطلوب غير متاح في المسار المحدد ($code). تحققي من اسم النموذج بالإعدادات.", code = ErrorCode.NOT_FOUND)
                    429 -> AppResult.Error("تم تجاوز الحصة أو معدل الطلبات لخدمة Gemini ($code).", code = ErrorCode.QUOTA_EXCEEDED)
                    400 -> AppResult.Error("الطلب غير صالح ($code). تحققي من المحتوى المحدد أو إعدادات النموذج.", code = ErrorCode.INVALID_FORMAT)
                    in 500..599 -> {
                        lastError = AppResult.Error("خطأ مؤقت في خادم Gemini ($code).", code = ErrorCode.NETWORK_UNAVAILABLE)
                        if (attempt < maxAttempts) {
                            delay(700L * attempt)
                            continue
                        }
                        lastError
                    }
                    else -> AppResult.Error("فشل الطلب برمز HTTP $code.", code = ErrorCode.UNKNOWN)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                lastError = AppResult.Error("انتهت مهلة الاتصال بخدمة Gemini. تحققي من سرعة الشبكة.", e, ErrorCode.TIMEOUT)
                if (attempt < maxAttempts) delay(700L * attempt)
            } catch (e: IOException) {
                return AppResult.Error("لا يوجد اتصال بالإنترنت أو تعذر الوصول إلى الخادم.", e, ErrorCode.NETWORK_UNAVAILABLE)
            } catch (e: Exception) {
                return AppResult.Error("حدث خطأ غير متوقع أثناء الاتصال بـ Gemini.", e, ErrorCode.UNKNOWN)
            }
        }
        return lastError
    }
}
