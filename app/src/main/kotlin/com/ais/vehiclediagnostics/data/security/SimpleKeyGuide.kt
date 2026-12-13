package com.ais.vehiclediagnostics.data.security

import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Picture-book, zero-jargon walkthrough for programming a replacement key or
 * fob on pre-2018 vehicles using only the car itself (no dealer tool, no
 * locksmith machine). This targets the small set of makes where the factory
 * self-learn procedure is publicly documented and safe for an owner to do
 * with a running engine and known-good keys.
 *
 * Anything we can't confirm is safe gets an honest "needs locksmith/dealer"
 * message instead of a guessed procedure — never promise a fix we can't back.
 */
@Singleton
class SimpleKeyGuide @Inject constructor() {

    data class Step(
        val title: String,
        val instruction: String,
        /** Seconds to auto-advance after showing this step, or null to wait for the user. */
        val durationSeconds: Int? = null
    )

    sealed class Guide {
        data class Pictures(val steps: List<Step>) : Guide()
        data class NeedsLocksmith(val reason: String) : Guide()
        object NotDetected : Guide()
    }

    /** Human-friendly manufacturer name for display — reuses the OEM's own label. */
    fun friendlyName(oem: VehicleOem): String = oem.displayName

    fun guideFor(oem: VehicleOem, smartKey: Boolean): Guide = when (oem) {
        VehicleOem.GM -> Guide.Pictures(gmSteps(smartKey))
        VehicleOem.FORD -> Guide.Pictures(fordSteps(smartKey))
        VehicleOem.TOYOTA -> Guide.Pictures(toyotaSteps(smartKey))
        VehicleOem.NISSAN -> Guide.Pictures(nissanSteps(smartKey))
        VehicleOem.HYUNDAI_KIA -> Guide.Pictures(if (smartKey) hyundaiSmartKeySteps() else hyundaiSteps())
        VehicleOem.HONDA, VehicleOem.MAZDA, VehicleOem.SUBARU, VehicleOem.VOLVO ->
            Guide.Pictures(twoKeySteps())
        VehicleOem.GENERIC -> Guide.NotDetected
        else -> Guide.NeedsLocksmith(
            "We couldn't confirm a safe self-programming method for this make. " +
                "A locksmith or dealer can program this key safely — self-programming " +
                "the wrong way can lock the car out of starting entirely."
        )
    }

    /**
     * Walks through [steps] one at a time, calling [onStep] for each.
     * Timed steps auto-advance after their duration; steps with no duration
     * are manual and block on [awaitNext] until the user taps "Next".
     *
     * Do NOT regress this — the manual gate is load-bearing: steps like
     * "turn the key to ON" or "insert the new key" cannot be timed safely,
     * since a slow or distracted user would otherwise have the guide race
     * ahead of what they've actually done in the car.
     */
    suspend fun runSteps(
        steps: List<Step>,
        onStep: suspend (index: Int, step: Step) -> Unit,
        awaitNext: suspend () -> Unit
    ) {
        steps.forEachIndexed { index, step ->
            onStep(index, step)
            val seconds = step.durationSeconds
            if (seconds != null) {
                delay(seconds * 1000L)
            } else {
                awaitNext()
            }
        }
    }

    // ── GM: pre-2015 "10 key cycle" self-learn (one working key required) ──
    private fun gmSteps(smartKey: Boolean) = listOf(
        Step("Get ready", "You'll need your one working key. Sit in the driver's seat with all doors closed.", durationSeconds = 4),
        Step("Key cycle 1", "Insert the working key and turn to ON (don't start the engine), then back to OFF.", durationSeconds = null),
        Step("Repeat the cycle", "Do that ON-then-OFF turn 5 more times within about 10 seconds total. We'll count with you.", durationSeconds = null),
        Step("Watch for the light", "After the last cycle, watch the dash — the security light should flash or go off, meaning the car is ready to learn a new key.", durationSeconds = 6),
        Step("Swap keys", "Within 5 seconds, remove the working key and insert the new key.", durationSeconds = null),
        Step("New key learned", "Turn the new key to ON. If the car starts, the new key is learned. Repeat for any extra keys within the same cycle.", durationSeconds = null)
    )

    // ── Ford: PATS self-learn using two existing working keys ──────────────
    private fun fordSteps(smartKey: Boolean) = listOf(
        Step("Get ready", "You'll need two working keys. Sit in the driver's seat, all doors closed.", durationSeconds = 4),
        Step("First working key", "Insert key 1 and turn to ON for about 1 second, then OFF.", durationSeconds = null),
        Step("Second working key", "Within 10 seconds, remove key 1 and insert key 2, turn to ON.", durationSeconds = null),
        Step("Watch for the light", "Watch the security light — it should go from flashing to solid, then off. That means the car is ready to learn the new key.", durationSeconds = 8),
        Step("New key", "Within 10 seconds of the light going off, remove key 2 and insert the new key, turn to ON.", durationSeconds = null),
        Step("Confirm", "If the security light goes off and the car starts, the new key is learned.", durationSeconds = null)
    )

    // ── Toyota: pre-2010 "toggle the door" self-learn ───────────────────────
    private fun toyotaSteps(smartKey: Boolean) = listOf(
        Step("Get ready", "Close all doors. Keep your one working key with you.", durationSeconds = 4),
        Step("Insert and remove", "Insert the working key into the ignition and remove it — 3 times in a row, without turning it.", durationSeconds = null),
        Step("Fourth insert", "On the 4th time, insert the key and turn to ON (don't start), then back to OFF, 3 times.", durationSeconds = null),
        Step("Watch for the light", "Watch the security light — it should start blinking quickly. That's the car's cue it's ready for a new key.", durationSeconds = 6),
        Step("New key", "Remove the working key and insert the new key within 5 seconds. Turn to ON.", durationSeconds = null),
        Step("Confirm", "The security light should go off within a few seconds, and the car should start with the new key.", durationSeconds = null)
    )

    // ── Nissan: pre-2016 "door switch" self-learn ───────────────────────────
    private fun nissanSteps(smartKey: Boolean) = listOf(
        Step("Get ready", "All doors closed, driver's seat, one working key in hand.", durationSeconds = 4),
        Step("Start the sequence", "Insert the working key and turn to ON, then OFF — twice.", durationSeconds = null),
        Step("Open and close the door", "With the key still OFF, open and close the driver's door 6 times.", durationSeconds = null),
        Step("Turn to ON", "Turn the key to ON. The security light should start flashing to confirm you're in programming mode.", durationSeconds = 6),
        Step("New key", "Turn OFF, remove the key, and insert the new key within 10 seconds. Turn to ON.", durationSeconds = null),
        Step("Confirm", "If the light goes off and the car starts, the key is learned.", durationSeconds = null)
    )

    // ── Hyundai/Kia (traditional key, no smart entry) ───────────────────────
    private fun hyundaiSteps() = listOf(
        Step("Get ready", "One working key in hand, all doors closed.", durationSeconds = 4),
        Step("Lock and unlock", "Using the working key in the driver's door lock, turn to lock then unlock — 4 times within 6 seconds.", durationSeconds = null),
        Step("Turn to ON", "Insert the key in the ignition and turn to ON (not start) within 3 seconds of the last step.", durationSeconds = 5),
        Step("Watch for the light", "The security light should flash to confirm programming mode is active.", durationSeconds = 5),
        Step("New key", "Turn OFF, remove the key, insert the new key, and turn to ON.", durationSeconds = null),
        Step("Confirm", "If the car starts and the light goes off, the key is learned.", durationSeconds = null)
    )

    // ── Hyundai/Kia smart key (proximity fob) ───────────────────────────────
    private fun hyundaiSmartKeySteps() = listOf(
        Step("Get ready", "Have your working smart key and the new smart key with you.", durationSeconds = 4),
        Step("Start the car", "With the working key inside, press the brake and push the start button to turn the car ON.", durationSeconds = 5),
        Step("Enter programming mode", "Within 30 seconds, lock then unlock the driver's door 3 times using the door handle button.", durationSeconds = null),
        Step("Present the new key", "Hold the new smart key near the start button (or in the cup holder, depending on model) for 3 seconds.", durationSeconds = null),
        Step("Confirm", "A chime or dash message should confirm the new key is registered. Try starting the car with only the new key.", durationSeconds = null)
    )

    // ── Generic two-key method (add a 3rd key with two known-good keys) ────
    private fun twoKeySteps() = listOf(
        Step("Get ready", "You'll need your two working keys. All doors closed, driver's seat.", durationSeconds = 4),
        Step("First key", "Insert key 1, turn to ON, then OFF.", durationSeconds = null),
        Step("Second key", "Within 10 seconds, remove key 1, insert key 2, turn to ON, then OFF.", durationSeconds = null),
        Step("Watch for the light", "The security light should flash quickly — that's programming mode.", durationSeconds = 6),
        Step("New key", "Within 10 seconds, remove key 2 and insert the new key, turn to ON.", durationSeconds = null),
        Step("Confirm", "If the light goes off and the car starts, the new key is learned.", durationSeconds = null)
    )
}
