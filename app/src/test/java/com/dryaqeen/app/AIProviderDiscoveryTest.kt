package com.dryaqeen.app

import com.dryaqeen.app.core.ai.AiConnectionState
import com.dryaqeen.app.core.ai.AiTaskKind
import com.dryaqeen.app.core.ai.FirebaseAiLogicProvider
import com.dryaqeen.app.core.ai.GeminiApiVersion
import com.dryaqeen.app.core.ai.GeminiClient
import com.dryaqeen.app.core.ai.GeminiDiagStatus
import com.dryaqeen.app.core.ai.SmartModelSelector
import com.dryaqeen.app.core.ai.VertexAiProvider
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.core.network.GeminiCandidate
import com.dryaqeen.app.core.network.GeminiContent
import com.dryaqeen.app.core.network.GeminiModelInfo
import com.dryaqeen.app.core.network.GeminiModelsListResponse
import com.dryaqeen.app.core.network.GeminiPart
import com.dryaqeen.app.core.network.GeminiRequest
import com.dryaqeen.app.core.network.GeminiResponse
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class AIProviderDiscoveryTest {

    private class ScriptedGeminiApi(
        private val onList: (String, String) -> Response<GeminiModelsListResponse> = { _, _ -> error("listModels unexpected") },
        private val onGen: (String, String, GeminiRequest) -> Response<GeminiResponse> = { _, _, _ -> error("generateContent unexpected") },
    ) : GeminiApiService {
        val listCalls = mutableListOf<String>()
        val genCalls = mutableListOf<String>()

        override suspend fun listModels(fullUrl: String, apiKey: String): Response<GeminiModelsListResponse> {
            listCalls += fullUrl
            return onList(fullUrl, apiKey)
        }

        override suspend fun generateContent(fullUrl: String, apiKey: String, body: GeminiRequest): Response<GeminiResponse> {
            genCalls += fullUrl
            return onGen(fullUrl, apiKey, body)
        }
    }

    private fun errJson(code: Int, status: String, message: String, reason: String? = null) =
        """{"error":{"code":$code,"status":"$status","message":"$message"${if (reason != null) ""","details":[{"reason":"$reason"}]""" else ""}}}"""
            .toResponseBody("application/json".toMediaType())

    @Test
    fun normalizeModelId_stripsDuplicateModelsPrefix() {
        assertEquals("gemini-3.5-flash-lite", SmartModelSelector.normalizeModelId("models/models/gemini-3.5-flash-lite"))
        assertEquals("gemini-3.8-flash", SmartModelSelector.normalizeModelId("  /models/gemini-3.8-flash/ "))
    }

    @Test
    fun buildEndpointUrl_neverDuplicatesModelsSegment() {
        val client = GeminiClient(ScriptedGeminiApi())
        val res = client.buildEndpointUrl(UserSettings(aiModel = "models/models/gemini-3.5-flash-lite", aiApiVersion = "v1beta"))
        assertTrue(res is AppResult.Success)
        val url = (res as AppResult.Success).value
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent", url)
        assertFalse(url.contains("models/models/"))
    }

    @Test
    fun smartModelSelector_filtersNonGenerateContent_andRanksNewerModelsHigher() {
        val raw = listOf(
            GeminiModelInfo(name = "models/text-embedding-004", supportedGenerationMethods = listOf("embedContent")),
            GeminiModelInfo(name = "models/imagen-3.0-generate", supportedGenerationMethods = listOf("predict")),
            GeminiModelInfo(name = "models/gemini-3.5-flash-lite", supportedGenerationMethods = listOf("generateContent")),
            GeminiModelInfo(name = "models/gemini-3.5-flash", supportedGenerationMethods = listOf("generateContent")),
            GeminiModelInfo(name = "models/gemini-3.8-flash", supportedGenerationMethods = listOf("generateContent")),
            GeminiModelInfo(name = "models/gemini-live-duplex-1", supportedGenerationMethods = listOf("generateContent")),
        )
        val filtered = raw.filter { SmartModelSelector.isGenerateContentCandidate(it) }
            .map { SmartModelSelector.toDiscoveredModel(it, GeminiApiVersion.V1_BETA) }
        val ranked = SmartModelSelector.rankModels(filtered, AiTaskKind.CHAT_EXPLAIN)
        assertEquals(3, ranked.size)
        assertEquals("gemini-3.8-flash", ranked[0].id)
        assertEquals("gemini-3.5-flash", ranked[1].id)
        assertEquals("gemini-3.5-flash-lite", ranked[2].id)
    }

    @Test
    fun diagnoseConnection_fallsBackOnceToVerifiedLiveFallbackOn404() = runTest {
        val api = ScriptedGeminiApi(
            onList = { _, _ ->
                Response.success(
                    GeminiModelsListResponse(
                        models = listOf(
                            GeminiModelInfo(name = "models/gemini-3.5-flash", supportedGenerationMethods = listOf("generateContent")),
                            GeminiModelInfo(name = "models/gemini-3.5-flash-lite", displayName = "Gemini 3.5 Flash-Lite", supportedGenerationMethods = listOf("generateContent")),
                        ),
                    ),
                )
            },
            onGen = { url, _, _ ->
                if ("gemini-3.5-flash:" in url) {
                    Response.error(404, errJson(404, "NOT_FOUND", "models/gemini-3.5-flash is temporarily unavailable"))
                } else {
                    Response.success(
                        GeminiResponse(
                            candidates = listOf(
                                GeminiCandidate(GeminiContent(parts = listOf(GeminiPart(text = "الميتوكوندريا Mitochondria مصنع الطاقة ATP.")))),
                            ),
                        ),
                    )
                }
            },
        )
        val client = GeminiClient(api)
        val result = client.diagnoseConnection(
            apiKey = "AIzaTestValidKey",
            settings = UserSettings(aiModel = "gemini-3.5-flash", aiFallbackModel = "gemini-3.5-flash-lite", aiApiVersion = "v1beta"),
        )
        assertTrue(result.isSuccess)
        assertTrue(result.fallbackUsed)
        assertEquals(AiConnectionState.CONNECTED, result.connectionState)
        assertEquals("gemini-3.5-flash-lite", result.modelUsed)
        assertTrue(api.listCalls.isNotEmpty())
        assertTrue(result.discoveredModels.any { it.id == "gemini-3.5-flash-lite" && it.verifiedOk == true })
    }

    @Test
    fun diagnoseConnection_neverSwitchesModelOnHttp401() = runTest {
        val api = ScriptedGeminiApi(
            onGen = { _, _, _ ->
                Response.error(401, errJson(401, "UNAUTHENTICATED", "API key not valid", reason = "API_KEY_INVALID"))
            },
        )
        val client = GeminiClient(api)
        val result = client.diagnoseConnection(
            apiKey = "BAD_KEY",
            settings = UserSettings(aiModel = "gemini-3.5-flash", autoSelectModelEnabled = true),
        )
        assertFalse(result.isSuccess)
        assertEquals(GeminiDiagStatus.INVALID_API_KEY, result.status)
        assertEquals(AiConnectionState.AUTH_FAILED, result.connectionState)
        assertTrue("Must NEVER call listModels on HTTP 401!", api.listCalls.isEmpty())
        assertEquals(1, api.genCalls.size)
    }

    @Test
    fun discoverModels_usesDirectV1BetaAndFiltersGenerateContentOnly() = runTest {
        val api = ScriptedGeminiApi(
            onList = { url, _ ->
                assertTrue(url.contains("/v1beta/models"))
                Response.success(
                    GeminiModelsListResponse(
                        models = listOf(
                            GeminiModelInfo(name = "models/gemini-3.5-flash", supportedGenerationMethods = listOf("generateContent")),
                            GeminiModelInfo(name = "models/text-embedding-004", supportedGenerationMethods = listOf("embedContent")),
                        ),
                    ),
                )
            },
        )
        val client = GeminiClient(api)
        val res = client.discoverModels("AIzaKey", UserSettings(aiApiVersion = "v1beta"))
        assertTrue(res is AppResult.Success)
        val (ver, models) = (res as AppResult.Success).value
        assertEquals(GeminiApiVersion.V1_BETA, ver)
        assertEquals(1, models.size)
        assertEquals("gemini-3.5-flash", models.first().id)
    }

    @Test
    fun parseErrorBody_handlesAllRequiredHttpStatusCodes() {
        val client = GeminiClient(ScriptedGeminiApi())
        assertEquals(GeminiDiagStatus.MALFORMED_RESPONSE, client.parseErrorBody(400, """{"error":{"message":"Bad request"}}""").first)
        assertEquals(GeminiDiagStatus.INVALID_API_KEY, client.parseErrorBody(401, """{"error":{"message":"Unauthorized"}}""").first)
        assertEquals(GeminiDiagStatus.PERMISSION_DENIED, client.parseErrorBody(403, """{"error":{"message":"Forbidden"}}""").first)
        assertEquals(GeminiDiagStatus.MODEL_NOT_FOUND, client.parseErrorBody(404, """{"error":{"message":"Not found"}}""").first)
        assertEquals(GeminiDiagStatus.TIMEOUT, client.parseErrorBody(408, """{"error":{"message":"Request timeout"}}""").first)
        assertEquals(GeminiDiagStatus.QUOTA_EXCEEDED, client.parseErrorBody(429, """{"error":{"message":"Too many requests"}}""").first)
        assertEquals(GeminiDiagStatus.NETWORK_ERROR, client.parseErrorBody(500, """{"error":{"message":"Internal error"}}""").first)
        assertEquals(GeminiDiagStatus.NETWORK_ERROR, client.parseErrorBody(503, """{"error":{"message":"Unavailable"}}""").first)
    }

    @Test
    fun firebaseAndVertexProviders_reportNeedsSetupWithoutMixingDeveloperKeys() = runTest {
        val firebase = FirebaseAiLogicProvider { false }
        val fbDiag = firebase.diagnoseConnection("AIzaShouldNotBeUsed", UserSettings())
        assertFalse(fbDiag.isSuccess)
        assertEquals(AiConnectionState.NEEDS_SETUP, fbDiag.connectionState)

        val vertex = VertexAiProvider()
        val vxDiag = vertex.diagnoseConnection("AIzaShouldNotBeUsed", UserSettings(vertexProjectId = "my-proj"))
        assertFalse(vxDiag.isSuccess)
        assertEquals(AiConnectionState.NEEDS_SETUP, vxDiag.connectionState)
    }
}
