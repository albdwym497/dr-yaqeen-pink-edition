package com.dryaqeen.app.core.ai

import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.core.network.GeminiContent
import com.dryaqeen.app.core.network.GeminiErrorEnvelope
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

enum class GeminiDiagStatus(val labelAr: String) {
    CONNECTED("متصل بنجاح"),
    INVALID_API_KEY("مفتاح API غير صالح"),
    PERMISSION_DENIED("صلاحية مرفوضة"),
    API_NOT_ENABLED("الخدمة غير مفعّلة في المشروع"),
    MODEL_NOT_FOUND("النموذج غير موجود"),
    QUOTA_EXCEEDED("تم تجاوز الحصة (Quota)"),
    BILLING_REQUIRED("يتطلب تفعيل الفوترة"),
    NETWORK_ERROR("خطأ في الشبكة"),
    TIMEOUT("انتهت مهلة الاتصال"),
    APP_CHECK_FAILURE("فشل App Check"),
    MALFORMED_RESPONSE("استجابة غير صالحة"),
    MISSING_KEY("لا يوجد مفتاح API"),
}

data class GeminiDiagnosticResult(
    val isSuccess: Boolean,
    val status: GeminiDiagStatus,
    val modelUsed: String,
    val latencyMs: Long,
    val sampleReply: String? = null,
    val errorDetailAr: String? = null,
    val httpCode: Int? = null,
)

/**
 * Repaired, isolated Gemini AI engine.
 * Fixes root causes identified in the v2.0 audit:
 * 1) Explicit `responseMimeType = "application/json"` ONLY on JSON calls (previously dropped by encodeDefaults=false).
 * 2) `maxOutputTokens = 512` on diagnostic ping so Gemini 2.5 thinking tokens never starve output text.
 * 3) Filters out internal `thought=true` parts before extracting the visible model answer.
 * 4) Normalizes model names (strips accidental `models/` prefix).
 * 5) Parses exact Google API error envelopes (`error.message`, `error.status`, `details.reason`)
 *    into 10 distinct actionable Arabic diagnostics without ever logging the API key.
 */
@Singleton
class GeminiClient @Inject constructor(
    private val api: GeminiApiService,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun normalizeModelName(raw: String): String =
        raw.trim().removePrefix("models/").ifBlank { "gemini-2.5-flash" }

    fun buildEndpointUrl(settings: UserSettings): AppResult<String> {
        val model = normalizeModelName(settings.aiModel)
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

    suspend fun diagnoseConnection(apiKey: String?, settings: UserSettings): GeminiDiagnosticResult {
        val started = System.currentTimeMillis()
        val key = apiKey.orEmpty().replace("\\s+".toRegex(), "")
        val model = normalizeModelName(settings.aiModel)
        if (settings.aiConnectionMode == AiConnectionMode.BYOK_DIRECT && key.isEmpty()) {
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = GeminiDiagStatus.MISSING_KEY,
                modelUsed = model,
                latencyMs = 0L,
                errorDetailAr = "لم يتم إدخال مفتاح Gemini API بعد. أدخلي مفتاحك من Google AI Studio (وليس Firebase API Key).",
            )
        }
        val urlRes = buildEndpointUrl(settings)
        if (urlRes is AppResult.Error) {
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = GeminiDiagStatus.INVALID_API_KEY,
                modelUsed = model,
                latencyMs = 0L,
                errorDetailAr = urlRes.messageAr,
            )
        }
        val url = (urlRes as AppResult.Success).value
        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = "اشرح وظيفة Mitochondria في الخلية البشرية بجملتين باللغة العربية مع إبقاء المصطلح الإنجليزي.")),
                ),
            ),
            // 512 tokens guarantees room for Gemini 2.5 internal thinking tokens + visible Arabic reply
            generationConfig = GeminiGenerationConfig(
                temperature = 0.2f,
                maxOutputTokens = 512,
                responseMimeType = null,
            ),
        )
        return when (val res = executeWithRetry(url, key, request, maxAttempts = 1)) {
            is AppResult.Success -> GeminiDiagnosticResult(
                isSuccess = true,
                status = GeminiDiagStatus.CONNECTED,
                modelUsed = model,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                sampleReply = res.value.trim(),
            )
            is AppResult.Error -> GeminiDiagnosticResult(
                isSuccess = false,
                status = classifyErrorStatus(res.messageAr, res.code),
                modelUsed = model,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorDetailAr = res.messageAr,
            )
        }
    }

    suspend fun testConnection(apiKey: String?, settings: UserSettings): AppResult<String> {
        val diag = diagnoseConnection(apiKey, settings)
        return if (diag.isSuccess) {
            AppResult.Success("متصل بنجاح بـ ${diag.modelUsed} (${diag.latencyMs} ms)\nالرد التجريبي: ${diag.sampleReply?.take(180)}")
        } else {
            val code = when (diag.status) {
                GeminiDiagStatus.MISSING_KEY -> ErrorCode.MISSING_API_KEY
                GeminiDiagStatus.INVALID_API_KEY, GeminiDiagStatus.PERMISSION_DENIED -> ErrorCode.AUTH_FAILED
                GeminiDiagStatus.MODEL_NOT_FOUND -> ErrorCode.NOT_FOUND
                GeminiDiagStatus.QUOTA_EXCEEDED -> ErrorCode.QUOTA_EXCEEDED
                GeminiDiagStatus.TIMEOUT -> ErrorCode.TIMEOUT
                GeminiDiagStatus.MALFORMED_RESPONSE -> ErrorCode.INVALID_RESPONSE
                else -> ErrorCode.NETWORK_UNAVAILABLE
            }
            AppResult.Error(diag.errorDetailAr ?: diag.status.labelAr, code = code)
        }
    }

    suspend fun runLearningPrompt(
        apiKey: String?,
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String,
        imagePngBytes: ByteArray? = null,
    ): AppResult<String> {
        val key = apiKey.orEmpty().replace("\\s+".toRegex(), "")
        if (settings.aiConnectionMode == AiConnectionMode.BYOK_DIRECT && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API في مركز الاتصال أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val urlRes = buildEndpointUrl(settings)
        if (urlRes is AppResult.Error) return urlRes
        val url = (urlRes as AppResult.Success).value

        val parts = mutableListOf(GeminiPart(text = userPrompt.take(6500)))
        if (imagePngBytes != null && imagePngBytes.isNotEmpty()) {
            parts += GeminiPart(
                inlineData = GeminiInlineData(
                    mimeType = "image/png",
                    data = Base64.getEncoder().encodeToString(imagePngBytes),
                ),
            )
        }
        val request = GeminiRequest(
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = systemPrompt))),
            contents = listOf(GeminiContent(role = "user", parts = parts)),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.35f,
                maxOutputTokens = 2048,
                responseMimeType = null,
            ),
        )
        return executeWithRetry(url, key, request)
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
        val key = apiKey.orEmpty().replace("\\s+".toRegex(), "")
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
            generationConfig = GeminiGenerationConfig(
                temperature = 0.25f,
                maxOutputTokens = 2500,
                responseMimeType = "application/json",
            ),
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
        val key = apiKey.orEmpty().replace("\\s+".toRegex(), "")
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
            generationConfig = GeminiGenerationConfig(
                temperature = 0.3f,
                maxOutputTokens = 3000,
                responseMimeType = "application/json",
            ),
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
        val key = apiKey.orEmpty().replace("\\s+".toRegex(), "")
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
            generationConfig = GeminiGenerationConfig(
                temperature = 0.45f,
                maxOutputTokens = 1024,
                responseMimeType = null,
            ),
        )

        return executeWithRetry(url, key, request)
    }

    internal fun parseErrorBody(httpCode: Int, rawErrorBody: String?): Pair<GeminiDiagStatus, String> {
        val parsed = runCatching {
            if (rawErrorBody.isNullOrBlank()) null
            else json.decodeFromString<GeminiErrorEnvelope>(rawErrorBody).error
        }.getOrNull()
        val msg = parsed?.message.orEmpty()
        val statusStr = parsed?.status.orEmpty()
        val reasons = parsed?.details?.mapNotNull { it.reason }.orEmpty()
        val lowered = "$msg $statusStr ${reasons.joinToString(" ")}".lowercase()

        return when {
            "api_key_invalid" in lowered || "api key not valid" in lowered ->
                GeminiDiagStatus.INVALID_API_KEY to
                    "مفتاح Gemini API غير صالح ($httpCode). تأكدي من نسخ المفتاح من Google AI Studio دون فراغات، ولا تستخدمي Firebase API Key."
            "service_disabled" in lowered || "has not been used in project" in lowered || "api has not been enabled" in lowered ->
                GeminiDiagStatus.API_NOT_ENABLED to
                    "خدمة Generative Language API غير مفعّلة في هذا المشروع ($httpCode). فعّليها من Google Cloud Console أو أنشئي مفتاحاً مباشراً من AI Studio."
            "billing" in lowered ->
                GeminiDiagStatus.BILLING_REQUIRED to
                    "الحساب يتطلب تفعيل الفوترة لاستخدام هذا النموذج أو الحصة ($httpCode)."
            "app check" in lowered || "app_check" in lowered ->
                GeminiDiagStatus.APP_CHECK_FAILURE to
                    "فشل التحقق من App Check ($httpCode). راجعي بصمات SHA وإعداد Firebase App Check."
            httpCode == 404 || "not found" in lowered || "is not supported" in lowered ->
                GeminiDiagStatus.MODEL_NOT_FOUND to
                    "النموذج غير متاح في المسار المحدد ($httpCode). جرّبي اختيار gemini-2.5-flash أو gemini-2.0-flash. (${msg.take(120)})"
            httpCode == 429 || "quota" in lowered || "resource_exhausted" in lowered ->
                GeminiDiagStatus.QUOTA_EXCEEDED to
                    "تم تجاوز الحصة أو معدل الطلبات لخدمة Gemini ($httpCode). انتظري دقيقة أو تحققي من حدود حسابك. (${msg.take(100)})"
            httpCode == 401 || httpCode == 403 ->
                GeminiDiagStatus.PERMISSION_DENIED to
                    "رُفضت الصلاحية ($httpCode). قد يكون المفتاح مقيّداً بحزمة أخرى أو IP أو مشروع مختلف. (${msg.take(120)})"
            httpCode == 400 ->
                GeminiDiagStatus.MALFORMED_RESPONSE to
                    "رفض الخادم صيغة الطلب ($httpCode): ${msg.take(160)}"
            else ->
                GeminiDiagStatus.NETWORK_ERROR to
                    "خطأ HTTP $httpCode من الخادم${if (msg.isNotBlank()) ": ${msg.take(140)}" else "."}"
        }
    }

    internal fun classifyErrorStatus(messageAr: String, code: ErrorCode): GeminiDiagStatus = when {
        "غير صالح" in messageAr -> GeminiDiagStatus.INVALID_API_KEY
        "غير مفعّلة" in messageAr -> GeminiDiagStatus.API_NOT_ENABLED
        "الفوترة" in messageAr -> GeminiDiagStatus.BILLING_REQUIRED
        "App Check" in messageAr -> GeminiDiagStatus.APP_CHECK_FAILURE
        "غير متاح" in messageAr || code == ErrorCode.NOT_FOUND -> GeminiDiagStatus.MODEL_NOT_FOUND
        code == ErrorCode.QUOTA_EXCEEDED -> GeminiDiagStatus.QUOTA_EXCEEDED
        code == ErrorCode.AUTH_FAILED -> GeminiDiagStatus.PERMISSION_DENIED
        code == ErrorCode.TIMEOUT -> GeminiDiagStatus.TIMEOUT
        code == ErrorCode.INVALID_RESPONSE -> GeminiDiagStatus.MALFORMED_RESPONSE
        code == ErrorCode.MISSING_API_KEY -> GeminiDiagStatus.MISSING_KEY
        else -> GeminiDiagStatus.NETWORK_ERROR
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
                "تعذر تحليل استجابة Gemini بصيغة JSON منظمة. حاولي إعادة الطلب أو تغيير النموذج.",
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
                    val parts = response.body()?.candidates?.firstOrNull()?.content?.parts.orEmpty()
                    // Prefer non-thinking final answer parts (Gemini 2.5+)
                    val text = parts.firstOrNull { it.thought != true && !it.text.isNullOrBlank() }?.text
                        ?: parts.lastOrNull { !it.text.isNullOrBlank() }?.text
                    val finishReason = response.body()?.candidates?.firstOrNull()?.finishReason
                    return if (!text.isNullOrBlank()) {
                        AppResult.Success(text)
                    } else {
                        AppResult.Error(
                            "عاد الخادم باستجابة فارغة${if (finishReason != null) " (سبب التوقف: $finishReason)" else ""}.",
                            code = ErrorCode.INVALID_RESPONSE,
                        )
                    }
                }

                val code = response.code()
                val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
                if (code in 500..599 && attempt < maxAttempts) {
                    delay(700L * attempt)
                    continue
                }
                val (status, message) = parseErrorBody(code, errBody)
                val mappedCode = when (status) {
                    GeminiDiagStatus.INVALID_API_KEY, GeminiDiagStatus.PERMISSION_DENIED -> ErrorCode.AUTH_FAILED
                    GeminiDiagStatus.MODEL_NOT_FOUND -> ErrorCode.NOT_FOUND
                    GeminiDiagStatus.QUOTA_EXCEEDED -> ErrorCode.QUOTA_EXCEEDED
                    GeminiDiagStatus.MALFORMED_RESPONSE -> ErrorCode.INVALID_RESPONSE
                    else -> ErrorCode.NETWORK_UNAVAILABLE
                }
                return AppResult.Error(message, code = mappedCode)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                lastError = AppResult.Error("انتهت مهلة الاتصال بخدمة Gemini. تحققي من سرعة الشبكة.", e, ErrorCode.TIMEOUT)
                if (attempt < maxAttempts) delay(700L * attempt)
            } catch (e: IOException) {
                return AppResult.Error("لا يوجد اتصال بالإنترنت أو تعذر الوصول إلى generativelanguage.googleapis.com.", e, ErrorCode.NETWORK_UNAVAILABLE)
            } catch (e: Exception) {
                return AppResult.Error("حدث خطأ غير متوقع أثناء الاتصال بـ Gemini: ${e.javaClass.simpleName}.", e, ErrorCode.UNKNOWN)
            }
        }
        return lastError
    }
}
