package com.dryaqeen.app.core.ai

import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.network.GeminiModelInfo
import com.dryaqeen.app.domain.model.AiConnectionMode
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.serialization.Serializable

/**
 * Cleanly separated AI providers so Developer API Keys, Firebase AI Logic (App Check),
 * and Vertex AI / Gemini Enterprise Agent Platform credentials are never mixed.
 */
enum class AIProviderType(val labelAr: String, val subtitleAr: String) {
    GEMINI_DEVELOPER_API(
        "Gemini Developer API",
        "مفتاح Google AI Studio شخصي عبر ترويسة x-goog-api-key",
    ),
    BACKEND_PROXY(
        "Backend Proxy (HTTPS)",
        "خادم وسيط خاص يحفظ بيانات الاعتماد خارج التطبيق",
    ),
    FIREBASE_AI_LOGIC(
        "Firebase AI Logic",
        "تكامل رسمي مع Firebase + App Check (لا يطلب مفتاح AI Studio)",
    ),
    VERTEX_AI(
        "Vertex AI / Agent Platform",
        "يتطلب معرّف مشروع Google Cloud ومنطقة ومصادقة OAuth2/خادم",
    ),
}

enum class GeminiApiVersion(val pathSegment: String, val labelAr: String) {
    V1("v1", "v1 (المستقر)"),
    V1_BETA("v1beta", "v1beta (الأحدث والميزات التجريبية)"),
    ;

    companion object {
        fun fromString(raw: String?): GeminiApiVersion =
            entries.firstOrNull { it.pathSegment.equals(raw?.trim(), ignoreCase = true) } ?: V1_BETA
    }
}

enum class AiTaskKind(val labelAr: String) {
    CHAT_EXPLAIN("المحادثة والشرح"),
    VISION_IMAGE("تحليل الصور"),
    DOCUMENTS("تحليل المستندات"),
    SUMMARIZE("التلخيص"),
    MCQ("إنشاء الأسئلة"),
    FLASHCARDS("البطاقات التعليمية"),
}

/**
 * Explicit user-facing AI connection states required for AI Connection Center.
 * Never displays CONNECTED until a real generation call succeeds.
 */
enum class AiConnectionState(val labelAr: String) {
    UNCONFIGURED("غير مهيأ"),
    NEEDS_SETUP("يحتاج إعداداً"),
    TESTING("يتم الاختبار"),
    CONNECTED("متصل فعلياً"),
    AUTH_FAILED("فشل التوثيق"),
    MODEL_UNAVAILABLE("النموذج غير متاح"),
    QUOTA_EXCEEDED("تجاوز الحصة"),
    TEMP_ERROR("خطأ مؤقت"),
    NO_INTERNET("لا يوجد اتصال بالإنترنت"),
}

/**
 * Exact 5 connection states displayed in Gemini Connection Center.
 * Never reports VERIFIED_CONNECTED until a real HTTP 200 generation reply with non-blank text succeeds.
 */
enum class GeminiConnectionUiState(val labelAr: String) {
    NO_KEY("لا يوجد مفتاح"),
    SAVED_UNTESTED("مفتاح محفوظ لم يختبر"),
    TESTING("جاري الاختبار"),
    VERIFIED_CONNECTED("متصل وموثق"),
    FAILED("فشل الاتصال"),
}

@Serializable
data class DiscoveredModel(
    val id: String,
    val rawName: String,
    val displayName: String,
    val description: String = "",
    val supportedMethods: List<String> = emptyList(),
    val inputTokenLimit: Int? = null,
    val outputTokenLimit: Int? = null,
    val supportsVision: Boolean = true,
    val supportsDocuments: Boolean = true,
    val apiVersion: String = GeminiConfig.API_VERSION,
    val verifiedOk: Boolean? = null,
)

/**
 * Unified provider interface decoupling authentication, model discovery, diagnostics,
 * and generation from screens and ViewModels.
 */
interface AIProvider {
    val providerType: AIProviderType

    suspend fun discoverModels(
        apiKey: String?,
        settings: UserSettings,
        tryFallbackVersion: Boolean = false,
    ): AppResult<Pair<GeminiApiVersion, List<DiscoveredModel>>>

    suspend fun diagnoseConnection(
        apiKey: String?,
        settings: UserSettings,
        autoDiscoverOn404: Boolean = true,
    ): GeminiDiagnosticResult

    suspend fun generateText(
        apiKey: String?,
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String,
        taskKind: AiTaskKind = AiTaskKind.CHAT_EXPLAIN,
        imagePngBytes: ByteArray? = null,
    ): AppResult<String>
}

/**
 * Dynamic, non-hardcoded filtering & task-aware ranking of models returned by `GET /v1beta/models`.
 * Prefers GeminiConfig.DEFAULT_PRIMARY_MODEL / DEFAULT_FALLBACK_MODEL when verified in the live
 * list, otherwise ranks the newest stable multimodal Flash models automatically.
 */
object SmartModelSelector {

    private val excludedIdTokens = listOf(
        "embedding", "aqa", "imagen", "veo", "tts", "whisper",
        "robotics", "computer-use", "deep-research", "audio-only",
        "live-", "native-audio", "image-generation", "transcribe",
    )

    fun normalizeModelId(raw: String): String = GeminiConfig.normalizeModelId(raw)

    fun isGenerateContentCandidate(info: GeminiModelInfo): Boolean {
        val methods = info.supportedGenerationMethods
        if (methods.none { it.equals("generateContent", ignoreCase = true) }) return false
        val id = normalizeModelId(info.name).lowercase()
        if (id.isBlank()) return false
        if (excludedIdTokens.any { it in id }) return false
        return id.startsWith("gemini") || id.contains("flash") || id.contains("pro")
    }

    fun toDiscoveredModel(info: GeminiModelInfo, apiVersion: GeminiApiVersion): DiscoveredModel {
        val id = normalizeModelId(info.name)
        val lowered = "$id ${info.description.orEmpty()}".lowercase()
        val supportsMultimodal = !lowered.contains("text-only")
        return DiscoveredModel(
            id = id,
            rawName = info.name.ifBlank { "models/$id" },
            displayName = info.displayName?.takeIf { it.isNotBlank() } ?: id,
            description = info.description.orEmpty().take(160),
            supportedMethods = info.supportedGenerationMethods,
            inputTokenLimit = info.inputTokenLimit,
            outputTokenLimit = info.outputTokenLimit,
            supportsVision = supportsMultimodal,
            supportsDocuments = supportsMultimodal,
            apiVersion = apiVersion.pathSegment,
        )
    }

    /**
     * Parses a numeric generation score directly from the model identifier (e.g. `3.8`, `3.5`)
     * so newer generations rank above older/retired ones automatically.
     */
    private fun versionScore(id: String): Double {
        val m = Regex("gemini-(\\d+(?:\\.\\d+)?)").find(id.lowercase())
        return m?.groupValues?.get(1)?.toDoubleOrNull() ?: 1.0
    }

    fun scoreForTask(model: DiscoveredModel, task: AiTaskKind): Double {
        val id = model.id.lowercase()
        var score = versionScore(id) * 10.0

        // Prefer verified models first!
        if (model.verifiedOk == true) score += 200.0
        if (model.verifiedOk == false) score -= 200.0

        // Deprioritize dated snapshots and experimental/preview when stable aliases exist
        if ("exp" in id) score -= 6.0
        if ("preview" in id) score -= 2.5
        if (Regex("-\\d{3}$|-\\d{2}-\\d{2}").containsMatchIn(id)) score -= 3.5

        when (task) {
            AiTaskKind.CHAT_EXPLAIN, AiTaskKind.SUMMARIZE, AiTaskKind.FLASHCARDS -> {
                if ("flash-lite" in id) score += 6.0
                else if ("flash" in id) score += 8.0
                else if ("pro" in id) score += 4.0
            }
            AiTaskKind.MCQ -> {
                if ("pro" in id) score += 7.0
                else if ("flash" in id && "lite" !in id) score += 8.0
                else if ("flash-lite" in id) score += 5.0
            }
            AiTaskKind.VISION_IMAGE, AiTaskKind.DOCUMENTS -> {
                if (model.supportsVision) score += 25.0
                if ("flash" in id && "lite" !in id) score += 8.0
                else if ("pro" in id) score += 6.0
                else if ("flash-lite" in id) score += 4.0
            }
        }
        return score
    }

    fun rankModels(models: List<DiscoveredModel>, task: AiTaskKind = AiTaskKind.CHAT_EXPLAIN): List<DiscoveredModel> =
        models.distinctBy { it.id }
            .sortedByDescending { scoreForTask(it, task) }

    fun pickBestForTask(models: List<DiscoveredModel>, task: AiTaskKind): DiscoveredModel? =
        rankModels(models, task).firstOrNull { it.verifiedOk != false }

    /**
     * Resolves primary and fallback models strictly from the LIVE `GET /v1beta/models` list:
     * 1) Prefers `GeminiConfig.DEFAULT_PRIMARY_MODEL` (`gemini-3.5-flash`) if present in the live list.
     *    Otherwise selects the newest stable Flash model supporting generateContent + text/image inputs.
     * 2) Prefers `GeminiConfig.DEFAULT_FALLBACK_MODEL` (`gemini-3.5-flash-lite`) if present and distinct.
     *    Otherwise selects the next best distinct Flash model from the live list (or null if none).
     */
    fun resolvePrimaryAndFallback(
        liveModels: List<DiscoveredModel>,
        preferredPrimary: String = GeminiConfig.DEFAULT_PRIMARY_MODEL,
        preferredFallback: String = GeminiConfig.DEFAULT_FALLBACK_MODEL,
    ): Pair<DiscoveredModel?, DiscoveredModel?> {
        val eligible = liveModels.filter { it.verifiedOk != false }.distinctBy { it.id }
        if (eligible.isEmpty()) return null to null

        val normPrimary = normalizeModelId(preferredPrimary)
        val normFallback = normalizeModelId(preferredFallback)

        val exactPrimary = eligible.firstOrNull { it.id.equals(normPrimary, ignoreCase = true) }
        val multimodalRanked = rankModels(eligible, AiTaskKind.VISION_IMAGE)
        val primary = exactPrimary
            ?: multimodalRanked.firstOrNull { "flash" in it.id.lowercase() && "preview" !in it.id.lowercase() && "exp" !in it.id.lowercase() }
            ?: multimodalRanked.firstOrNull { "flash" in it.id.lowercase() }
            ?: multimodalRanked.firstOrNull()

        val fallbackCandidates = eligible.filterNot { it.id.equals(primary?.id, ignoreCase = true) }
        val exactFallback = fallbackCandidates.firstOrNull { it.id.equals(normFallback, ignoreCase = true) }
        val fallbackRanked = rankModels(fallbackCandidates, AiTaskKind.CHAT_EXPLAIN)
        val fallback = exactFallback
            ?: fallbackRanked.firstOrNull { "flash-lite" in it.id.lowercase() && "preview" !in it.id.lowercase() }
            ?: fallbackRanked.firstOrNull { "flash" in it.id.lowercase() && "preview" !in it.id.lowercase() }
            ?: fallbackRanked.firstOrNull()

        return primary to fallback
    }
}

/**
 * Provider adapter for Firebase AI Logic.
 * Strictly separated from Gemini Developer API keys: requires valid Firebase app configuration
 * (`google-services.json` -> `google_app_id`) and Firebase App Check.
 */
class FirebaseAiLogicProvider(
    private val isFirebaseConfigured: () -> Boolean,
) : AIProvider {
    override val providerType: AIProviderType = AIProviderType.FIREBASE_AI_LOGIC

    override suspend fun discoverModels(
        apiKey: String?,
        settings: UserSettings,
        tryFallbackVersion: Boolean,
    ): AppResult<Pair<GeminiApiVersion, List<DiscoveredModel>>> =
        if (!isFirebaseConfigured()) {
            AppResult.Error(
                "مزوّد Firebase AI Logic يحتاج إلى ملف app/google-services.json وتفعيل App Check في مشروع Firebase. لا تستخدمي مفتاح AI Studio هنا.",
                code = ErrorCode.MISSING_API_KEY,
            )
        } else {
            AppResult.Error(
                "تم رصد إعداد Firebase، لكن SDK الرسمي لـ Firebase AI Logic يتطلب إضافة تبعية firebase-ai وتفعيل App Check قبل اكتشاف النماذج.",
                code = ErrorCode.NETWORK_UNAVAILABLE,
            )
        }

    override suspend fun diagnoseConnection(
        apiKey: String?,
        settings: UserSettings,
        autoDiscoverOn404: Boolean,
    ): GeminiDiagnosticResult = GeminiDiagnosticResult(
        isSuccess = false,
        status = GeminiDiagStatus.MISSING_KEY,
        connectionState = AiConnectionState.NEEDS_SETUP,
        modelUsed = SmartModelSelector.normalizeModelId(settings.aiModel).ifBlank { "غير محدد" },
        apiVersionUsed = "firebase-ai-logic",
        latencyMs = 0L,
        errorDetailAr = if (!isFirebaseConfigured()) {
            "Firebase AI Logic غير مهيأ بعد: يلزم ربط app/google-services.json وتفعيل Firebase AI Logic وApp Check. (هذه الخدمة منفصلة تماماً عن مفتاح Google AI Studio.)"
        } else {
            "يرجى استكمال تفعيل Firebase AI Logic SDK وApp Check في Google Cloud / Firebase Console."
        },
    )

    override suspend fun generateText(
        apiKey: String?,
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String,
        taskKind: AiTaskKind,
        imagePngBytes: ByteArray?,
    ): AppResult<String> = AppResult.Error(
        "Firebase AI Logic يحتاج إعداداً خارجياً (google-services.json + App Check). بدّلي إلى Gemini Developer API أو أكملي ربط Firebase.",
        code = ErrorCode.MISSING_API_KEY,
    )
}

/**
 * Provider adapter for Vertex AI / Gemini Enterprise Agent Platform.
 * Never accepts a Gemini Developer API key in place of Google Cloud IAM/OAuth2 credentials.
 */
class VertexAiProvider : AIProvider {
    override val providerType: AIProviderType = AIProviderType.VERTEX_AI

    override suspend fun discoverModels(
        apiKey: String?,
        settings: UserSettings,
        tryFallbackVersion: Boolean,
    ): AppResult<Pair<GeminiApiVersion, List<DiscoveredModel>>> = AppResult.Error(
        "مزوّد Vertex AI / Agent Platform يتطلب معرّف مشروع Google Cloud ومنطقة وخادماً وسيطاً بمصادقة OAuth2/Service Account (ولا يقبل مفتاح Gemini Developer API).",
        code = ErrorCode.AUTH_FAILED,
    )

    override suspend fun diagnoseConnection(
        apiKey: String?,
        settings: UserSettings,
        autoDiscoverOn404: Boolean,
    ): GeminiDiagnosticResult = GeminiDiagnosticResult(
        isSuccess = false,
        status = GeminiDiagStatus.PERMISSION_DENIED,
        connectionState = AiConnectionState.NEEDS_SETUP,
        modelUsed = SmartModelSelector.normalizeModelId(settings.aiModel).ifBlank { "غير محدد" },
        apiVersionUsed = "vertex-${settings.vertexLocation.ifBlank { "us-central1" }}",
        latencyMs = 0L,
        errorDetailAr = "Vertex AI / Gemini Enterprise يتطلب المشروع (${settings.vertexProjectId.ifBlank { "غير محدد" }}) والمنطقة (${settings.vertexLocation.ifBlank { "us-central1" }}) ومصادقة خادم OAuth2 عبر Backend Proxy. لا تُرسلي مفتاح AI Studio كمصادقة Vertex.",
    )

    override suspend fun generateText(
        apiKey: String?,
        settings: UserSettings,
        systemPrompt: String,
        userPrompt: String,
        taskKind: AiTaskKind,
        imagePngBytes: ByteArray?,
    ): AppResult<String> = AppResult.Error(
        "مصادقة Vertex AI تتطلب خادماً وسيطاً آمنًا (OAuth2). استخدمي Gemini Developer API مع مفتاح AI Studio أو Backend Proxy HTTPS.",
        code = ErrorCode.AUTH_FAILED,
    )
}

fun AIProviderType.toLegacyConnectionMode(): AiConnectionMode = when (this) {
    AIProviderType.BACKEND_PROXY -> AiConnectionMode.BACKEND_PROXY
    else -> AiConnectionMode.BYOK_DIRECT
}

fun parseProviderType(raw: String?, legacyMode: AiConnectionMode): AIProviderType =
    AIProviderType.entries.firstOrNull { it.name == raw }
        ?: if (legacyMode == AiConnectionMode.BACKEND_PROXY) AIProviderType.BACKEND_PROXY else AIProviderType.GEMINI_DEVELOPER_API
