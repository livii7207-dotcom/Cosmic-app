# DTC database — sources and method

Implemented 2026-12-12: `DtcDatabase.kt` (997 generic codes at
introduction: 950 P, 8 C, 39 U).

## What is in it
- Code titles follow the standard generic definitions of SAE J2012 /
  ISO 15031-6 (the public standard every OBD-II car shares), written
  as short factual labels in plain words. No OEM service-manual text
  was copied.
- Plain-English notes and "common causes" are Cosmic's own generic
  guidance by system area (lean/rich, misfire, EVAP, transmission,
  etc.), not a diagnosis for a specific car. The UI says the code
  alone does not identify the failed part.
- Severity (low/medium/high/critical) is Cosmic's triage judgement,
  e.g. misfires and oil-pressure-too-low are high/critical, EVAP
  leaks are low.
- Manufacturer-specific codes (second character 1; parts of 3 are
  shared) are deliberately absent: only the maker defines them.
  Lookup returns null and the UI says so instead of guessing.
- Repair-cost bands were removed. The same code can be a loose gas
  cap or a major repair, so the app now says cost cannot be
  estimated from the code alone.

## Code structure reference (SAE J2012 grouping)
- Letter: P powertrain, C chassis, B body, U network.
- Second character: 0/2 SAE generic, 1 manufacturer-specific,
  3 shared.
- P0 third character areas: 0-2 fuel/air metering, 3 ignition/
  misfire, 4 auxiliary emissions, 5 speed/idle, 6 computer/output,
  7-9 transmission.

## Public references consulted 2026-12-12
- https://utilitiesbunker.com/kb/understanding-obd2-and-trouble-codes
  (J2012 structure, area grouping, generic vs manufacturer split)
- https://automano.com/en-us/obd (common generic code definitions
  and severity cross-check)
- https://www.unitedautoparts.com/obd2-codes/ (generic definitions
  by system, cross-check)
- https://steer.so/blog/obd2-trouble-codes-list/ (common code
  cross-check)

Definitions were cross-checked across these public lists and
standard knowledge of the generic code set; wording is Cosmic's own.
