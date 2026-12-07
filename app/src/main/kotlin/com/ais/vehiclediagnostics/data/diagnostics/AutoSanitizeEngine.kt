package com.ais.vehiclediagnostics.data.diagnostics

import com.ais.vehiclediagnostics.data.security.SecurityProtocol
import com.ais.vehiclediagnostics.domain.model.DTC
import com.ais.vehiclediagnostics.domain.model.DTCSeverity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AutoSanitizeEngine: Continuously monitors DTCs and automatically clears "nuisance codes"
 * (minor, non-critical faults) without user intervention.
 *
 * This is the "Auto-Sanitize" protocol that keeps the vehicle's dash clean.
 */
@Singleton
class AutoSanitizeEngine @Inject constructor(
    private val securityProtocol: SecurityProtocol
) {

    private val _clearedCodes = MutableSharedFlow<ClearedCodeEvent>(replay = 10)
    val clearedCodes: SharedFlow<ClearedCodeEvent> = _clearedCodes.asSharedFlow()

    private val _autoSanitizeStatus = MutableSharedFlow<AutoSanitizeStatus>(replay = 1)
    val autoSanitizeStatus: SharedFlow<AutoSanitizeStatus> = _autoSanitizeStatus.asSharedFlow()

    private var monitoringJob: Job? = null
    private var lastSeenCodes: Set<String> = emptySet()
    private var isEnabled: Boolean = false  // Off by default — user must enable via Settings

    /**
     * Start the Auto-Sanitize monitoring loop
     * Polls for new DTCs every 2 seconds and auto-clears nuisance codes.
     */
    fun startMonitoring(scope: CoroutineScope, dtcProvider: suspend () -> List<DTC>) {
        monitoringJob?.cancel()
        monitoringJob = scope.launch {
            while (isActive) {
                try {
                    val currentCodes = dtcProvider()
                    val newCodes = currentCodes.filter { it.code !in lastSeenCodes }

                    // Process new codes for auto-clearing
                    newCodes.forEach { dtc ->
                        if (shouldAutoClear(dtc)) {
                            // Auto-clear this nuisance code
                            securityProtocol.clearDiagnosticCodes().onSuccess {
                                _clearedCodes.emit(ClearedCodeEvent(
                                    code = dtc.code,
                                    description = dtc.description,
                                    reason = "Auto-cleared: Nuisance code",
                                    timestamp = System.currentTimeMillis()
                                ))
                            }
                        }
                    }

                    lastSeenCodes = currentCodes.map { it.code }.toSet()
                    _autoSanitizeStatus.emit(AutoSanitizeStatus(
                        isActive = true,
                        totalCodesMonitored = currentCodes.size,
                        nuisanceCodesCleared = newCodes.count { shouldAutoClear(it) }
                    ))

                    delay(2000) // Poll every 2 seconds
                } catch (e: Exception) {
                    _autoSanitizeStatus.emit(AutoSanitizeStatus(
                        isActive = false,
                        error = e.message ?: "Unknown error"
                    ))
                    delay(5000) // Retry after 5 seconds on error
                }
            }
        }
    }

    /**
     * Stop monitoring
     */
    fun stopMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    /**
     * Enable/Disable auto-sanitize
     */
    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
    }

    /** True when the user has turned Auto-Sanitize on in Settings. */
    fun isAutoSanitizeEnabled(): Boolean = isEnabled

    /**
     * Determine if a DTC should be auto-cleared
     * Filters out critical faults that require user attention.
     */
    private fun shouldAutoClear(dtc: DTC): Boolean {
        if (!isEnabled) return false

        // Never auto-clear critical safety systems
        val safetySystemCodes = setOf(
            "P0500", "P0505", "P0506", "P0507",  // RPM issues
            "P0600", "P0601", "P0602", "P0603",  // ECU/BCM communication
            "C0000", "C0001", "C0002",           // ABS codes
            "B0000", "B0001", "B0002",           // SRS/Airbag codes
            "U0000", "U0001", "U0100", "U0101"   // CAN bus codes
        )

        if (dtc.code in safetySystemCodes) return false

        // Auto-clear only minor/informational codes
        return dtc.severity == DTCSeverity.LOW || dtc.severity == DTCSeverity.UNKNOWN
    }

    /**
     * Manual trigger for "Total Dash Clear" / "Total Wipe"
     * Clears all codes across all modules.
     */
    suspend fun totalDashClear(): Result<String> {
        return try {
            val result = securityProtocol.globalModuleClear()
            _clearedCodes.emit(ClearedCodeEvent(
                code = "GLOBAL",
                description = "Total Dash Clear",
                reason = "User-initiated global module wipe",
                timestamp = System.currentTimeMillis()
            ))
            result
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

data class ClearedCodeEvent(
    val code: String,
    val description: String,
    val reason: String,
    val timestamp: Long
)

data class AutoSanitizeStatus(
    val isActive: Boolean = false,
    val totalCodesMonitored: Int = 0,
    val nuisanceCodesCleared: Int = 0,
    val error: String? = null
)
