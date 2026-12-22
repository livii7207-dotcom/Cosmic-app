# OBD key enrollment — documented research (2026-12-21)

Rule: no guessed PIN, incode, routine ID, or seed/key algorithm is ever
sent to a car. A make gets OBD enrollment only with a documented routine
plus its documented security-access credential path, proven on a real car.

## What runs today (free test, no charge, no credit)
- GM turn-key PASS-Key III/III+: OBD security access (10 03, 27 03/04,
  in-code documented GM transform), then fast add-key swap. No relearn wait.
- Ford/Lincoln, Chrysler-family, Mazda turn-key: manufacturer onboard
  two-working-key procedures (Ford push-button: backup-slot). Car learns
  the key in seconds; Cosmic sends no enrollment command for these.
- Success only after the new key alone is tested. Failure = no charge.

## Documented blockers to true OBD enrollment
- Ford PATS: security access is timed (~10 min vehicle-enforced) or coded
  (vehicle outcode -> incode from an authorized generator). Newer Ford
  IDS/FDRS access runs through Ford servers with NASTF VSP credential.
  Cosmic has no incode algorithm and no documented routine ID.
  Sources: Ford service procedure (Escape PATS scan-tool programming);
  Snap-on Ford PATS quick tip; FORScan PATS documentation (coded vs timed).
- Chrysler/Dodge/Jeep/Ram: SKIM/SKREEM/WIN/RFH programming requires the
  vehicle-specific PIN from a credentialed lookup (dealer/wiTECH retrieve
  PIN, licensed locksmith). Customer Key Programming (two valid keys) is
  the documented onboard path. Cosmic has no PIN source.
  Sources: Chrysler TSB 08-020-01; 2012 Chrysler 200 owner's manual
  Customer Key Programming; wiTECH WCM/RFH service functions.
- Mazda: PATS-era (2002-2012) rolling outcode -> matching incode;
  2017+ DST AES 4-digit PIN; 2020+ PIN/online authorization. Push-button
  Mazdas have no onboard option. Cosmic has no incode/PIN source.
  Sources: Mazda locksmith generation guide; FORScan Mazda PATS procedure.
- GM push-button PEPS: fob learning via scan tool with SPS/TIS online
  security authorization; 2014+ PIN/rolling codes, 2020+ CAN FD.
  Cosmic has no SPS authorization and no CAN FD adapter path.
  Sources: GM service bulletins (RCDLR Program Key Fobs, SPS pass-thru).

## Adapter: OBDLink EX
- STN2230/2231/2232 silicon, USB, MS-CAN + HS-CAN electronic switching,
  default USB baud 115200 (OBDLink Family Reference Manual; scantool.net
  EX product page and forum). No SW-CAN/GMLAN (MX/MX+ for that).
- Cosmic now catalogs EX as Full and the USB manager probes ATI/ST I at
  115200; Full only on explicit EX/STN223x identity, never on FTDI alone.
- Unproven until Liv tests on a car: USB bulk reads include FTDI status
  bytes in the generic path; probe strips them, normal commands may need
  the same treatment after device proof.
