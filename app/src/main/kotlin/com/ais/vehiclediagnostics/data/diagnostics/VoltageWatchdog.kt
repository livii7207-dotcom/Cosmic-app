package com.ais.vehiclediagnostics.data.diagnostics

import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.domain.model.PID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VoltageWatchdog: battery-voltage safety gate for key programming.
 *
 * Programming at low voltage can corrupt an ECU, so operations
 * require >= 12.1V, checked before starting and again mid-workflow
 * (see ImmobilizerWorkflows). Voltage is the real PID 01 42 reading;
 * when it can't be read the gate fails closed.
 *
 * There is deliberately no CAN-bus load figure: an ELM327 cannot
 * measure bus load, so the app never invents one or decides safety
 * on it.
 */
@Singleton
class VoltageWatchdog @Inject constructor(
    private val obdRepository: OBDRepository
) {

    private val _watchdogStatus = MutableStateFlow(WatchdogStatus())
    val watchdogStatus: StateFlow<WatchdogStatus> = _watchdogStatus.asStateFlow()

    companion object {
        const val MIN_SAFE_VOLTAGE = 12.1
    }

    /** Real module voltage in volts, or null when the car didn't report it. */
    suspend fun currentVoltage(): Double? = try {
        obdRepository.readLiveValues(listOf(PID.CONTROL_MODULE_VOLTAGE))[
            PID.CONTROL_MODULE_VOLTAGE
        ]?.value?.takeIf { it > 0.0 }
    } catch (_: Exception) {
        null
    }

    /** True only when voltage was actually read and is safe. */
    suspend fun isOperationSafe(): Boolean {
        val voltage = currentVoltage()
        val isSafe = voltage != null && voltage >= MIN_SAFE_VOLTAGE
        _watchdogStatus.emit(
            WatchdogStatus(
                batteryVoltage = voltage ?: 0.0,
                isSafe = isSafe,
                warnings = when {
                    voltage == null -> listOf(
                        "Battery voltage could not be read. " +
                            "Check the adapter connection, then try again."
                    )
                    voltage < MIN_SAFE_VOLTAGE -> listOf(
                        "Battery voltage too low (${"%.1f".format(voltage)}V). " +
                            "Connect a charger before proceeding."
                    )
                    else -> emptyList()
                }
            )
        )
        return isSafe
    }
}

data class WatchdogStatus(
    val batteryVoltage: Double = 0.0,
    val isSafe: Boolean = false,
    val warnings: List<String> = emptyList(),
    val error: String? = null
)
