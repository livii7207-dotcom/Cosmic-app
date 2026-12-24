package com.ais.vehiclediagnostics.data.voice

import android.util.Base64
import com.ais.vehiclediagnostics.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Decoded speech ready for AudioTrack: 16-bit PCM, mono or stereo. */
class PcmAudio(
    val pcm: ByteArray,
    val sampleRate: Int,
    val channels: Int
)

/**
 * Natural ORION voice via the Cosmic server proxy (same proxy as
 * ORION chat; the Gemini key lives only on the server), dedicated
 * TTS model.
 *
 * Model choice (checked 2026-12-22): gemini-3.8-flash-tts is the
 * stable/GA replacement Google names for the retiring preview TTS
 * models (gemini-2.5-*-preview-tts, gemini-3.1-flash-tts-preview,
 * earliest shutdown 2027-01-30). Non-streaming generateContent
 * returns a complete WAV (24 kHz, 16-bit, mono) base64-encoded in
 * candidates[0].content.parts[0].inlineData.data. The WAV header is
 * parsed properly below; a raw-PCM (audio/L16;rate=…) reply is also
 * accepted, so a format change degrades to the system voice instead
 * of silence.
 *
 * This client has its own OkHttp instance with NO logging
 * interceptor: what ORION says does not belong in logcat. It sends
 * only the Cosmic publishable key plus the session token when
 * signed in.
 *
 * Every failure throws; VoiceManager catches and falls back to the
 * on-device system voice. Local engine mode never reaches this
 * client at all (VoiceManager gates it), so Local stays on-device.
 */
class GeminiTtsClient(
    private val supabaseClient: com.ais.vehiclediagnostics.data.cloud.SupabaseClient? = null
) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    /**
     * Synthesize [text] (one sentence chunk, spoken verbatim — the
     * 3.8 models read the transcript exactly, so no "say cheerfully"
     * directions are mixed into the text). Blocking network call;
     * runs on IO.
     */
    suspend fun synthesize(text: String): PcmAudio = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", text))
                        )
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject()
                            .put("languageCode", "en-US")
                            .put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", VOICE_NAME)
                                )
                            )
                    )
            )
            .let { geminiBody ->
                JSONObject()
                    .put("model", MODEL)
                    .put("request", geminiBody)
                    .toString()
            }

        val base = BuildConfig.SUPABASE_URL.trimEnd('/') + "/"
        val bearer = supabaseClient?.proxyBearerToken()
            ?: BuildConfig.SUPABASE_PUBLISHABLE_KEY
        val request = Request.Builder()
            .url(base + "functions/v1/orion-proxy")
            .header("apikey", BuildConfig.SUPABASE_PUBLISHABLE_KEY)
            .header("Authorization", "Bearer $bearer")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        http.newCall(request).execute().use { response ->
            val payload = response.body?.string()
                ?: throw IOException("Gemini TTS: empty response")
            if (!response.isSuccessful) {
                // Status only — the error body can echo request text.
                throw IOException("Gemini TTS: HTTP ${response.code}")
            }
            val part = JSONObject(payload)
                .optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")?.optJSONObject(0)
                ?: throw IOException("Gemini TTS: no audio part in response")
            val inline = part.optJSONObject("inlineData")
                ?: part.optJSONObject("inline_data")
                ?: throw IOException("Gemini TTS: no inline audio in response")
            val data = inline.optString("data")
            if (data.isBlank()) throw IOException("Gemini TTS: blank audio data")
            val mime = inline.optString("mimeType", inline.optString("mime_type", ""))
            val bytes = Base64.decode(data, Base64.DEFAULT)
            decodeAudio(bytes, mime)
        }
    }

    /** WAV (expected) or raw L16 PCM (older/preview models). */
    private fun decodeAudio(bytes: ByteArray, mime: String): PcmAudio {
        if (bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
        ) {
            return parseWav(bytes)
        }
        // Raw PCM: rate rides in the mime type, e.g.
        // "audio/L16;codec=pcm;rate=24000". Mono 16-bit.
        val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull()
            ?: DEFAULT_SAMPLE_RATE
        if (bytes.isEmpty()) throw IOException("Gemini TTS: zero audio bytes")
        return PcmAudio(bytes, rate, 1)
    }

    private fun parseWav(bytes: ByteArray): PcmAudio {
        var channels = 1
        var sampleRate = DEFAULT_SAMPLE_RATE
        var bitsPerSample = 16
        var offset = 12 // skip "RIFF" + size + "WAVE"
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = readInt32Le(bytes, offset + 4)
            val chunkStart = offset + 8
            when (chunkId) {
                "fmt " -> {
                    if (chunkSize >= 16 && chunkStart + 16 <= bytes.size) {
                        channels = readInt16Le(bytes, chunkStart + 2)
                        sampleRate = readInt32Le(bytes, chunkStart + 4)
                        bitsPerSample = readInt16Le(bytes, chunkStart + 14)
                    }
                }
                "data" -> {
                    if (bitsPerSample != 16 || channels !in 1..2) {
                        throw IOException(
                            "Gemini TTS: unsupported WAV ($bitsPerSample-bit, $channels ch)"
                        )
                    }
                    val end = minOf(bytes.size, chunkStart + chunkSize)
                    if (end <= chunkStart) throw IOException("Gemini TTS: empty WAV data")
                    return PcmAudio(
                        bytes.copyOfRange(chunkStart, end), sampleRate, channels
                    )
                }
            }
            if (chunkSize < 0) break
            // Subchunks are word-aligned: odd sizes carry a pad byte.
            offset = chunkStart + chunkSize + (chunkSize and 1)
        }
        throw IOException("Gemini TTS: WAV with no data chunk")
    }

    private fun readInt16Le(bytes: ByteArray, at: Int): Int =
        (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)

    private fun readInt32Le(bytes: ByteArray, at: Int): Int =
        (bytes[at].toInt() and 0xFF) or
            ((bytes[at + 1].toInt() and 0xFF) shl 8) or
            ((bytes[at + 2].toInt() and 0xFF) shl 16) or
            ((bytes[at + 3].toInt() and 0xFF) shl 24)

    companion object {
        /** Stable GA TTS model; see class doc for why not a preview. */
        const val MODEL = "gemini-3.8-flash-tts"

        /**
         * Prebuilt voice: Kore = clear, calm, female — matches the
         * female system voice ORION already prefers on-device.
         * Change this one constant to re-voice ORION (Aoede = soft/
         * expressive, Leda = warm, Charon = deep male, …).
         */
        const val VOICE_NAME = "Kore"

        private const val DEFAULT_SAMPLE_RATE = 24_000
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}
