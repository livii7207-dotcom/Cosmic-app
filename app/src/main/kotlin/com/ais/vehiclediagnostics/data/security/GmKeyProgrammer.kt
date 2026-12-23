package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.data.obd.OBDRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

sealed class GmProgramResult {
    data object Success : GmProgramResult()
    data object NeedsSlowMode : GmProgramResult()
    data class Failed(val why: String) : GmProgramResult()
}

/**
 * GM turn-key security access, finished against the documented
 * in-code transform only (BuiltInKnowns GM module 24B, level 03:
 * seed 27 03 -> key 27 04), or against one known GM 16-bit
 * algorithm entry supplied by the caller (see [GmSeedKey16]).
 * No cracker, no on-car brute force, no trying entries until one
 * works, no backdoor/raw key. Security access only — key learning
 * is the GM onboard procedure, and success/credit require the
 * new-key-alone test in the workflow. Session is always returned
 * to default (10 01) in finally, including on cancellation.
 */
@Singleton
class GmKeyProgrammer @Inject constructor(
    private val obdRepository: OBDRepository,
) {
    suspend fun programAdditionalKey(
        swapKeysNow: suspend () -> Unit,
        algorithmEntryHex: String? = null,
    ): GmProgramResult {
        // One known algorithm entry wins when the caller supplies it;
        // an entry that does not parse stops here, before any command
        // reaches the car. Without an entry, the documented in-code
        // transform is used exactly as before.
        if (algorithmEntryHex != null &&
            GmSeedKey16.parseEntry(algorithmEntryHex) == null
        ) {
            return GmProgramResult.Failed(
                "GM algorithm entry is not a valid 12/13-byte entry. " +
                    "Nothing was sent to the car. No credit was used."
            )
        }
        val transform = if (algorithmEntryHex != null) null else
            BuiltInKnowns.buildProfiles(nowEpochMs = 0L)
                .firstOrNull { it.oem == "GM" && it.module == "24B" && it.secLevelHex == "03" }
                ?.transform
                ?: return GmProgramResult.Failed(
                    "GM documented security math is missing from this build. No credit was used."
                )
        return try {
            val session = clean(obdRepository.sendCommand("10 03"))
            if (!session.contains("5003")) {
                return GmProgramResult.Failed("Could not enter extended session. No credit was used.")
            }
            val seedHex = parseSeed(obdRepository.sendCommand("27 03"), 0x03)
                ?: return GmProgramResult.Failed(
                    "Couldn't read a valid security seed from the car. No credit was used."
                )
            if (seedHex.all { it == '0' }) {
                // Already unlocked at this level.
                swapKeysNow()
                return GmProgramResult.Success
            }
            val seed = seedHex.hexToByteArray()
            val expectedBytes = transform?.widthBytes ?: 2
            if (seed.size != expectedBytes) {
                return GmProgramResult.Failed(
                    "GM seed was ${seed.size} bytes; documented math expects " +
                        "$expectedBytes. No guessed key was sent. No credit was used."
                )
            }
            val keyBytes = if (algorithmEntryHex != null) {
                GmSeedKey16.calculateKey(seed, algorithmEntryHex)
                    ?: return GmProgramResult.Failed(
                        "GM algorithm entry could not produce a key. " +
                            "No guessed key was sent. No credit was used."
                    )
            } else {
                transform!!.apply(seed)
            }
            val key = keyBytes.toHexString()
            val auth = clean(obdRepository.sendCommand("27 04 $key"))
            if (!auth.contains("6704")) {
                return GmProgramResult.Failed(
                    "Security access was rejected by the car. No credit was used."
                )
            }
            swapKeysNow()
            GmProgramResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GmProgramResult.Failed(e.message ?: "Key programming failed. No credit was used.")
        } finally {
            runCatching { obdRepository.sendCommand("10 01") }
        }
    }

    private fun clean(response: String): String =
        response.replace(" ", "").replace("\r", "").replace("\n", "")
            .replace(">", "").uppercase()

    private fun parseSeed(response: String, secLevel: Int): String? {
        val clean = clean(response)
        val prefix = "67%02X".format(secLevel)
        val idx = clean.indexOf(prefix)
        if (idx < 0) return null
        return clean.substring(idx + prefix.length)
            .takeWhile { it.isDigit() || it in 'A'..'F' }
            .ifEmpty { null }
    }
}
