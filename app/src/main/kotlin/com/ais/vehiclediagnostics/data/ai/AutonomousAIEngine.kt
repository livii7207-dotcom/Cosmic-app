package com.ais.vehiclediagnostics.data.ai

import com.ais.vehiclediagnostics.domain.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Autonomous AI Engine — proactively monitors vehicle data, surfaces insights,
 * and generates alerts without waiting for user input.
 */
@Singleton
class AutonomousAIEngine @Inject constructor(
    private val aiRepository: AIRepository
) {
    private val _insights = MutableSharedFlow<AIInsight>(replay = 5, extraBufferCapacity = 10)
    val insights: SharedFlow<AIInsight> = _insights.asSharedFlow()

    private val _orbState = MutableStateFlow(com.ais.vehiclediagnostics.presentation.components.OrbState.IDLE)
    val orbState: StateFlow<com.ais.vehiclediagnostics.presentation.components.OrbState> = _orbState.asStateFlow()

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private var monitorJob: Job? = null
    private var lastScanResult: ScanResult? = null
    private var lastLiveData: Map<PID, LiveDataParameter> = emptyMap()
    private var currentVehicle: VehicleInfo = VehicleInfo()

    /**
     * Start autonomous monitoring. Runs background analysis every interval.
     */
    fun startMonitoring(scope: CoroutineScope, vehicleInfo: VehicleInfo) {
        currentVehicle = vehicleInfo
        monitorJob?.cancel()
        monitorJob = scope.launch {
            // Initial greeting insight
            delay(1500)
            emitInsight(
                AIInsight(
                    type = InsightType.INFO,
                    title = "ORION Online",
                    message = "Onboard Real-time Intelligence & Optimization Network is active. I'm monitoring your vehicle in real time.",
                    priority = InsightPriority.LOW
                )
            )
        }
    }

    /**
     * Analyze a new scan result autonomously — called when scan completes.
     */
    fun analyzeScanResult(scope: CoroutineScope, scanResult: ScanResult) {
        val previous = lastScanResult
        lastScanResult = scanResult

        scope.launch {
            _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.THINKING
            _isThinking.value = true

            try {
                // Detect new DTCs since last scan
                val newDTCs = if (previous != null) {
                    scanResult.storedDTCs.filter { new ->
                        previous.storedDTCs.none { old -> old.code == new.code }
                    }
                } else {
                    scanResult.storedDTCs
                }

                // Critical health alert
                if (scanResult.overallHealth == VehicleHealthLevel.CRITICAL) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.CRITICAL,
                            title = "Critical Issues Detected",
                            message = "Your vehicle has ${scanResult.storedDTCs.size} stored fault codes including critical severity issues. Immediate attention is recommended.",
                            priority = InsightPriority.CRITICAL,
                            relatedDTCs = scanResult.storedDTCs.filter { it.severity == DTCSeverity.CRITICAL }.map { it.code }
                        )
                    )
                }

                // New DTCs detected
                if (newDTCs.isNotEmpty() && previous != null) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.WARNING,
                            title = "${newDTCs.size} New Fault Code${if (newDTCs.size > 1) "s" else ""} Detected",
                            message = "New codes: ${newDTCs.joinToString { it.code }}. I'm analyzing these now.",
                            priority = InsightPriority.HIGH,
                            relatedDTCs = newDTCs.map { it.code }
                        )
                    )
                }

                // Pattern detection — multiple codes from same system
                val powertrain = scanResult.storedDTCs.filter { it.system == DTCSystem.POWERTRAIN }
                if (powertrain.size >= 3) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.PATTERN,
                            title = "Pattern Detected",
                            message = "${powertrain.size} powertrain faults detected. These may share a common root cause — analyzing relationship.",
                            priority = InsightPriority.HIGH,
                            relatedDTCs = powertrain.map { it.code }
                        )
                    )
                }

                // MIL on
                if (scanResult.milOn) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.WARNING,
                            title = "Check Engine Light Active",
                            message = "Your MIL (Malfunction Indicator Lamp) is on with ${scanResult.storedDTCs.size} stored code${if (scanResult.storedDTCs.size != 1) "s" else ""}.",
                            priority = InsightPriority.HIGH
                        )
                    )
                }

                // Get AI explanation if DTCs exist
                if (scanResult.storedDTCs.isNotEmpty()) {
                    val explanation = aiRepository.explainDTCs(
                        scanResult.storedDTCs.take(5),
                        currentVehicle
                    )
                    explanation.onSuccess { text ->
                        emitInsight(
                            AIInsight(
                                type = InsightType.AI_ANALYSIS,
                                title = "Diagnostic Analysis",
                                message = text,
                                priority = InsightPriority.MEDIUM
                            )
                        )
                    }
                }

                // Clean bill of health
                if (scanResult.totalDTCs == 0 && !scanResult.milOn) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.SUCCESS,
                            title = "All Systems Clear",
                            message = "No fault codes detected. Your vehicle systems are operating normally.",
                            priority = InsightPriority.LOW
                        )
                    )
                }

                _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.SPEAKING
                delay(2000)
            } finally {
                _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.IDLE
                _isThinking.value = false
            }
        }
    }

    /**
     * Monitor live data stream — autonomously flags abnormal values.
     */
    fun monitorLiveData(scope: CoroutineScope, params: Map<PID, LiveDataParameter>) {
        val previous = lastLiveData
        lastLiveData = params

        scope.launch {
            // Detect newly abnormal values
            val newAbnormal = params.filter { (pid, param) ->
                param.isAbnormal && previous[pid]?.isAbnormal != true
            }

            if (newAbnormal.isNotEmpty()) {
                _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.ALERT
                newAbnormal.forEach { (pid, param) ->
                    emitInsight(
                        AIInsight(
                            type = InsightType.WARNING,
                            title = "Abnormal: ${param.displayName}",
                            message = "${param.displayName} reading is ${param.formattedValue} ${param.unit}, " +
                                    "which is outside normal range (${pid.normalMin}-${pid.normalMax} ${pid.unit}).",
                            priority = InsightPriority.HIGH
                        )
                    )
                }
                delay(3000)
                _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.IDLE
            }

            // Critical threshold checks
            params[PID.COOLANT_TEMP]?.let { temp ->
                if (temp.value > 110.0) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.CRITICAL,
                            title = "Engine Overheating",
                            message = "Coolant temperature is ${temp.formattedValue}°C — dangerously high. Stop driving safely and allow engine to cool.",
                            priority = InsightPriority.CRITICAL
                        )
                    )
                    _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.ALERT
                }
            }

            params[PID.CONTROL_MODULE_VOLTAGE]?.let { volt ->
                if (volt.value < 11.5) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.WARNING,
                            title = "Low Battery Voltage",
                            message = "Battery voltage is ${volt.formattedValue}V. The alternator may not be charging properly.",
                            priority = InsightPriority.HIGH
                        )
                    )
                }
            }

            params[PID.FUEL_LEVEL]?.let { fuel ->
                if (fuel.value < 10.0) {
                    emitInsight(
                        AIInsight(
                            type = InsightType.INFO,
                            title = "Low Fuel",
                            message = "Fuel level is at ${fuel.formattedValue}%. Plan to refuel soon.",
                            priority = InsightPriority.LOW
                        )
                    )
                }
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        _orbState.value = com.ais.vehiclediagnostics.presentation.components.OrbState.IDLE
    }

    private suspend fun emitInsight(insight: AIInsight) {
        _insights.emit(insight)
    }
}

data class AIInsight(
    val type: InsightType,
    val title: String,
    val message: String,
    val priority: InsightPriority,
    val relatedDTCs: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val id: String = java.util.UUID.randomUUID().toString()
)

enum class InsightType {
    INFO, WARNING, CRITICAL, SUCCESS, PATTERN, AI_ANALYSIS
}

enum class InsightPriority {
    LOW, MEDIUM, HIGH, CRITICAL
}
