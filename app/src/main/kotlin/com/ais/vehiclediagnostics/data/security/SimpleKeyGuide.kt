package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.data.local.VaultCrypto
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * SimpleKeyGuide: picture-book layer over [OnboardKeyProcedures].
 *
 * Only manufacturer-published onboard procedures are offered
 * (GM / Ford / Chrysler / Mazda — see docs/onboard-key-procedures.md).
 * Brought-in Toyota / Nissan / Hyundai-Kia sequences were research-
 * checked Dec 12, 2026 and NOT included: the Nissan six-insertions
 * sequence programs remote buttons only, not the immobilizer chip;
 * Hyundai's own manual sends smart-key registration to the dealer;
 * Toyota transponder registration is era/model-specific with no
 * single owner procedure. Those makes get an honest locksmith
 * answer instead of a guess. See docs/simple-key-guide.md.
 */
@Singleton
class SimpleKeyGuide @Inject constructor(
    @ApplicationContext private val context: Context
) {
    sealed class Guide {
        data class Pictures(
            val vehicleName: String,
            val procedures: List<OnboardKeyProcedures.Procedure>
        ) : Guide()
        data class NeedsLocksmith(val vehicleName: String, val why: String) : Guide()
    }

    fun guideFor(oem: VehicleOem): Guide {
        val brand = friendlyName(oem)
        val ids = when (oem) {
            VehicleOem.GM -> listOf("gm-add-key", "gm-30min-relearn")
            VehicleOem.FORD -> listOf("ford-add-key", "ford-intelligent-access")
            VehicleOem.STELLANTIS -> listOf("chrysler-add-key")
            VehicleOem.MAZDA -> listOf("mazda-add-key", "ford-add-key")
            else -> emptyList()
        }
        val procs = ids.mapNotNull { OnboardKeyProcedures.byId(it) }
        if (procs.isNotEmpty()) return Guide.Pictures(brand, procs)
        val why = when (oem) {
            VehicleOem.TOYOTA ->
                "Toyota keys need a locksmith or dealer tool to add. " +
                    "The door-and-key tricks online mostly program remote buttons, not the chip that starts the car."
            VehicleOem.NISSAN ->
                "Nissan keys need a locksmith or dealer tool to add. " +
                    "The key-in-and-out trick only programs remote buttons — the chip that starts the car still needs a tool."
            VehicleOem.HYUNDAI_KIA ->
                "Hyundai and Kia smart keys need a dealer or locksmith tool to add — " +
                    "the owner's manual says so too."
            VehicleOem.HONDA ->
                "Honda keys need a locksmith or the dealer to add a new one."
            else ->
                "We don't have a do-it-yourself way for $brand yet. A locksmith can do it in minutes."
        }
        return Guide.NeedsLocksmith(brand, why)
    }

    /** Giant picture for a step, picked from what the step asks. */
    fun iconFor(step: OnboardKeyProcedures.Step): String {
        val t = (step.title + " " + step.detail).lowercase()
        return when {
            step.timerSeconds != null && step.timerSeconds >= 60 -> "⏱️"
            "test" in t || "start the engine" in t || "start it" in t -> "🚗"
            "slot" in t -> "🎒"
            "check" in t || "cut" in t || "prep" in t || "set up" in t -> "🔎"
            "off" in t && "out" in t -> "🔄"
            "new key" in t -> "🆕"
            "working key" in t || "valid key" in t -> "🔑"
            "more keys" in t || "extra" in t -> "➕"
            else -> "🔑"
        }
    }

    /**
     * Local evidence log: did the car actually start with the new
     * key? Stored on-device only (SharedPreferences), never uploaded.
     * This is how a procedure earns trust per vehicle over time.
     */
    fun recordOutcome(procedureId: String, vin: String, started: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val line = listOf(
            System.currentTimeMillis().toString(),
            procedureId,
            vin.uppercase(),
            if (started) "started" else "did-not-start"
        ).joinToString("|")
        val existing = readOutcomes(prefs)
        // Lines contain VINs: encrypted at rest, legacy set migrated.
        if (VaultCrypto.writeEncryptedPref(
                prefs, KEY_OUTCOMES_ENC, (existing + line).joinToString("\n")
            )) {
            prefs.edit().remove(KEY_OUTCOMES).apply()
        }
    }

    private fun readOutcomes(
        prefs: android.content.SharedPreferences
    ): Set<String> {
        VaultCrypto.readEncryptedPref(prefs, KEY_OUTCOMES_ENC)?.let {
            return it.lines().filter { line -> line.isNotBlank() }.toSet()
        }
        return prefs.getStringSet(KEY_OUTCOMES, emptySet()) ?: emptySet()
    }

    fun outcomeCount(): Int =
        readOutcomes(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        ).size

    fun friendlyName(oem: VehicleOem): String = when (oem) {
        VehicleOem.GM -> "your GM car"
        VehicleOem.FORD -> "your Ford"
        VehicleOem.STELLANTIS -> "your Chrysler, Dodge, Ram or Jeep"
        VehicleOem.TOYOTA -> "your Toyota"
        VehicleOem.HONDA -> "your Honda"
        VehicleOem.NISSAN -> "your Nissan"
        VehicleOem.VW -> "your Volkswagen"
        VehicleOem.AUDI -> "your Audi"
        VehicleOem.BMW -> "your BMW"
        VehicleOem.HYUNDAI_KIA -> "your Hyundai or Kia"
        VehicleOem.VOLVO -> "your Volvo"
        VehicleOem.MAZDA -> "your Mazda"
        VehicleOem.SUBARU -> "your Subaru"
        VehicleOem.MERCEDES -> "your Mercedes"
        VehicleOem.FERRARI -> "your Ferrari"
        VehicleOem.MASERATI -> "your Maserati"
        VehicleOem.GENERIC -> "this car"
    }

    companion object {
        private const val PREFS = "simple_key_guide"
        private const val KEY_OUTCOMES = "outcomes"
        private const val KEY_OUTCOMES_ENC = "outcomes_enc"
    }
}
