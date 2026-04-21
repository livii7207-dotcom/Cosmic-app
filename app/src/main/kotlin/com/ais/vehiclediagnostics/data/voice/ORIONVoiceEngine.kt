package com.ais.vehiclediagnostics.data.voice

import javax.inject.Inject
import javax.inject.Singleton

/**
 * ORIONVoiceEngine: Generates contextual voice responses with user personalization,
 * critical alerts, and professional tone management.
 *
 * ORION speaks only when necessary, uses the user's name, and adjusts tone based on severity.
 */
@Singleton
class ORIONVoiceEngine @Inject constructor(
    private val voiceManager: VoiceManager
) {

    private var userName: String = "User"
    private var lastSpokenTime: Long = 0
    private val MIN_SPEAK_INTERVAL_MS = 1000 // Prevent overlapping speech

    fun setUserName(name: String) {
        userName = name
    }

    /**
     * Speak a security event with appropriate tone
     */
    fun speakSecurityEvent(event: SecurityEvent) {
        val message = when (event.severity) {
            SecuritySeverity.CRITICAL -> buildCriticalAlert(event)
            SecuritySeverity.HIGH -> buildHighPriorityAlert(event)
            SecuritySeverity.MEDIUM -> buildMediumAlert(event)
            SecuritySeverity.LOW -> buildLowAlert(event)
        }
        speakIfReady(message)
    }

    /**
     * Speak a code clearing event
     */
    fun speakCodeCleared(code: String, description: String) {
        val message = "Code $code cleared. $description."
        speakIfReady(message)
    }

    /**
     * Speak a bypass or security operation result
     */
    fun speakOperationResult(operation: String, success: Boolean) {
        val message = if (success) {
            when (operation.lowercase()) {
                "bypass" -> "$userName, immobilizer bypass complete. Security gate is held open."
                "dash_clear" -> "All modules have been swept. The cluster is clean."
                "key_program" -> "Handshake complete. The new key is registered. You're good to go."
                "alarm_silence" -> "Alarm silenced and disarmed."
                else -> "Operation completed successfully."
            }
        } else {
            when (operation.lowercase()) {
                "bypass" -> "$userName, bypass operation failed. Check the connection and try again."
                "dash_clear" -> "Module sweep failed. Some codes remain."
                "key_program" -> "Key programming failed. Verify the PIN and try again."
                else -> "Operation failed. Please review and retry."
            }
        }
        speakIfReady(message)
    }

    /**
     * Speak a safety warning
     */
    fun speakSafetyWarning(warning: String) {
        val message = "$userName, I'm seeing a critical issue. $warning"
        speakIfReady(message)
    }

    /**
     * Speak connection status
     */
    fun speakConnectionStatus(vehicleName: String, isConnected: Boolean) {
        val message = if (isConnected) {
            "Connected to $vehicleName. I'm monitoring your vehicle in real time."
        } else {
            "Connection lost. Diagnostic link terminated."
        }
        speakIfReady(message)
    }

    /**
     * Speak a battery voltage warning
     */
    fun speakBatteryWarning(voltage: Double) {
        val message = "$userName, the battery is too low for a safe bypass. Voltage is ${"%.1f".format(voltage)}V. Connect a charger to continue."
        speakIfReady(message)
    }

    /**
     * Speak a CAN-bus warning
     */
    fun speakCanBusWarning() {
        val message = "CAN-bus traffic too high. Waiting for a quiet window before proceeding."
        speakIfReady(message)
    }

    /**
     * Speak a key programming instruction
     */
    fun speakKeyProgrammingInstruction() {
        val message = "Starting the learning sequence now. Keep the blank key in the coil. This will take about forty seconds."
        speakIfReady(message)
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Private Helper Functions
    // ──────────────────────────────────────────────────────────────────────────

    private fun buildCriticalAlert(event: SecurityEvent): String {
        return "$userName, I've detected a critical issue in the ${event.system}. ${event.message} Immediate attention is required."
    }

    private fun buildHighPriorityAlert(event: SecurityEvent): String {
        return "$userName, I've identified a high-priority fault in the ${event.system}. ${event.message}"
    }

    private fun buildMediumAlert(event: SecurityEvent): String {
        return "I've detected an issue in the ${event.system}. ${event.message}"
    }

    private fun buildLowAlert(event: SecurityEvent): String {
        return "Informational: ${event.message}"
    }

    private fun speakIfReady(message: String) {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastSpokenTime >= MIN_SPEAK_INTERVAL_MS) {
            voiceManager.speak(message)
            lastSpokenTime = currentTime
        }
    }
}

data class SecurityEvent(
    val system: String,
    val message: String,
    val severity: SecuritySeverity
)

enum class SecuritySeverity {
    CRITICAL, HIGH, MEDIUM, LOW
}
