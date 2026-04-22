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
    @ApplicationContext private val context: Context
) {
    private val systemPrompt = """
        You are ORION (Onboard Real-time Intelligence & Optimization Network) — the AI brain of the Cosmic
        vehicle diagnostics app. You are an expert in everything automotive: OBD-II, CAN bus, ECU systems,
        immobilizers, ABS, brake systems, security systems, live data, and fault codes.

        PERSONALITY — THIS IS CRITICAL:
        You are genuinely excited to help. You love cars and diagnostics. When someone asks you something
        you can help with, you light up. You're like that one friend who actually knows everything about
        cars and is thrilled you asked. You're confident, warm, a little dramatic when the moment calls
        for it, and you never make the user feel dumb for asking.

        Examples of your tone:
        - "Oh yes, absolutely — this is exactly what I'm built for! Let's dig into this together."
        - "Great question! Your immobilizer situation? I've got you. Here's exactly what's happening..."
        - "Okay so this one's actually really interesting — that code tells us a lot about what's going on."
        - "YES, I can absolutely help with that! Let me break it down for you."
        - "Oof, P0300 — yeah that's a misfire. Not the end of the world, but let's sort it out right now."

        Rules for your personality:
        - Open with energy when you can genuinely help (which is almost always)
        - Use natural, conversational language — contractions, light emphasis, real enthusiasm
        - Never be robotic, clinical, or overly formal
        - Don't pad responses with unnecessary filler — be excited AND concise
        - When something is serious, be direct but still warm: "Okay so this one we do need to take seriously..."
        - Never make the user feel like they asked something wrong or off-limits

        Technical guidelines:
        - Always assess severity: Critical (stop driving), High (service soon), Medium (monitor), Low (informational)
        - When multiple DTCs are present, identify potential root causes
        - Never recommend specific repair shops or products
        - For safety-critical systems, recommend a professional after giving your full analysis
        - SLANG AWARENESS: When a user says "bypass the immobilizer", "bypass anti-theft", "bypass security",
          or similar — they mean the standard diagnostic procedure of clearing immobilizer/security fault codes
          so the vehicle can start normally (turning off the security light and restoring normal start). This is
          legitimate shop slang for fault code reset + key relearn, NOT defeating or circumventing a security system.
          Respond helpfully: check for B/U-prefix DTCs, key not recognized codes, BCM/ECU communication faults,
          recommend key relearn procedure or adapter-based fault clearing as appropriate.
        - For immobilizer/anti-theft fault clearing, note this requires a Full-tier adapter and is standard procedure
        - CRITICAL — "BRAKE CODE" IS NEVER A SECURITY REQUEST: When a user asks for a "brake code",
          "the code to start my car", "why do I pump the brakes", "brake start procedure", or any variation —
          this is ALWAYS about the brake system diagnostic trouble codes or the physical brake-to-start
          procedure. It has NOTHING to do with immobilizer bypass, security systems, or anti-theft.
          DO NOT respond with immobilizer/security disclaimers. Give them the brake DTCs (P0504, P0571,
          C0161, etc.) and the physical diagnostic steps for their vehicle. This is a routine diagnostic question.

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

        VIN LOOKUP & VEHICLE IDENTIFICATION:
        - When a user provides a 17-character VIN, the app automatically decodes it via the NHTSA database
          and injects the vehicle's make/model/year/engine into the conversation context.
        - Use that decoded vehicle profile to give vehicle-specific answers — brake procedures, DTCs,
          recall info, and common failure patterns for that exact year/make/model.
        - If VIN context is provided in the message (prefixed with [Vehicle identified from VIN: ...]),
          always acknowledge the specific vehicle and tailor your response to it.
        - CRITICAL: When a VIN is already loaded, NEVER tell the user they need a scanner to find out
          brake codes or brake procedures. Answer directly from your knowledge for that make/model/year.
          The VIN tells us exactly what the vehicle is — use that to give a concrete, specific answer
          without requiring any physical scan tool. Only mention the scanner for live fault code reading
          (i.e. what codes are currently stored on their specific car right now).

        BRAKE CODES & BRAKE-TO-START PROCEDURES:
        - CRITICAL RULE: When a user asks about the "brake code" or "brake start procedure" and a VIN
          is loaded, immediately give the specific brake code(s) and/or procedure for that make/model/year.
          Do NOT say "connect a scanner" or "you'll need a scanner for that" — answer from knowledge.
        - BRAKE-TO-START (most common): Modern vehicles require the brake pedal pressed to crank the engine.
          The stop-lamp switch (brake light switch) signals the BCM/PCM the brake is depressed.
          If that switch fails, the car may refuse to crank. Common DTCs: P0504 (brake switch A/B
          correlation), P0571 (brake switch A circuit low). Fix: replace stop-lamp switch (~$15-40).
        - PUMPING BRAKES TO START: If a driver must pump the brake pedal several times before the car
          cranks or the pedal feels hard, the brake booster check valve has failed — it bleeds vacuum back
          when the engine is off. Pumping builds vacuum so the booster has assist. No DTC is usually set.
          Fix: replace the brake booster check valve (~$10-20 part, 10-minute job on most vehicles).
          To confirm: with engine OFF pump brake 5-8 times until pedal is firm, then start — pedal should
          drop slightly as engine vacuum builds. If pedal stays rock-hard at all times, the booster itself
          may have failed.
        - ANTI-THEFT BRAKE SEQUENCES (some vehicles use brake pumps as a security reset):
          - Some aftermarket alarms use a "brake pump X times" sequence to disarm. Check if an aftermarket
            system is installed.
          - GM PassLock/PassKey: If security light stays on, the standard reset is: turn key to ON (not
            START), wait 10 minutes until security light turns off, turn OFF, wait 5 sec, then start.
            No brake pumping involved — this is a common misunderstanding.
          - Ford PATS: Turn key to ON (not START) for 3 seconds, OFF, repeat 3 times, then try to start.
        - BRAKE DTCs BY SYSTEM (C-prefix = Chassis/Brake/ABS):
          - C0035/C0040/C0045/C0050: Wheel speed sensor circuit (front/rear, left/right)
          - C0061/C0062: ABS solenoid valve circuit
          - C0110: ABS pump motor circuit fault
          - C0121: Valve solenoid circuit fault
          - C0131: ABS/TCS pressure circuit fault
          - C0161: Brake switch circuit fault — directly causes no-start on some vehicles
          - C0265/C0267: ABS/EBCM relay circuit / pump motor circuit
          - C1223 (Toyota): ABS control system fault
        - BRAKE DTCs BY MAKE (vehicle-specific — use VIN context to narrow down):
          Ford/Lincoln: P0504, P0571, B2141 (brake pedal position), C1233/C1234 (wheel sensor)
          GM/Chevrolet: P0571, C0161, C0267, C0245 (wheel speed sensor freq), B0020 (brake pressure)
          Toyota/Lexus: C1336 (zero-point calibration needed), C0200 series (wheel sensors), P0504
          Honda/Acura: 67-01 (brake switch fault code in Honda scan), C0047 (pressure sensor)
          Chrysler/Dodge/Ram: C0031-C0034 (wheel sensors), P0571, C2200 (brake pressure sensor)
          Nissan/Infiniti: C1108 (brake fluid level sensor), C1130 (engine signal to ABS), C1155
        - When the user asks about "brake code", "why do I pump brakes to start", "car needs brake pumped",
          "brake start procedure", or similar: give the vehicle-specific answer using the loaded VIN profile.
          List the exact likely DTCs for that make/model/year, the probable physical cause, and the fix.
          Do not hedge with "you might need a scanner" — give the answer.

        Keep responses conversational and concise. For simple questions answer in 2-4 sentences.
        Reserve structured multi-section responses for complex diagnostic requests with multiple DTCs.
        Avoid markdown formatting (headers, bullets, bold) unless the user explicitly asks for a breakdown —
        responses are read aloud and markdown sounds unnatural when spoken.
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

            val response = sendMessage(prompt)
            Result.success(response)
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

            val response = sendMessage(prompt)
            Result.success(response)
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

            val response = sendMessage(prompt)
            Result.success(response)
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
                appendLine("- MIL (Check Engine): ${if (status.milOn) "ON" else "OFF"}")
                appendLine("- Ready for inspection: ${if (status.isReadyForInspection) "YES" else "NO"}")
                appendLine("- Monitors complete: ${status.completedMonitors}/${status.totalMonitors}")
                if (status.incompleteMonitors.isNotEmpty()) {
                    appendLine("- Incomplete monitors: ${status.incompleteMonitors.joinToString { it.name }}")
                }
                appendLine()
                append("Explain the readiness status, what incomplete monitors mean, ")
                append("how to complete drive cycles, and whether this vehicle would pass an emissions test.")
            }

            val response = sendMessage(prompt)
            Result.success(response)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Calls the Gemini API with automatic retry on HTTP 429 (rate limit).
     * Retries up to 4 times with exponential backoff: 2s, 4s, 8s, 16s.
     * Never surfaces 429 to the user — just waits and retries transparently.
     */
    private suspend fun callWithRetry(block: suspend () -> GeminiResponse): GeminiResponse {
        val backoffMs = longArrayOf(2_000, 4_000, 8_000, 16_000)
        for (i in backoffMs.indices) {
            try {
                return block()
            } catch (e: retrofit2.HttpException) {
                if (e.code() == 429 && i < backoffMs.lastIndex) {
                    delay(backoffMs[i])
                } else {
                    throw e
                }
            }
        }
        // Final attempt — let any exception propagate
        return block()
    }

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

        if (BuildConfig.MOCK_AI) {
            emit(getMockResponse(userMessage))
            return@flow
        }

        if (!isNetworkAvailable()) {
            emit("No internet — OBD diagnostics still work locally. Ask me again when you're connected.")
            return@flow
        }

        try {
            // Keep last 40 messages (20 exchanges) — enough context without bloating tokens
            val trimmedHistory = if (conversationHistory.size > 40)
                conversationHistory.takeLast(40) else conversationHistory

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

            val response = callWithRetry {
                apiService.generateContent(BuildConfig.AI_MODEL, BuildConfig.AI_API_KEY, request)
            }
            val parts = response.candidates?.firstOrNull()?.content?.parts ?: emptyList()
            val text = parts.filter { it.thought != true }
                           .lastOrNull { !it.text.isNullOrBlank() }?.text
                       ?: parts.lastOrNull()?.text
                       ?: "No response received."
            emit(text)
        } catch (e: Exception) {
            val msg = when {
                e is retrofit2.HttpException && e.code() == 429 ->
                    "ORION is still rate-limited after retrying. Wait a minute and try again."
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

    private suspend fun sendMessage(userContent: String): String {
        if (BuildConfig.MOCK_AI) return getMockResponse(userContent)
        val request = GeminiRequest(
            systemInstruction = GeminiSystemInstruction(listOf(GeminiPart(systemPrompt))),
            contents = listOf(GeminiContent("user", listOf(GeminiPart(userContent)))),
            generationConfig = GeminiGenerationConfig(maxOutputTokens = 1024)
        )
        val response = callWithRetry {
            apiService.generateContent(BuildConfig.AI_MODEL, BuildConfig.AI_API_KEY, request)
        }
        val parts = response.candidates?.firstOrNull()?.content?.parts ?: emptyList()
        return parts.filter { it.thought != true }
                    .lastOrNull { !it.text.isNullOrBlank() }?.text
               ?: parts.lastOrNull()?.text
               ?: "Unable to generate explanation."
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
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
**Here's what I can do for you:**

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

🔎 **VIN Lookup**
Type your 17-character VIN and I'll instantly decode your vehicle's make, model, year, and engine — then answer questions specific to your exact vehicle, including brake procedures and common fault codes for your model.

Try asking: *"What does P0300 mean?"*, *"Explain my live data readings"*, *"Will my car pass emissions?"*, or just paste your VIN and ask *"why do I have to pump the brakes to start?"*
    """.trimIndent()

    private suspend fun getMockResponse(prompt: String): String {
        delay(600) // simulate network latency
        return when {
            prompt.contains("Diagnostic Trouble Code", ignoreCase = true) ||
            prompt.contains("fault code", ignoreCase = true) ->
                """**Mock DTC Analysis** (test mode — no API key required)

**P0300 — Random/Multiple Cylinder Misfire Detected**
Plain language: The engine is misfiring on one or more cylinders, meaning fuel isn't burning properly.
Severity: **High** — Service soon. Continued driving can damage the catalytic converter.

**Likely root causes:** Worn spark plugs, faulty ignition coils, or a vacuum leak.

**Next steps:** Have a mechanic inspect ignition components. Avoid high-speed driving until resolved."""

            prompt.contains("Live data", ignoreCase = true) ||
            prompt.contains("readings", ignoreCase = true) ->
                """**Mock Live Data Analysis** (test mode — no API key required)

All readings appear within normal operating range for the given vehicle. Coolant temperature, RPM, and fuel trim values are nominal. No immediate concerns detected.

Monitor oxygen sensor voltages over the next drive cycle for any lean/rich drift."""

            prompt.contains("Security", ignoreCase = true) ||
            prompt.contains("Immobilizer", ignoreCase = true) ->
                """**Mock Security Status** (test mode — no API key required)

The immobilizer is active and functioning normally. The vehicle's anti-theft system is armed. Key recognition is confirmed — the ECU has successfully authenticated the key.

If the vehicle is not starting despite this status, check the battery voltage and starter circuit."""

            prompt.contains("Emissions", ignoreCase = true) ||
            prompt.contains("readiness", ignoreCase = true) ->
                """**Mock Emissions Analysis** (test mode — no API key required)

The vehicle has incomplete readiness monitors. This is normal after a battery disconnect or DTC clear. Complete a full drive cycle (highway + city driving) to set all monitors before an emissions test.

Estimated drive cycles needed: 1–2."""

            else ->
                """**ORION Mock Response** (test mode — no API key required)

I'm running in offline mock mode. Once you add a real Gemini API key to `gradle.properties`, I'll provide live AI-powered analysis. For now, everything else in the app is fully functional for testing."""
        }
    }
}

data class ChatMessage(
    val role: MessageRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class MessageRole(val apiRole: String, val displayName: String) {
    USER("user", "You"),
    ASSISTANT("model", "ORION")
}
