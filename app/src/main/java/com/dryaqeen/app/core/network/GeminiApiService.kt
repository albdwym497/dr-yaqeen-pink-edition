package com.dryaqeen.app.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url

/**
 * Retrofit contract for Gemini API and optional production Backend Proxy.
 * Uses the `x-goog-api-key` header instead of URL query parameters so keys are
 * never leaked in URLs, proxy access logs, or crash breadcrumbs.
 */
interface GeminiApiService {
    @GET
    suspend fun listModels(
        @Url fullUrl: String,
        @Header("x-goog-api-key") apiKey: String,
    ): Response<GeminiModelsListResponse>

    @POST
    suspend fun generateContent(
        @Url fullUrl: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body body: GeminiRequest,
    ): Response<GeminiResponse>
}
