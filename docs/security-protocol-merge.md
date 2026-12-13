# SecurityProtocol merge (2026-12-12)

Liv brought in a corrected `SecurityProtocol.kt` (cross-checked with
another AI). It was merged into the snapshot at head `085f289f`,
keeping Cosmic's stricter fixes where the two disagreed. Most of the
brought-in fixes were already present from the earlier cross-check
pass; this merge took the remainder and recorded the rest.

## Taken

- **Positive-response prefix validation** — clear codes (`0x44`),
  global module clear (`0x54`), extended session (`0x50`), security
  access (`0x67 <sub>`), routine (`0x71`), alarm (`0x6F`),
  keep-alive (`0x7E`): success only when the reply *starts* with the
  positive response (after CAN-header/ISO-TP stripping in
  `OBDResponseParser.hasPositiveResponsePrefix`). An ELM "OK", empty
  reply, buried byte, or negative response is not success.
  (Already present; verified, not regressed.)
- **Per-module request header conversion** — response ID
  `0x18DA<ECU>F1` → request header `0x18DAF1<ECU>`
  (`requestHeaderForResponseId`), functional header `18DB33F1`
  restored after global clear — now in a `finally`, so a throwing
  module clear can't leave a per-module `AT SH` misaddressing later
  commands. (Conversion already present; `finally` added.)
- **PIN parser header-at-start** — `parsePinFromReadMemoryResponse`
  now requires `0x63` at the payload start instead of `indexOf("63")`
  anywhere (a coincidental 63 in data/CAN ID/noise, or a `7F 23`
  negative response, previously could yield a bogus PIN).
- **ELM noise stripping** — `stripElmNoise` removes adapter status
  text ("SEARCHING", "NO DATA", "BUS ERROR", "OK", prompts…) before
  hex parsing, so hex-looking letters in those words can't poison
  parsed values. Applied via a shared `payloadBytes` helper (CAN
  headers + ISO-TP PCI dropped, mirroring `OBDResponseParser`) used
  by the PIN and voltage parsers; voltage now searches byte-aligned
  for `41 42` instead of a nibble-aligned hex substring.
- **`readVin()` helper** and removal of unused
  `IgnitionState`/`KeyPinState` imports.
- Unit tests: `SecurityProtocolParserTest` (PIN start/noise/header,
  buried-63 rejection, header conversion). Seed parser tests
  (`UdsSeedParserTest`) unchanged.

## Rejected / not regressed, and why

- **"Level-1 public variant" seed-key formulas** — the brought-in
  file describes fixed per-OEM formulas as usable for pre-2018 cars.
  They are unverified: no source, no real-car proof, and a wrong key
  wastes security attempts (NRC 0x36/0x37 lockout risk). Cosmic's
  stricter rule stands: invented formulas stay deleted,
  `OemSeedKeyCalculator.calculateKey` returns null without a
  validated profile, coverage is labelled listed-unvalidated.
- **Sending placeholder PIN address `0xF190`, learning routine
  `0x0101`, AKL routine `0xFFFF`, alarm DID `0x0001`** — the
  brought-in file sends these with "unvalidated" comments. A comment
  doesn't stop a destructive routine reaching a customer's car.
  Cosmic's gate stands: security access, PIN read, enrollment, AKL
  and alarm refuse *before sending anything* until a
  `ValidatedKeyProfiles` entry is proven on a real car. The onboard
  "Add a Key Yourself" procedures remain the working path.
- **CAN-bus load from PID `01 92`** — PID 0x92 is not a bus-load PID
  (it's an OEM/auxiliary PID; nothing in SAE J1979 defines bus load),
  and an ELM327 cannot measure bus load. The brought-in
  `parseCanLoadFromResponse` would fabricate a percentage from an
  unrelated byte and gate safety on it. Fake CAN load stays removed;
  pre-flight decides on real voltage only.
- **Routine-response-as-success** — a positive `0x71` plus keep-alive
  only proves the learning window ran. Success/credit still requires
  the user to test the new key alone and confirm the car recognizes
  it (plus start-enable), per the earlier cross-check fix.
- **Double security access** — single authorization stands:
  `performSecurityAccess` (extended session first, since a session
  change clears unlock) is the only `0x27` exchange; `programKey`
  requires `alreadyAuthorized = true` and never re-requests. The
  brought-in `alreadyUnlocked` flag/default-false path was not taken
  because the default would silently reintroduce the second unlock.
