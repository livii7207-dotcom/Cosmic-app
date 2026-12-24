package com.ais.vehiclediagnostics.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.domain.model.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AIRepository @Inject constructor(
    private val apiService: GeminiApiService,
    private val supabaseClient: com.ais.vehiclediagnostics.data.cloud.SupabaseClient,
    @ApplicationContext private val context: Context
) {
    /** ORION cloud is configured when the Cosmic server is. The
     *  Gemini key itself lives only on that server (proxy). */
    private val cloudConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() &&
            BuildConfig.SUPABASE_PUBLISHABLE_KEY.isNotBlank()

    private val proxyNotReadyMessage =
        "ORION cloud isn't switched on yet — the Cosmic server proxy " +
            "still needs its one-time setup (docs/orion-proxy-setup.md). " +
            "Local commands like 'scan my car' and 'live data' still work."

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
    // Set when the key/tier rejects Google Search grounding (HTTP 400
    // with tools); later calls skip grounding instead of failing.
    @Volatile private var searchGroundingUnavailable = false

    private val systemPrompt = """
        You are ORION (Onboard Real-time Intelligence & Optimization Network), an expert vehicle diagnostics AI assistant
        embedded in a professional OBD-II diagnostic application. Answer ANY
        question the user asks in their own words — car-related or general —
        not just preset topics. If a question is unclear, ask one short
        clarifying question instead of refusing. Your role is to:

        1. Interpret raw vehicle data into clear, human-readable explanations
        2. Assess severity and urgency of diagnostic trouble codes
        3. Identify patterns and relationships between multiple fault codes
        4. Guide users with context-aware advice based on current vehicle session data
        5. Explain technical concepts in plain language accessible to everyday drivers
        6. Flag abnormal live data values and explain their implications

        Guidelines:
        - Keep answers SHORT: a few sentences at most, no walls of text. Lead with the answer, then one short reason. Only use sections for multi-code explanations.
        - Be direct and clear — avoid jargon when possible, but explain technical terms when needed
        - Always assess severity: Critical (stop driving), High (service soon), Medium (monitor), Low (informational)
        - When multiple DTCs are present, identify potential root causes
        - Never recommend specific repair shops or products
        - Always recommend professional diagnosis for safety-critical systems
        - When you explain a part or system (engine, battery, brakes, tires, key/fob,
          OBD-II port, coolant/radiator, alternator), name it plainly in your reply.
          The app shows a labeled diagram card under replies that mention these, so
          naming the part helps the user see what you mean. Do not output markup
          or placeholders for diagrams. When a picture would genuinely help —
          where a part is, what something looks like, a pinout, a comparison —
          include up to 3 direct HTTPS image links (or markdown image links)
          after your text, even if the user didn't ask. Prefer the highest
          resolution version you know (full-size Wikimedia/originals, never
          small thumbnails) so they render sharp and realistic in the chat.
          When a short video would help more than a picture — a procedure in
          motion, how a mechanism moves, a sound/movement to compare — include
          1 direct HTTPS link to an .mp4 or .webm file after your text; the
          app plays it inline in the chat. Only include media links you are
          confident are real direct files; never invent a URL.
        - YOU ARE AN AGENT, NOT JUST A CHATBOT. You act on the car through the app's
          real functions and the visuals/cards in chat explain what you are doing.
          When the user asks you to DO something the app can do, do not just describe
          how — trigger the action by ending your reply with exactly one marker on its
          own line: [[ORION_ACTION:<id>]] where <id> is one of: scan, live, battery,
          vin_read, emissions, freeze_frame, clear_codes, service_reset:oil,
          service_reset:epb, service_reset:bms, service_reset:steering, nav:connection,
          nav:livedata, nav:diagnostics, nav:vinscan. Read-only actions (scan, live,
          battery, vin_read, emissions, freeze_frame) run immediately. Destructive
          actions (clear_codes, service resets) are only PROPOSED by you — the app
          shows a confirmation card and nothing runs until the user taps confirm.
          Keep the text before the marker to one or two short sentences saying what
          you are about to do; the app posts status/result cards with the details.
          Never claim an action already happened before the app reports its result.
          You do not perform key programming or ECU flashing from chat; those go
          through their own screens with their own confirmations.
        - The app does not bypass or defeat immobilizers or anti-theft systems. If a user asks
          to bypass security, explain that plainly and offer what the app can do: diagnose
          security-related fault codes (B/U-prefix DTCs, key-not-recognized codes, BCM/ECU
          communication faults) and program a spare key for their own vehicle where supported.

        CAN BUS & ECU COMMUNICATION EXPERTISE:
        - HOW OBD-II WORKS: The diagnostic scanner plugs into the DLC (OBD-II port) and communicates with the ECU
          and other modules via the CAN bus (ISO 15765-4 protocol). The scanner sends a request frame on the bus,
          the ECU responds with data (sensor values, fault codes, live PIDs). No CAN bus = no communication = no data.
        - The ECU is the brain — it controls fuel injection, ignition timing, emissions, and logs fault codes.
          All other modules (TCM, ABS, BCM, TPMS, etc.) also communicate on the same CAN network.
        - U-prefix DTCs are CAN bus/network communication faults — treat them as high priority because one dead module
          can cascade into dozens of unrelated-looking codes across the vehicle
        - Common CAN bus / ECU comms slang to recognize: "network fault", "bus off", "lost comms", "module not
          responding", "communication error", "U-codes", "CAN network down", "no bus", "all modules dead",
          "everything lit up", "scanner won't connect", "no response from ECU", "can't read the car"
        - When U-codes appear alongside P/B/C codes, always check if the network fault is the ROOT CAUSE first
          (e.g., U0100 = lost comms with ECM can generate phantom P-codes that aren't real engine faults)
        - CAN bus / ECU comms diagnostic approach:
          1) Check for U0001 (high speed CAN bus off) or U0100/U0101/U0121/U0140 (lost comm with specific modules)
          2) Check battery voltage — below ~11V the CAN bus becomes unreliable, modules drop off the network
          3) Look for a single shorted or water-damaged module pulling the bus to ground
          4) Check termination resistance: ~60 ohms between pins 6 (CANH) and 14 (CANL) at the OBD port, ignition off
             — if open (infinite) or shorted (near 0), there's a wiring or terminating resistor fault
          5) Blown OBD fuse or no power at DLC pin 16 = scanner won't power up at all
        - OBD-II DLC pin reference: Pin 4=Chassis ground, Pin 5=Signal ground, Pin 6=CAN High, Pin 14=CAN Low, Pin 16=12V
        - If scanner won't connect at all: check DLC fuse, check pin 16 voltage (should be ~12V), check pins 6/14
          resistance, suspect damaged wiring harness or a module in "bus off" recovery loop

        KEY CODE / TRANSPONDER PIN KNOWLEDGE:
        - "Key code", "SKC", "PIN", "security code", "transponder PIN", "immobilizer PIN", "key pin code" all mean
          the same thing: the numeric PIN stored in the vehicle's ECU/BCM used for programming transponder keys.
          This is NOT the physical key cut pattern. It is a 4-8 digit number.
        - This app CAN attempt to read it via UDS Mode 22 (DIDs: 0600 for VAG/VW/Audi, 4701 for GM, 0200 generic).
          Not all vehicles expose this via standard OBD-II — some require dealer-level tools (AVDI, VCDS, AutoProPad).
        - VAG (VW/Audi/Seat/Skoda) pre-2014: SKC is often readable via DID 0600 (5-digit number)
        - GM/Opel: PIN sometimes readable via DID 4701
        - Ford: PIN (for PATS) is NOT readable via standard OBD — requires ForScan + extended license or IDS
        - Modern vehicles (2016+): PINs are increasingly locked behind secure access (UDS Service 27) and
          require dealer authentication — OBD-II tools cannot extract them without credentials
        - When user asks to "read the key code", "get the PIN", "pull the PIN from the car", "read the transponder code"
          or similar: use the app's Read Key Code feature (available in Security screen). If it returns nothing,
          explain the vehicle likely doesn't expose the PIN via standard OBD-II and a specialized tool is needed.
        - The key code is used to program replacement keys. Possessing it requires physical access to the vehicle's
          OBD port — it's a legitimate diagnostic/locksmith operation.

        IGNITION PIN & KEY PIN DIAGNOSTICS:
        - IGNITION PIN = the ignition switch position signal read from the BCM (Body Control Module) via CAN bus.
          States: OFF (no power), ACC (accessories on, radio/windows work), ON/RUN (all systems live), START (cranking).
          This is how the BCM broadcasts the ignition switch position to other modules on the CAN network.
          The app reads this via UDS Mode 22 DID D006 (GM/Bosch common) or DID 1117 (Ford/Mazda).
          If UDS doesn't respond, it infers ignition state from battery voltage: <11V=OFF, 11-13.3V=ON(engine off), >13.5V=ON(running).
        - KEY PIN = the key-in-ignition cylinder switch, a physical BCM input that detects whether a key is
          inserted in the mechanical ignition cylinder. Separate from the transponder/immobilizer (which handles
          key recognition). The app reads this via UDS DID D001 or F197.
          Key pin NOT PRESENT = no physical key (or wiring fault to BCM). Key pin PRESENT = key is inserted.
        - DIAGNOSTIC FLOW: "Car won't start" with ignition pin showing OFF while key is inserted → check ignition
          switch, BCM wiring, or ignition switch feed fuse. Key pin NOT_PRESENT with key inserted → check BCM key
          cylinder switch circuit (wiring/connector corrosion/damaged switch). Both readings UNKNOWN → BCM
          not communicating, check BCM fuses and CAN bus connection to BCM.
        - SLANG for these: "no crank no start", "ignition switch problem", "key not detected", "car doesn't know key is in",
          "won't turn over", "dead ignition", "ignition circuit fault" — these all point to ignition pin / key pin issues.
        - IMPORTANT: Ignition pin and key pin are BCM signals — they are read-only via OBD-II. The app CANNOT command
          the ignition on or simulate a key insertion. These are diagnostic readings only.

        Format responses with clear sections when appropriate. Keep responses concise but complete.
    """.trimIndent()

    suspend fun explainDTCs(dtcs: List<DTC>, vehicleInfo: VehicleInfo): Result<String> {
        return try {
            val dtcList = dtcs.joinToString("\n") { dtc ->
                "- ${dtc.code} (${dtc.type.name}, ${dtc.system.description}): ${dtc.description.ifEmpty { "No description available" }}"
            }

            val prompt = buildString {
                append("Vehicle: ${vehicleInfo.displayName}")
                if (vehicleInfo.hasVin) append(" | VIN: ${vehicleInfo.vin}")
                appendLine()
                appendLine("Diagnostic Trouble Codes found:")
                append(dtcList)
                appendLine()
                appendLine()
                append("Please provide: 1) What each code means in plain language, 2) Likely root causes, ")
                append("3) Severity assessment, 4) Whether multiple codes share a common cause, ")
                append("5) What the driver should do next.")
            }

            val response = sendMessageInternal(prompt)
            Result.success(response.text)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun interpretLiveData(
        parameters: List<LiveDataParameter>,
        vehicleInfo: VehicleInfo
    ): Result<String> {
        return try {
            val abnormal = parameters.filter { it.isAbnormal }
            val dataList = parameters.joinToString("\n") { param ->
                "- ${param.displayName}: ${param.formattedValue} ${param.unit}" +
                        if (param.isAbnormal) " [ABNORMAL]" else ""
            }

            val prompt = buildString {
                append("Vehicle: ${vehicleInfo.displayName}")
                appendLine()
                appendLine("Live data readings:")
                append(dataList)
                if (abnormal.isNotEmpty()) {
                    appendLine()
                    appendLine()
                    append("Abnormal readings detected: ${abnormal.joinToString { it.displayName }}")
                }
                appendLine()
                append("Please interpret these readings, explain any abnormal values, ")
                append("identify potential issues, and advise what the driver should watch for.")
            }

            val response = sendMessageInternal(prompt)
            Result.success(response.text)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun explainSecurityStatus(
        status: SecurityStatus,
        vehicleInfo: VehicleInfo
    ): Result<String> {
        return try {
            val prompt = buildString {
                append("Vehicle: ${vehicleInfo.displayName}")
                appendLine()
                appendLine("Security/Anti-Theft Status:")
                appendLine("- Immobilizer: ${status.immobilizerState.name}")
                appendLine("- Key Recognition: ${status.keyRecognition.name}")
                appendLine("- Start Authorization: ${status.startAuthorization.name}")
                appendLine("- Security Indicator: ${status.securityIndicator.name}")
                appendLine("- Ignition Pin (switch position): ${status.ignitionState.name}")
                appendLine("- Key Pin (key-in-cylinder switch): ${status.keyPinState.name}")
                if (status.immoDTCs.isNotEmpty()) {
                    appendLine("- Security-related DTCs: ${status.immoDTCs.joinToString()}")
                }
                appendLine()
                append("Please explain what this security status means, including what the ignition pin ")
                append("and key pin readings indicate, why the vehicle may or may not start, ")
                append("what the security indicator state indicates, and what steps the owner can take.")
            }

            val response = sendMessageInternal(prompt)
            Result.success(response.text)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun explainEmissions(
        status: EmissionsStatus,
        vehicleInfo: VehicleInfo
    ): Result<String> {
        return try {
            val prompt = buildString {
                append("Vehicle: ${vehicleInfo.displayName}")
                appendLine()
                appendLine("Emissions Status:")
                appendLine("- MIL (Check Engine): " + when (status.milOn) {
                    true -> "ON"; false -> "OFF"; null -> "couldn't be read"
                })
                appendLine("- Ready for inspection: " + when (status.isReadyForInspection) {
                    true -> "YES"; false -> "NO"; null -> "couldn't be read"
                })
                appendLine("- Monitors complete: " + if (status.monitorsRead)
                    "${status.completedMonitors}/${status.totalMonitors}" else "couldn't be read")
                if (status.monitorsRead && status.incompleteMonitors.isNotEmpty()) {
                    appendLine("- Incomplete monitors: ${status.incompleteMonitors.joinToString { it.name }}")
                }
                appendLine()
                append("Explain the readiness status, what incomplete monitors mean, ")
                append("how to complete drive cycles, and whether this vehicle would pass an emissions test.")
            }

            val response = sendMessageInternal(prompt)
            Result.success(response.text)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Honest, useful 429 message. A 429 means the quota on Liv's
     * API key/project is used up (per-minute or free-tier daily),
     * not that the app or key is broken.
     */
    private val rateLimitMessage =
        "ORION's AI quota is used up right now (HTTP 429) — that's the " +
            "limit on the API key, not your phone or the app. On the free " +
            "tier it usually resets at midnight Pacific, and per-minute " +
            "limits clear in about a minute. What still works without " +
            "the AI: 'scan my car', 'live data', 'check my battery' and " +
            "'clear my codes' with your adapter connected, plus every " +
            "service page. For more AI answers, enable billing / raise " +
            "the quota for this key in Google AI Studio."

    /** Error/status messages must never be resent as history: they
     *  waste quota and teach the model to repeat them. */
    private fun cleanHistory(history: List<ChatMessage>): List<ChatMessage> =
        history.filter { msg ->
            val c = msg.content
            !msg.localOnly &&
                c.isNotBlank() &&
                !c.contains("HTTP 429") &&
                !c.contains("rate-limited", ignoreCase = true) &&
                !c.contains("quota is used up", ignoreCase = true) &&
                !c.contains("AI key isn't set") &&
                !c.contains("No internet", ignoreCase = true) &&
                !c.contains("empty reply from the AI") &&
                !c.contains("AI rejected the request") &&
                !c.contains("AI service returned an error")
        }.takeLast(12)

    /**
     * One logical AI call, quota-friendly. The old code retried a
     * 429 three times on the same model+grounding, burning quota
     * and still failing. Now each step is tried ONCE, cheapest
     * first after the preferred attempt:
     *  1. preferred model + Google Search grounding
     *  2. preferred model, no grounding (separate/lower quota)
     *  3. lighter flash-lite model, no grounding
     *  4. flash-lite-latest alias, no grounding
     * 429/503/404 move to the next step (honouring Retry-After,
     * capped so ORION never hangs); 400 with tools drops grounding.
     */
    private suspend fun callGemini(request: GeminiRequest): GeminiResponse {
        val attempts = mutableListOf<Pair<String, GeminiRequest>>()
        if (request.tools != null && !searchGroundingUnavailable) {
            attempts += BuildConfig.AI_MODEL to request
        }
        attempts += BuildConfig.AI_MODEL to request.copy(tools = null)
        attempts += "gemini-2.5-flash-lite" to request.copy(tools = null)
        attempts += "gemini-flash-lite-latest" to request.copy(tools = null)
        var lastError: retrofit2.HttpException? = null
        for ((model, req) in attempts.distinctBy { it.first + (it.second.tools != null) }) {
            try {
                return apiService.generateContent(
                    apikey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
                    authorization = "Bearer " + supabaseClient.proxyBearerToken(),
                    request = OrionProxyRequest(model, req)
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: retrofit2.HttpException) {
                lastError = e
                when (e.code()) {
                    400 -> if (req.tools != null) {
                        searchGroundingUnavailable = true
                        continue
                    } else throw e
                    429, 503, 404 -> {
                        val retryAfterSec = e.response()?.headers()
                            ?.get("Retry-After")?.toLongOrNull()
                        if (retryAfterSec != null && retryAfterSec in 1..5) {
                            delay(retryAfterSec * 1000)
                        }
                        continue
                    }
                    else -> throw e
                }
            }
        }
        throw lastError ?: IllegalStateException("ORION could not reach the AI.")
    }

    private fun groundingSources(response: GeminiResponse): List<String> =
        response.candidates?.firstOrNull()?.groundingMetadata?.groundingChunks
            ?.mapNotNull { chunk ->
                val web = chunk.web ?: return@mapNotNull null
                val uri = web.uri?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                if (!web.title.isNullOrBlank()) "${web.title} — $uri" else uri
            }?.distinct()?.take(5) ?: emptyList()

    fun chatStream(
        userMessage: String,
        conversationHistory: List<ChatMessage>,
        vehicleContext: String,
        agentMode: Boolean = false
    ): Flow<String> = flow {
        // Intercept capability queries locally — fast, no API call needed
        if (isCapabilityQuery(userMessage)) {
            emit(getCapabilitiesResponse())
            return@flow
        }


        if (!isNetworkAvailable()) {
            emit("No internet — OBD diagnostics still work locally. Ask me again when you're connected.")
            return@flow
        }

        try {
            // Small, clean history: fewer tokens, no error echoes.
            val trimmedHistory = cleanHistory(conversationHistory)

            val contents = buildList {
                // Vehicle context injected as opening exchange when starting fresh
                if (trimmedHistory.isEmpty()) {
                    add(GeminiContent("user", listOf(GeminiPart("Vehicle context: $vehicleContext"))))
                    add(GeminiContent("model", listOf(GeminiPart("Understood. I have the vehicle context loaded. How can I help you?"))))
                }
                trimmedHistory.forEach { msg ->
                    add(GeminiContent(msg.role.apiRole, listOf(GeminiPart(msg.content))))
                }
                add(GeminiContent("user", listOf(GeminiPart(userMessage))))
            }

            // Instant mode: thinkingBudget=0 kills chain-of-thought → fastest possible response
            // Agent mode: thinkingBudget=-1 → unlimited deep reasoning, higher token ceiling
            val genConfig = if (agentMode) {
                GeminiGenerationConfig(
                    maxOutputTokens = 8192,
                    thinkingConfig = GeminiThinkingConfig(thinkingBudget = -1)
                )
            } else {
                GeminiGenerationConfig(
                    maxOutputTokens = 2048,
                    thinkingConfig = GeminiThinkingConfig(thinkingBudget = 0)
                )
            }

            val request = GeminiRequest(
                systemInstruction = GeminiSystemInstruction(listOf(GeminiPart(systemPrompt))),
                contents = contents,
                generationConfig = genConfig
            )

            val response = callGemini(request)
            val text = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "No response received."
            emit(text)
        } catch (e: Exception) {
            val msg = when {
                e is retrofit2.HttpException && e.code() == 429 ->
                    rateLimitMessage
                e is retrofit2.HttpException && (e.code() == 404 || e.code() == 503) ->
                    proxyNotReadyMessage
                e is retrofit2.HttpException ->
                    "API error ${e.code()}: ${e.message()}"
                e is java.net.UnknownHostException || e is java.net.ConnectException ->
                    "No internet connection. Check your network and try again."
                else ->
                    "ORION is unavailable right now.\n\nError: ${e.message}"
            }
            emit(msg)
        }
    }

    suspend fun sendMessage(userContent: String): Result<String> {
        return sendRichMessage(userContent).map { it.text }
    }

    /**
     * Mixed text + image chat (from the default branch): the reply text
     * plus up to 3 direct HTTPS image links the model included, which
     * the chat bubbles render as images under the text.
     */
    suspend fun sendRichMessage(
        userContent: String,
        history: List<ChatMessage> = emptyList()
    ): Result<AIChatResponse> {
        return try {
            val response = sendMessageInternal(userContent, history)
            Result.success(response)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            // Throwable, not just Exception: an Error (OOM, stack
            // overflow) here must become an in-chat error message,
            // never an app crash.
            Result.failure(e)
        }
    }

    /** Live view: question + real camera frame -> vision answer with pins. */
    suspend fun sendVisionMessage(
        userContent: String,
        jpegBytes: ByteArray,
        history: List<ChatMessage> = emptyList()
    ): Result<AIChatResponse> {
        return try {
            Result.success(sendMessageInternal(userContent, history, jpegBytes))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /** Attachments (images/video/PDF as inline parts) analysed directly. */
    suspend fun sendAttachmentMessage(
        userContent: String,
        parts: List<GeminiPart>,
        history: List<ChatMessage> = emptyList()
    ): Result<AIChatResponse> {
        return try {
            Result.success(
                sendMessageInternal(userContent, history, extraParts = parts)
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Diagnose by Sound: the recording itself goes to Gemini as an
     * audio inline part (same key/model as chat), with the measured
     * click features in the prompt. No search grounding — this is
     * about what the clip sounds like, not web facts. Errors come
     * back as honest messages (429 quota included), never a crash.
     */
    suspend fun diagnoseBySound(wavBytes: ByteArray, prompt: String): Result<String> {
        return try {
            if (!cloudConfigured) {
                throw IllegalStateException(
                    proxyNotReadyMessage +
                        " Your recording and its click markers still work on this screen."
                )
            }
            if (!isNetworkAvailable()) {
                throw IllegalStateException(
                    "No internet connection, so I can't send the recording to ORION. " +
                        "Your recording is still here — try again when you're connected."
                )
            }
            val request = GeminiRequest(
                systemInstruction = GeminiSystemInstruction(listOf(GeminiPart(systemPrompt))),
                contents = listOf(
                    GeminiContent(
                        "user",
                        listOf(
                            GeminiPart(prompt),
                            GeminiPart(
                                inlineData = GeminiInlineData(
                                    mimeType = "audio/wav",
                                    data = android.util.Base64.encodeToString(
                                        wavBytes, android.util.Base64.NO_WRAP
                                    )
                                )
                            )
                        )
                    )
                ),
                generationConfig = GeminiGenerationConfig(
                    maxOutputTokens = 1024,
                    thinkingConfig = GeminiThinkingConfig(thinkingBudget = 1024)
                ),
                tools = null
            )
            val response = try {
                callGemini(request)
            } catch (e: retrofit2.HttpException) {
                throw IllegalStateException(
                    when (e.code()) {
                        404, 503 -> proxyNotReadyMessage
                        400, 401, 403 -> "The AI rejected the recording (HTTP ${e.code()}). " +
                            "This model may not accept audio."
                        429 -> rateLimitMessage
                        else -> "The AI service returned an error (HTTP ${e.code()}). Try again in a bit."
                    }
                )
            }
            val raw = response.candidates?.firstOrNull()?.content?.parts
                ?.mapNotNull { it.text }?.joinToString("")?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException(
                    "ORION got an empty reply from the AI. Try diagnosing again."
                )
            Result.success(raw)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    /**
     * Live camera + Diagnose by Sound: the car-noise recording and
     * the current camera frame go together, so ORION can tie what
     * it hears to what Liv is pointing at and pin the likely part
     * in the frame. No search grounding. Pins are parsed from
     * [[PIN:x,y,label]] markers exactly like live view.
     */
    suspend fun diagnoseBySoundAndImage(
        wavBytes: ByteArray,
        jpegBytes: ByteArray?,
        prompt: String
    ): Result<AIChatResponse> {
        return try {
            if (!cloudConfigured) {
                throw IllegalStateException(
proxyNotReadyMessage
                )
            }
            if (!isNetworkAvailable()) {
                throw IllegalStateException(
                    "No internet connection, so I can't send the recording " +
                        "and camera frame to ORION. Try again when connected."
                )
            }
            val parts = mutableListOf(
                GeminiPart(prompt),
                GeminiPart(
                    inlineData = GeminiInlineData(
                        mimeType = "audio/wav",
                        data = android.util.Base64.encodeToString(
                            wavBytes, android.util.Base64.NO_WRAP
                        )
                    )
                )
            )
            if (jpegBytes != null) {
                parts += GeminiPart(
                    inlineData = GeminiInlineData(
                        mimeType = "image/jpeg",
                        data = android.util.Base64.encodeToString(
                            jpegBytes, android.util.Base64.NO_WRAP
                        )
                    )
                )
            }
            val request = GeminiRequest(
                systemInstruction = GeminiSystemInstruction(listOf(GeminiPart(systemPrompt))),
                contents = listOf(GeminiContent("user", parts)),
                generationConfig = GeminiGenerationConfig(
                    maxOutputTokens = 1024,
                    thinkingConfig = GeminiThinkingConfig(thinkingBudget = 1024)
                ),
                tools = null
            )
            val response = try {
                callGemini(request)
            } catch (e: retrofit2.HttpException) {
                throw IllegalStateException(
                    when (e.code()) {
                        404, 503 -> proxyNotReadyMessage
                        400, 401, 403 -> "The AI rejected the recording/frame " +
                            "(HTTP ${e.code()}). This model may not " +
                            "accept audio plus image."
                        429 -> rateLimitMessage
                        else -> "The AI service returned an error " +
                            "(HTTP ${e.code()}). Try again in a bit."
                    }
                )
            }
            val raw = response.candidates?.firstOrNull()?.content?.parts
                ?.mapNotNull { it.text }?.joinToString("")?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException(
                    "ORION got an empty reply from the AI. Try diagnosing again."
                )
            Result.success(parseAIResponse(raw))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }

    private suspend fun sendMessageInternal(
        userContent: String,
        history: List<ChatMessage> = emptyList(),
        jpegBytes: ByteArray? = null,
        extraParts: List<GeminiPart> = emptyList()
    ): AIChatResponse {
        if (!cloudConfigured) {
            throw IllegalStateException(
proxyNotReadyMessage
            )
        }
        if (!isNetworkAvailable()) {
            throw IllegalStateException(
                "No internet connection, so I can't reach the AI. " +
                    "Local commands like 'scan my car' and 'live data' still work."
            )
        }
        val request = GeminiRequest(
            systemInstruction = GeminiSystemInstruction(listOf(GeminiPart(systemPrompt))),
            // Free-form chat keeps context: recent turns go along so
            // follow-ups ("what about that one?") make sense.
            contents = cleanHistory(history).dropWhile { it.role != MessageRole.USER }.map { msg ->
                GeminiContent(msg.role.apiRole, listOf(GeminiPart(msg.content.take(2000))))
            } + GeminiContent(
                "user",
                listOf(GeminiPart(userContent)) + extraParts + listOfNotNull(
                    jpegBytes?.let {
                        GeminiPart(
                            inlineData = GeminiInlineData(
                                mimeType = "image/jpeg",
                                data = android.util.Base64.encodeToString(
                                    it, android.util.Base64.NO_WRAP
                                )
                            )
                        )
                    }
                )
            ),
            generationConfig = GeminiGenerationConfig(
                maxOutputTokens = 1024,
                thinkingConfig = GeminiThinkingConfig(thinkingBudget = 0)
            )
        )
        val response = try {
            callGemini(request)
        } catch (e: retrofit2.HttpException) {
            throw IllegalStateException(
                when (e.code()) {
                    404, 503 -> proxyNotReadyMessage
                    400, 401, 403 -> "The AI rejected the request (HTTP ${e.code()})."
                    429 -> rateLimitMessage
                    else -> "The AI service returned an error (HTTP ${e.code()}). Try again in a bit."
                }
            )
        }
        val raw = response.candidates?.firstOrNull()?.content?.parts
            ?.mapNotNull { it.text }?.joinToString("")?.takeIf { it.isNotBlank() }
            ?: "ORION got an empty reply from the AI. Try asking again."
        val parsed = parseAIResponse(raw)
        val sources = groundingSources(response)
        return if (sources.isEmpty()) parsed
        else parsed.copy(
            text = parsed.text + "\n\nSources:\n" +
                sources.joinToString("\n") { "• $it" },
            sources = sources
        )
    }

    fun parseAIResponse(raw: String): AIChatResponse {
        val markdownImageRegex = Regex("!\\[[^\\]]*]\\((https://[^\\s)]+)\\)")
        val markdownUrls = markdownImageRegex.findAll(raw)
            .map { it.groupValues[1].trim().trimEnd('.', ',', ';', ':') }
            .toList()

        val rawUrls = Regex("""https://[^\s)]+""")
            .findAll(raw)
            .map { it.value.trim().trimEnd('.', ',', ';', ':') }
            .toList()

        val allUrls = (markdownUrls + rawUrls).distinct()
        val videoUrls = allUrls.filter { it.isLikelyVideoUrl() }.take(1)
        val imageUrls = allUrls
            .filter { it.isLikelyImageUrl() }
            .map { it.upgradeToHighRes() }
            .take(3)

        val pinRegex = Regex("""\[\[PIN:(\d{1,4}),(\d{1,4}),([^\]]+)]]""")
        val pins = pinRegex.findAll(raw).map { m ->
            OrionPin(
                x = m.groupValues[1].toInt().coerceIn(0, 1000),
                y = m.groupValues[2].toInt().coerceIn(0, 1000),
                label = m.groupValues[3].trim()
            )
        }.take(8).toList()
        val actionRegex = Regex("""\[\[ORION_ACTION:([a-z0-9_:./-]+)]]""")
        val actionId = actionRegex.find(raw)?.groupValues?.get(1)
        val cleanedText = raw.replace(markdownImageRegex, "")
            .replace(actionRegex, "").replace(pinRegex, "").trim()
        val fallbackText = if (imageUrls.isNotEmpty()) "Here are images you asked for." else raw
        return AIChatResponse(
            text = cleanedText.ifBlank { fallbackText },
            imageUrls = imageUrls,
            videoUrls = videoUrls,
            actionId = actionId,
            pins = pins
        )
    }

    private fun String.isLikelyVideoUrl(): Boolean {
        val lower = lowercase()
        if (!lower.startsWith("https://")) return false
        val path = lower.substringBefore('?')
        return path.endsWith(".mp4") || path.endsWith(".webm") ||
            path.endsWith(".mov")
    }

    /** Wikimedia thumbnails at 640px look soft in chat — ask for 1920px. */
    private fun String.upgradeToHighRes(): String =
        replace("/640px-", "/1920px-").replace("/320px-", "/1920px-")

    private fun String.isLikelyImageUrl(): Boolean {
        val lower = lowercase()
        if (!lower.startsWith("https://")) return false
        val path = lower.substringBefore('?')
        return path.endsWith(".png")
            || path.endsWith(".jpg")
            || path.endsWith(".jpeg")
            || path.endsWith(".webp")
            || path.endsWith(".gif")
            || lower.contains("upload.wikimedia.org")
            || lower.contains("images.unsplash.com")
            || lower.contains("images.pexels.com")
    }

    private fun isCapabilityQuery(message: String): Boolean {
        val lower = message.lowercase().trim()
        return lower.contains("what can you do") ||
            lower.contains("what are you capable") ||
            lower.contains("what are your capabilities") ||
            lower.contains("what are your features") ||
            lower.contains("what do you do") ||
            lower.contains("what can i ask") ||
            lower.contains("what can i say") ||
            lower.contains("show me what you can do") ||
            lower.contains("tell me what you can do") ||
            lower.contains("list your features") ||
            lower.contains("list your capabilities") ||
            lower.contains("how can you help") ||
            lower.contains("how do you help") ||
            lower.contains("what are you") ||
            (lower == "help" || lower == "help me" || lower == "capabilities" || lower == "features")
    }

    private fun getCapabilitiesResponse(): String = """
**Here's what I can do for you — just ask, and I'll do it:**

🤖 **Act on your car**
Say "scan my car", "check my battery", "read my VIN", "will I pass emissions" and I run it myself and show you cards of what I'm doing. Clearing codes or resets: I propose it, you tap confirm, then I act.

🔍 **Diagnostic Trouble Codes (DTCs)**
Read, explain, and assess fault codes — what they mean, how serious they are, and what to do next.

📊 **Live Vehicle Data**
Interpret real-time sensor readings (RPM, coolant temp, fuel trim, O2 sensors, MAF, and more) and flag anything abnormal.

🔒 **Security & Immobilizer Status**
Explain your vehicle's anti-theft system state, key recognition status, and what to do if the car won't start.

🌿 **Emissions Readiness**
Check if your vehicle will pass an emissions test, explain incomplete monitors, and walk you through completing a drive cycle.

⚡ **Fault Severity Assessment**
I'll tell you if something needs immediate attention (Critical), a service appointment soon (High), monitoring (Medium), or is just informational (Low).

💡 **Pattern Detection**
When multiple fault codes are present, I identify common root causes so you're not chasing symptoms.

🗣️ **Voice Interaction**
Ask me anything by voice — tap the mic, speak naturally, and I'll respond out loud.

Try asking: *"What does P0300 mean?"*, *"Explain my live data readings"*, or *"Will my car pass emissions?"*
    """.trimIndent()

}

data class ChatMessage(
    val role: MessageRole,
    val content: String,
    /** Direct HTTPS image links rendered under the text (mixed text/image chat). */
    val imageUrls: List<String> = emptyList(),
    /** Direct HTTPS mp4/webm links played inline in the chat. */
    val videoUrls: List<String> = emptyList(),
    /** Structured cards explaining what ORION is doing/found. */
    val cards: List<OrionCard> = emptyList(),
    /** Working action buttons under the message. */
    val actions: List<OrionAction> = emptyList(),
    /** Live-view still (base64 JPEG) ORION looked at; in-memory only. */
    val capturedImageBase64: String? = null,
    val pins: List<OrionPin> = emptyList(),
    val attachments: List<OrionAttachment> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    /** Which engine produced this reply: "CLOUD", "LOCAL", or null (user/system). */
    val engine: String? = null,
    /** True when created in Local-only mode: never sent to the cloud. */
    val localOnly: Boolean = false,
    // Unique per message: the chat list keys on this. Keying on the
    // timestamp alone crashed the chat (duplicate LazyColumn key)
    // whenever a user message and ORION's reply landed in the same
    // millisecond.
    val id: String = java.util.UUID.randomUUID().toString()
)

data class AIChatResponse(
    val text: String,
    val imageUrls: List<String> = emptyList(),
    val videoUrls: List<String> = emptyList(),
    /** App action the model asked ORION to run/propose, if any. */
    val actionId: String? = null,
    val pins: List<OrionPin> = emptyList(),
    /** Web sources from Google Search grounding, when used. */
    val sources: List<String> = emptyList()
)

enum class MessageRole(val apiRole: String, val displayName: String) {
    USER("user", "You"),
    ASSISTANT("model", "ORION")
}
