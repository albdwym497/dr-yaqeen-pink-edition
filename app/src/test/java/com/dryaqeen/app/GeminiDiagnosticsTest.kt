package com.dryaqeen.app

import com.dryaqeen.app.core.ai.GeminiClient
import com.dryaqeen.app.core.ai.GeminiDiagStatus
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.core.network.GeminiCandidate
import com.dryaqeen.app.core.network.GeminiContent
import com.dryaqeen.app.core.network.GeminiGenerationConfig
import com.dryaqeen.app.core.network.GeminiPart
import com.dryaqeen.app.core.network.GeminiRequest
import com.dryaqeen.app.core.network.GeminiResponse
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class GeminiDiagnosticsTest {

    private class CapturingGeminiApi(
        private val reply: () -> Response<GeminiResponse>,
    ) : GeminiApiService {
        var lastRequest: GeminiRequest? = null
        override suspend fun listModels(fullUrl: String, apiKey: String) =
            Response.success(com.dryaqeen.app.core.network.GeminiModelsListResponse())
        override suspend fun generateContent(fullUrl: String, apiKey: String, body: GeminiRequest): Response<GeminiResponse> {
            lastRequest = body
            return reply()
        }
    }

    @Test
    fun normalizeModelName_stripsModelsPrefixAndTrims() {
        val client = GeminiClient(CapturingGeminiApi { error("unused") })
        assertEquals("gemini-3.5-flash", client.normalizeModelName("  models/models/gemini-3.5-flash "))
        assertEquals("", client.normalizeModelName(""))
        assertEquals("gemini-3.5-flash-lite", client.normalizeModelName("models/gemini-3.5-flash-lite:generateContent"))
    }

    @Test
    fun parseErrorBody_distinguishesAllMajorGoogleApiErrors() {
        val client = GeminiClient(CapturingGeminiApi { error("unused") })
        assertEquals(GeminiDiagStatus.INVALID_API_KEY, client.parseErrorBody(400, """{"error":{"message":"API key not valid","status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}""").first)
        assertEquals(GeminiDiagStatus.API_NOT_ENABLED, client.parseErrorBody(403, """{"error":{"message":"Generative Language API has not been used in project","details":[{"reason":"SERVICE_DISABLED"}]}}""").first)
        assertEquals(GeminiDiagStatus.BILLING_REQUIRED, client.parseErrorBody(403, """{"error":{"message":"Billing must be enabled on this project"}}""").first)
        assertEquals(GeminiDiagStatus.APP_CHECK_FAILURE, client.parseErrorBody(403, """{"error":{"message":"Firebase App Check token is invalid"}}""").first)
        assertEquals(GeminiDiagStatus.MODEL_NOT_FOUND, client.parseErrorBody(404, """{"error":{"message":"models/foo is not found"}}""").first)
        assertEquals(GeminiDiagStatus.QUOTA_EXCEEDED, client.parseErrorBody(429, """{"error":{"message":"Quota exceeded","status":"RESOURCE_EXHAUSTED"}}""").first)
        assertEquals(GeminiDiagStatus.PERMISSION_DENIED, client.parseErrorBody(403, """{"error":{"message":"Caller lacks permission"}}""").first)
        assertEquals(GeminiDiagStatus.MALFORMED_RESPONSE, client.parseErrorBody(400, """{"error":{"message":"Invalid JSON field"}}""").first)
        assertEquals(GeminiDiagStatus.NETWORK_ERROR, client.parseErrorBody(503, """{"error":{"message":"Service temporarily unavailable"}}""").first)
    }

    @Test
    fun diagnoseConnection_filtersThoughtParts_andUses512MaxTokens() = runTest {
        val api = CapturingGeminiApi {
            Response.success(
                GeminiResponse(
                    candidates = listOf(
                        GeminiCandidate(
                            GeminiContent(
                                parts = listOf(
                                    GeminiPart(text = "internal reasoning...", thought = true),
                                    GeminiPart(text = "تنتج Mitochondria جزيئات ATP اللازمة لطاقة الخلية."),
                                ),
                            ),
                        ),
                    ),
                ),
            )
        }
        val client = GeminiClient(api)
        val diag = client.diagnoseConnection("AIzaDummyTestKey", UserSettings(aiModel = "models/gemini-3.5-flash"))
        assertTrue(diag.isSuccess)
        assertEquals(GeminiDiagStatus.CONNECTED, diag.status)
        assertEquals("gemini-3.5-flash", diag.modelUsed)
        assertEquals(512, api.lastRequest?.generationConfig?.maxOutputTokens)
        assertEquals("اشرح وظيفة Mitochondria في الخلية البشرية.", api.lastRequest?.contents?.firstOrNull()?.parts?.firstOrNull()?.text)
        assertEquals("تنتج Mitochondria جزيئات ATP اللازمة لطاقة الخلية.", diag.sampleReply)
        assertFalse(diag.sampleReply!!.contains("internal reasoning"))
    }

    @OptIn(ExperimentalSerializationApi::class)
    @Test
    fun jsonSerializer_encodesResponseMimeTypeWhenJson_andOmitsWhenNull() {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
            explicitNulls = false
        }
        val jsonCfg = json.encodeToString(GeminiGenerationConfig(responseMimeType = "application/json"))
        val plainCfg = json.encodeToString(GeminiGenerationConfig(responseMimeType = null))
        assertTrue(jsonCfg.contains("responseMimeType"))
        assertTrue(jsonCfg.contains("application/json"))
        assertFalse(plainCfg.contains("responseMimeType"))
    }
}
