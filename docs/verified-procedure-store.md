# Verified-procedure store + locksmith path

Cosmic mimics a locksmith in three layers: (1) data — verified
per-ECU procedures, (2) hardware — adapter capability tier,
(3) the physical electronic blank. Code alone solves none fully.

## Store
`app/src/main/assets/verified_key_procedures.json`, schemaVersion 1,
starts empty. Loaded at app start into `VerifiedProcedureStore`;
`ValidatedKeyProfiles.forOem` consults it. An entry validates only
with: evidence of a real-car proof, an `algorithmId` registered in
code (JSON never carries math; registry empty until a documented
algorithm is proven), a non-empty ECU, an explicit `[first,last]`
model-year range, a parseable VIN-pattern regex, byte-sized service
subfunctions, routine ID, PIN method (`none` | `readMemoryByAddress`
+ address | `userEntered`), and >=1 strict-hex golden vector
(seedHex -> keyHex from a real accepted handshake) reproducing exactly.
Failed entries are ignored and enrollment keeps refusing with the
honest message. Profile lookup additionally requires both the model
year and the full VIN to match; missing vehicle identifiers never
broaden a profile match.

Entry fields: id, oem (VehicleOem name), vinPattern, modelYears
[first,last], ecu, algorithmId, seedRequestSubFunction,
keySendSubFunction, pinMethod, pinAddressHex, pinLengthBytes,
learningRoutineIdHex, goldenVectors[], evidence.

## Adapter tier
Hardware class detected at connect: ELM327 clone (read/diagnostics),
STN/OBDLink (STI probe; key-writing class when Full tier), J2534-class
(name-detected on USB; Cosmic has no J2534 driver yet, so it is
displayed honestly and does not unlock key writing). Key-writing UI
gates on Full tier + a validated profile; neither alone is enough.

## Blank keys
`BlankKeyGuide` per OEM: chip family/stamp matching, blade cut
separately, smart-fob pre-provisioning. No store links or prices
until Cosmic actually sells blanks.
