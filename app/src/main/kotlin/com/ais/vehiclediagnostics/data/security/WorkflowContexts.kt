package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.domain.model.IgnitionState
import java.util.UUID

/**
 * Context objects for the immobilizer / anti-theft / key workflows,
 * as specified in Orion.pdf ("Orion" spec, Liv's upload).
 *
 * Core principle from the spec: every immobilizer function takes
 * context, not commands. These objects carry vehicle identity, ECU
 * references, authorization state and technician intent — never raw
 * commands, security codes or OEM algorithms. The PDF contains none
 * of those, and neither does this file.
 *
 * Two app extensions, marked as such, beyond the PDF's exact shapes:
 * - [WorkflowContext.keyType]: which kind of key is being programmed
 *   (transponder or push-to-start smart fob). High-level, not raw data.
 * - [WorkflowContext.outcome]/[WorkflowContext.outcomeSuccess]: the
 *   final result, so logWorkflowOutcome can read it from the context.
 * - [IgnitionState] is the app's existing domain enum
 *   (OFF / ACCESSORY / ON / START / UNKNOWN) — the PDF's version is
 *   the same four values without UNKNOWN; UNKNOWN here means "not yet
 *   read from the car".
 */

/** Role of an ECU on the vehicle network (PDF: engine, BCM, immobilizer, etc.). */
enum class EcuRole {
    IMMOBILIZER,
    BODY_CONTROL,
    ENGINE,
    TRANSMISSION,
    ABS,
    SRS,
    UNKNOWN
}

/**
 * EcuReference: identifies one ECU. requestId/responseId are the
 * 29-bit CAN IDs the ELM327 uses (AT SH) to talk to it.
 */
data class EcuReference(
    val id: String,
    val name: String,
    val requestId: Int,
    val responseId: Int,
    val role: EcuRole
)

/** Workflow risk, exactly as specified in the PDF. */
enum class RiskLevel {
    LOW, MEDIUM, HIGH, CRITICAL
}

/**
 * VehicleContext: the vehicle as a whole. immobilizerEcu is nullable
 * because most vehicles have no separate immobilizer ECU with its own
 * CAN ID — the immobilizer function usually lives in the BCM — so a
 * null here means "no dedicated immobilizer ECU known", not "no
 * immobilizer". Callers fall back to [bodyControlEcu] in that case.
 */
data class VehicleContext(
    val vin: String,
    val platform: String,
    val immobilizerEcu: EcuReference?,
    val bodyControlEcu: EcuReference?,
    val engineEcu: EcuReference?,
    val ignitionState: IgnitionState,
    val batteryVoltage: Double,
    val commsStable: Boolean
)

/** SecurityContext: the authorization state for security-critical work. */
data class SecurityContext(
    val vehicle: VehicleContext,
    val authorized: Boolean,
    val authorizationLevel: Int?,
    val attemptTimestamp: Long
)

/**
 * WorkflowContext: the workflow being executed. Every workflow step
 * receives this same object, so warnings, consent and logging are
 * always tied to the same operation, vehicle and risk level.
 */
data class WorkflowContext(
    val vehicle: VehicleContext,
    val targetEcu: EcuReference?,
    val security: SecurityContext?,
    val workflowName: String,
    val workflowId: String,
    val riskLevel: RiskLevel,
    val technicianConfirmed: Boolean,
    /** App extension: which key is being programmed (push-start support). */
    val keyType: KeyType? = null,
    /** App extension: set by the run* functions so logging can read the result. */
    val outcome: String? = null,
    val outcomeSuccess: Boolean? = null
)

/** Workflow names used by [WorkflowContext.workflowName]. */
object WorkflowNames {
    const val KEY_PROGRAMMING = "key-programming"
    const val IMMOBILIZER_ALIGNMENT = "immobilizer-alignment"
    const val ANTI_THEFT_RECOVERY = "anti-theft-recovery"
}

/**
 * The ECUs the app already knows, from the module list in
 * SecurityProtocol.globalModuleClear. Response IDs are the modules'
 * CAN IDs as listed there; request IDs are derived with the same
 * rule as SecurityProtocol.requestHeaderForResponseId
 * (response 0x18DA<ECU>F1 → request 0x18DAF1<ECU>).
 */
object KnownEcus {
    val ENGINE = EcuReference(
        id = "ECM", name = "Engine Control Module",
        requestId = 0x18DAF100, responseId = 0x18DA00F1, role = EcuRole.ENGINE
    )
    val BODY_CONTROL = EcuReference(
        id = "BCM", name = "Body Control Module",
        requestId = 0x18DAF1EC, responseId = 0x18DAECF1, role = EcuRole.BODY_CONTROL
    )
    val TRANSMISSION = EcuReference(
        id = "TCM", name = "Transmission Control Module",
        requestId = 0x18DAF110, responseId = 0x18DA10F1, role = EcuRole.TRANSMISSION
    )
    val ABS = EcuReference(
        id = "ABS", name = "Anti-lock Braking System",
        requestId = 0x18DAF131, responseId = 0x18DA31F1, role = EcuRole.ABS
    )
    val SRS = EcuReference(
        id = "SRS", name = "Airbag Control Module",
        requestId = 0x18DAF171, responseId = 0x18DA71F1, role = EcuRole.SRS
    )

    /**
     * Every ECU the app knows how to address. The PDF's multi-ECU
     * list is PCM (= ENGINE / ECM here), TCM, ABS, SRS, BCM.
     * Gateway has no CAN id in the app, so it is not listed and
     * not probed — see VehicleDiscovery.
     */
    val all: List<EcuReference> = listOf(ENGINE, TRANSMISSION, ABS, SRS, BODY_CONTROL)

    /** A fresh workflow id for [WorkflowContext.workflowId]. */
    fun newWorkflowId(): String = UUID.randomUUID().toString()
}
