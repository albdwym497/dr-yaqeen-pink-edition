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
import java.net.URLEncoder
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

enum class GeminiDiagStatus(val labelAr: String) {
    CONNECTED("متصل فعلياً"),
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
    val modelUsed: String,
    val apiVersionUsed: String = "v1beta",
    val latencyMs: Long,
    val sampleReply: String? = null,
    val errorDetailAr: String? = null,
    val httpCode: Int? = null,
    val discoveredModels: List<DiscoveredModel> = emptyList(),
    val autoSelectedModel: Boolean = false,
)

/**
 * Dynamic, self-healing Gemini Developer API & Backend Proxy provider.
 *
 * Root-cause fixes:
 * 1) Zero hardcoded retired model IDs (no forced "gemini-2.5-flash" fallback).
 * 2) Programmatically queries `GET /{apiVersion}/models?pageSize=100` with `x-goog-api-key`
 *    header and pagination, filtering `supportedGenerationMethods` for `"generateContent"`.
 * 3) Automatically probes discovered candidate models with a real small generation request
 *    (`maxOutputTokens = 512`, `thought != true`) whenever no model is configured OR the saved
 *    model returns HTTP 404.
 * 4) NEVER switches models or wipes the API key on HTTP 401 / invalid key / 403 permission errors.
 * 5) Supports explicit `v1` and `v1beta` API versions with zero duplicated `models/` path segments.
 * 6) Explicit diagnostics for HTTP 400/401/403/404/408/429/500/503, Network Error, and Timeout.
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

    fun normalizeModelName(raw: String): String = SmartModelSelector.normalizeModelId(raw)

    private fun resolveBaseUrl(settings: UserSettings): AppResult<String> = when (
        parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
    ) {
        AIProviderType.BACKEND_PROXY -> {
            val base = settings.proxyBaseUrl.trim().trimEnd('/')
            if (base.isEmpty() || !base.startsWith("https://")) {
                AppResult.Error(
                    "رابط الخادم الوسيط (Proxy) يجب أن يبدأ بـ https://.",
                    code = ErrorCode.INVALID_FORMAT,
                )
            } else {
                AppResult.Success(base)
            }
        }
        else -> AppResult.Success("https://generativelanguage.googleapis.com")
    }

    fun buildModelsListUrl(
        settings: UserSettings,
        version: GeminiApiVersion = GeminiApiVersion.fromString(settings.aiApiVersion),
        pageToken: String? = null,
    ): AppResult<String> {
        val baseRes = resolveBaseUrl(settings)
        if (baseRes is AppResult.Error) return baseRes
        val base = (baseRes as AppResult.Success).value
        val qs = buildString {
            append("?pageSize=100")
            if (!pageToken.isNullOrBlank()) {
                append("&pageToken=")
                append(URLEncoder.encode(pageToken, "UTF-8"))
            }
        }
        return AppResult.Success("$base/${version.pathSegment}/models$qs")
    }

    fun buildEndpointUrl(
        settings: UserSettings,
        modelOverride: String? = null,
        versionOverride: GeminiApiVersion? = null,
    ): AppResult<String> {
        val model = normalizeModelName(modelOverride ?: settings.aiModel)
        if (model.isBlank()) {
            return AppResult.Error(
                "لم يتم تحديد نموذج بعد. اضغطي «اكتشاف النماذج المتاحة» لجلب النماذج المفعّلة لمفتاحك تلقائياً.",
                code = ErrorCode.NOT_FOUND,
            )
        }
        val baseRes = resolveBaseUrl(settings)
        if (baseRes is AppResult.Error) return baseRes
        val base = (baseRes as AppResult.Success).value
        val version = versionOverride ?: GeminiApiVersion.fromString(settings.aiApiVersion)
        return AppResult.Success("$base/${version.pathSegment}/models/$model:generateContent")
    }

    override suspend fun discoverModels(
        apiKey: String?,
        settings: UserSettings,
        tryFallbackVersion: Boolean,
    ): AppResult<Pair<GeminiApiVersion, List<DiscoveredModel>>> {
        val key = sanitizeKey(apiKey)
        val provider = parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
        if (provider == AIProviderType.GEMINI_DEVELOPER_API && key.isEmpty()) {
            return AppResult.Error(
                "أدخلي مفتاح Gemini API من Google AI Studio أولاً ثم اضغطي «اكتشاف النماذج المتاحة».",
                code = ErrorCode.MISSING_API_KEY,
            )
        }
        val primaryVersion = GeminiApiVersion.fromString(settings.aiApiVersion)
        val primaryResult = fetchModelsForVersion(key, settings, primaryVersion)
        if (primaryResult is AppResult.Success && primaryResult.value.isNotEmpty()) {
            return AppResult.Success(primaryVersion to primaryResult.value)
        }

        // Only try alternate documented API version on 404 or empty result — NEVER on auth errors!
        if (tryFallbackVersion && shouldTryAlternateVersion(primaryResult)) {
            val altVersion = if (primaryVersion == GeminiApiVersion.V1_BETA) GeminiApiVersion.V1 else GeminiApiVersion.V1_BETA
            val altResult = fetchModelsForVersion(key, settings, altVersion)
            if (altResult is AppResult.Success && altResult.value.isNotEmpty()) {
                return AppResult.Success(altVersion to altResult.value)
            }
        }

        return when (primaryResult) {
            is AppResult.Error -> primaryResult
            is AppResult.Success -> AppResult.Error(
                "اتصلنا بالخدمة لكن لم تُعد أي نماذج تدعم generateContent لهذا المشروع/المفتاح في الإصدار ${primaryVersion.pathSegment}.",
                code = ErrorCode.NOT_FOUND,
            )
        }
    }

    private fun shouldTryAlternateVersion(res: AppResult<List<DiscoveredModel>>): Boolean = when (res) {
        is AppResult.Success -> res.value.isEmpty()
        is AppResult.Error -> res.code == ErrorCode.NOT_FOUND
    }

    private suspend fun fetchModelsForVersion(
        key: String,
        settings: UserSettings,
        version: GeminiApiVersion,
    ): AppResult<List<DiscoveredModel>> {
        val collected = mutableListOf<DiscoveredModel>()
        var pageToken: String? = null
        var pagesFetched = 0

        while (pagesFetched < 5) {
            val urlRes = buildModelsListUrl(settings, version, pageToken)
            if (urlRes is AppResult.Error) return urlRes
            val url = (urlRes as AppResult.Success).value

            try {
                val resp = api.listModels(url, key)
                if (!resp.isSuccessful) {
                    val code = resp.code()
                    val errBody = runCatching { resp.errorBody()?.string() }.getOrNull()
                    val (diagStatus, msg) = parseErrorBody(code, errBody)
                    return AppResult.Error(msg, code = mapStatusToErrorCode(diagStatus))
                }
                val body = resp.body()
                val infos = body?.models.orEmpty()
                infos.filter { SmartModelSelector.isGenerateContentCandidate(it) }
                    .forEach { collected += SmartModelSelector.toDiscoveredModel(it, version) }
                pageToken = body?.nextPageToken
                pagesFetched++
                if (pageToken.isNullOrBlank()) break
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                return AppResult.Error("انتهت مهلة الاتصال أثناء اكتشاف النماذج (408/Timeout). حاولي مرة أخرى.", e, ErrorCode.TIMEOUT)
            } catch (e: IOException) {
                return AppResult.Error("لا يوجد اتصال بالإنترنت أو تعذر الوصول إلى generativelanguage.googleapis.com.", e, ErrorCode.NETWORK_UNAVAILABLE)
            } catch (e: Exception) {
                return AppResult.Error("خطأ غير متوقع أثناء اكتشاف النماذج: ${e.javaClass.simpleName}.", e, ErrorCode.UNKNOWN)
            }
        }
        return AppResult.Success(SmartModelSelector.rankModels(collected, AiTaskKind.CHAT_EXPLAIN))
    }

    /**
     * Discovers available models from the provider, ranks them dynamically, and runs a tiny real
     * generation probe on top candidates until one genuinely responds (or stops immediately on
     * auth/permission/network errors).
     */
    suspend fun discoverAndVerifyBestModel(
        apiKey: String?,
        settings: UserSettings,
        taskKind: AiTaskKind = AiTaskKind.CHAT_EXPLAIN,
    ): GeminiDiagnosticResult {
        val started = System.currentTimeMillis()
        val key = sanitizeKey(apiKey)
        val discovery = discoverModels(key, settings, tryFallbackVersion = true)
        if (discovery is AppResult.Error) {
            val status = classifyErrorStatus(discovery.messageAr, discovery.code)
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = status,
                connectionState = mapDiagToConnectionState(status),
                modelUsed = normalizeModelName(settings.aiModel).ifBlank { "غير محدد" },
                apiVersionUsed = settings.aiApiVersion,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                errorDetailAr = discovery.messageAr,
            )
        }

        val (discoveredVersion, rawModels) = (discovery as AppResult.Success).value
        val ranked = SmartModelSelector.rankModels(rawModels, taskKind)
        val updatedModels = ranked.toMutableList()
        var lastErr: GeminiDiagnosticResult? = null

        val maxProbes = ranked.size.coerceAtMost(5)
        for (i in 0 until maxProbes) {
            val candidate = ranked[i]
            val probe = executeSingleDiagnosticProbe(key, settings, candidate.id, discoveredVersion)
            if (probe.isSuccess) {
                updatedModels[i] = candidate.copy(verifiedOk = true)
                return probe.copy(
                    apiVersionUsed = discoveredVersion.pathSegment,
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                    discoveredModels = updatedModels,
                    autoSelectedModel = true,
                )
            }
            updatedModels[i] = candidate.copy(verifiedOk = false)
            lastErr = probe
            // NEVER switch models when authentication, billing, API enablement, or network failed!
            if (probe.status in setOf(
                    GeminiDiagStatus.INVALID_API_KEY,
                    GeminiDiagStatus.PERMISSION_DENIED,
                    GeminiDiagStatus.API_NOT_ENABLED,
                    GeminiDiagStatus.BILLING_REQUIRED,
                    GeminiDiagStatus.APP_CHECK_FAILURE,
                    GeminiDiagStatus.NETWORK_ERROR,
                    GeminiDiagStatus.TIMEOUT,
                    GeminiDiagStatus.MISSING_KEY,
                )
            ) {
                return probe.copy(
                    apiVersionUsed = discoveredVersion.pathSegment,
                    discoveredModels = updatedModels,
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                )
            }
        }

        return (lastErr ?: GeminiDiagnosticResult(
            isSuccess = false,
            status = GeminiDiagStatus.MODEL_NOT_FOUND,
            connectionState = AiConnectionState.MODEL_UNAVAILABLE,
            modelUsed = "غير متاح",
            apiVersionUsed = discoveredVersion.pathSegment,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            errorDetailAr = "لم ينجح أي نموذج مكتشف في اختبار التوليد.",
        )).copy(discoveredModels = updatedModels)
    }

    override suspend fun diagnoseConnection(
        apiKey: String?,
        settings: UserSettings,
        autoDiscoverOn404: Boolean,
    ): GeminiDiagnosticResult {
        val started = System.currentTimeMillis()
        val key = sanitizeKey(apiKey)
        val provider = parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
        if (provider == AIProviderType.GEMINI_DEVELOPER_API && key.isEmpty()) {
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = GeminiDiagStatus.MISSING_KEY,
                connectionState = AiConnectionState.UNCONFIGURED,
                modelUsed = normalizeModelName(settings.aiModel).ifBlank { "غير محدد" },
                apiVersionUsed = settings.aiApiVersion,
                latencyMs = 0L,
                errorDetailAr = "لم يتم إدخال مفتاح Gemini API بعد. أدخلي مفتاحك من Google AI Studio (وليس Firebase API Key).",
            )
        }

        val currentModel = normalizeModelName(settings.aiModel)
        val currentVersion = GeminiApiVersion.fromString(settings.aiApiVersion)

        // If no model has been selected yet, discover & verify dynamically first!
        if (currentModel.isBlank()) {
            return if (autoDiscoverOn404) {
                discoverAndVerifyBestModel(key, settings, AiTaskKind.CHAT_EXPLAIN)
            } else {
                GeminiDiagnosticResult(
                    isSuccess = false,
                    status = GeminiDiagStatus.MODEL_NOT_FOUND,
                    connectionState = AiConnectionState.NEEDS_SETUP,
                    modelUsed = "غير محدد",
                    apiVersionUsed = currentVersion.pathSegment,
                    latencyMs = 0L,
                    errorDetailAr = "اضغطي «اكتشاف النماذج المتاحة» لاختيار نموذج فعّال لمفتاحك.",
                )
            }
        }

        val firstProbe = executeSingleDiagnosticProbe(key, settings, currentModel, currentVersion)
        if (firstProbe.isSuccess) return firstProbe

        // Auto-discover & heal ONLY on HTTP 404 MODEL_NOT_FOUND — NEVER on auth/401/403/429!
        if (autoDiscoverOn404 && firstProbe.status == GeminiDiagStatus.MODEL_NOT_FOUND && settings.autoSelectModelEnabled) {
            val healed = discoverAndVerifyBestModel(key, settings, AiTaskKind.CHAT_EXPLAIN)
            if (healed.isSuccess) {
                return healed.copy(
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                    autoSelectedModel = true,
                )
            }
            return healed.copy(
                errorDetailAr = "النموذج ($currentModel) غير متاح (404)، ومحاولة الاكتشاف التلقائي أعادت: ${healed.errorDetailAr.orEmpty()}",
            )
        }
        return firstProbe
    }

    private suspend fun executeSingleDiagnosticProbe(
        key: String,
        settings: UserSettings,
        modelId: String,
        version: GeminiApiVersion,
    ): GeminiDiagnosticResult {
        val started = System.currentTimeMillis()
        val urlRes = buildEndpointUrl(settings, modelOverride = modelId, versionOverride = version)
        if (urlRes is AppResult.Error) {
            return GeminiDiagnosticResult(
                isSuccess = false,
                status = GeminiDiagStatus.INVALID_API_KEY,
                connectionState = AiConnectionState.NEEDS_SETUP,
                modelUsed = modelId,
                apiVersionUsed = version.pathSegment,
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
            // 512 tokens guarantees room for internal reasoning/thinking tokens + visible Arabic reply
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
                connectionState = AiConnectionState.CONNECTED,
                modelUsed = modelId,
                apiVersionUsed = version.pathSegment,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                sampleReply = res.value.trim(),
            )
            is AppResult.Error -> {
                val diagStatus = classifyErrorStatus(res.messageAr, res.code)
                GeminiDiagnosticResult(
                    isSuccess = false,
                    status = diagStatus,
                    connectionState = mapDiagToConnectionState(diagStatus),
                    modelUsed = modelId,
                    apiVersionUsed = version.pathSegment,
                    latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
                    errorDetailAr = res.messageAr,
                )
            }
        }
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
            AppResult.Success("متصل فعلياً بـ ${diag.modelUsed} عبر ${diag.apiVersionUsed} (${diag.latencyMs} ms)\nالرد التجريبي: ${diag.sampleReply?.take(180)}")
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
        val key = sanitizeKey(apiKey)
        val provider = parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
        if (provider == AIProviderType.GEMINI_DEVELOPER_API && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API في مركز الاتصال (AI Connection Center) أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val activeModel = resolveModelForCall(key, settings)
        if (activeModel is AppResult.Error) return activeModel
        val (modelId, version) = (activeModel as AppResult.Success).value
        val urlRes = buildEndpointUrl(settings, modelOverride = modelId, versionOverride = version)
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
        val res = executeWithRetry(url, key, request)
        if (res is AppResult.Error && res.code == ErrorCode.NOT_FOUND && settings.autoSelectModelEnabled) {
            val healed = discoverAndVerifyBestModel(key, settings, if (imagePngBytes != null) AiTaskKind.VISION_IMAGE else AiTaskKind.CHAT_EXPLAIN)
            if (healed.isSuccess) {
                val retryUrl = buildEndpointUrl(settings, healed.modelUsed, GeminiApiVersion.fromString(healed.apiVersionUsed))
                if (retryUrl is AppResult.Success) {
                    return executeWithRetry(retryUrl.value, key, request)
                }
            }
        }
        return res
    }

    private suspend fun resolveModelForCall(key: String, settings: UserSettings): AppResult<Pair<String, GeminiApiVersion>> {
        val current = normalizeModelName(settings.aiModel)
        val ver = GeminiApiVersion.fromString(settings.aiApiVersion)
        if (current.isNotBlank()) return AppResult.Success(current to ver)
        val healed = discoverAndVerifyBestModel(key, settings, AiTaskKind.CHAT_EXPLAIN)
        return if (healed.isSuccess) {
            AppResult.Success(healed.modelUsed to GeminiApiVersion.fromString(healed.apiVersionUsed))
        } else {
            AppResult.Error(healed.errorDetailAr ?: "تعذر العثور على نموذج متاح.", code = mapStatusToErrorCode(healed.status))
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
        val key = sanitizeKey(apiKey)
        val provider = parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
        if (provider == AIProviderType.GEMINI_DEVELOPER_API && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API من مركز الاتصال أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val activeModel = resolveModelForCall(key, settings)
        if (activeModel is AppResult.Error) return activeModel
        val (modelId, version) = (activeModel as AppResult.Success).value
        val urlResult = buildEndpointUrl(settings, modelOverride = modelId, versionOverride = version)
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

        var raw = executeWithRetry(url, key, request)
        if (raw is AppResult.Error && raw.code == ErrorCode.NOT_FOUND && settings.autoSelectModelEnabled) {
            val healed = discoverAndVerifyBestModel(key, settings, if (imagePngBytes != null) AiTaskKind.VISION_IMAGE else AiTaskKind.CHAT_EXPLAIN)
            if (healed.isSuccess) {
                val retryUrl = buildEndpointUrl(settings, healed.modelUsed, GeminiApiVersion.fromString(healed.apiVersionUsed))
                if (retryUrl is AppResult.Success) {
                    raw = executeWithRetry(retryUrl.value, key, request)
                }
            }
        }
        return when (raw) {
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
        val key = sanitizeKey(apiKey)
        val provider = parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
        if (provider == AIProviderType.GEMINI_DEVELOPER_API && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API من مركز الاتصال أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val activeModel = resolveModelForCall(key, settings)
        if (activeModel is AppResult.Error) return activeModel
        val (modelId, version) = (activeModel as AppResult.Success).value
        val urlResult = buildEndpointUrl(settings, modelOverride = modelId, versionOverride = version)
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
        val key = sanitizeKey(apiKey)
        val provider = parseProviderType(settings.aiProviderType, settings.aiConnectionMode)
        if (provider == AIProviderType.GEMINI_DEVELOPER_API && key.isEmpty()) {
            return AppResult.Error("أدخلي مفتاح Gemini API من مركز الاتصال أولاً.", code = ErrorCode.MISSING_API_KEY)
        }
        val activeModel = resolveModelForCall(key, settings)
        if (activeModel is AppResult.Error) return activeModel
        val (modelId, version) = (activeModel as AppResult.Success).value
        val urlResult = buildEndpointUrl(settings, modelOverride = modelId, versionOverride = version)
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
            httpCode == 408 ->
                GeminiDiagStatus.TIMEOUT to
                    "انتهت مهلة الطلب من الخادم (HTTP 408). يمكنكِ إعادة المحاولة الآن."
            httpCode == 404 || "not found" in lowered || "is not supported" in lowered ->
                GeminiDiagStatus.MODEL_NOT_FOUND to
                    "النموذج أو مسار الإصدار غير متاح لهذا المشروع (HTTP $httpCode). اضغطي «اكتشاف النماذج المتاحة» لجلب قائمة النماذج الفعلية التي يدعمها مفتاحك. (${msg.take(120)})"
            httpCode == 429 || "quota" in lowered || "resource_exhausted" in lowered ->
                GeminiDiagStatus.QUOTA_EXCEEDED to
                    "تم تجاوز الحصة أو معدل الطلبات لخدمة Gemini (HTTP $httpCode). انتظري قليلاً ثم أعيدي المحاولة أو راجعي حدود المشروع. (${msg.take(100)})"
            httpCode == 401 ->
                GeminiDiagStatus.INVALID_API_KEY to
                    "فشل التوثيق (HTTP 401). تحققي من صحة بيانات المصادقة ومفتاح API (تغيير النموذج لن يعالج خطأ 401). (${msg.take(120)})"
            httpCode == 403 ->
                GeminiDiagStatus.PERMISSION_DENIED to
                    "رُفضت الصلاحية (HTTP 403). قد يكون المفتاح مقيّداً بحزمة أو مشروع مختلف أو IP محدد. (${msg.take(120)})"
            httpCode == 400 ->
                GeminiDiagStatus.MALFORMED_RESPONSE to
                    "مشكلة في صيغة الطلب أو المعاملات (HTTP 400): ${msg.take(160)}"
            httpCode == 500 || httpCode == 503 ->
                GeminiDiagStatus.NETWORK_ERROR to
                    "الخدمة غير متوفرة مؤقتاً أو خطأ مؤقت في الخادم (HTTP $httpCode). أعيدي المحاولة بعد لحظات."
            else ->
                GeminiDiagStatus.NETWORK_ERROR to
                    "خطأ HTTP $httpCode من الخادم${if (msg.isNotBlank()) ": ${msg.take(140)}" else "."}"
        }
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

    private fun sanitizeKey(raw: String?): String = raw.orEmpty().replace("\\s+".toRegex(), "")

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
                "تعذر تحليل استجابة Gemini بصيغة JSON منظمة. حاولي إعادة الطلب أو اختيار نموذج آخر مكتشف.",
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
                val isTransient = code == 408 || code == 429 || code in 500..599
                if (isTransient && attempt < maxAttempts) {
                    delay(800L * (1 shl (attempt - 1)))
                    continue
                }
                val (status, message) = parseErrorBody(code, errBody)
                return AppResult.Error(message, code = mapStatusToErrorCode(status))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: SocketTimeoutException) {
                lastError = AppResult.Error("انتهت مهلة الاتصال بخدمة Gemini (Timeout). تحققي من سرعة الشبكة.", e, ErrorCode.TIMEOUT)
                if (attempt < maxAttempts) delay(800L * (1 shl (attempt - 1)))
            } catch (e: IOException) {
                return AppResult.Error("لا يوجد اتصال بالإنترنت أو تعذر الوصول إلى generativelanguage.googleapis.com.", e, ErrorCode.NETWORK_UNAVAILABLE)
            } catch (e: Exception) {
                return AppResult.Error("حدث خطأ غير متوقع أثناء الاتصال بـ Gemini: ${e.javaClass.simpleName}.", e, ErrorCode.UNKNOWN)
            }
        }
        return lastError
    }
}
