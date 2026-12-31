package com.dryaqeen.app.core.ai

import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.core.network.GeminiContent
import com.dryaqeen.app.core.network.GeminiErrorEnvelope
import com.dryaqeen.app.core.network.GeminiExplanationPayload
import com.dryaqeen.app.core.network.GeminiFlashcardListPayload
import com.dryaqeen.app.core.network.GeminiGenerationConfig
import com.dryaqeen.app.core.network.GeminiInlineData
import com.dryaqeen.app.core.network.GeminiMcqListPayload
import com.dryaqeen.app.core.network.GeminiPart
import com.dryaqeen.app.core.network.GeminiRequest
import com.dryaqeen.app.domain.model.AiExplanation
import com.dryaqeen.app.domain.model.Flashcard
import com.dryaqeen.app.domain.model.McqQuestion
import com.dryaqeen.app.domain.model.MedicalDiagram
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton

enum class GeminiDiagStatus(val labelAr: String) {
    CONNECTED("متصل وموثق"),
    INVALID_API_KEY("مفتاح API غير صالح"),
    PERMISSION_DENIED("صلاحية مرفوضة"),
    API_NOT_ENABLED("الخدمة غير مفعّلة في المشروع"),
    MODEL_NOT_FOUND("النموذج غير متاح"),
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
    val connectionState: AiConnectionState = if (isSuccess) AiConnectionState.CONNECTED else AiConnectionState.TEMP_ERROR,
    val uiState: GeminiConnectionUiState = when {
        isSuccess -> GeminiConnectionUiState.VERIFIED_CONNECTED
        status == GeminiDiagStatus.MISSING_KEY -> GeminiConnectionUiState.NO_KEY
        else -> GeminiConnectionUiState.FAILED
    },
    val modelUsed: String,
    val apiVersionUsed: String = GeminiConfig.API_VERSION,
    val latencyMs: Long,
    val sampleReply: String? = null,
    val errorDetailAr: String? = null,
    val rawErrorMessage: String? = null,
    val httpCode: Int? = null,
    val discoveredModels: List<DiscoveredModel> = emptyList(),
    val autoSelectedModel: Boolean = false,
    val fallbackUsed: Boolean = false,
    val resolvedPrimaryModel: String? = null,
    val resolvedFallbackModel: String? = null,
)

private data class RawAttemptResult(
    val isSuccess: Boolean,
    val text: String? = null,
    val httpCode: Int? = null,
    val diagStatus: GeminiDiagStatus = GeminiDiagStatus.CONNECTED,
    val errorCode: ErrorCode = ErrorCode.UNKNOWN,
    val errorDetailAr: String? = null,
    val rawErrorMessage: String? = null,
    val modelUsed: String = "",
    val latencyMs: Long = 0L,
)

/**
 * Central, unified direct Gemini Developer API v1beta engine.
 *
 * Key guarantees:
 * 1) Single base URL: https://generativelanguage.googleapis.com/v1beta (zero duplicate `models/`).
 * 2) Sends API key strictly via `x-goog-api-key` HTTP header (trimmed of whitespace/newlines).
 * 3) Auto-migrates legacy/empty/malformed model IDs via GeminiConfig.
 * 4) Discovers live models via `GET /v1beta/models` filtered strictly by `generateContent`.
 * 5) Falls back ONCE to the fallback model ONLY on HTTP 404, 429, or 503 AND ONLY when the
 *    fallback model is confirmed present in the live models list.
 * 6) Stops fallback immediately on HTTP 401, 403, 400, or network disconnect.
 * 7) Unifies text explanations, image compression + Base64.NO_WRAP, chunked PDF summarization,
 *    structured MCQ & Flashcard JSON generation, mnemonics, and SVG diagram sanitization.
 */
@Singleton
class GeminiClient @Inject constructor(
    private val api: GeminiApiService,
) : AIProvider {

    override val providerType: AIProviderType = AIProviderType.GEMINI_DEVELOPER_API

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    /** Optional override used strictly for MockWebServer unit tests (defaults to official v1beta URL). */
    internal var apiBaseUrlOverride: String? = null

    private val retryableFallbackHttpCodes = setOf(404, 429, 503)

    fun normalizeModelName(raw: String): String = GeminiConfig.normalizeModelId(raw)

    private fun resolveVersionedBaseUrl(settings: UserSettings): AppResult<String> {
        val override = apiBaseUrlOverride
        if (!override.isNullOrBlank()) {
            return AppResult.Success(override.trim().trimEnd('/'))
        }
        val isProxy = settings.aiProviderType == AIProviderType.BACKEND_PROXY.name ||
            settings.aiConnectionMode == com.dryaqeen.app.domain.model.AiConnectionMode.BACKEND_PROXY
        return if (isProxy) {
            val base = settings.proxyBaseUrl.trim().trimEnd('/')
            if (base.isEmpty() || !base.startsWith("https://")) {
                AppResult.Error(
                    "رابط الخادم الوسيط (Proxy) يجب أن يبدأ بـ https://.",
                    code = ErrorCode.INVALID_FORMAT,
                )
            } else {
                val normalized = if (base.endsWith("/${GeminiConfig.API_VERSION}")) {
                    base
                } else {
                    "$base/${GeminiConfig.API_VERSION}"
                }
                AppResult.Success(normalized)
            }
        } else {
            AppResult.Success(GeminiConfig.BASE_URL)
        }
    }

    fun buildModelsListUrl(
        settings: UserSettings,
        version: GeminiApiVersion = GeminiApiVersion.V1_BETA,
        pageToken: String? = null,
    ): AppResult<String> {
        val baseRes = resolveVersionedBaseUrl(settings)
        if (baseRes is AppResult.Error) return baseRes
        val base = (baseRes as AppResult.Success).value
        return AppResult.Success(GeminiConfig.modelsListUrl(baseUrl = base, pageSize = 100, pageToken = pageToken))
    }

    fun buildEndpointUrl(
        settings: UserSettings,
        modelOverride: String? = null,
        versionOverride: GeminiApiVersion? = null,
    ): AppResult<String> {
        val model = normalizeModelName(modelOverride ?: settings.aiModel)
        if (model.isBlank()) {
            return AppResult.Error(
                "لم يتم تحديد نموذج صالح بعد. اضغطي «تحديث قائمة النماذج الحية».",
                code = ErrorCode.NOT_FOUND,
            )
        }
        val baseRes = resolveVersionedBaseUrl(settings)
        if (baseRes is AppResult.Error) return baseRes
        val base = (baseRes as AppResult.Success).value
        return AppResult.Success(GeminiConfig.generateContentUrl(modelId = model, baseUrl = base))
    }

    override suspend fun discoverModels(
        apiKey: String?,
        settings: UserSettings,
        tryFallbackVersion: Boolean,
    ): AppResult<Pair<GeminiApiVersion, List<DiscoveredModel>>> {
        val key = GeminiConfig.sanitizeApiKey(apiKey)
        if (key.isEmpty()) {
            return AppResult.Error(
                "لا يوجد مفتاح API محفوظ. أدخلي مفتاح Google AI Studio أولاً.",
                code = ErrorCode.MISSING_API_KEY,
            )
        }
        return when (val res = fetchModelsForV1Beta(key, settings)) {
            is AppResult.Success -> {
                if (res.value.isEmpty()) {
                    AppResult.Error(
                        "اتصلنا بـ Gemini Developer API v1beta لكن لم تُعد أي نماذج تدعم generateContent لهذا المفتاح.",
                        code = ErrorCode.NOT_FOUND,
                    )
                } else {
                    AppResult.Success(GeminiApiVersion.V1_BETA to res.value)
                }
            }
            is AppResult.Error -> res
        }
    }

    private suspend fun fetchModelsForV1Beta(
        key: String,
        settings: UserSettings,
    ): AppResult<List<DiscoveredModel>> {
        val collected = mutableListOf<DiscoveredModel>()
        var pageToken: String? = null
        var pagesFetched = 0

        while (pagesFetched < 5) {
            val urlRes = buildModelsListUrl(settings, GeminiApiVersion.V1_BETA, pageToken)
            if (urlRes is AppResult.Error) return urlRes
            val url = (urlRes as AppResult.Success).value

            try {
                val resp = api.listModels(url, key)
                if (!resp.isSuccessful) {
                    val code = resp.code()
                    val errBody = runCatching { resp.errorBody()?.string() }.getOrNull()
                    val (diagStatus, msg, rawMsg) = parseErrorBodyDetailed(code, errBody)
                    val combined = if (!rawMsg.isNullOrBlank() && rawMsg !in msg) "$msg — $rawMsg" else msg
                    return AppResult.Error(combined, code = mapStatusToErrorCode(diagStatus))
                }
                val body = resp.body()
                body?.models.orEmpty()
                    .filter { SmartModelSelector.isGenerateContentCandidate(it) }
                    .forEach { collected += SmartModelSelector.toDiscoveredModel(it, GeminiApiVersion.V1_BETA) }
                pageToken = body?.nextPageToken
                pagesFetched++
                if (pageToken.isNullOrBlank()) break
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                return AppResult.Error("انتهت مهلة الاتصال أثناء جلب النماذج المتاحة (Timeout).", e, ErrorCode.TIMEOUT)
            } catch (e: IOException) {
                return AppResult.Error("انقطاع الاتصال بالإنترنت أو تعذر الوصول إلى Gemini Developer API v1beta.", e, ErrorCode.NETWORK_UNAVAILABLE)
            } catch (e: Exception) {
                return AppResult.Error("خطأ غير متوقع أثناء جلب النماذج: ${e.javaClass.simpleName}.", e, ErrorCode.UNKNOWN)
            }
        }
        return AppResult.Success(SmartModelSelector.rankModels(collected, AiTaskKind.CHAT_EXPLAIN))
    }

    /**
     * Resolves primary and fallback models strictly from the live `GET /v1beta/models` list
     * and probes with the exact Mitochondria prompt.
     */
    suspend fun discoverAndVerifyBestModel(
        apiKey: String?,
        settings: UserSettings,
        taskKind: AiTaskKind = AiTaskKind.CHAT_EXPLAIN,
    ): GeminiDiagnosticResult {
        val started = System.currentTimeMillis()
        val key = GeminiConfig.sanitizeApiKey(apiKey)
        val discovery = discoverModels(key, settings, tryFallbackVersion = false)
        if (discovery is AppResult.Error) {
            val status = classifyErrorStatus(discovery.messageAr, discovery.code)
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = status,
                connectionState = mapDiagToConnectionState(status),
                uiState = GeminiConnectionUiState.FAILED,
                modelUsed = GeminiConfig.migratePrimaryModel(settings.aiModel),
                apiVersionUsed = GeminiConfig.API_VERSION,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorDetailAr = discovery.messageAr,
                rawErrorMessage = discovery.messageAr,
            )
        }

        val (_, liveModels) = (discovery as AppResult.Success).value
        val (primary, fallback) = SmartModelSelector.resolvePrimaryAndFallback(
            liveModels = liveModels,
            preferredPrimary = GeminiConfig.DEFAULT_PRIMARY_MODEL,
            preferredFallback = GeminiConfig.DEFAULT_FALLBACK_MODEL,
        )
        val resolvedPrimaryId = primary?.id
        val resolvedFallbackId = fallback?.id
        if (resolvedPrimaryId.isNullOrBlank()) {
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = GeminiDiagStatus.MODEL_NOT_FOUND,
                connectionState = AiConnectionState.MODEL_UNAVAILABLE,
                uiState = GeminiConnectionUiState.FAILED,
                modelUsed = GeminiConfig.migratePrimaryModel(settings.aiModel),
                apiVersionUsed = GeminiConfig.API_VERSION,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorDetailAr = "لم تُعد القائمة الحية أي نموذج متوافق مع generateContent.",
                discoveredModels = liveModels,
            )
        }

        val updated = liveModels.toMutableList()
        val firstAttempt = executeDiagnosticProbeRaw(key, settings, resolvedPrimaryId)
        val pIdx = updated.indexOfFirst { it.id.equals(resolvedPrimaryId, ignoreCase = true) }
        if (firstAttempt.isSuccess) {
            if (pIdx >= 0) updated[pIdx] = updated[pIdx].copy(verifiedOk = true)
            return buildSuccessDiagnostic(
                attempt = firstAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = updated,
                autoSelected = resolvedPrimaryId != normalizeModelName(settings.aiModel),
                fallbackUsed = false,
                resolvedPrimary = resolvedPrimaryId,
                resolvedFallback = resolvedFallbackId,
            )
        }
        if (pIdx >= 0) updated[pIdx] = updated[pIdx].copy(verifiedOk = false)

        // Fallback ONCE strictly for HTTP 404/429/503 when fallback is verified present in live list
        if (shouldFallback(firstAttempt) && !resolvedFallbackId.isNullOrBlank() && !resolvedFallbackId.equals(resolvedPrimaryId, ignoreCase = true)) {
            val secondAttempt = executeDiagnosticProbeRaw(key, settings, resolvedFallbackId)
            val fIdx = updated.indexOfFirst { it.id.equals(resolvedFallbackId, ignoreCase = true) }
            if (secondAttempt.isSuccess) {
                if (fIdx >= 0) updated[fIdx] = updated[fIdx].copy(verifiedOk = true)
                return buildSuccessDiagnostic(
                    attempt = secondAttempt,
                    totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                    discovered = updated,
                    autoSelected = true,
                    fallbackUsed = true,
                    resolvedPrimary = resolvedPrimaryId,
                    resolvedFallback = resolvedFallbackId,
                )
            }
            if (fIdx >= 0) updated[fIdx] = updated[fIdx].copy(verifiedOk = false)
            return buildFailureDiagnostic(
                attempt = secondAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = updated,
                fallbackUsed = true,
                resolvedPrimary = resolvedPrimaryId,
                resolvedFallback = resolvedFallbackId,
            )
        }

        return buildFailureDiagnostic(
            attempt = firstAttempt,
            totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            discovered = updated,
            fallbackUsed = false,
            resolvedPrimary = resolvedPrimaryId,
            resolvedFallback = resolvedFallbackId,
        )
    }

    override suspend fun diagnoseConnection(
        apiKey: String?,
        settings: UserSettings,
        autoDiscoverOn404: Boolean,
    ): GeminiDiagnosticResult {
        val started = System.currentTimeMillis()
        val key = GeminiConfig.sanitizeApiKey(apiKey)
        if (key.isEmpty()) {
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = GeminiDiagStatus.MISSING_KEY,
                connectionState = AiConnectionState.UNCONFIGURED,
                uiState = GeminiConnectionUiState.NO_KEY,
                modelUsed = GeminiConfig.migratePrimaryModel(settings.aiModel),
                apiVersionUsed = GeminiConfig.API_VERSION,
                latencyMs = 0L,
                errorDetailAr = "لا يوجد مفتاح API محفوظ داخل Android Keystore.",
            )
        }

        val primaryModel = GeminiConfig.migratePrimaryModel(settings.aiModel)
        val firstAttempt = executeDiagnosticProbeRaw(key, settings, primaryModel)
        if (firstAttempt.isSuccess) {
            return buildSuccessDiagnostic(
                attempt = firstAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = emptyList(),
                autoSelected = false,
                fallbackUsed = false,
                resolvedPrimary = primaryModel,
                resolvedFallback = GeminiConfig.migrateFallbackModel(settings.aiFallbackModel),
            )
        }

        // Strict policy: STOP immediately on 401, 403, 400, or network error!
        if (!autoDiscoverOn404 || !shouldFallback(firstAttempt)) {
            return buildFailureDiagnostic(
                attempt = firstAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = emptyList(),
                fallbackUsed = false,
                resolvedPrimary = primaryModel,
                resolvedFallback = GeminiConfig.migrateFallbackModel(settings.aiFallbackModel),
            )
        }

        // HTTP 404, 429, or 503 -> verify fallback availability against the LIVE models list!
        val liveModelsRes = fetchModelsForV1Beta(key, settings)
        if (liveModelsRes is AppResult.Error) {
            return buildFailureDiagnostic(
                attempt = firstAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = emptyList(),
                fallbackUsed = false,
                resolvedPrimary = primaryModel,
                resolvedFallback = GeminiConfig.migrateFallbackModel(settings.aiFallbackModel),
            ).copy(
                errorDetailAr = "${firstAttempt.errorDetailAr.orEmpty()} (تعذر التحقق من القائمة الحية للنموذج الاحتياطي: ${liveModelsRes.messageAr})",
            )
        }

        val liveModels = (liveModelsRes as AppResult.Success).value
        val candidateFallback = chooseVerifiedFallback(
            primaryFailed = primaryModel,
            preferredFallback = GeminiConfig.migrateFallbackModel(settings.aiFallbackModel),
            liveModels = liveModels,
        )
        if (candidateFallback.isNullOrBlank()) {
            return buildFailureDiagnostic(
                attempt = firstAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = liveModels,
                fallbackUsed = false,
                resolvedPrimary = primaryModel,
                resolvedFallback = null,
            )
        }

        val secondAttempt = executeDiagnosticProbeRaw(key, settings, candidateFallback)
        val updated = liveModels.map { m ->
            when {
                m.id.equals(primaryModel, ignoreCase = true) -> m.copy(verifiedOk = false)
                m.id.equals(candidateFallback, ignoreCase = true) -> m.copy(verifiedOk = secondAttempt.isSuccess)
                else -> m
            }
        }
        return if (secondAttempt.isSuccess) {
            buildSuccessDiagnostic(
                attempt = secondAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = updated,
                autoSelected = true,
                fallbackUsed = true,
                resolvedPrimary = primaryModel,
                resolvedFallback = candidateFallback,
            )
        } else {
            buildFailureDiagnostic(
                attempt = secondAttempt,
                totalLatencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                discovered = updated,
                fallbackUsed = true,
                resolvedPrimary = primaryModel,
                resolvedFallback = candidateFallback,
            )
        }
    }

    private suspend fun executeDiagnosticProbeRaw(
        key: String,
        settings: UserSettings,
        modelId: String,
    ): RawAttemptResult {
        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(GeminiPart(text = GeminiConfig.CONNECTION_TEST_PROMPT)),
                ),
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.2f,
                maxOutputTokens = 512,
                responseMimeType = null,
            ),
        )
        return executeSingleRequest(key, settings, modelId, request)
    }

    override suspend fun generateText(
        apiKey: String?,
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String,
        taskKind: AiTaskKind,
        imagePngBytes: ByteArray?,
    ): AppResult<String> = runLearningPrompt(apiKey, settings, systemPrompt, userPrompt, imagePngBytes)

    suspend fun testConnection(apiKey: String?, settings: UserSettings): AppResult<String> {
        val diag = diagnoseConnection(apiKey, settings)
        return if (diag.isSuccess) {
            AppResult.Success(
                "متصل وموثق بـ ${diag.modelUsed} عبر Gemini Developer API ${diag.apiVersionUsed} (${diag.latencyMs} ms)\n${diag.sampleReply?.take(220).orEmpty()}",
            )
        } else {
            AppResult.Error(diag.errorDetailAr ?: diag.status.labelAr, code = mapStatusToErrorCode(diag.status))
        }
    }

    suspend fun runLearningPrompt(
        apiKey: String?,
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String,
        imagePngBytes: ByteArray? = null,
    ): AppResult<String> {
        val parts = mutableListOf(GeminiPart(text = userPrompt.take(7000)))
        if (imagePngBytes != null && imagePngBytes.isNotEmpty()) {
            val encoded = ImagePayloadEncoder.prepareForGemini(imagePngBytes)
            parts += GeminiPart(
                inlineData = GeminiInlineData(
                    mimeType = encoded.mimeType,
                    data = encoded.base64Data,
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
        return executeWithVerifiedFallback(apiKey, settings, request).toAppResult()
    }

    /**
     * Summarizes long extracted PDF/document text safely by splitting into token-bounded chunks
     * via PdfTextChunker and combining partial summaries through the single central engine.
     */
    suspend fun summarizePdfText(
        apiKey: String?,
        settings: UserSettings,
        documentTitle: String,
        fullExtractedText: String,
    ): AppResult<String> {
        val chunks = PdfTextChunker.chunkText(fullExtractedText)
        if (chunks.isEmpty()) {
            return AppResult.Error("لا يوجد نص مستخرج قابل للتلخيص داخل هذا الملف.", code = ErrorCode.INVALID_FORMAT)
        }
        if (chunks.size == 1) {
            return runLearningPrompt(
                apiKey = apiKey,
                settings = settings,
                systemPrompt = MedicalSystemPrompt.PDF_SUMMARY_SYSTEM,
                userPrompt = "لخّص المحاضرة التالية بعنوان \"$documentTitle\":\n\n${chunks.first()}",
            )
        }

        val partialSummaries = mutableListOf<String>()
        for ((idx, chunk) in chunks.withIndex()) {
            val partRes = runLearningPrompt(
                apiKey = apiKey,
                settings = settings,
                systemPrompt = MedicalSystemPrompt.PDF_SUMMARY_SYSTEM,
                userPrompt = "المحاضرة: \"$documentTitle\" — الجزء ${idx + 1} من ${chunks.size}:\n\n$chunk",
            )
            when (partRes) {
                is AppResult.Error -> return partRes
                is AppResult.Success -> partialSummaries += "### الجزء ${idx + 1}\n${partRes.value.trim()}"
            }
        }
        val merged = partialSummaries.joinToString("\n\n")
        return runLearningPrompt(
            apiKey = apiKey,
            settings = settings,
            systemPrompt = MedicalSystemPrompt.PDF_SUMMARY_SYSTEM,
            userPrompt = "ادمج هذه الملخصات الجزئية للمحاضرة \"$documentTitle\" في ملخص نهائي منظم دون تكرار:\n\n$merged",
        )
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
            val encoded = ImagePayloadEncoder.prepareForGemini(imagePngBytes)
            parts += GeminiPart(
                inlineData = GeminiInlineData(
                    mimeType = encoded.mimeType,
                    data = encoded.base64Data,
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

        return when (val raw = executeWithVerifiedFallback(apiKey, settings, request).toAppResult()) {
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
        return when (val raw = executeWithVerifiedFallback(apiKey, settings, request).toAppResult()) {
            is AppResult.Error -> raw
            is AppResult.Success -> parseMcqs(raw.value, subjectId, documentId)
        }
    }

    suspend fun generateFlashcards(
        apiKey: String?,
        settings: UserSettings,
        sourceText: String,
        subjectId: Long,
        topic: String,
        count: Int = 5,
    ): AppResult<List<Flashcard>> {
        val safeCount = count.coerceIn(1, 12)
        val request = GeminiRequest(
            systemInstruction = GeminiContent(parts = listOf(GeminiPart(text = MedicalSystemPrompt.FLASHCARD_GENERATOR_SYSTEM))),
            contents = listOf(
                GeminiContent(
                    role = "user",
                    parts = listOf(
                        GeminiPart(
                            text = "Generate $safeCount high-yield medical flashcard(s) on topic \"$topic\" strictly from this text:\n\n${sourceText.take(6000)}",
                        ),
                    ),
                ),
            ),
            generationConfig = GeminiGenerationConfig(
                temperature = 0.3f,
                maxOutputTokens = 2500,
                responseMimeType = "application/json",
            ),
        )
        return when (val raw = executeWithVerifiedFallback(apiKey, settings, request).toAppResult()) {
            is AppResult.Error -> raw
            is AppResult.Success -> parseFlashcards(raw.value, subjectId, topic)
        }
    }

    suspend fun generateMnemonic(
        apiKey: String?,
        settings: UserSettings,
        topic: String,
        itemsText: String,
        language: String,
    ): AppResult<String> {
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
        return executeWithVerifiedFallback(apiKey, settings, request).toAppResult()
    }

    /**
     * Central unified execution path:
     * 1) Calls primary model.
     * 2) On HTTP 404, 429, or 503 ONLY, queries live `GET /v1beta/models` to verify the
     *    fallback model exists and supports `generateContent`, then retries ONCE.
     * 3) On HTTP 401, 403, 400, or network disconnect, stops immediately with zero fallback.
     */
    private suspend fun executeWithVerifiedFallback(
        apiKey: String?,
        settings: UserSettings,
        request: GeminiRequest,
    ): RawAttemptResult {
        val key = GeminiConfig.sanitizeApiKey(apiKey)
        if (key.isEmpty()) {
            return RawAttemptResult(
                isSuccess = false,
                diagStatus = GeminiDiagStatus.MISSING_KEY,
                errorCode = ErrorCode.MISSING_API_KEY,
                errorDetailAr = "لا يوجد مفتاح API محفوظ. أدخلي مفتاح Google AI Studio في الإعدادات أولاً.",
            )
        }
        val primary = GeminiConfig.migratePrimaryModel(settings.aiModel)
        val first = executeSingleRequest(key, settings, primary, request)
        if (first.isSuccess || !shouldFallback(first)) return first

        val liveRes = fetchModelsForV1Beta(key, settings)
        if (liveRes is AppResult.Error) return first
        val liveModels = (liveRes as AppResult.Success).value
        val fallback = chooseVerifiedFallback(
            primaryFailed = primary,
            preferredFallback = GeminiConfig.migrateFallbackModel(settings.aiFallbackModel),
            liveModels = liveModels,
        ) ?: return first

        return executeSingleRequest(key, settings, fallback, request)
    }

    private fun shouldFallback(attempt: RawAttemptResult): Boolean {
        val code = attempt.httpCode ?: return false
        return code in retryableFallbackHttpCodes
    }

    private fun chooseVerifiedFallback(
        primaryFailed: String,
        preferredFallback: String,
        liveModels: List<DiscoveredModel>,
    ): String? {
        val normPrimary = normalizeModelName(primaryFailed)
        val normPref = normalizeModelName(preferredFallback)
        val candidates = liveModels.filterNot { it.id.equals(normPrimary, ignoreCase = true) }
        if (candidates.isEmpty()) return null
        val exact = candidates.firstOrNull { it.id.equals(normPref, ignoreCase = true) }
        if (exact != null) return exact.id
        return SmartModelSelector.resolvePrimaryAndFallback(
            liveModels = candidates,
            preferredPrimary = GeminiConfig.DEFAULT_FALLBACK_MODEL,
            preferredFallback = GeminiConfig.DEFAULT_PRIMARY_MODEL,
        ).first?.id
    }

    private suspend fun executeSingleRequest(
        key: String,
        settings: UserSettings,
        modelId: String,
        request: GeminiRequest,
    ): RawAttemptResult {
        val started = System.currentTimeMillis()
        val urlRes = buildEndpointUrl(settings, modelOverride = modelId)
        if (urlRes is AppResult.Error) {
            return RawAttemptResult(
                isSuccess = false,
                diagStatus = GeminiDiagStatus.MALFORMED_RESPONSE,
                errorCode = urlRes.code,
                errorDetailAr = urlRes.messageAr,
                modelUsed = modelId,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            )
        }
        val url = (urlRes as AppResult.Success).value

        return try {
            val response = api.generateContent(url, key, request)
            val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
            if (response.isSuccessful) {
                val parts = response.body()?.candidates?.firstOrNull()?.content?.parts.orEmpty()
                val text = parts.firstOrNull { it.thought != true && !it.text.isNullOrBlank() }?.text
                    ?: parts.lastOrNull { !it.text.isNullOrBlank() }?.text
                val finishReason = response.body()?.candidates?.firstOrNull()?.finishReason
                if (!text.isNullOrBlank()) {
                    RawAttemptResult(
                        isSuccess = true,
                        text = text,
                        httpCode = response.code(),
                        diagStatus = GeminiDiagStatus.CONNECTED,
                        modelUsed = modelId,
                        latencyMs = elapsed,
                    )
                } else {
                    RawAttemptResult(
                        isSuccess = false,
                        httpCode = response.code(),
                        diagStatus = GeminiDiagStatus.MALFORMED_RESPONSE,
                        errorCode = ErrorCode.INVALID_RESPONSE,
                        errorDetailAr = "عاد الخادم باستجابة فارغة${if (finishReason != null) " (سبب التوقف: $finishReason)" else ""}.",
                        rawErrorMessage = "Empty candidate text (finishReason=$finishReason)",
                        modelUsed = modelId,
                        latencyMs = elapsed,
                    )
                }
            } else {
                val code = response.code()
                val errBody = runCatching { response.errorBody()?.string() }.getOrNull()
                val (status, msgAr, rawMsg) = parseErrorBodyDetailed(code, errBody)
                RawAttemptResult(
                    isSuccess = false,
                    httpCode = code,
                    diagStatus = status,
                    errorCode = mapStatusToErrorCode(status),
                    errorDetailAr = msgAr,
                    rawErrorMessage = rawMsg,
                    modelUsed = modelId,
                    latencyMs = elapsed,
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: SocketTimeoutException) {
            RawAttemptResult(
                isSuccess = false,
                diagStatus = GeminiDiagStatus.TIMEOUT,
                errorCode = ErrorCode.TIMEOUT,
                errorDetailAr = "انتهت مهلة الاتصال بـ Gemini Developer API v1beta (Timeout).",
                rawErrorMessage = e.message ?: "SocketTimeoutException",
                modelUsed = modelId,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            )
        } catch (e: IOException) {
            RawAttemptResult(
                isSuccess = false,
                diagStatus = GeminiDiagStatus.NETWORK_ERROR,
                errorCode = ErrorCode.NETWORK_UNAVAILABLE,
                errorDetailAr = "لا يوجد اتصال بالإنترنت أو تعذر الوصول إلى Gemini Developer API v1beta.",
                rawErrorMessage = e.message ?: e.javaClass.simpleName,
                modelUsed = modelId,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            )
        } catch (e: Exception) {
            RawAttemptResult(
                isSuccess = false,
                diagStatus = GeminiDiagStatus.MALFORMED_RESPONSE,
                errorCode = ErrorCode.UNKNOWN,
                errorDetailAr = "خطأ غير متوقع أثناء الاتصال بـ Gemini: ${e.javaClass.simpleName}.",
                rawErrorMessage = e.message ?: e.javaClass.simpleName,
                modelUsed = modelId,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            )
        }
    }

    private fun RawAttemptResult.toAppResult(): AppResult<String> =
        if (isSuccess && !text.isNullOrBlank()) {
            AppResult.Success(text)
        } else {
            val technical = httpCode?.let { " [HTTP $it]" }.orEmpty()
            AppResult.Error(
                messageAr = (errorDetailAr ?: diagStatus.labelAr) + if (technical.isNotBlank() && technical !in errorDetailAr.orEmpty()) technical else "",
                code = errorCode,
            )
        }

    private fun buildSuccessDiagnostic(
        attempt: RawAttemptResult,
        totalLatencyMs: Long,
        discovered: List<DiscoveredModel>,
        autoSelected: Boolean,
        fallbackUsed: Boolean,
        resolvedPrimary: String?,
        resolvedFallback: String?,
    ) = GeminiDiagnosticResult(
        isSuccess = true,
        status = GeminiDiagStatus.CONNECTED,
        connectionState = AiConnectionState.CONNECTED,
        uiState = GeminiConnectionUiState.VERIFIED_CONNECTED,
        modelUsed = attempt.modelUsed,
        apiVersionUsed = GeminiConfig.API_VERSION,
        latencyMs = totalLatencyMs,
        sampleReply = attempt.text?.trim(),
        httpCode = attempt.httpCode ?: 200,
        discoveredModels = discovered,
        autoSelectedModel = autoSelected,
        fallbackUsed = fallbackUsed,
        resolvedPrimaryModel = resolvedPrimary,
        resolvedFallbackModel = resolvedFallback,
    )

    private fun buildFailureDiagnostic(
        attempt: RawAttemptResult,
        totalLatencyMs: Long,
        discovered: List<DiscoveredModel>,
        fallbackUsed: Boolean,
        resolvedPrimary: String?,
        resolvedFallback: String?,
    ) = GeminiDiagnosticResult(
        isSuccess = false,
        status = attempt.diagStatus,
        connectionState = mapDiagToConnectionState(attempt.diagStatus),
        uiState = if (attempt.diagStatus == GeminiDiagStatus.MISSING_KEY) {
            GeminiConnectionUiState.NO_KEY
        } else {
            GeminiConnectionUiState.FAILED
        },
        modelUsed = attempt.modelUsed.ifBlank { GeminiConfig.DEFAULT_PRIMARY_MODEL },
        apiVersionUsed = GeminiConfig.API_VERSION,
        latencyMs = totalLatencyMs,
        errorDetailAr = attempt.errorDetailAr ?: attempt.diagStatus.labelAr,
        rawErrorMessage = attempt.rawErrorMessage,
        httpCode = attempt.httpCode,
        discoveredModels = discovered,
        fallbackUsed = fallbackUsed,
        resolvedPrimaryModel = resolvedPrimary,
        resolvedFallbackModel = resolvedFallback,
    )

    internal fun parseErrorBody(httpCode: Int, rawErrorBody: String?): Pair<GeminiDiagStatus, String> {
        val (status, msg, _) = parseErrorBodyDetailed(httpCode, rawErrorBody)
        return status to msg
    }

    internal fun parseErrorBodyDetailed(httpCode: Int, rawErrorBody: String?): Triple<GeminiDiagStatus, String, String?> {
        val parsed = runCatching {
            if (rawErrorBody.isNullOrBlank()) null
            else json.decodeFromString<GeminiErrorEnvelope>(rawErrorBody).error
        }.getOrNull()
        val msg = parsed?.message.orEmpty().trim()
        val statusStr = parsed?.status.orEmpty().trim()
        val reasons = parsed?.details?.mapNotNull { it.reason }.orEmpty()
        val lowered = "$msg $statusStr ${reasons.joinToString(" ")}".lowercase()
        val rawDetail = when {
            msg.isNotBlank() && statusStr.isNotBlank() -> "$statusStr: $msg"
            msg.isNotBlank() -> msg
            !rawErrorBody.isNullOrBlank() -> rawErrorBody.take(300)
            else -> null
        }

        val (status, messageAr) = when {
            "api_key_invalid" in lowered || "api key not valid" in lowered ->
                GeminiDiagStatus.INVALID_API_KEY to
                    "مفتاح Gemini API غير صالح (HTTP $httpCode). تحققي من المفتاح في Google AI Studio دون فراغات."
            "service_disabled" in lowered || "has not been used in project" in lowered || "api has not been enabled" in lowered ->
                GeminiDiagStatus.API_NOT_ENABLED to
                    "خدمة Generative Language API غير مفعّلة في هذا المشروع (HTTP $httpCode)."
            "billing" in lowered ->
                GeminiDiagStatus.BILLING_REQUIRED to
                    "الحساب يتطلب تفعيل الفوترة لاستخدام هذا النموذج أو الحصة (HTTP $httpCode)."
            "app check" in lowered || "app_check" in lowered ->
                GeminiDiagStatus.APP_CHECK_FAILURE to
                    "فشل التحقق من App Check (HTTP $httpCode)."
            httpCode == 408 ->
                GeminiDiagStatus.TIMEOUT to
                    "انتهت مهلة الطلب من الخادم (HTTP 408)."
            httpCode == 404 || "not found" in lowered || "is not supported" in lowered ->
                GeminiDiagStatus.MODEL_NOT_FOUND to
                    "النموذج غير متاح لهذا المشروع أو الحساب (HTTP $httpCode). اضغطي «تحديث قائمة النماذج الحية» لاختيار نموذج متاح فعلياً."
            httpCode == 429 || "quota" in lowered || "resource_exhausted" in lowered ->
                GeminiDiagStatus.QUOTA_EXCEEDED to
                    "تم تجاوز الحصة أو معدل الطلبات لخدمة Gemini (HTTP $httpCode). انتظري قليلاً ثم أعيدي المحاولة."
            httpCode == 401 ->
                GeminiDiagStatus.INVALID_API_KEY to
                    "فشل التوثيق (HTTP 401). مفتاح API مرفوض — لن يتم التحويل لنموذج احتياطي."
            httpCode == 403 ->
                GeminiDiagStatus.PERMISSION_DENIED to
                    "رُفضت الصلاحية (HTTP 403). قد يكون المفتاح مقيّداً بتطبيق أو مشروع مختلف — لن يتم التحويل لنموذج احتياطي."
            httpCode == 400 ->
                GeminiDiagStatus.MALFORMED_RESPONSE to
                    "طلب غير صالح أو معاملات مرفوضة (HTTP 400)."
            httpCode == 500 || httpCode == 503 ->
                GeminiDiagStatus.NETWORK_ERROR to
                    "الخدمة غير متوفرة مؤقتاً أو خطأ مؤقت في الخادم (HTTP $httpCode)."
            else ->
                GeminiDiagStatus.NETWORK_ERROR to
                    "خطأ HTTP $httpCode من خادم Gemini."
        }
        return Triple(status, messageAr, rawDetail)
    }

    internal fun classifyErrorStatus(messageAr: String, code: ErrorCode): GeminiDiagStatus = when {
        "غير صالح" in messageAr || "401" in messageAr -> GeminiDiagStatus.INVALID_API_KEY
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

    private fun mapStatusToErrorCode(status: GeminiDiagStatus): ErrorCode = when (status) {
        GeminiDiagStatus.MISSING_KEY -> ErrorCode.MISSING_API_KEY
        GeminiDiagStatus.INVALID_API_KEY, GeminiDiagStatus.PERMISSION_DENIED -> ErrorCode.AUTH_FAILED
        GeminiDiagStatus.MODEL_NOT_FOUND -> ErrorCode.NOT_FOUND
        GeminiDiagStatus.QUOTA_EXCEEDED -> ErrorCode.QUOTA_EXCEEDED
        GeminiDiagStatus.TIMEOUT -> ErrorCode.TIMEOUT
        GeminiDiagStatus.MALFORMED_RESPONSE -> ErrorCode.INVALID_RESPONSE
        else -> ErrorCode.NETWORK_UNAVAILABLE
    }

    private fun mapDiagToConnectionState(status: GeminiDiagStatus): AiConnectionState = when (status) {
        GeminiDiagStatus.CONNECTED -> AiConnectionState.CONNECTED
        GeminiDiagStatus.MISSING_KEY -> AiConnectionState.UNCONFIGURED
        GeminiDiagStatus.INVALID_API_KEY, GeminiDiagStatus.PERMISSION_DENIED,
        GeminiDiagStatus.API_NOT_ENABLED, GeminiDiagStatus.APP_CHECK_FAILURE,
        GeminiDiagStatus.BILLING_REQUIRED,
        -> AiConnectionState.AUTH_FAILED
        GeminiDiagStatus.MODEL_NOT_FOUND -> AiConnectionState.MODEL_UNAVAILABLE
        GeminiDiagStatus.QUOTA_EXCEEDED -> AiConnectionState.QUOTA_EXCEEDED
        GeminiDiagStatus.TIMEOUT, GeminiDiagStatus.MALFORMED_RESPONSE -> AiConnectionState.TEMP_ERROR
        GeminiDiagStatus.NETWORK_ERROR -> AiConnectionState.NO_INTERNET
    }

    internal fun parseExplanation(
        rawText: String,
        selectedText: String,
        documentTitle: String,
        pageIndex: Int,
        pageId: Long?,
        subjectId: Long?,
    ): AppResult<AiExplanation> {
        val cleaned = extractJsonObject(rawText)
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
                "تعذر تحليل استجابة Gemini بصيغة JSON منظمة. حاولي إعادة الطلب أو اختيار نموذج آخر متاح.",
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
        val cleaned = extractJsonObject(rawText)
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

    internal fun parseFlashcards(
        rawText: String,
        subjectId: Long,
        defaultTopic: String,
    ): AppResult<List<Flashcard>> {
        val cleaned = extractJsonObject(rawText)
        return runCatching {
            val dto = json.decodeFromString<GeminiFlashcardListPayload>(cleaned)
            val valid = dto.flashcards.mapNotNull { c ->
                val front = c.front.trim()
                val back = c.back.trim()
                if (front.isEmpty() || back.isEmpty()) {
                    null
                } else {
                    Flashcard(
                        subjectId = subjectId,
                        topic = c.topic.trim().ifBlank { defaultTopic.ifBlank { "مراجعة طبية" } },
                        front = front,
                        back = if (c.hint.isNotBlank()) "$back\n\n💡 تلميح: ${c.hint.trim()}" else back,
                    )
                }
            }
            if (valid.isEmpty()) {
                AppResult.Error("لم ينتج النموذج بطاقات تعليمية صالحة من هذا المحتوى.", code = ErrorCode.INVALID_RESPONSE)
            } else {
                AppResult.Success(valid)
            }
        }.getOrElse {
            AppResult.Error("تعذر تحليل البطاقات التعليمية بصيغة JSON صالحة.", it, ErrorCode.INVALID_RESPONSE)
        }
    }

    /** Strips markdown code fences and extracts the outermost JSON object safely. */
    internal fun extractJsonObject(raw: String): String {
        val stripped = stripCodeFences(raw)
        val firstBrace = stripped.indexOf('{')
        val lastBrace = stripped.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            stripped.substring(firstBrace, lastBrace + 1).trim()
        } else {
            stripped
        }
    }

    internal fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.contains("```")) return trimmed
        val fenceRegex = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)```")
        val match = fenceRegex.find(trimmed)
        if (match != null) {
            return match.groupValues[1].trim()
        }
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
