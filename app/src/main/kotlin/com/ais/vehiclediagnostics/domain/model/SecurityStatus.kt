package com.ais.vehiclediagnostics.domain.model

import androidx.compose.runtime.Immutable

enum class ImmobilizerState {
    ACTIVE,
    INACTIVE,
    UNKNOWN,
    NOT_SUPPORTED
}

enum class KeyRecognitionState {
    RECOGNIZED,
    NOT_RECOGNIZED,
    LEARNING_MODE,
    UNKNOWN
}

enum class StartAuthorizationState {
    ALLOWED,
    INHIBITED,
    UNKNOWN
}

enum class SecurityIndicatorState {
    OFF,
    ON_SOLID,
    FLASHING_SLOW,
    FLASHING_FAST,
    UNKNOWN
}

enum class IgnitionState {
    OFF,        // Ignition switch in OFF position
    ACCESSORY,  // ACC position (radio/accessories on, engine off)
    ON,         // RUN/ON position (all systems live, engine running or key-on engine-off)
    START,      // Cranking (starter engaged)
    UNKNOWN
}

enum class KeyPinState {
    PRESENT,      // Physical key detected in ignition cylinder
    NOT_PRESENT,  // No key in cylinder
    UNKNOWN
}

@Immutable
data class SecurityStatus(
    val immobilizerState: ImmobilizerState = ImmobilizerState.UNKNOWN,
    val keyRecognition: KeyRecognitionState = KeyRecognitionState.UNKNOWN,
    val startAuthorization: StartAuthorizationState = StartAuthorizationState.UNKNOWN,
    val securityIndicator: SecurityIndicatorState = SecurityIndicatorState.UNKNOWN,
    val ignitionState: IgnitionState = IgnitionState.UNKNOWN,
    val keyPinState: KeyPinState = KeyPinState.UNKNOWN,
    val immoDTCs: List<String> = emptyList(),
    val aiExplanation: String = "",
    val isSupported: Boolean = false,
    val lastUpdated: Long = System.currentTimeMillis()
) {
    val canStart: Boolean get() = startAuthorization == StartAuthorizationState.ALLOWED &&
            immobilizerState != ImmobilizerState.ACTIVE

    val statusSummary: String get() = when {
        !isSupported -> "Security status monitoring not supported by this vehicle/adapter"
        startAuthorization == StartAuthorizationState.INHIBITED -> "Start inhibited by security system"
        immobilizerState == ImmobilizerState.ACTIVE -> "Immobilizer active"
        keyRecognition == KeyRecognitionState.NOT_RECOGNIZED -> "Key not recognized"
        keyPinState == KeyPinState.NOT_PRESENT -> "No key detected in ignition cylinder"
        ignitionState == IgnitionState.OFF -> "Ignition off"
        canStart -> "Security system: OK"
        else -> "Security status unknown"
    }
}

@Immutable
data class KeyCodeResult(
    val supported: Boolean = false,
    val rawHex: String? = null,
    val pinCode: String? = null,
    val message: String = ""
)

@Immutable
data class ReadinessMonitor(
    val name: String,
    val isComplete: Boolean,
    val isSupported: Boolean
)

@Immutable
data class EmissionsStatus(
    /** Null when the car didn't answer the MIL request — never default to off. */
    val milOn: Boolean? = null,
    val readinessMonitors: List<ReadinessMonitor> = emptyList(),
    /** Null when the car didn't answer the MIL request. */
    val dtcCount: Int? = null,
    /**
     * Null when the car didn't answer — never guess ready or not ready.
     * In particular an empty monitor list must not make `all {}` true.
     */
    val isReadyForInspection: Boolean? = null,
    /**
     * False when the readiness reply never came back; the monitor list
     * is then empty because it wasn't read, not because everything is done.
     */
    val monitorsRead: Boolean = true,
    val aiExplanation: String = ""
) {
    val completedMonitors: Int get() = readinessMonitors.count { it.isComplete && it.isSupported }
    val totalMonitors: Int get() = readinessMonitors.count { it.isSupported }
    val incompleteMonitors: List<ReadinessMonitor>
        get() = readinessMonitors.filter { it.isSupported && !it.isComplete }
}
