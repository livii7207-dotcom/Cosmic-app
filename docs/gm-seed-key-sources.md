# GM seed/key sources Liv supplied (2026-12-22)

Four downloads were checked before anything was added to Cosmic.
This is the record of what each one is, what licence it carries,
and what Cosmic took from it. Short version: the operation meanings
were reimplemented clean-room in
`data/security/GmSeedKey16.kt`; no code, table, or binary file was
copied from any of the four, because none of them can legally be
copied into Cosmic as-is.

## 1. github.com/jezzab/GMSeedKey

- One C# file (`Program.cs`, Jeremy Beall, 2021) plus a two-line
  README. **No licence file** — default copyright, all rights
  reserved. Copying its code or its three tables into Cosmic is
  not permitted.
- What it contains: three 256-entry algorithm tables (13 bytes per
  entry) and an opcode interpreter. The algorithm selector packs a
  table choice and an entry index into one number.
- Taken: nothing copied. Its opcode meanings agree with the other
  sources and were used only as a cross-check for the clean-room
  implementation. Attribution: Jeremy Beall (jezzab), GMSeedKey.

## 2. github.com/YustasSwamp/gm-seed-key

- C program with three tables (`table_gmlan.h`, `table_class2.h`,
  `table_others.h`, 3,328 bytes each = 256 entries x 13 bytes) and
  a test-vector header. **Licence: GPL-3.0.** Copying its code or
  tables into Cosmic would make Cosmic subject to GPL-3.0
  copyleft (source disclosure for the whole app), so nothing was
  copied.
- Taken: nothing copied. Its published test vectors and opcode
  meanings were used only as a cross-check. Attribution:
  YustasSwamp (Alexey Makhalov), gm-seed-key, GPL-3.0; that project
  in turn credits gearhead-efi and SCResearch/GM-Seed-key-Tester.

## 3. github.com/malibuw/ECM-seedkey-decoder (+ stgterm_clean.bin)

- Python scripts for a claimed GM Global A (Delco E88) 5-byte
  seed/key, plus `STGTERM.dat` and `stgterm_clean.bin`.
  **No licence file** — all rights reserved.
- Checked and **not integrated**, for accuracy as well as licence:
  - `stgterm_clean.bin` is 3,290 bytes. It is not 256 algorithms
    (that would be 65,536 bytes at 256 bytes each, or 3,328 bytes
    at 13 bytes each). The script that made it keeps only bytes
    under 0x80 from the input, which destroys real algorithm data.
  - The seed list in the repo reads like byte patterns lifted out
    of the old 16-bit table, not seeds captured from a car, and
    there is no captured seed/key pair proving the 5-byte formula
    against a real E88.
  - Sending an unproven key to a real module risks a lockout
    (NRC 0x36 after a few wrong keys). Cosmic does not send
    unproven keys.
- Taken: nothing. If a real E88 seed/key pair captured from a car
  (or a properly licensed source) confirms a 5-byte algorithm, it
  can be added then, the same clean-room way.

## 4. malibuw/e88seed2keyc_encrypted — gmseedkeyalgs.md

- A write-up of the classic GM 16-bit seed/key format: 256
  algorithm entries, 13 bytes each, four operations per entry,
  with the opcode meanings and a worked example (entry 0x24,
  seed 0x1234 -> key 0x5E2C). **No licence stated.**
- Taken: the format facts and the worked example only, which is
  what `GmSeedKey16.kt` implements and its test checks. The
  256-entry table printed in the document was not copied in.

## What Cosmic now has

- `GmSeedKey16`: clean-room calculator for the GM 16-bit format.
  All eleven opcodes seen across the sources: swap (0x05), add
  (0x14), complement (0x2A), AND swapped (0x37), rotate left
  (0x4C), OR swapped (0x52), rotate right (0x6B), add swapped
  (0x75), swap-and-add (0x7E), subtract (0x98), subtract swapped
  (0xF8). Unknown opcodes are no-operations.
- `GmKeyProgrammer.programAdditionalKey` accepts one known
  algorithm entry and uses it for the 27 03 -> 27 04 security
  access. Without an entry it behaves exactly as before.
- Unit tests cover the published worked example and each opcode.

## What this does not add yet (honest coverage)

- No algorithm table ships in Cosmic, for the licence reasons
  above, and no module-to-entry mapping (which entry a given
  year/model/module uses) came with the downloads. So no new
  vehicle is unlocked by this change alone: a caller still has to
  supply the one correct entry for the module in front of it.
- Cosmic will not try entries against a car until one works.
  Wrong keys can lock a module out; that is brute force, and it
  stays out.
- The 5-byte Global A path is not in Cosmic (see source 3).
- Ways to close the gap legally: get written permission or a
  permissive licence from a table owner, capture seed/key pairs
  from real modules Liv services and record which entry each
  module uses, or license the data properly. Any of those turns
  this calculator into real coverage without legal risk.
