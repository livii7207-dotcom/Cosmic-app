package com.ais.vehiclediagnostics.data.security

import javax.inject.Inject
import javax.inject.Singleton

/** Result of a fast-mode GM key programming attempt. */
sealed class GmProgramResult {
    data object Success : GmProgramResult()

    /** No validated fast path — UI must use the onboard timed guide. */
    data object NeedsSlowMode : GmProgramResult()
    data class Failed(val why: String) : GmProgramResult()
}

/**
 * GM "Engine B" fast programming — GATED OFF in the PR2 merge.
 *
 * The default-branch version tried GMLAN address/session tables with
 * a placeholder XOR seed-key (OemSeedKeyCalculator.gmKeyFromSeed),
 * an invented key-learn write/routine (2E FE B5 / 31 01 02 03) and
 * an invented status DID (22 40 A0), and reported Success on any
 * 62 40 A0 response. None of that was validated on a real car, so
 * none of it is run: sending a guessed key can waste security
 * attempts and lock a module, and a guessed routine is not key
 * programming.
 *
 * This class therefore refuses every attempt and sends nothing to
 * the car. GM owners get the verified onboard procedures instead
 * (gm-add-key / gm-30min-relearn in [OnboardKeyProcedures]).
 * A fast path may only return here as a [ValidatedKeyProfile]
 * proven end-to-end on a real vehicle, with the new key recognized.
 */
@Singleton
class GmKeyProgrammer @Inject constructor() {

    /**
     * Always [GmProgramResult.NeedsSlowMode]. [swapKeysNow] is never
     * invoked and no diagnostic command is sent.
     */
    suspend fun programAdditionalKey(
        swapKeysNow: suspend () -> Unit
    ): GmProgramResult {
        // Deliberately unused: no validated GM profile exists yet.
        return GmProgramResult.NeedsSlowMode
    }
}
