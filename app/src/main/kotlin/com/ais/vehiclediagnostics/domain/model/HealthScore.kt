package com.ais.vehiclediagnostics.domain.model

/**
 * Health score 0–100, computed only from real readings the app already
 * has: fault codes, the check-engine light, readiness monitors, battery
 * voltage and coolant temperature. Anything the car did not report costs
 * nothing and is shown as "not read" — never guessed.
 *
 * Keep it simple: one number, one plain verdict, and a short list of
 * exactly what cost points, behind a single "See why" tap.
 */
@androidx.compose.runtime.Immutable
data class ScoreDeduction(
    val label: String,
    val pointsLost: Int
)

@androidx.compose.runtime.Immutable
data class HealthScore(
    /** Null when no scan has run yet — the UI says so instead of scoring. */
    val score: Int?,
    val verdict: String,
    val deductions: List<ScoreDeduction> = emptyList(),
    /** What couldn't be read, when [score] is null because the scan didn't finish. */
    val missing: List<String> = emptyList()
)

object HealthScoreCalculator {

    fun compute(
        scanResult: ScanResult?,
        emissions: EmissionsStatus?,
        batteryVolts: Double?,
        coolantTempC: Double?
    ): HealthScore {
        if (scanResult == null) {
            return HealthScore(
                score = null,
                verdict = "No scan yet — connect your adapter and run a health scan."
            )
        }

        // A score needs a real scan: fault codes actually read, the
        // check-engine light actually read, and the readiness monitors
        // actually read. Anything missing means no score at all — never
        // a 100 for a car that was never properly read. Battery and
        // coolant stay optional: not reading them costs nothing.
        val missing = mutableListOf<String>()
        if (!scanResult.dtcsRead) missing.add("Fault codes")
        if (scanResult.milOn == null) missing.add("Check-engine light")
        if (emissions == null || !emissions.monitorsRead) missing.add("Emissions checks")
        if (missing.isNotEmpty()) {
            return HealthScore(
                score = null,
                verdict = "Not read yet — the scan didn't finish.",
                missing = missing
            )
        }

        val deductions = mutableListOf<ScoreDeduction>()
        var score = 100

        // ── Fault codes, grouped by how urgent they are ──
        val bySeverity = scanResult.allDTCs.groupBy { it.severity }
        var dtcLost = 0
        for ((severity, dtcs) in bySeverity) {
            val each = when (severity) {
                DTCSeverity.CRITICAL -> 25
                DTCSeverity.HIGH -> 15
                DTCSeverity.MEDIUM -> 10
                DTCSeverity.LOW -> 5
                DTCSeverity.UNKNOWN -> 5
            }
            val lost = (each * dtcs.size).coerceAtMost(50 - dtcLost).coerceAtLeast(0)
            if (lost > 0) {
                dtcLost += lost
                val word = when (severity) {
                    DTCSeverity.CRITICAL -> "serious"
                    DTCSeverity.HIGH -> "needs attention soon"
                    DTCSeverity.MEDIUM -> "worth checking"
                    DTCSeverity.LOW -> "minor"
                    DTCSeverity.UNKNOWN -> "unclear"
                }
                deductions.add(
                    ScoreDeduction(
                        "${dtcs.size} $word fault code${if (dtcs.size != 1) "s" else ""}",
                        lost
                    )
                )
            }
        }
        score -= dtcLost

        // ── Check-engine light ──
        if (scanResult.milOn == true) {
            score -= 10
            deductions.add(ScoreDeduction("Check-engine light is on", 10))
        }

        // ── Readiness monitors not finished yet ──
        val incomplete = emissions?.incompleteMonitors?.size ?: 0
        if (incomplete > 0) {
            val lost = (incomplete * 3).coerceAtMost(15)
            score -= lost
            deductions.add(
                ScoreDeduction(
                    "$incomplete emissions check${if (incomplete != 1) "s" else ""} not finished yet",
                    lost
                )
            )
        }

        // ── Battery ──
        when {
            batteryVolts == null -> Unit // Not read — costs nothing.
            batteryVolts < 11.8 -> {
                score -= 15
                deductions.add(ScoreDeduction("Battery low (${"%.1f".format(batteryVolts)} V)", 15))
            }
            batteryVolts < 12.4 -> {
                score -= 8
                deductions.add(ScoreDeduction("Battery a bit low (${"%.1f".format(batteryVolts)} V)", 8))
            }
        }

        // ── Coolant: only overheating costs points. A cold engine is
        // just warming up — normal, not a fault. ──
        if (coolantTempC != null && coolantTempC > 110.0) {
            score -= 15
            deductions.add(
                ScoreDeduction("Engine overheating (${"%.0f".format(coolantTempC)}°C)", 15)
            )
        }

        score = score.coerceIn(0, 100)
        val verdict = when {
            score >= 90 -> "Great shape"
            score >= 75 -> "Good — a few things to watch"
            score >= 50 -> "Needs attention"
            else -> "Get it checked soon"
        }
        return HealthScore(score = score, verdict = verdict, deductions = deductions)
    }
}

/**
 * Plain-English help for one fault code, from DtcDatabase (generic
 * SAE definitions + generic common causes). Unknown or manufacturer-
 * specific codes are labelled as such — never guessed. No cost
 * estimate: a code alone cannot price a repair.
 */
data class DtcGuideResult(
    val plainEnglish: String,
    val urgency: String,
    val urgencyLevel: Urgency,
    val costEstimate: String
)

enum class Urgency { LOW, MEDIUM, HIGH }

object DtcGuide {

    fun explain(dtc: DTC): DtcGuideResult {
        val definition = DtcDatabase.lookup(dtc.code)
        val plain = when {
            definition != null ->
                "${definition.title}. ${definition.plainEnglish} " +
                    "The code alone doesn't say which part failed — " +
                    "a mechanic needs to check it to know the exact cause."
            dtc.description.isNotBlank() -> dtc.description
            dtc.isManufacturerSpecific ->
                "This is a manufacturer-specific code — only your car's " +
                    "maker defines it, so Cosmic doesn't guess at its " +
                    "meaning. A shop with the maker's service information " +
                    "can identify it."
            else ->
                "Cosmic doesn't have a definition for this code yet, so " +
                    "it won't guess. The code alone doesn't say which " +
                    "part failed — a mechanic needs to check it."
        }

        val (urgency, level) = when (dtc.severity) {
            DTCSeverity.CRITICAL, DTCSeverity.HIGH ->
                "High — get it checked soon" to Urgency.HIGH
            DTCSeverity.MEDIUM ->
                "Medium — book a visit when you can" to Urgency.MEDIUM
            DTCSeverity.LOW ->
                "Low — keep an eye on it" to Urgency.LOW
            DTCSeverity.UNKNOWN ->
                "Not sure — ask a mechanic" to Urgency.MEDIUM
        }

        return DtcGuideResult(
            plainEnglish = plain,
            urgency = urgency,
            urgencyLevel = level,
            // No invented cost bands: the same code can be a loose
            // gas cap or a major repair. Honest answer only.
            costEstimate = "Repair cost can't be estimated from the " +
                "code alone — it depends on the actual cause, the car, " +
                "and the shop. Get a quote after diagnosis."
        )
    }
}
