package com.dryaqeen.app.core.ai

/**
 * Single central source of truth for Gemini Developer API configuration, model IDs,
 * normalization, legacy migration detection, and diagnostic prompt.
 *
 * Screens, ViewModels, and UseCases MUST NOT hardcode Gemini model identifiers.
 */
object GeminiConfig {
    const val DEVELOPER_API_HOST = "https://generativelanguage.googleapis.com"
    const val API_VERSION = "v1beta"
    const val BASE_URL = "$DEVELOPER_API_HOST/$API_VERSION"

    const val DEFAULT_PRIMARY_MODEL = "gemini-3.5-flash"
    const val DEFAULT_FALLBACK_MODEL = "gemini-3.5-flash-lite"

    const val API_KEY_HEADER = "x-goog-api-key"

    /** Exact verification prompt sent by Gemini Connection Center test button. */
    const val CONNECTION_TEST_PROMPT = "اشرح وظيفة Mitochondria في الخلية البشرية."

    const val CONNECT_TIMEOUT_SECONDS = 20L
    const val READ_TIMEOUT_SECONDS = 60L
    const val WRITE_TIMEOUT_SECONDS = 45L

    /** Tokens matching legacy/retired model generations that must be auto-migrated. */
    private val LEGACY_MODEL_PREFIXES = listOf(
        "gemini-2.5",
        "gemini-2.0",
        "gemini-1.5",
        "gemini-1.0",
    )

    private val VALID_MODEL_ID_REGEX = Regex("^[a-zA-Z0-9][a-zA-Z0-9._-]{2,96}$")

    /**
     * Strips whitespace, surrounding slashes, repeated `models/` segments, and trailing `:action`
     * suffixes so URL construction never produces `/v1beta/models/models/...`.
     */
    fun normalizeModelId(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        var cleaned = raw.trim().trim('/')
        while (cleaned.startsWith("models/", ignoreCase = true)) {
            cleaned = cleaned.substring("models/".length).trimStart('/')
        }
        // Strip accidental action suffix such as `:generateContent`
        val colonIdx = cleaned.indexOf(':')
        if (colonIdx > 0) {
            cleaned = cleaned.substring(0, colonIdx)
        }
        return cleaned.trim().trim('/')
    }

    /** Removes all whitespace and line breaks from an API key retrieved from Keystore. */
    fun sanitizeApiKey(raw: String?): String =
        raw.orEmpty().replace(Regex("\\s+"), "")

    /**
     * Returns true when a stored model string is empty, malformed, deprecated, or belongs
     * to a retired generation that triggers HTTP 404 for new projects.
     */
    fun isLegacyOrInvalidModel(raw: String?): Boolean {
        val normalized = normalizeModelId(raw)
        if (normalized.isBlank()) return true
        if (!VALID_MODEL_ID_REGEX.matches(normalized)) return true
        val lower = normalized.lowercase()
        if (lower == "gemini-pro" || lower == "gemini-pro-vision" || lower == "gemini") return true
        return LEGACY_MODEL_PREFIXES.any { lower.startsWith(it) }
    }

    /**
     * Migrates a stored primary model identifier safely to a clean valid ID without losing
     * valid user-selected Gemini 3.x / newer models.
     */
    fun migratePrimaryModel(raw: String?): String {
        val normalized = normalizeModelId(raw)
        return if (isLegacyOrInvalidModel(normalized)) DEFAULT_PRIMARY_MODEL else normalized
    }

    /**
     * Migrates a stored fallback model identifier safely, preferring DEFAULT_FALLBACK_MODEL.
     */
    fun migrateFallbackModel(raw: String?): String {
        val normalized = normalizeModelId(raw)
        return if (isLegacyOrInvalidModel(normalized)) DEFAULT_FALLBACK_MODEL else normalized
    }

    /** Builds the canonical `GET /v1beta/models` URL safely. */
    fun modelsListUrl(baseUrl: String = BASE_URL, pageSize: Int = 100, pageToken: String? = null): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val qs = buildString {
            append("?pageSize=").append(pageSize.coerceIn(1, 1000))
            if (!pageToken.isNullOrBlank()) {
                append("&pageToken=").append(java.net.URLEncoder.encode(pageToken, "UTF-8"))
            }
        }
        return "$cleanBase/models$qs"
    }

    /** Builds the canonical `POST /v1beta/models/{id}:generateContent` URL with zero duplicate `models/`. */
    fun generateContentUrl(modelId: String, baseUrl: String = BASE_URL): String {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val normalized = normalizeModelId(modelId)
        require(normalized.isNotBlank()) { "Model ID must not be blank" }
        return "$cleanBase/models/$normalized:generateContent"
    }
}
