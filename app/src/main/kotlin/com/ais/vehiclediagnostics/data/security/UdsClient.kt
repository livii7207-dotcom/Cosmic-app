package com.ais.vehiclediagnostics.data.security

import javax.inject.Inject
import javax.inject.Singleton

/** Thrown when a diagnostic request is refused before it is sent. */
class UdsException(message: String) : Exception(message)

/**
 * UDS helper from the default branch — GATED OFF in the PR2 merge.
 *
 * Its only caller was the unvalidated GM fast-programming path
 * (see [GmKeyProgrammer]). Raw UDS access with guessed addresses,
 * security levels or routine IDs must not reach a car, so [target]
 * and [raw] refuse instead of sending. Validated work goes through
 * [SecurityProtocol] / [ValidatedKeyProfiles], which already gate
 * enrollment on a proven profile (currently none).
 */
@Singleton
class UdsClient @Inject constructor() {

    suspend fun target(canHeader: String): Nothing =
        throw UdsException(
            "Raw UDS addressing is disabled: no validated key profile " +
                "exists for this car yet, so Cosmic will not send " +
                "unproven diagnostic commands to it."
        )

    suspend fun raw(command: String): Nothing =
        throw UdsException(
            "Raw UDS commands are disabled: no validated key profile " +
                "exists for this car yet, so Cosmic will not send " +
                "unproven diagnostic commands to it."
        )
}
