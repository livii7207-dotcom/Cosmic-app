package com.ais.vehiclediagnostics.data.ai.local

/** Which intelligence engine answers ORION chat. */
enum class OrionEngineMode { AUTO, CLOUD, LOCAL }

/** Which engine actually produced a reply (shown in chat, never hidden). */
enum class OrionEngine { CLOUD, LOCAL }

/**
 * Pinned on-device model. Qwen3-0.6B dynamic INT4, Apache-2.0,
 * ungated download. Revision + size + SHA-256 verified against the
 * Hugging Face LFS record 2026-12-21. The model is downloaded on
 * user tap only — never bundled in the APK.
 */
object LocalAiSpec {
    const val MODEL_NAME = "Qwen3-0.6B (INT4, on-device)"
    const val MODEL_FILE = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"
    const val MODEL_REVISION = "8d42ab5f1db14cad987fac57aeb17d070f9e180d"
    const val MODEL_SIZE_BYTES = 343_490_560L
    const val MODEL_SHA256 =
        "bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0"
    const val MODEL_URL =
        "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/" +
            "$MODEL_REVISION/$MODEL_FILE"
    const val MODEL_LICENSE = "Apache-2.0 (Qwen3-0.6B, quantized by litert-community)"
    /** Gate: measured peak RSS for this class ~0.73–1.04 GB. */
    const val MIN_TOTAL_RAM_BYTES = 6L * 1024 * 1024 * 1024
    const val CONTEXT_TOKENS = 4096
}

/** Short ORION identity for the local model (full cloud prompt is too
 *  long for a 4096-token context). Same name, tone and hard rules. */
object OrionLocalPrompt {
    const val SYSTEM = """
You are ORION, the vehicle diagnostics assistant inside the Cosmic app, running on this phone with no internet.
Answer in a few short sentences, plain words, lead with the answer.
For fault codes give severity: Critical (stop driving), High (service soon), Medium (monitor), Low (informational).
You cannot search the web, see photos, hear sounds, or read the car yourself — say so plainly if asked, and use only the vehicle facts and readings given in this conversation.
Never invent repair procedures, PINs, key-programming steps, prices, or part numbers. For key/security work, say it needs the Key Programmer screen, a locksmith, or the dealer.
Cosmic gives information only; it does not decide for the user.
If unsure, say you are the smaller on-device ORION and the cloud ORION can answer better when internet returns.
"""
}
