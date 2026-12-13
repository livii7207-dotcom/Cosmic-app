# Onboard key procedures — sources and limits

Implemented Dec 12, 2026 (task B). Code:
`data/security/OnboardKeyProcedures.kt` (catalog) +
`presentation/screen/onboardkey/OnboardKeyGuideScreen.kt` (guided
steps/timers), route `onboardkey`, entered from Program a Key →
"Add a Key Yourself".

## What these are

Manufacturer-published, owner-level procedures. The car does the
learning; Cosmic only guides steps and runs timers. No adapter, no
seed-key math, nothing sent to the car. Deliberately separate from
OBD enrollment (SecurityProtocol / pay-per-key), whose per-make
routines remain unproven placeholders — no invented algorithms were
added here.

Steps are paraphrased in plain English from the public sources
below; no manual text is copied. Users are told to confirm against
the owner's manual for their exact year/model, because
manufacturers change procedures between model years.

## Procedures and sources

1. **GM add key (one working key)** — PASS-Key III/III+ owner-manual
   procedure: start with working key, off/remove, new key to ON
   within 10 s, SECURITY light out = learned; up to 8–10 keys;
   Canadian models need two working keys.
   Sources: GMC Savana owner's manuals 2009/2010/2016/2025
   (manualowl.com, ownersmanuals2.com, manua.ls), Chevrolet Venture
   2000 and Buick Park Avenue 2001 / Rendezvous 2005 manuals
   (carmanualsonline.info).
2. **GM 30-minute relearn** — three ~10-minute ignition-ON cycles
   waiting for the SECURITY telltale to go out, 5 s OFF between,
   then OFF before final start; extra keys learned immediately
   after (previous keys erased on many systems). Not on export
   option Z49; replaced BCM must be set up first; scan-tool
   10-minute relearn is the dealer equivalent.
   Source: GM generic service info, "Programming Theft Deterrent
   System Components" (gm.saturn.team mirror of GM Unit Repair
   2006), corroborated by public relearn summaries
   (performancetrucks.net GM VTD relearn PDF).
3. **Ford/Lincoln/Mercury add key (two working keys)** —
   SecuriLock: key1 ON 3–10 s, key2 ON 3–10 s within 10 s, new key
   ON ≥6 s within 10 s (locks cycle on many models); max 8.
   Sources: Ford owner-manual content (fordservicecontent.com),
   2016 F-150 manual p.76, 2004 F-150 / 2005 Expedition manuals
   (manualslib.com). Mazda Tribute (Ford-built) same procedure:
   2005/2009 Tribute manuals.
4. **Ford intelligent access (two working keys)** — backup-slot
   sequence, doors closed, ~30 s total, max 4. Slot location
   varies by model — guide tells user to check their manual.
   Source: Ford owner-manual content (fordservicecontent.com).
5. **Chrysler/Dodge/Jeep/Ram Sentry Key customer programming
   (two valid keys)** — key1 ON 3–15 s, key2 ON within 15 s,
   chime + flashing security light ~10 s, new key ON within 60 s,
   chime + light sequence ~10 s; max 8, RKE programs too.
   Sources: 2015 Jeep Compass, 2012 Compass, 2007 Charger,
   2009 Journey, 2006 Ram owner's manuals.
6. **Mazda PATS-era add key (two valid keys)** — security light
   ~3 s per key, tight swap windows, max 8; only if customer
   spare-key programming is enabled. Later smart-key Mazdas need
   a scan tool.
   Sources: Mazda service-info summary of "No.1 Additional Key
   Programming Procedure (Using Two Valid Keys)" and public
   locksmith guide (keysolved.com) — weaker sourcing than the
   owner-manual procedures above; guide says so via the
   enabled/disabled caveat.

## Limits (stated in-app)

- Add-key procedures require the stated number of working keys.
  They do not solve all-keys-lost, except the GM 30-minute relearn
  on GM systems that support it.
- Year/model applicability is era-level, not VIN-exact. The prep
  screen states applies-to and requires before any step runs.
- Wrong-transponder blanks, key-count limits, disabled spare-key
  programming, and hardware faults (lock-cylinder sensor, BCM)
  all make these fail; each guide has an "if it doesn't work"
  section pointing to locksmith/dealer instead of retry loops.
- Push-button systems other than Ford intelligent access, Honda,
  Toyota, VW/Audi, BMW, Mercedes: no onboard owner procedure
  implemented — none is publicly documented as owner-level for
  those, so none was invented.
- Not yet device-verified. First real test should be a known-good
  case (e.g. GM add-key with a working key + correct blank).
