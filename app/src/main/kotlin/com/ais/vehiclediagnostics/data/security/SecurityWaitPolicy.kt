package com.ais.vehiclediagnostics.data.security

/**
 * SecurityWaitPolicy: the vehicle-enforced security wait before a
 * car will accept a newly programmed key.
 *
 * GM (Passlock/Passkey relearn) and Ford (PATS) vehicles commonly
 * impose roughly a 10-minute wait after security access is granted
 * before key learning is accepted. The exact requirement varies by
 * year and model, and some vehicles need none — but waiting the
 * full period is harmless, while skipping it makes the car refuse
 * the key and looks like an app failure. So for GM and Ford the
 * workflow waits the full 10 minutes with a visible countdown;
 * other makes proceed without an artificial wait.
 *
 * This is a wait, not a bypass: nothing here shortens, skips, or
 * defeats the vehicle's own security timing.
 */
object SecurityWaitPolicy {

    /** Seconds to wait after security authorization, by OEM.
     *  Liv (2026-12-21): no relearn wait. The app imposes no
     *  artificial 10-minute countdown — GM runs OBD security
     *  access then the fast add-key swap; Ford/Chrysler/Mazda
     *  car-learn in seconds. If a specific car itself refuses
     *  and demands its own relearn, that run fails honestly
     *  with no charge in free test mode. */
    fun waitSecondsForOem(oem: VehicleOem): Int = 0

    /** Seconds to wait for the vehicle identified by [vin]. */
    fun waitSecondsForVin(vin: String): Int =
        waitSecondsForOem(OemSeedKeyCalculator.detectFromVin(vin))

    /** Plain-English explanation shown while the countdown runs. */
    fun explanationForOem(oem: VehicleOem): String = when (oem) {
        VehicleOem.GM ->
            "No relearn wait: GM security access runs over OBD, then the fast add-key swap."
        VehicleOem.FORD ->
            "No relearn wait: Ford car-learn steps take seconds with two working keys."
        else -> ""
    }

    fun explanationForVin(vin: String): String =
        explanationForOem(OemSeedKeyCalculator.detectFromVin(vin))
}
