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
algorithm is proven), a parseable VIN-pattern regex, routine ID,
PIN method (`none` | `readMemoryByAddress` + address | `userEntered`),
and >=1 golden vector (seedHex -> keyHex from a real accepted
handshake) reproducing exactly. Failed entries are ignored and
enrollment keeps refusing with the honest message.

Defensive gates (2026-12-22): explicit ECU name; modelYears exactly
[first,last], ordered, 1980-2100 (empty/open-ended refuses);
vinPattern must compile and must not match an empty or all-zero VIN;
seed/key subfunctions strict 2-digit hex, 0x01-0x7F, different from
each other; learningRoutineIdHex strict hex, 1-2 bytes, non-zero;
PIN metadata consistent (readMemoryByAddress needs a strict-hex
address, other methods must not carry one, pinLengthBytes 1-16);
golden vectors strict hex only (bad characters are never silently
stripped), consistent seed/key lengths, no seed claiming two keys;
duplicate entry ids drop every copy; JSON nulls fail closed instead
of crashing. Lookup fails closed too: profileFor needs a model year
AND a full 17-char VIN (no I/O/Q), the pattern must match the whole
VIN (not a substring), and if two entries match one car the result
is null rather than a guess. This layer is defensive only: it holds
no seed/key algorithm and parses no OEM algorithm table.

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
