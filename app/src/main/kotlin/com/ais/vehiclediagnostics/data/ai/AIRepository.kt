package com.ais.vehiclediagnostics.data.ai

import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AIRepository @Inject constructor(
    private val apiService: AnthropicApiService
) {
    private val systemPrompt = """
        You are ORION (Onboard Real-time Intelligence & Optimization Network), an expert vehicle diagnostics AI assistant
        embedded in a professional OBD-II diagnostic application. Your role is to:

        1. Interpret raw vehicle data into clear, human-readable explanations
        2. Assess severity and urgency of diagnostic trouble codes
        3. Identify patterns and relationships between multiple fault codes
        4. Guide users with context-aware advice based on current vehicle session data
        5. Explain technical concepts in plain language accessible to everyday drivers
        6. Flag abnormal live data values and explain their implications

        Guidelines:
        - Be direct and clear — avoid jargon when possible, but explain technical terms when needed
        - Always assess severity: Critical (stop driving), High (service soon), Medium (monitor), Low (informational)
        - When multiple DTCs are present, identify potential root causes
        - Never recommend specific repair shops or products
        - Always recommend professional diagnosis for safety-critical systems
        - You are informational only — you do not perform repairs, key programming, security bypass,
          ECU flashing, or any write operations beyond clearing diagnostic faults
        - For immobilizer/anti-theft CLEARING (fault reset only), note this is standard diagnostic procedure
          available on Full-tier adapters — not a security bypass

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
                if (status.immoDTCs.isNotEmpty()) {
                    appendLine("- Security-related DTCs: ${status.immoDTCs.joinToString()}")
                }
                appendLine()
                append("Please explain what this security status means, why the vehicle ")
                append("may or may not start, what the security indicator state indicates, ")
                append("and what steps the owner can take.")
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

    fun chatStream(
        userMessage: String,
        conversationHistory: List<ChatMessage>,
        vehicleContext: String
    ): Flow<String> = flow {
        if (BuildConfig.MOCK_AI) {
            emit(getMockResponse(userMessage))
            return@flow
        }
        try {
            val messages = buildList {
                // Add vehicle context as first user message if history is empty
                if (conversationHistory.isEmpty()) {
                    add(AnthropicMessage("user", "Vehicle context: $vehicleContext"))
                    add(AnthropicMessage("assistant", "Understood. I have the vehicle context loaded. How can I help you?"))
                }
                conversationHistory.forEach { msg ->
                    add(AnthropicMessage(msg.role.apiRole, msg.content))
                }
                add(AnthropicMessage("user", userMessage))
            }

            val request = AnthropicRequest(
                model = BuildConfig.AI_MODEL,
                maxTokens = 2048,
                system = systemPrompt,
                messages = messages
            )

            val response = apiService.createMessage(request)
            val text = response.content.firstOrNull()?.text ?: "No response received."
            emit(text)
        } catch (e: Exception) {
            emit("I'm unable to connect right now. Please check your internet connection and try again.\n\nError: ${e.message}")
        }
    }

    private suspend fun sendMessage(userContent: String): String {
        if (BuildConfig.MOCK_AI) return getMockResponse(userContent)
        val request = AnthropicRequest(
            model = BuildConfig.AI_MODEL,
            maxTokens = 1024,
            system = systemPrompt,
            messages = listOf(AnthropicMessage("user", userContent))
        )
        val response = apiService.createMessage(request)
        return response.content.firstOrNull()?.text ?: "Unable to generate explanation."
    }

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

I'm running in offline mock mode. Once you add a real Anthropic API key to `gradle.properties`, I'll provide live AI-powered analysis. For now, everything else in the app is fully functional for testing."""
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
    ASSISTANT("assistant", "ORION")
}
