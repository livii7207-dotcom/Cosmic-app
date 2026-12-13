package com.ais.vehiclediagnostics.data.security

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay

/** Result of a fast-mode GM key programming attempt. */
sealed class GmProgramResult {
    data object Success : GmProgramResult()

    /** Car demanded the slow path (e.g. no working key learned) — UI should fall back to Engine A. */
    data object NeedsSlowMode : GmProgramResult()
    data class Failed(val why: String) : GmProgramResult()
}

/**
 * GM Engine B: direct immobilizer key programming (add-a-key) over the OBD adapter.
 * Requires exactly ONE working key in the ignition, in ON position, at start.
 *
 * If anything is uncertain, returns NeedsSlowMode so the UI can run the
 * 10-minute timer guide — never strand the user in a half-programmed state.
 */
@Singleton
class GmKeyProgrammer @Inject constructor(
    private val uds: UdsClient
) {
    class Config(
        val addresses: List<String>,
        val session: String,
        val secLevel: Int
    )

    /**
     * GMLAN variants, tried in order. TODO(reference-car): confirm against one
     * real pre-2018 GM (Chevy) on the bench; adjust/extend these tables —
     * that is the ONLY unknown in this file.
     */
    private val configs = listOf(
        Config(addresses = listOf("24B", "7E0"), session = "10 03", secLevel = 0x01),
        Config(addresses = listOf("24B", "640"), session = "10 BD", secLevel = 0x03)
    )

    /**
     * Fast add-a-key. Caller drives UI; [swapKeysNow] is invoked at the exact
     * moment the user must pull the old key and insert the NEW cut key.
     */
    suspend fun programAdditionalKey(
        swapKeysNow: suspend () -> Unit
    ): GmProgramResult {
        for (cfg in configs) {
            try {
                val result = attemptConfig(cfg, swapKeysNow)
                if (result != null) return result
                // null means "wrong table for this config" — try the next one.
            } catch (_: Exception) {
                // wrong bus/address — try next config
            } finally {
                // ALWAYS exit to default session so the ECU is never left sulking,
                // on every path through this config (success, fallback, or exception).
                finish()
            }
        }
        return GmProgramResult.NeedsSlowMode
    }

    /** Returns null to mean "this config's tables didn't match — try the next one". */
    private suspend fun attemptConfig(cfg: Config, swapKeysNow: suspend () -> Unit): GmProgramResult? {
        uds.target(cfg.addresses.first())
        uds.raw(cfg.session)
        delay(300)

        // 1) Security access: seed/key. Free — no PIN service needed.
        val seedResp = uds.raw("27 %02X".format(cfg.secLevel))
        val seed = extractAfter(seedResp, "67%02X".format(cfg.secLevel)) ?: return null
        val key = OemSeedKeyCalculator.gmKeyFromSeed(seed) ?: return null
        val keyResp = uds.raw("27 %02X".format(cfg.secLevel + 1) + " " + key)
        if (extractAfter(keyResp, "67%02X".format(cfg.secLevel + 1)) == null) return null

        delay(200)

        // 2) Learn mode ON. From here the ECU expects a new key within ~30 s.
        runCatching { uds.raw("2E FE B5 01") } // write: enable key-learn
        runCatching { uds.raw("31 01 02 03") } // routine: start key learn

        // 3) THE moment: user swaps keys. UI counts them through it.
        swapKeysNow()
        delay(5_000) // new key ON, ignition cycles settle

        // 4) Poll for new-slot confirmation.
        repeat(6) {
            val status = runCatching { uds.raw("22 40 A0") }.getOrNull() // DID: immo/key status
            val clean = status?.replace(" ", "")
            if (clean != null && clean.contains("6240A0")) {
                return GmProgramResult.Success
            }
            delay(1_500)
        }

        // Learn command went out; car didn't confirm. Don't guess.
        return GmProgramResult.NeedsSlowMode
    }

    /** ALWAYS exit to default session so the ECU is never left sulking. */
    private suspend fun finish() {
        runCatching { uds.raw("10 01") }
    }

    private fun extractAfter(resp: String, prefixHex: String): String? {
        val clean = resp.replace(" ", "").replace("\r", "").replace("\n", "")
            .replace(">", "").uppercase()
        if (clean.contains("NODATA") || clean.contains("CANERROR") || clean.contains("7F")) return null
        val idx = clean.indexOf(prefixHex.uppercase())
        if (idx < 0) return null
        return clean.substring(idx + prefixHex.length)
            .takeWhile { it.isDigit() || it in 'A'..'F' }.ifEmpty { null }
    }
}
