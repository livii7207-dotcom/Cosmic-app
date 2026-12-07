package com.ais.vehiclediagnostics.data.security

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SecurityAuditLog: the audit trail for every immobilizer / key /
 * anti-theft workflow, as specified in Orion.pdf
 * (logSecurityEvent / logTechnicianConsent / logWorkflowOutcome).
 *
 * Each entry records the operation name, timestamp, VIN, ECU involved
 * and technician confirmation state — the exact fields the spec
 * requires. The log is in-memory for now (plus Android logcat, so a
 * run is still traceable after the fact); persisting it (e.g. to
 * DataStore/Room) is future work, flagged in the report.
 */
data class SecurityAuditEvent(
    val timestamp: Long,
    val operation: String,
    val vin: String,
    val ecuName: String?,
    val technicianConfirmed: Boolean,
    val outcome: String?
)

@Singleton
class SecurityAuditLog @Inject constructor() {

    private val _events = MutableStateFlow<List<SecurityAuditEvent>>(emptyList())
    val events: StateFlow<List<SecurityAuditEvent>> = _events.asStateFlow()

    fun append(event: SecurityAuditEvent) {
        _events.update { it + event }
        Log.d(
            "SecurityAudit",
            "${event.operation} vin=${event.vin} ecu=${event.ecuName} " +
                "confirmed=${event.technicianConfirmed} outcome=${event.outcome}"
        )
    }

    fun clear() {
        _events.value = emptyList()
    }
}
