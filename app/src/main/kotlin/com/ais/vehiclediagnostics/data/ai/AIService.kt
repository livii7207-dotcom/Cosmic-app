package com.ais.vehiclediagnostics.data.ai

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Header

/**
 * ORION cloud goes through the Cosmic server proxy (Supabase Edge
 * Function supabase/functions/orion-proxy), which holds the Gemini
 * key as a server secret. The app sends only the publishable key
 * plus, when signed in, the Cosmic session token. No Gemini key
 * exists in the APK, BuildConfig, URL or logs.
 */
interface GeminiApiService {
    @POST("functions/v1/orion-proxy")
    suspend fun generateContent(
        @Header("apikey") apikey: String,
        @Header("Authorization") authorization: String,
        @Body request: OrionProxyRequest
    ): GeminiResponse
}

data class OrionProxyRequest(
    val model: String,
    val request: GeminiRequest
)

data class GeminiRequest(
    @SerializedName("system_instruction") val systemInstruction: GeminiSystemInstruction? = null,
    val contents: List<GeminiContent>,
    @SerializedName("generationConfig") val generationConfig: GeminiGenerationConfig? = null,
    /** Google Search grounding: ORION can look up current info. */
    val tools: List<GeminiTool>? = listOf(GeminiTool())
)

data class GeminiTool(
    @SerializedName("google_search") val googleSearch: GeminiGoogleSearch = GeminiGoogleSearch()
)

class GeminiGoogleSearch

data class GeminiSystemInstruction(
    val parts: List<GeminiPart>
)

data class GeminiContent(
    val role: String,
    val parts: List<GeminiPart>
)

data class GeminiPart(
    val text: String? = null,
    /** Live-view frame sent to the vision model. */
    @SerializedName("inline_data") val inlineData: GeminiInlineData? = null
)

data class GeminiInlineData(
    @SerializedName("mime_type") val mimeType: String,
    val data: String
)

data class GeminiGenerationConfig(
    @SerializedName("maxOutputTokens") val maxOutputTokens: Int = 2048,
    /** thinkingBudget: 0 = off (instant), -1 = dynamic/unlimited (agent), >0 = fixed budget */
    @SerializedName("thinkingConfig") val thinkingConfig: GeminiThinkingConfig? = null
)

data class GeminiThinkingConfig(
    @SerializedName("thinkingBudget") val thinkingBudget: Int
)

data class GeminiResponse(
    val candidates: List<GeminiCandidate>?
)

data class GeminiCandidate(
    val content: GeminiContent?,
    @SerializedName("finishReason") val finishReason: String?,
    @SerializedName("groundingMetadata") val groundingMetadata: GeminiGroundingMetadata? = null
)

data class GeminiGroundingMetadata(
    @SerializedName("webSearchQueries") val webSearchQueries: List<String>? = null,
    @SerializedName("groundingChunks") val groundingChunks: List<GeminiGroundingChunk>? = null
)

data class GeminiGroundingChunk(
    val web: GeminiGroundingWeb? = null
)

data class GeminiGroundingWeb(
    val uri: String? = null,
    val title: String? = null
)
