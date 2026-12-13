package com.ais.vehiclediagnostics.data.security

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * SmartKey Engine B — GM fast key programming ("tap → done"). Sits on top of
 * [UdsClient] and tries to register a new key directly over diagnostics in
 * under a minute. Cars that don't support fast learn (or whose seed/key math
 * isn't verified yet) fall through to the existing timed [SimpleKeyGuide]
 * flow — the button never dead-ends.
 *
 * UI must never show jargon from anything in this file.
 */
sealed class ProgramOutcome {
    /** Fast path worked: key registered in ~[elapsedSeconds]. */
    data class FastSuccess(val elapsedSeconds: Int) : ProgramOutcome()

    /** Car doesn't support fast learn (or we couldn't prove it does) — fall back to the timed guide. */
    data class NeedsTimerFallback(val vehicleName: String) : ProgramOutcome()

    /** Car answered but actively refused; timer guide remains available as a retry. */
    data class Failure(val friendly: String) : ProgramOutcome()
}

interface KeyProgrammingStrategy {
    /**
     * The whole "tap → done" experience. Must return an outcome for expected
     * car-says-no cases — never throw for those.
     */
    suspend fun addKey(vin: String, vehicleName: String): ProgramOutcome
}

@Singleton
class GmKeyProgrammingStrategy @Inject constructor(
    private val uds: UdsClient
) : KeyProgrammingStrategy {

    // GM module addressing — standard passenger-car GMLAN values.
    // TODO(reference-car): verify on one real car; extend as needed.
    private val candidateTargets = listOf("7E0", "7E1", "24B")
    private val candidateSessions = listOf("10 03", "10 60")
    private val learnRoutineIds = listOf("20 03", "20 02")

    override suspend fun addKey(vin: String, vehicleName: String): ProgramOutcome {
        for (target in candidateTargets) {
            for (session in candidateSessions) {
                cleanUp()
                delay(600)
                when (val result = tryFastPath(target, session)) {
                    is ProgramOutcome.FastSuccess,
                    is ProgramOutcome.Failure -> return result
                    is ProgramOutcome.NeedsTimerFallback -> { /* keep trying other targets */ }
                }
            }
        }
        cleanUp()
        // Car answered on no channel with fast learn, or nothing responded
        // in a fast-path-compatible way — the timer guide is the right path.
        return ProgramOutcome.NeedsTimerFallback(vehicleName)
    }

    private suspend fun tryFastPath(target: String, session: String): ProgramOutcome =
        withTimeoutOrNull(45_000) { attemptFastPath(target, session) }
            ?: ProgramOutcome.NeedsTimerFallback("")

    private suspend fun attemptFastPath(target: String, session: String): ProgramOutcome {
        try {
            uds.target(target)
            uds.raw(session)
            delay(300)

            // 1) Security access: 27 03 (seed), derive, 27 04 (key)
            val seedResp = uds.raw("27 03")
            val seed = payloadAfterPositive(seedResp, "6703")
                ?: return ProgramOutcome.NeedsTimerFallback("") // car answered but no security access here
            val key = OemSeedKeyCalculator.gmSecurityKey(seed)
                ?: return ProgramOutcome.NeedsTimerFallback("")
            val keyResp = uds.raw("27 04 $key")
            if (!keyResp.replace(" ", "").contains("6704")) {
                return ProgramOutcome.NeedsTimerFallback("")
            }
            delay(250)

            // 2) Key-learn routine: try known routine IDs, poll for completion.
            val poll = startLearnAndPoll()
            if (poll != null) return poll

            return ProgramOutcome.NeedsTimerFallback("")
        } catch (e: UdsException) {
            cleanUp()
            return ProgramOutcome.Failure("The car said no to the quick way. The careful way still works!")
        } catch (e: Exception) {
            cleanUp()
            return ProgramOutcome.NeedsTimerFallback("")
        } finally {
            // ALWAYS leave default session so the ECU is never stuck.
            runCatching { uds.raw("10 01") }
        }
    }

    /**
     * Starts the learn routine and polls up to ~20 s for completion.
     * Returns FastSuccess on a positive completed response, NeedsTimerFallback
     * on rejection, or null if no routine ID worked on this target.
     */
    private suspend fun startLearnAndPoll(): ProgramOutcome? {
        var anyRoutineStarted = false
        for (rid in learnRoutineIds) {
            val startResp = runCatching { uds.raw("31 01 $rid") }.getOrNull() ?: continue
            val startClean = clean(startResp) ?: continue
            if (startClean.startsWith("71")) { anyRoutineStarted = true; break }
            // 7F = negative response → try next routine id
        }
        if (!anyRoutineStarted) return null

        repeat(20) { i ->
            delay(1_000)
            val pollResp = runCatching { uds.raw("31 01 ${learnRoutineIds[0]}") }.getOrNull()
            val pollClean = pollResp?.let { clean(it) } ?: return@repeat
            if (pollClean.startsWith("71") && pollClean.endsWith("00")) {
                return ProgramOutcome.FastSuccess(elapsedSeconds = i + 1)
            }
            if (!pollClean.startsWith("71") && pollClean.isNotEmpty()) {
                // routine aborted by car — nonzero/unsupported status
                return ProgramOutcome.NeedsTimerFallback("")
            }
        }
        return ProgramOutcome.NeedsTimerFallback("")
    }

    /** ALWAYS exit diagnostics cleanly. */
    private suspend fun cleanUp() {
        runCatching { uds.raw("10 01") }
    }

    private fun clean(response: String): String? {
        val s = response.replace(" ", "")
            .replace("\r", "").replace("\n", "").replace(">", "").uppercase()
        if (s.isEmpty() || s.contains("NODATA") || s.contains("UNABLE") || s.contains("CANERROR")) {
            return null
        }
        return s
    }

    private fun payloadAfterPositive(response: String, prefix: String): String? {
        val s = clean(response) ?: return null
        val idx = s.indexOf(prefix.uppercase())
        if (idx < 0) return null
        return s.substring(idx + prefix.length)
            .takeWhile { it.isDigit() || it in 'A'..'F' }
            .ifEmpty { null }
    }
}

/**
 * Coordinator: fast path first, timer guide fallback. UI calls only this.
 * Future OEM strategies (Nissan, Toyota, Hyundai) plug in here.
 */
@Singleton
class KeyProgrammingOrchestrator @Inject constructor(
    private val gm: GmKeyProgrammingStrategy
) {
    /** Returns the fast outcome, or null meaning "run the timed guide steps". */
    suspend fun addKey(oem: VehicleOem, vin: String, vehicleName: String): ProgramOutcome? {
        val strategy: KeyProgrammingStrategy? = when (oem) {
            VehicleOem.GM -> gm
            else -> null // future: nissan, toyota, hyundai strategies plug in here
        }
        return strategy?.addKey(vin, vehicleName)
    }
}
