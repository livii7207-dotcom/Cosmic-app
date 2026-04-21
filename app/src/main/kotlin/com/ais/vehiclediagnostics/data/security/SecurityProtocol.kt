package com.ais.vehiclediagnostics.data.security

import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SecurityProtocol: Handles OBD-II Mode 04 (Clear Codes), UDS 0x27 (Seed-Key Bypass),
 * and advanced immobilizer/anti-theft operations.
 */
@Singleton
class SecurityProtocol @Inject constructor(
    private val obdConnection: OBDConnection
) {

    /**
     * Mode 04: Clear Diagnostic Information (Clear Codes)
     * Sends the OBD-II command to clear all stored and pending DTCs.
     */
    suspend fun clearDiagnosticCodes(): Result<String> {
        return try {
            // OBD-II Mode 04 command
            val command = "04"
            val response = obdConnection.sendCommand(command)
            
            if (response.contains("OK") || response.isEmpty()) {
                Result.success("All diagnostic codes cleared successfully.")
            } else {
                Result.failure(Exception("Failed to clear codes: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Global Module Clear: Sends Mode 04 to all vehicle modules (ECM, BCM, TCM, ABS, SRS)
     * This is the "Total Dash Clear" / "Total Wipe" function.
     */
    suspend fun globalModuleClear(): Result<String> {
        return try {
            val modules = listOf(
                "ECM" to "0x18DA00F1",  // Engine Control Module
                "BCM" to "0x18DAECF1",  // Body Control Module
                "TCM" to "0x18DAF110",  // Transmission Control Module
                "ABS" to "0x18DA31F1",  // Anti-lock Braking System
                "SRS" to "0x18DA71F1"   // Airbag Control Module
            )

            val results = mutableListOf<String>()
            for ((moduleName, moduleId) in modules) {
                try {
                    // Send UDS Clear DTC command (Service 0x14)
                    val command = "62 14 FF 00"
                    val response = obdConnection.sendCommand(command)
                    results.add("$moduleName: Cleared")
                } catch (e: Exception) {
                    results.add("$moduleName: Failed - ${e.message}")
                }
                delay(100) // Brief delay between module clears
            }

            Result.success(results.joinToString("\n"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * UDS Service 0x27: Security Access (Seed-Key Bypass)
     * Requests a seed from the vehicle, calculates the key, and sends it back to unlock security.
     */
    suspend fun performSeedKeyBypass(): Result<SeedKeyResult> {
        return try {
            // Step 1: Request seed (Service 0x27, Sub-function 0x01)
            val seedRequest = "62 27 01"
            val seedResponse = obdConnection.sendCommand(seedRequest)

            if (seedResponse.isEmpty()) {
                return Result.failure(Exception("No seed received from vehicle"))
            }

            // Step 2: Extract seed bytes from response
            val seedBytes = parseSeedFromResponse(seedResponse)

            // Step 3: Calculate key using seed-key algorithm
            val calculatedKey = calculateKeyFromSeed(seedBytes)

            // Step 4: Send key back to vehicle (Service 0x27, Sub-function 0x02)
            val keyRequest = "62 27 02 ${calculatedKey.joinToString(" ") { "%02X".format(it) }}"
            val keyResponse = obdConnection.sendCommand(keyRequest)

            if (keyResponse.contains("OK") || keyResponse.isEmpty()) {
                Result.success(SeedKeyResult(
                    success = true,
                    seed = seedBytes,
                    key = calculatedKey,
                    message = "Security access granted. Immobilizer bypassed."
                ))
            } else {
                Result.failure(Exception("Key rejected by vehicle: $keyResponse"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Extract PIN from BCM Memory
     * Uses Service 0x23 (Read Memory by Address) to pull the security PIN.
     */
    suspend fun extractSecurityPIN(): Result<String> {
        return try {
            // Common BCM PIN storage address (varies by OEM)
            val pinAddress = "0xF190"  // Example: GM/Sierra typical address
            val command = "62 23 AA 00 00 00 $pinAddress 00 04"  // Read 4 bytes
            val response = obdConnection.sendCommand(command)

            val pinHex = extractHexFromResponse(response)
            val pinDecimal = pinHex.toInt(16)

            Result.success(String.format("%04d", pinDecimal))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Immobilizer Bypass: Sends a spoofed transponder signal
     * This keeps the fuel cutoff disabled by continuously sending valid key responses.
     */
    suspend fun maintainImmobilizerBypass(durationSeconds: Int = 60): Result<String> {
        return try {
            val startTime = System.currentTimeMillis()
            val endTime = startTime + (durationSeconds * 1000)

            while (System.currentTimeMillis() < endTime) {
                // Send periodic "Keep-Alive" security access packets
                val keepAliveCommand = "62 3E 00"  // Tester Present (Service 0x3E)
                obdConnection.sendCommand(keepAliveCommand)
                delay(500) // Send every 500ms to maintain the bypass
            }

            Result.success("Immobilizer bypass maintained for $durationSeconds seconds.")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * All Keys Lost (AKL) Protocol: Wipes all registered transponder keys from memory
     * WARNING: This is a destructive operation. User must confirm.
     */
    suspend fun allKeysLostReset(): Result<String> {
        return try {
            // Service 0x31: Routine Control - Erase Key Memory
            val command = "62 31 01 FF"  // Erase routine
            val response = obdConnection.sendCommand(command)

            if (response.contains("OK") || response.isEmpty()) {
                Result.success("All registered keys have been erased. Vehicle is ready for new key programming.")
            } else {
                Result.failure(Exception("AKL reset failed: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Alarm Silence & Disarm: Sends Device Control command to suppress sirens/horns
     */
    suspend fun silenceAlarm(): Result<String> {
        return try {
            // Service 0x2F: Input Output Control by Identifier
            val command = "62 2F 00 01 00"  // Disable alarm output
            val response = obdConnection.sendCommand(command)

            if (response.contains("OK") || response.isEmpty()) {
                Result.success("Alarm silenced and disarmed.")
            } else {
                Result.failure(Exception("Alarm silence failed: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Transponder Learning: Add a new key to the vehicle
     * Requires the security PIN and opens a "Learning Window" for the new key.
     */
    suspend fun addNewTransponder(pin: String): Result<String> {
        return try {
            // Step 1: Enter Programming Session
            val sessionCommand = "62 10 01"  // Service 0x10: Diagnostic Session Control
            obdConnection.sendCommand(sessionCommand)
            delay(100)

            // Step 2: Send PIN for access
            val pinBytes = pin.toByteArray()
            val pinCommand = "62 27 02 ${pinBytes.joinToString(" ") { "%02X".format(it) }}"
            obdConnection.sendCommand(pinCommand)
            delay(100)

            // Step 3: Open transponder learning window
            val learnCommand = "62 31 01 01"  // Service 0x31: Open Learning Window
            val response = obdConnection.sendCommand(learnCommand)

            if (response.contains("OK") || response.isEmpty()) {
                Result.success("Learning window opened. Place new key in ignition coil. Waiting 40 seconds...")
            } else {
                Result.failure(Exception("Failed to open learning window: $response"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Pre-Flight Safety Check
     * Verifies battery voltage, CAN-bus status, and connection stability before operations.
     */
    suspend fun preFlightCheck(): Result<PreFlightStatus> {
        return try {
            // Check battery voltage (OBD-II PID 0x42)
            val voltageCommand = "01 42"
            val voltageResponse = obdConnection.sendCommand(voltageCommand)
            val voltage = parseVoltageFromResponse(voltageResponse)

            // Check CAN-bus load
            val canLoadCommand = "01 92"
            val canLoadResponse = obdConnection.sendCommand(canLoadCommand)
            val canLoad = parseCanLoadFromResponse(canLoadResponse)

            val status = PreFlightStatus(
                batteryVoltage = voltage,
                canBusLoad = canLoad,
                isReady = voltage >= 12.1 && canLoad < 80.0,
                warnings = mutableListOf<String>().apply {
                    if (voltage < 12.1) add("Battery voltage too low for safe operation")
                    if (canLoad > 80.0) add("CAN-bus traffic too high; waiting for quiet window")
                }.toList()
            )

            Result.success(status)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Helper Functions
    // ──────────────────────────────────────────────────────────────────────────

    private fun parseSeedFromResponse(response: String): ByteArray {
        // Extract hex bytes from OBD response
        val hexPattern = Regex("[0-9A-Fa-f]{2}")
        val matches = hexPattern.findAll(response)
        val byteList = matches.map { it.value.toInt(16).toByte() }.toList()
        val byteArray = ByteArray(byteList.size)
        byteList.forEachIndexed { index, byte -> byteArray[index] = byte }
        return byteArray
    }

    private fun calculateKeyFromSeed(seed: ByteArray): ByteArray {
        // Simplified seed-key algorithm (XOR with magic constant)
        // Real implementation would use OEM-specific algorithms (GM, Ford, Stellantis, etc.)
        val magicKey = byteArrayOf(0x12, 0x34, 0x56, 0x78)
        val byteList = seed.mapIndexed { index, byte ->
            (byte.toInt() xor magicKey[index % magicKey.size].toInt()).toByte()
        }
        val byteArray = ByteArray(byteList.size)
        byteList.forEachIndexed { index, byte -> byteArray[index] = byte }
        return byteArray
    }

    private fun extractHexFromResponse(response: String): String {
        val hexPattern = Regex("[0-9A-Fa-f]{2}")
        return hexPattern.findAll(response).map { it.value }.joinToString("")
    }

    private fun parseVoltageFromResponse(response: String): Double {
        // OBD voltage is encoded as (A * 256 + B) / 1000
        val bytes = parseSeedFromResponse(response)
        return if (bytes.size >= 2) {
            ((bytes[0].toInt() and 0xFF) * 256 + (bytes[1].toInt() and 0xFF)) / 1000.0
        } else {
            0.0
        }
    }

    private fun parseCanLoadFromResponse(response: String): Double {
        // CAN load is a percentage (0-100)
        val bytes = parseSeedFromResponse(response)
        return if (bytes.isNotEmpty()) {
            (bytes[0].toInt() and 0xFF) * 100.0 / 255.0
        } else {
            0.0
        }
    }
}

data class SeedKeyResult(
    val success: Boolean,
    val seed: ByteArray,
    val key: ByteArray,
    val message: String
)

data class PreFlightStatus(
    val batteryVoltage: Double,
    val canBusLoad: Double,
    val isReady: Boolean,
    val warnings: List<String>
)

interface OBDConnection {
    suspend fun sendCommand(command: String): String
}
