package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.domain.model.IgnitionState
import com.ais.vehiclediagnostics.domain.model.KeyPinState

/**
 * KeyType: the two kinds of car key the app can program.
 *
 * - TRANSPONDER: a physical key with a chip, turned in an ignition
 *   cylinder. The car has a key-in-ignition switch (Key Pin).
 * - PUSH_START: a proximity smart fob for a push-button-start car.
 *   There is no ignition cylinder and no key pin — the fob is woken by
 *   holding it against the start button. The bus sequence to learn one
 *   is the same skeleton as a transponder key (extended session →
 *   seed-key → learning routine); see SecurityProtocol.
 */
enum class KeyType(val displayName: String) {
    TRANSPONDER("Transponder key (turn in ignition)"),
    PUSH_START("Push-to-start smart fob"),
    UNKNOWN("Key type unknown")
}

/**
 * Best-effort detection from the BCM readings the app already takes.
 * This is a hint, not a certainty — the user picks the key type in the
 * pay-per-key flow and the picker wins over this guess.
 *
 * - A key-in-ignition switch reporting PRESENT means there is a
 *   cylinder, so it is a transponder key.
 * - Ignition ON/START with NO key in the cylinder means the car started
 *   without a physical key in a switch — consistent with push-to-start.
 * - Anything else: unknown.
 */
fun detectKeyType(ignitionState: IgnitionState, keyPinState: KeyPinState): KeyType =
    when {
        keyPinState == KeyPinState.PRESENT -> KeyType.TRANSPONDER
        keyPinState == KeyPinState.NOT_PRESENT &&
            (ignitionState == IgnitionState.ON || ignitionState == IgnitionState.START) ->
            KeyType.PUSH_START
        else -> KeyType.UNKNOWN
    }
