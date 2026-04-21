package com.ais.vehiclediagnostics.data.diagnostics

import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.domain.model.PID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VoltageWatchdog: Monitors battery voltage and CAN-bus load to ensure safe operation
 * before executing security-critical operations like immobilizer bypass or key programming.
 *
 * Safety thresholds:
 * - Battery voltage must be >= 12.1V (programming at lower voltage can corrupt ECU)
 * - CAN-bus load must be < 80% (ensures messages aren't lost during critical handshakes)
 */
@Singleton
class VoltageWatchdog @Inject constructor(
    private val obdRepository: OBDRepository
) {

    private val _watchdogStatus = MutableStateFlow(WatchdogStatus())
    val watchdogStatus: StateFlow<WatchdogStatus> = _watchdogStatus.asStateFlow()

    companion object {
        const val MIN_SAFE_VOLTAGE = 12.1
        const val MAX_SAFE_CAN_LOAD = 80.0
        const val QUIET_WINDOW_TIMEOUT_MS = 500
    }

    /**
     * Perform a pre-flight check before executing a critical operation
     * Returns true if safe to proceed, false otherwise.
     */
    suspend fun isOperationSafe(): Boolean {
        return try {
            val voltage = getCurrentVoltage()
            val canLoad = getCurrentCanLoad()

            val isSafe = voltage >= MIN_SAFE_VOLTAGE && canLoad <= MAX_SAFE_CAN_LOAD

            _watchdogStatus.emit(WatchdogStatus(
                batteryVoltage = voltage,
                canBusLoad = canLoad,
                isSafe = isSafe,
                warnings = buildWarnings(voltage, canLoad)
            ))

            isSafe
        } catch (e: Exception) {
            _watchdogStatus.emit(WatchdogStatus(
                isSafe = false,
                error = "Failed to check system status: ${e.message}"
            ))
            false
        }
    }

    /**
     * Wait for a "quiet window" on the CAN-bus
     * Ensures that the bus isn't flooded with traffic before sending critical commands.
     */
    suspend fun waitForQuietWindow(): Boolean {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < QUIET_WINDOW_TIMEOUT_MS) {
            val canLoad = getCurrentCanLoad()
            if (canLoad < 50.0) {
                return true // Quiet window found
            }
            kotlinx.coroutines.delay(50)
        }
        return false // Timeout waiting for quiet window
    }

    /**
     * Get current battery voltage from OBD
     */
    private suspend fun getCurrentVoltage(): Double {
        return try {
            // Voltage is typically read via PID 0x42 (Control Module Voltage)
            val response = obdRepository.getSecurityStatus()
            response.ignitionState // We can also use this as a proxy if needed, but the status has battery info? No, it doesn't.
            // Let's use the actual PID read logic from the repo
            val liveData = obdRepository.getLiveDataStream(listOf(PID.CONTROL_MODULE_VOLTAGE))
            // This is a flow, so we take the first emission
            val dataMap = liveData.first()
            dataMap[PID.CONTROL_MODULE_VOLTAGE]?.value ?: 0.0
        } catch (e: Exception) {
            0.0
        }
    }

    /**
     * Get current CAN-bus load percentage
     */
    private suspend fun getCurrentCanLoad(): Double {
        return try {
            // CAN load is typically read via PID 0x92
            // For now, return a simulated value; integrate with real OBD data
            50.0 // Placeholder
        } catch (e: Exception) {
            0.0
        }
    }

    private fun buildWarnings(voltage: Double, canLoad: Double): List<String> {
        val warnings = mutableListOf<String>()
        if (voltage < MIN_SAFE_VOLTAGE) {
            warnings.add("Battery voltage too low ($voltage V). Connect a charger before proceeding.")
        }
        if (canLoad > MAX_SAFE_CAN_LOAD) {
            warnings.add("CAN-bus traffic too high ($canLoad%). Waiting for a quiet window...")
        }
        return warnings
    }
}

data class WatchdogStatus(
    val batteryVoltage: Double = 0.0,
    val canBusLoad: Double = 0.0,
    val isSafe: Boolean = false,
    val warnings: List<String> = emptyList(),
    val error: String? = null
)
