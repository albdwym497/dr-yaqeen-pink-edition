package com.dryaqeen.app

import com.dryaqeen.app.core.ai.GeminiClient
import com.dryaqeen.app.core.ai.GeminiConfig
import com.dryaqeen.app.core.ai.GeminiConnectionUiState
import com.dryaqeen.app.core.ai.ImagePayloadEncoder
import com.dryaqeen.app.core.ai.PdfTextChunker
import com.dryaqeen.app.core.ai.SmartModelSelector
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.network.GeminiApiService
import com.dryaqeen.app.domain.model.UserSettings
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Real wire-level OkHttp + Retrofit + loopback HTTP/1.1 mock server tests.
 *
 * Uses a real `127.0.0.1` ServerSocket instead of the external `mockwebserver` artifact
 * (Maven Central returned HTTP 429 from this build VM) while still exercising the actual
 * OkHttpClient, Retrofit, HTTP headers, request bodies, status codes, and TCP disconnects.
 */
class GeminiMockWebServerTest {

    private data class QueuedResponse(
        val code: Int,
        val body: String = "",
        val disconnectImmediately: Boolean = false,
    )

    private data class RecordedRequest(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
        val body: String,
    ) {
        fun header(name: String): String? = headers[name.lowercase()]
    }

    private class LocalHttpMockServer {
        private val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        private val responses = ConcurrentLinkedQueue<QueuedResponse>()
        private val requests = LinkedBlockingQueue<RecordedRequest>()
        private val counter = AtomicInteger(0)
        @Volatile private var running = true
        private val worker: Thread

        val port: Int get() = socket.localPort
        val requestCount: Int get() = counter.get()

        init {
            worker = thread(isDaemon = true, name = "local-gemini-mock-${socket.localPort}") {
                while (running) {
                    val conn = try {
                        socket.accept()
                    } catch (_: SocketException) {
                        break
                    } catch (_: Exception) {
                        continue
                    }
                    try {
                        conn.soTimeout = 5000
                        val next = responses.poll() ?: QueuedResponse(500, """{"error":{"message":"No queued mock response"}}""")
                        val req = readRequest(conn.getInputStream())
                        if (req != null) {
                            counter.incrementAndGet()
                            requests.offer(req)
                        }
                        if (next.disconnectImmediately) {
                            conn.close()
                            continue
                        }
                        val payload = next.body.toByteArray(Charsets.UTF_8)
                        val reason = when (next.code) {
                            200 -> "OK"
                            400 -> "Bad Request"
                            401 -> "Unauthorized"
                            403 -> "Forbidden"
                            404 -> "Not Found"
                            429 -> "Too Many Requests"
                            503 -> "Service Unavailable"
                            else -> "Status"
                        }
                        val head = buildString {
                            append("HTTP/1.1 ${next.code} $reason\r\n")
                            append("Content-Type: application/json; charset=utf-8\r\n")
                            append("Content-Length: ${payload.size}\r\n")
                            append("Connection: close\r\n\r\n")
                        }.toByteArray(Charsets.UTF_8)
                        val out = conn.getOutputStream()
                        out.write(head)
                        out.write(payload)
                        out.flush()
                        conn.close()
                    } catch (_: Exception) {
                        runCatching { conn.close() }
                    }
                }
            }
        }

        private fun readRequest(rawIn: java.io.InputStream): RecordedRequest? {
            val input = BufferedInputStream(rawIn)
            val headerBytes = ByteArrayOutputStream()
            var state = 0
            while (true) {
                val b = input.read()
                if (b == -1) return null
                headerBytes.write(b)
                state = when {
                    state == 0 && b == '\r'.code -> 1
                    state == 1 && b == '\n'.code -> 2
                    state == 2 && b == '\r'.code -> 3
                    state == 3 && b == '\n'.code -> break
                    b == '\r'.code -> 1
                    else -> 0
                }
            }
            val lines = headerBytes.toString(Charsets.UTF_8.name()).split("\r\n").filter { it.isNotEmpty() }
            if (lines.isEmpty()) return null
            val requestParts = lines.first().split(' ')
            val method = requestParts.getOrNull(0).orEmpty()
            val path = requestParts.getOrNull(1).orEmpty()
            val headers = mutableMapOf<String, String>()
            for (line in lines.drop(1)) {
                val idx = line.indexOf(':')
                if (idx > 0) {
                    headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                }
            }
            val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
            val bodyBuf = ByteArray(contentLength)
            var readTotal = 0
            while (readTotal < contentLength) {
                val n = input.read(bodyBuf, readTotal, contentLength - readTotal)
                if (n <= 0) break
                readTotal += n
            }
            return RecordedRequest(method, path, headers, String(bodyBuf, 0, readTotal, Charsets.UTF_8))
        }

        fun enqueue(resp: QueuedResponse) {
            responses.add(resp)
        }

        fun takeRequest(): RecordedRequest =
            requests.poll(5, TimeUnit.SECONDS) ?: error("Timed out waiting for mock HTTP request")

        fun baseUrl(path: String): String = "http://127.0.0.1:$port$path"

        fun shutdown() {
            running = false
            runCatching { socket.close() }
        }
    }

    private lateinit var server: LocalHttpMockServer
    private lateinit var client: GeminiClient

    @OptIn(ExperimentalSerializationApi::class)
    @Before
    fun setup() {
        server = LocalHttpMockServer()
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
            explicitNulls = false
        }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val api = Retrofit.Builder()
            .baseUrl(server.baseUrl("/"))
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(GeminiApiService::class.java)
        client = GeminiClient(api).apply {
            apiBaseUrlOverride = server.baseUrl("/v1beta")
        }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun okReply(text: String) = QueuedResponse(
        code = 200,
        body = """{"candidates":[{"content":{"parts":[{"text":${Json.encodeToString(kotlinx.serialization.serializer<String>(), text)}}]}}]}""",
    )

    private fun errorReply(code: Int, status: String, message: String) = QueuedResponse(
        code = code,
        body = """{"error":{"code":$code,"status":"$status","message":"$message"}}""",
    )

    private fun modelsReply(vararg entries: Pair<String, List<String>>): QueuedResponse {
        val items = entries.joinToString(",") { (name, methods) ->
            val mJson = methods.joinToString(",") { "\"$it\"" }
            """{"name":"$name","displayName":"$name","supportedGenerationMethods":[$mJson]}"""
        }
        return QueuedResponse(code = 200, body = """{"models":[$items]}""")
    }

    @Test
    fun urlNormalization_preventsDuplicateModelsSegment_andMigratesLegacySettings() {
        assertEquals("gemini-3.5-flash", GeminiConfig.normalizeModelId("  models/models/gemini-3.5-flash  "))
        assertEquals("gemini-3.5-flash-lite", GeminiConfig.normalizeModelId("/models/gemini-3.5-flash-lite:generateContent"))
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent",
            GeminiConfig.generateContentUrl("models/models/gemini-3.5-flash"),
        )
        // Auto-migration from retired legacy model, blank, or malformed strings
        assertEquals(GeminiConfig.DEFAULT_PRIMARY_MODEL, GeminiConfig.migratePrimaryModel("gemini-2.5-flash"))
        assertEquals(GeminiConfig.DEFAULT_PRIMARY_MODEL, GeminiConfig.migratePrimaryModel("models/gemini-2.0-flash"))
        assertEquals(GeminiConfig.DEFAULT_PRIMARY_MODEL, GeminiConfig.migratePrimaryModel(""))
        assertEquals(GeminiConfig.DEFAULT_PRIMARY_MODEL, GeminiConfig.migratePrimaryModel("invalid model id / ???"))
        assertEquals(GeminiConfig.DEFAULT_FALLBACK_MODEL, GeminiConfig.migrateFallbackModel("gemini-1.5-flash"))
        // Preserves valid newer user-selected models
        assertEquals("gemini-3.8-flash", GeminiConfig.migratePrimaryModel("models/gemini-3.8-flash"))
    }

    @Test
    fun request_sendsKeyInHeaderOnly_andStripsWhitespace() = runTest {
        server.enqueue(okReply("الميتوكوندريا Mitochondria تولد طاقة الخلية ATP."))

        val diag = client.diagnoseConnection(
            apiKey = "  AIza_TEST_KEY_123 \n ",
            settings = UserSettings(aiModel = "models/models/gemini-3.5-flash"),
        )
        assertTrue(diag.isSuccess)
        assertEquals(GeminiConnectionUiState.VERIFIED_CONNECTED, diag.uiState)
        assertEquals(200, diag.httpCode)
        assertEquals("gemini-3.5-flash", diag.modelUsed)

        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/v1beta/models/gemini-3.5-flash:generateContent", req.path)
        assertFalse(req.path.contains("models/models/"))
        assertEquals("AIza_TEST_KEY_123", req.header("x-goog-api-key"))
        assertFalse("API key must NEVER appear in URL!", req.path.contains("AIza_TEST_KEY_123"))
        assertTrue(req.body.contains("Mitochondria"))
    }

    @Test
    fun listModels_filtersStrictlyToGenerateContent() = runTest {
        server.enqueue(
            modelsReply(
                "models/gemini-3.5-flash" to listOf("generateContent", "countTokens"),
                "models/gemini-3.5-flash-lite" to listOf("generateContent"),
                "models/text-embedding-004" to listOf("embedContent"),
                "models/imagen-3.0-generate" to listOf("predict"),
            ),
        )
        val res = client.discoverModels("AIzaKey", UserSettings())
        assertTrue(res is AppResult.Success)
        val (_, models) = (res as AppResult.Success).value
        assertEquals(listOf("gemini-3.5-flash", "gemini-3.5-flash-lite"), models.map { it.id })
        val req = server.takeRequest()
        assertEquals("GET", req.method)
        assertTrue(req.path.startsWith("/v1beta/models?"))
        assertEquals("AIzaKey", req.header("x-goog-api-key"))
        assertFalse(req.path.contains("AIzaKey"))
    }

    @Test
    fun fallback_triggersOnceOn404_429_and503_whenFallbackVerifiedInLiveList() = runTest {
        for (code in listOf(404, 429, 503)) {
            server.enqueue(errorReply(code, "ERROR_$code", "Primary failed with $code"))
            server.enqueue(
                modelsReply(
                    "models/gemini-3.5-flash" to listOf("generateContent"),
                    "models/gemini-3.5-flash-lite" to listOf("generateContent"),
                ),
            )
            server.enqueue(okReply("تم الرد بنجاح عبر النموذج الاحتياطي بعد $code"))

            val diag = client.diagnoseConnection(
                apiKey = "AIzaKey",
                settings = UserSettings(aiModel = "gemini-3.5-flash", aiFallbackModel = "gemini-3.5-flash-lite"),
            )
            assertTrue("Expected fallback success for HTTP $code", diag.isSuccess)
            assertTrue(diag.fallbackUsed)
            assertEquals("gemini-3.5-flash-lite", diag.modelUsed)
            assertEquals(200, diag.httpCode)

            val r1 = server.takeRequest()
            val r2 = server.takeRequest()
            val r3 = server.takeRequest()
            assertEquals("/v1beta/models/gemini-3.5-flash:generateContent", r1.path)
            assertTrue(r2.path.startsWith("/v1beta/models?"))
            assertEquals("/v1beta/models/gemini-3.5-flash-lite:generateContent", r3.path)
        }
    }

    @Test
    fun fallback_doesNotRetryWhenFallbackAbsentFromLiveList() = runTest {
        server.enqueue(errorReply(404, "NOT_FOUND", "Primary model not found"))
        server.enqueue(modelsReply("models/gemini-3.5-flash" to listOf("generateContent")))

        val diag = client.diagnoseConnection(
            apiKey = "AIzaKey",
            settings = UserSettings(aiModel = "gemini-3.5-flash", aiFallbackModel = "gemini-3.5-flash-lite"),
        )
        assertFalse(diag.isSuccess)
        assertFalse(diag.fallbackUsed)
        assertEquals(404, diag.httpCode)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun fallback_stopsImmediatelyOn401_403_400() = runTest {
        for (code in listOf(401, 403, 400)) {
            val before = server.requestCount
            server.enqueue(errorReply(code, "FATAL_$code", "Fatal error $code"))

            val diag = client.diagnoseConnection(
                apiKey = "AIzaKey",
                settings = UserSettings(aiModel = "gemini-3.5-flash", aiFallbackModel = "gemini-3.5-flash-lite"),
            )
            assertFalse("HTTP $code must fail immediately", diag.isSuccess)
            assertFalse("HTTP $code must NOT trigger fallback", diag.fallbackUsed)
            assertEquals(GeminiConnectionUiState.FAILED, diag.uiState)
            assertEquals(code, diag.httpCode)
            assertNotNull(diag.rawErrorMessage)
            assertTrue(diag.rawErrorMessage!!.contains("Fatal error $code"))
            assertEquals("Must send ONLY 1 request on HTTP $code", 1, server.requestCount - before)
        }
    }

    @Test
    fun fallback_stopsImmediatelyOnNetworkDisconnect() = runTest {
        server.enqueue(QueuedResponse(code = 0, disconnectImmediately = true))

        val diag = client.diagnoseConnection(
            apiKey = "AIzaKey",
            settings = UserSettings(aiModel = "gemini-3.5-flash"),
        )
        assertFalse(diag.isSuccess)
        assertFalse(diag.fallbackUsed)
        assertEquals(GeminiConnectionUiState.FAILED, diag.uiState)
        assertNull(diag.httpCode)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun parseMcqs_and_parseFlashcards_stripFencesAndExtraProseLeniently() {
        val noisyMcq = """
            إليك السؤال المطلوب:
            ```json
            {
              "questions": [
                {
                  "vignette": "A 55-year-old man presents with chest pain relieved by leaning forward.",
                  "options": ["Pericarditis", "MI", "PE", "GERD", "Pneumonia"],
                  "correct_indices": [0],
                  "correct_explanation": "Classic positional pain of acute Pericarditis.",
                  "distractors_explanation": ["", "", "", "", ""],
                  "key_takeaway": "Diffuse ST elevation + PR depression."
                }
              ]
            }
            ```
            موفقة يا دكتورة!
        """.trimIndent()
        val mcqRes = client.parseMcqs(noisyMcq, subjectId = 1L, documentId = 2L)
        assertTrue(mcqRes is AppResult.Success)
        assertEquals(1, (mcqRes as AppResult.Success).value.size)
        assertEquals("Pericarditis", mcqRes.value.first().options[mcqRes.value.first().correctIndices.first()])

        val noisyCards = """
            ```json
            {
              "flashcards": [
                {"topic": "Cell Biology", "front": "What is the main function of Mitochondria?", "back": "ATP synthesis via oxidative phosphorylation.", "hint": "Powerhouse"}
              ]
            }
            ```
        """.trimIndent()
        val cardRes = client.parseFlashcards(noisyCards, subjectId = 1L, defaultTopic = "Histology")
        assertTrue(cardRes is AppResult.Success)
        val cards = (cardRes as AppResult.Success).value
        assertEquals(1, cards.size)
        assertEquals("Cell Biology", cards.first().topic)
        assertTrue(cards.first().back.contains("ATP synthesis"))
        assertTrue(cards.first().back.contains("Powerhouse"))
    }

    @Test
    fun resolvePrimaryAndFallback_prefers35FlashAndLite_orNewestStableMultimodal() {
        val live = listOf(
            SmartModelSelector.toDiscoveredModel(
                com.dryaqeen.app.core.network.GeminiModelInfo(name = "models/gemini-3.5-flash", supportedGenerationMethods = listOf("generateContent")),
                com.dryaqeen.app.core.ai.GeminiApiVersion.V1_BETA,
            ),
            SmartModelSelector.toDiscoveredModel(
                com.dryaqeen.app.core.network.GeminiModelInfo(name = "models/gemini-3.5-flash-lite", supportedGenerationMethods = listOf("generateContent")),
                com.dryaqeen.app.core.ai.GeminiApiVersion.V1_BETA,
            ),
        )
        val (p1, f1) = SmartModelSelector.resolvePrimaryAndFallback(live)
        assertEquals("gemini-3.5-flash", p1?.id)
        assertEquals("gemini-3.5-flash-lite", f1?.id)

        val altLive = listOf(
            SmartModelSelector.toDiscoveredModel(
                com.dryaqeen.app.core.network.GeminiModelInfo(name = "models/gemini-3.8-flash", supportedGenerationMethods = listOf("generateContent")),
                com.dryaqeen.app.core.ai.GeminiApiVersion.V1_BETA,
            ),
            SmartModelSelector.toDiscoveredModel(
                com.dryaqeen.app.core.network.GeminiModelInfo(name = "models/gemini-3.8-flash-lite", supportedGenerationMethods = listOf("generateContent")),
                com.dryaqeen.app.core.ai.GeminiApiVersion.V1_BETA,
            ),
        )
        val (p2, f2) = SmartModelSelector.resolvePrimaryAndFallback(altLive)
        assertEquals("gemini-3.8-flash", p2?.id)
        assertEquals("gemini-3.8-flash-lite", f2?.id)
    }

    @Test
    fun imageEncoder_and_pdfChunker_workWithinBounds() {
        assertEquals(1280 to 640, ImagePayloadEncoder.computeScaledDimensions(2560, 1280, 1280))
        assertEquals(800 to 600, ImagePayloadEncoder.computeScaledDimensions(800, 600, 1280))
        assertTrue(ImagePayloadEncoder.computeInSampleSize(6000, 4000, 1280) >= 2)
        val b64 = ImagePayloadEncoder.encodeBase64NoWrap("DrYaqeen".toByteArray())
        assertFalse(b64.contains("\n"))

        val longText = (1..200).joinToString("\n") { "Paragraph $it: Mitochondria produce ATP through oxidative phosphorylation." }
        val chunks = PdfTextChunker.chunkText(longText, maxCharsPerChunk = 600, maxChunks = 8)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 600 })
    }
}
