package com.ais.vehiclediagnostics.data.security

/**
 * OnboardKeyProcedures: manufacturer-published, owner-level key
 * procedures — the ones printed in owner's manuals / public service
 * info. The car itself does the learning; Cosmic only guides the
 * steps and runs the timers. No adapter, no seed-key math, nothing
 * sent to the car.
 *
 * This is deliberately separate from OBD key enrollment
 * (SecurityProtocol / pay-per-key), whose per-make routines are
 * not yet proven on a real car. These onboard procedures only
 * work when their stated precondition holds (usually: you already
 * have working keys). All-keys-lost is NOT solved by add-key
 * procedures — only the GM 30-minute relearn covers some of those
 * cases, on the GM systems that support it.
 *
 * Sources and limits: docs/onboard-key-procedures.md. Steps are
 * paraphrased in plain English, not copied manual text. Always
 * confirm against the owner's manual for the exact year/model —
 * manufacturers change these procedures between model years.
 */
object OnboardKeyProcedures {

    data class Step(
        val title: String,
        val detail: String,
        /** Countdown the user should wait out on this step, if any. */
        val timerSeconds: Int? = null,
        /** Hard time window for the action itself, shown as a warning. */
        val windowNote: String? = null
    )

    data class Procedure(
        val id: String,
        val make: String,
        val title: String,
        val summary: String,
        val appliesTo: String,
        val requires: String,
        val warnings: List<String>,
        val steps: List<Step>,
        val ifItFails: String
    )

    val procedures: List<Procedure> = listOf(
        Procedure(
            id = "gm-add-key",
            make = "GM (Chevy / GMC / Buick / Cadillac)",
            title = "Add a key — one working key",
            summary = "PASS-Key III / III+ cars learn a new key right after a working key starts the engine. About a minute.",
            appliesTo = "GM turn-key models with PASS-Key III or III+ (key stamped PK3 or with a circled +). " +
                "Many 1998–2010s models; some later ones (e.g. Savana/Express) kept it. " +
                "Not push-button start, not PASS-Key I/II resistor keys, not Passlock-only cars with a plain metal key.",
            requires = "One key that already starts the car, plus the new key cut to match, with the correct transponder blank.",
            warnings = listOf(
                "US models: one working key is enough. Canadian models: manuals say you need two working keys — repeat the start-and-remove with the second key before inserting the new one.",
                "A wrong-transponder blank can be cut perfectly and still never start the car. Match the stamp on your working key.",
                "This adds a key only. If every programmed key is lost, this does nothing — see the 30-minute relearn or a locksmith."
            ),
            steps = listOf(
                Step("Check the new key", "Confirm the new key has the same stamp as your working key (PK3, or a circled + for III+) and is cut to match."),
                Step("Start the engine", "Insert the working key and start the engine. If it won't start, stop — this procedure can't help until it does."),
                Step("Off and out", "Turn the key to LOCK/OFF and remove it."),
                Step(
                    "New key in, turn to ON",
                    "Insert the new key and turn it to ON/RUN (dash lights on, engine off). The SECURITY light/message turns off once the key is learned — it can happen so fast you barely see it.",
                    windowNote = "Within 10 seconds of removing the working key"
                ),
                Step("Test it", "Turn off, then start the engine with the new key. If it starts and stays running, it's programmed."),
                Step("More keys?", "Repeat the whole sequence for each additional key. Most of these cars hold up to 8–10 keys total.")
            ),
            ifItFails = "If the SECURITY light stays on and the new key won't start the car, the blank is likely the wrong transponder type, or the car is at its key limit. Try once more slowly; after that it's a locksmith/dealer job."
        ),
        Procedure(
            id = "gm-30min-relearn",
            make = "GM (Chevy / GMC / Buick / Cadillac)",
            title = "30-minute relearn — no working key / parts replaced",
            summary = "Three 10-minute ignition cycles teach the car a key with no scan tool. The documented fallback after key, ignition, BCM or PCM replacement on supported GM systems.",
            appliesTo = "GM PASS-Key III / Passlock-era vehicles whose service info lists the 30-minute relearn. " +
                "Not available on export-configuration (option Z49) cars, and not on newer GM immobilizer systems that require a scan tool / dealer programming.",
            requires = "A correctly cut key with the correct transponder, a fully charged battery, and 35 uninterrupted minutes. A battery maintainer/charger is strongly recommended.",
            warnings = listOf(
                "On many of these systems the relearn erases previously learned keys. Have every key you want to keep with you — extra keys are learned immediately after the first, or they stop working.",
                "If the BCM was replaced, it must be set up/programmed first; the relearn alone won't fix an unprogrammed module.",
                "Turn everything electrical off (lights, blower, radio). A battery that sags mid-cycle fails the relearn and you start over.",
                "Do not crank the engine during the cycles. Ignition ON only, engine off, until the final start."
            ),
            steps = listOf(
                Step("Prep", "Battery charged or on a maintainer. All accessories off. Doors closed. Have all keys you want to keep in hand."),
                Step(
                    "Cycle 1 — ignition ON",
                    "Insert the key, turn to ON/RUN (do not start). The SECURITY light comes on. Leave it exactly like this until the light goes out — about 10 minutes. Don't touch anything.",
                    timerSeconds = 600
                ),
                Step("Off, brief pause", "When the SECURITY light is out, turn the ignition OFF.", timerSeconds = 5),
                Step(
                    "Cycle 2 — ignition ON",
                    "Turn back to ON/RUN. SECURITY light on again. Wait for it to go out, about 10 minutes.",
                    timerSeconds = 600
                ),
                Step("Off, brief pause", "Light out → ignition OFF.", timerSeconds = 5),
                Step(
                    "Cycle 3 — ignition ON",
                    "Turn to ON/RUN a third time. Wait for the SECURITY light to go out, about 10 minutes.",
                    timerSeconds = 600
                ),
                Step("Off — then start", "Turn the ignition OFF first (the car learns on the OFF-to-start transition), then start the engine with that key. If it starts and stays running, the relearn worked."),
                Step(
                    "Learn extra keys now",
                    "For each extra key: turn off, remove the learned key, insert the next key and turn to ON within about 10 seconds, wait for the SECURITY light to go out, then test-start it. Do this immediately — later is too late on systems that erased old keys.",
                    windowNote = "Within ~10 seconds per key swap"
                )
            ),
            ifItFails = "If the SECURITY light never goes out, or the car still won't start after cycle 3, the fault is hardware (sensor in the lock cylinder, wiring, BCM) or this model doesn't support the relearn — it needs diagnosis or a scan-tool relearn, not more cycles. Clear any stored codes after a successful relearn."
        ),
        Procedure(
            id = "ford-add-key",
            make = "Ford / Lincoln / Mercury",
            title = "Add a key — two working keys",
            summary = "SecuriLock/PATS turn-key Fords program a spare when two programmed keys are cycled first. Max 8 coded keys.",
            appliesTo = "Ford/Lincoln/Mercury turn-key models with SecuriLock coded keys (owner manuals document this across many 2000s–2010s models; exact years vary). " +
                "The Ford-built Mazda Tribute uses the same procedure. Push-button models use the intelligent-access procedure instead.",
            requires = "Two different keys that already start the car, plus the new cut SecuriLock/integrated keyhead key. One working key is not enough — that's dealer/locksmith territory.",
            warnings = listOf(
                "Read all steps before starting — the swaps are timed.",
                "Only correct SecuriLock blanks work. A plain metal copy will crank-or-not-start and can trigger the theft system.",
                "On integrated keyhead keys this programs the remote buttons too."
            ),
            steps = listOf(
                Step(
                    "First working key",
                    "Insert working key 1, turn OFF → ON. Keep it ON at least 3 seconds, no more than 10. Then OFF and remove it.",
                    timerSeconds = 3,
                    windowNote = "ON for 3–10 seconds"
                ),
                Step(
                    "Second working key",
                    "Insert working key 2 and turn OFF → ON, hold 3–10 seconds, then OFF and remove it.",
                    timerSeconds = 3,
                    windowNote = "Start within 10 seconds of key 1 coming out"
                ),
                Step(
                    "New key",
                    "Insert the new key and turn OFF → ON. Keep it ON at least 6 seconds — on many models the door locks cycle to confirm.",
                    timerSeconds = 6,
                    windowNote = "Start within 10 seconds of key 2 coming out"
                ),
                Step("Test it", "Remove the new key, then start the engine with it. Theft light should light ~3 seconds and go out. Test the remote buttons too."),
                Step("More keys?", "Repeat the whole sequence for each additional key, up to 8 coded keys total.")
            ),
            ifItFails = "Wait 20 seconds and repeat once, carefully. Still failing usually means a wrong blank, the car is at 8 keys, or spare-key programming was switched off — dealer/locksmith with a scan tool."
        ),
        Procedure(
            id = "ford-intelligent-access",
            make = "Ford / Lincoln",
            title = "Add a push-button key — two working keys",
            summary = "Intelligent-access (push-button start) Fords learn a spare fob in the backup slot. Max 4 keys.",
            appliesTo = "Ford/Lincoln push-button-start models whose manual lists spare intelligent-access programming. " +
                "The backup slot location varies by model (center console, under a mat, steering column) — check your manual for where yours is before starting.",
            requires = "Two programmed intelligent-access keys inside the car, plus the new unprogrammed one. Doors closed the whole time.",
            warnings = listOf(
                "The whole sequence must finish within about 30 seconds of starting. Read it fully first.",
                "If you do a step out of order, stop and wait at least a minute before restarting.",
                "Fewer than two working keys = dealer/locksmith. No onboard workaround."
            ),
            steps = listOf(
                Step("Set up", "Ignition off, all doors closed and staying closed. Keys in hand, backup slot located."),
                Step("Key 1 in the slot", "Place programmed key 1 in the backup slot (buttons up, unlock button toward the front on console slots). Press the start button.", timerSeconds = 5),
                Step("Press start again", "After ~5 seconds press the start button again, then remove key 1."),
                Step(
                    "Key 2 in the slot",
                    "Place programmed key 2 in the backup slot and press the start button. Wait ~5 seconds, press start again, remove key 2.",
                    timerSeconds = 5,
                    windowNote = "Within 10 seconds of removing key 1"
                ),
                Step(
                    "New key in the slot",
                    "Wait ~5 seconds, place the new key in the backup slot and press the start button. Programming completes.",
                    timerSeconds = 5
                ),
                Step("Test it", "Check the remote buttons lock/unlock, then start the car with only the new key inside.")
            ),
            ifItFails = "Wait 10 seconds and repeat once. If it still fails, the fob may be the wrong frequency/part or the car is at 4 keys — dealer/locksmith."
        ),
        Procedure(
            id = "chrysler-add-key",
            make = "Chrysler / Dodge / Jeep / Ram",
            title = "Add a key — two working keys",
            summary = "Sentry Key customer programming, printed in the owner's manual. Max 8 keys; remote buttons program at the same time.",
            appliesTo = "Chrysler/Dodge/Jeep/Ram turn-key models with Sentry Key immobilizer whose manual lists Customer Key Programming (many late-1990s–2010s models; later push-button/FOBIK models dropped it).",
            requires = "Two different valid Sentry Keys that start the car, plus the new blank cut to match. One key only = dealer/locksmith.",
            warnings = listOf(
                "The two working keys must be two different keys, not the same key twice.",
                "Chimes and the security light are the confirmation — watch/listen for them at each step.",
                "A wrong-chip blank will not program and repeated tries can lock things up; if it fails twice, stop."
            ),
            steps = listOf(
                Step(
                    "First working key",
                    "Insert valid key 1, turn to ON/RUN for at least 3 seconds, no more than 15. Then turn to LOCK and remove it.",
                    timerSeconds = 3,
                    windowNote = "ON for 3–15 seconds"
                ),
                Step(
                    "Second working key",
                    "Insert valid key 2 and turn to ON/RUN. After about 10 seconds a chime sounds and the security light starts flashing — you're in programming mode. Turn to LOCK and remove key 2.",
                    timerSeconds = 10,
                    windowNote = "Insert within 15 seconds of removing key 1"
                ),
                Step(
                    "New key",
                    "Insert the new key and turn to ON/RUN. After about 10 seconds a chime sounds, the security light stops flashing, lights again for ~3 seconds, then goes out. Programmed — remote buttons included.",
                    timerSeconds = 10,
                    windowNote = "Insert within 60 seconds of removing key 2"
                ),
                Step("Test it", "Start the engine with the new key and test lock/unlock."),
                Step("More keys?", "Repeat the whole sequence per key, up to 8 keys total including the originals.")
            ),
            ifItFails = "No chime/flashing light at step 2 means programming mode never opened — timing, a key that isn't actually valid, or this model doesn't support it. Retry once slowly, then dealer/locksmith."
        ),
        Procedure(
            id = "mazda-add-key",
            make = "Mazda",
            title = "Add a key — two working keys",
            summary = "PATS-era Mazdas add a third key onboard when customer spare-key programming is enabled. Max 8 keys.",
            appliesTo = "Mazda turn-key models with the PATS-style immobilizer (roughly 2000s–early 2010s; the Ford-built Tribute uses the Ford procedure). " +
                "Later smart-key Mazdas generally need a scan tool — no onboard add.",
            requires = "Two different valid keys that start the car, plus the new key cut first (the car reads the chip in the barrel).",
            warnings = listOf(
                "This only works if 'customer spare key programming' is still enabled on the car — a previous owner/dealer may have disabled it, and only a scan tool can tell.",
                "Watch the red security light: on ~3 seconds, then out = key accepted at each step.",
                "One working key or none = locksmith/dealer with the immobilizer PIN/tool."
            ),
            steps = listOf(
                Step("Cut the new key first", "The blade must turn the lock so the chip sits in the reader. Have all three keys in hand."),
                Step(
                    "First working key",
                    "Insert key 1, turn to ON (not START). Security light on ~3 seconds, then out. Within ~4 seconds of it going out, turn to LOCK and remove key 1.",
                    timerSeconds = 3,
                    windowNote = "Off within ~4 seconds of light out"
                ),
                Step(
                    "Second working key",
                    "Insert key 2, turn to ON, wait for the security light (~3 seconds, then out), turn to LOCK and remove it.",
                    timerSeconds = 3,
                    windowNote = "Insert within ~10 seconds"
                ),
                Step(
                    "New key",
                    "Insert the new key and turn to ON. Security light on ~3 seconds, then out = learned.",
                    timerSeconds = 3,
                    windowNote = "Insert within ~10 seconds"
                ),
                Step("Test every key", "Start the car with each key, waiting at least 5 seconds between keys. Repeat the cycle for more keys, up to 8 total.")
            ),
            ifItFails = "If the light behaves differently or the new key won't start it, spare-key programming may be disabled or the car is at 8 keys — a locksmith/dealer scan tool is the next step, not more attempts."
        )
    )

    fun byId(id: String): Procedure? = procedures.firstOrNull { it.id == id }
}
