package com.dryaqeen.app

import com.dryaqeen.app.core.ai.GeminiClient
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.core.network.GeminiCandidate
import com.dryaqeen.app.core.network.GeminiContent
import com.dryaqeen.app.core.network.GeminiPart
import com.dryaqeen.app.core.network.GeminiRequest
import com.dryaqeen.app.core.network.GeminiResponse
import com.dryaqeen.app.domain.model.AiConnectionMode
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class GeminiClientParsingTest {

    private class FakeGeminiApi(
        private val responseBlock: (String, String, GeminiRequest) -> Response<GeminiResponse>,
    ) : GeminiApiService {
        var lastHeaderKey: String? = null
        var lastUrl: String? = null
        override suspend fun listModels(fullUrl: String, apiKey: String) =
            Response.success(com.dryaqeen.app.core.network.GeminiModelsListResponse())
        override suspend fun generateContent(
            fullUrl: String,
            apiKey: String,
            body: GeminiRequest,
        ): Response<GeminiResponse> {
            lastUrl = fullUrl
            lastHeaderKey = apiKey
            return responseBlock(fullUrl, apiKey, body)
        }
    }

    @Test
    fun missingKeyInByokMode_returnsMissingApiKeyError() = runTest {
        val client = GeminiClient(FakeGeminiApi { _, _, _ -> error("Should not be called") })
        val result = client.testConnection(apiKey = "", settings = UserSettings())
        assertTrue(result is AppResult.Error)
        assertEquals(ErrorCode.MISSING_API_KEY, (result as AppResult.Error).code)
    }

    @Test
    fun proxyMode_rejectsNonHttpsUrl() = runTest {
        val client = GeminiClient(FakeGeminiApi { _, _, _ -> error("Should not be called") })
        val result = client.buildEndpointUrl(
            UserSettings(aiConnectionMode = AiConnectionMode.BACKEND_PROXY, proxyBaseUrl = "http://insecure.example"),
        )
        assertTrue(result is AppResult.Error)
    }

    @Test
    fun explainSelection_sendsKeyInHeaderNotUrl_andSanitizesSvg() = runTest {
        val payload = """
            ```json
            {
              "medical_explanation_ar": "شرح واضح لـ Pericarditis",
              "clinical_correlation_ar": "ألم صدري يتحسن بالانحناء للأمام",
              "certainty_note_ar": "شرح تعليمي عام",
              "references": ["Harrison's"],
              "diagram_title": "Pericardial Layers",
              "diagram_type": "labeled",
              "svg": "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 600 320'><script>bad()</script><rect x='10' y='10' width='80' height='40' fill='#2C6E75'/></svg>"
            }
            ```
        """.trimIndent()
        val fake = FakeGeminiApi { _, _, _ ->
            Response.success(
                GeminiResponse(
                    candidates = listOf(
                        GeminiCandidate(GeminiContent(parts = listOf(GeminiPart(text = payload)))),
                    ),
                ),
            )
        }
        val client = GeminiClient(fake)
        val res = client.explainSelection(
            apiKey = "TEST_KEY_123",
            settings = UserSettings(aiModel = "gemini-3.5-flash-lite"),
            selectedText = "Pericarditis",
            imagePngBytes = null,
            documentTitle = "Cardiology",
            pageIndex = 2,
            pageId = 10L,
            subjectId = 1L,
        )
        assertTrue(res is AppResult.Success)
        assertEquals("TEST_KEY_123", fake.lastHeaderKey)
        assertFalse(fake.lastUrl!!.contains("TEST_KEY_123"))
        val exp = (res as AppResult.Success).value
        assertTrue(exp.diagram!!.svgContent!!.contains("<rect"))
        assertFalse(exp.diagram!!.svgContent!!.contains("script"))
    }
}
