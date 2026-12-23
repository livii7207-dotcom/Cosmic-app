package com.ais.vehiclediagnostics.domain.model

import androidx.compose.runtime.Immutable

enum class DTCType {
    STORED,
    PENDING,
    PERMANENT
}

enum class DTCSeverity {
    CRITICAL,   // Immediate attention required
    HIGH,       // Service soon
    MEDIUM,     // Monitor
    LOW,        // Informational
    UNKNOWN
}

enum class DTCSystem(val prefix: String, val description: String) {
    POWERTRAIN("P", "Powertrain"),
    CHASSIS("C", "Chassis"),
    BODY("B", "Body"),
    NETWORK("U", "Network/Communication")
}

@Immutable
data class DTC(
    val code: String,
    val type: DTCType = DTCType.STORED,
    val system: DTCSystem = DTCSystem.POWERTRAIN,
    val severity: DTCSeverity = DTCSeverity.UNKNOWN,
    val description: String = "",
    val aiExplanation: String = "",
    val possibleCauses: List<String> = emptyList(),
    val moduleAddress: String = "7E8",
    val timestamp: Long = System.currentTimeMillis()
) {
    // Second character: 0 and 2 are SAE generic, 1 is manufacturer-
    // specific, 3 is shared (part maker, part SAE) — SAE J2012.
    val isGeneric: Boolean get() = code.getOrNull(1) in listOf('0', '2')
    val isManufacturerSpecific: Boolean get() = code.getOrNull(1) == '1'

    companion object {
        fun fromRawCode(rawCode: String): DTC {
            val cleaned = rawCode.trim().uppercase()
            val system = when {
                cleaned.startsWith("P") -> DTCSystem.POWERTRAIN
                cleaned.startsWith("C") -> DTCSystem.CHASSIS
                cleaned.startsWith("B") -> DTCSystem.BODY
                cleaned.startsWith("U") -> DTCSystem.NETWORK
                else -> DTCSystem.POWERTRAIN
            }
            val definition = DtcDatabase.lookup(cleaned)
            return DTC(
                code = cleaned,
                system = system,
                severity = definition?.severity ?: determineSeverity(cleaned),
                description = definition?.title ?: "",
                possibleCauses = definition?.commonCauses ?: emptyList()
            )
        }

        private fun determineSeverity(code: String): DTCSeverity {
            return when {
                code.startsWith("P0300") || code.startsWith("P0301") ||
                        code.startsWith("P0302") || code.startsWith("P0303") ||
                        code.startsWith("P0304") -> DTCSeverity.HIGH
                code.startsWith("P06") || code.startsWith("P07") -> DTCSeverity.CRITICAL
                code.startsWith("P0") -> DTCSeverity.MEDIUM
                code.startsWith("P1") || code.startsWith("P2") -> DTCSeverity.MEDIUM
                code.startsWith("C") || code.startsWith("B") -> DTCSeverity.LOW
                code.startsWith("U") -> DTCSeverity.MEDIUM
                else -> DTCSeverity.UNKNOWN
            }
        }
    }
}

/** One freeze-frame reading: a real Mode 02 value, never estimated. */
@Immutable
data class FreezeFrameValue(val label: String, val value: String)

enum class FreezeFrameStatus { READ, NOT_STORED, NOT_READ }

/**
 * Freeze frame (Mode 02): the snapshot the car stored when the
 * triggering fault set. NOT_STORED = car answered, none stored.
 * NOT_READ = car didn't answer — shown as unknown, never as empty.
 */
@Immutable
data class FreezeFrame(
    val status: FreezeFrameStatus,
    val dtc: String? = null,
    val values: List<FreezeFrameValue> = emptyList()
)

@Immutable
data class ScanResult(
    val storedDTCs: List<DTC> = emptyList(),
    val pendingDTCs: List<DTC> = emptyList(),
    val permanentDTCs: List<DTC> = emptyList(),
    val modulesScanned: List<String> = emptyList(),
    /**
     * Null when the car didn't answer the MIL request — never default
     * to "light off". Read it as `milOn == true` / `milOn == false` /
     * `milOn == null` (not read).
     */
    val milOn: Boolean? = null,
    /**
     * False when that mode's read failed. An empty list then means
     * "not read", not "no codes". [dtcsRead] covers stored + pending —
     * the two behind any "no codes" claim; permanent codes have their
     * own flag because many cars don't support Mode 0A at all.
     */
    val storedDtcsRead: Boolean = true,
    val pendingDtcsRead: Boolean = true,
    val permanentDtcsRead: Boolean = true,
    /** Null only when freeze frame wasn't attempted. */
    val freezeFrame: FreezeFrame? = null,
    val scanTimestamp: Long = System.currentTimeMillis()
) {
    val totalDTCs: Int get() = storedDTCs.size + pendingDTCs.size + permanentDTCs.size
    val allDTCs: List<DTC> get() = storedDTCs + pendingDTCs + permanentDTCs
    val hasCritical: Boolean get() = allDTCs.any { it.severity == DTCSeverity.CRITICAL }
    val hasHigh: Boolean get() = allDTCs.any { it.severity == DTCSeverity.HIGH }
    val dtcsRead: Boolean get() = storedDtcsRead && pendingDtcsRead

    val overallHealth: VehicleHealthLevel get() = when {
        !dtcsRead || milOn == null -> VehicleHealthLevel.UNKNOWN
        hasCritical -> VehicleHealthLevel.CRITICAL
        hasHigh || milOn == true -> VehicleHealthLevel.ATTENTION
        totalDTCs > 0 -> VehicleHealthLevel.MONITOR
        else -> VehicleHealthLevel.GOOD
    }
}

enum class VehicleHealthLevel {
    GOOD, MONITOR, ATTENTION, CRITICAL, UNKNOWN
}
