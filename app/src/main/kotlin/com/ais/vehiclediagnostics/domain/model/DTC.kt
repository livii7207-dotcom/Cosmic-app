package com.ais.vehiclediagnostics.domain.model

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
    val isGeneric: Boolean get() = code.getOrNull(1) == '0'
    val isManufacturerSpecific: Boolean get() = code.getOrNull(1) in listOf('2', '3')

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
            return DTC(
                code = cleaned,
                system = system,
                severity = determineSeverity(cleaned)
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

data class ScanResult(
    val storedDTCs: List<DTC> = emptyList(),
    val pendingDTCs: List<DTC> = emptyList(),
    val permanentDTCs: List<DTC> = emptyList(),
    val modulesScanned: List<String> = emptyList(),
    val milOn: Boolean = false,
    val scanTimestamp: Long = System.currentTimeMillis()
) {
    val totalDTCs: Int get() = storedDTCs.size + pendingDTCs.size + permanentDTCs.size
    val allDTCs: List<DTC> get() = storedDTCs + pendingDTCs + permanentDTCs
    val hasCritical: Boolean get() = allDTCs.any { it.severity == DTCSeverity.CRITICAL }
    val hasHigh: Boolean get() = allDTCs.any { it.severity == DTCSeverity.HIGH }

    val overallHealth: VehicleHealthLevel get() = when {
        hasCritical -> VehicleHealthLevel.CRITICAL
        hasHigh || milOn -> VehicleHealthLevel.ATTENTION
        totalDTCs > 0 -> VehicleHealthLevel.MONITOR
        else -> VehicleHealthLevel.GOOD
    }
}

enum class VehicleHealthLevel {
    GOOD, MONITOR, ATTENTION, CRITICAL
}
