package com.ais.vehiclediagnostics.data.security

import com.ais.vehiclediagnostics.data.obd.OBDRepository
import javax.inject.Inject
import javax.inject.Singleton

sealed class GmProgramResult {
    data object Success : GmProgramResult()
    data object NeedsSlowMode : GmProgramResult()
    data class Failed(val why: String) : GmProgramResult()
}

@Singleton
class GmKeyProgrammer @Inject constructor(
    private val obdRepository: OBDRepository,
    private val oracle: SeedKeyOracle,
) {
    suspend fun programAdditionalKey(
        swapKeysNow: suspend () -> Unit
    ): GmProgramResult {
        return try {
            val seedResponse = obdRepository.sendCommand("27 03")
            val seed = parseSeed(seedResponse, 0x03)
                ?: return GmProgramResult.Failed(
                    "Couldn't read a valid security seed from the car."
                )

            val key = oracle.keyFor(
                oem = "GM",
                module = "24B",
                secLevel = 0x03,
                seedHex = seed,
                send = { cmd -> obdRepository.sendCommand(cmd) },
                startSession = { obdRepository.sendCommand("10 03") },
                endSession = { runCatching { obdRepository.sendCommand("10 01") } },
            ) ?: return GmProgramResult.Failed(
                "The car uses math we haven't learned yet — teach it in Seed Cracker."
            )

            val auth = obdRepository.sendCommand("27 04 $key")
            val cleanAuth = auth.uppercase().replace(" ", "")
            if (!cleanAuth.contains("6704")) {
                return GmProgramResult.Failed("Security access was rejected by the car.")
            }

            swapKeysNow()
            GmProgramResult.Success
        } catch (e: Exception) {
            GmProgramResult.Failed(e.message ?: "Key programming failed.")
        }
    }

    private fun parseSeed(response: String, secLevel: Int): String? {
        val clean = response
            .replace(" ", "")
            .replace("\r", "")
            .replace("\n", "")
            .replace(">", "")
            .uppercase()
        val prefix = "67%02X".format(secLevel)
        val idx = clean.indexOf(prefix)
        if (idx < 0) return null
        return clean.substring(idx + prefix.length)
            .takeWhile { it.isDigit() || it in 'A'..'F' }
            .ifEmpty { null }
    }
}

