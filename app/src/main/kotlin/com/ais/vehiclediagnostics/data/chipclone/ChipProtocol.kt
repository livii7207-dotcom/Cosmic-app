package com.ais.vehiclediagnostics.data.chipclone

/**
 * Chip Kit cloning — NOT AVAILABLE, gated in the PR2 merge.
 *
 * The default-branch version shipped an invented BLE protocol
 * (placeholder service/characteristic UUIDs and opcodes) wired to a
 * simulator that always reported a successful copy. That is a
 * cloning claim with no hardware behind it, so it is dropped:
 * no UUIDs, no opcodes, no chip families, no simulator.
 *
 * Cloning copies a physical key's transponder chip onto a blank
 * and needs a dedicated cloner device to read the key itself — an
 * OBD adapter talks to the car, not the key, so it cannot clone.
 * This may only return when real cloner hardware, its real
 * protocol, and end-to-end write-verify on real keys exist.
 */
object ChipKitAvailability {
    const val AVAILABLE: Boolean = false
    const val REASON: String =
        "Chip copying isn't available in Cosmic yet. It needs a " +
            "dedicated cloner device to read your physical key — " +
            "the OBD adapter talks to the car, not the key, so it " +
            "can't copy a chip by itself."
}

class ChipKitException(message: String) : Exception(message)
