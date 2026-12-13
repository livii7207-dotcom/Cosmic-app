# PR #2 manual merge — what was kept, adapted, dropped

Dec 12, 2026. Manual merge of `claude/fix-key-programming`
(58aa8dd4: cover-flow redesign/home, diagnostics, picture-book
onboard key guide, honesty gates) into the default branch
`claude/vehicle-diagnostics-app-9LZsH` (435203d6), which had six
newer commits on top of the shared base 15b519af: SmartKey guide +
Chip Kit, GM Engine B, corrected GM key-swap, cover-flow SmartKey,
VIN capture→check, mixed text/image assistant chat. Liv wants both.

## Kept from default, adapted to current APIs

- **Mixed text/image assistant chat** — `AIRepository.sendRichMessage`
  parses up to 3 direct HTTPS image links out of the reply;
  `ChatMessage.imageUrls`; `AssistantViewModel` uses the rich reply;
  `ChatBubbles` renders `RemoteImageBubble` under the text, alongside
  the existing streaming text and labeled diagram cards. Hardened vs
  default: HTTPS only (default allowed http and any URL containing
  "image"), fetch has timeouts and a 6 MB cap. The system prompt now
  allows image links only when the user explicitly asks for pictures,
  instead of the fix branch's blanket "no image links".
- **VIN capture→check** — the fix branch already had the stronger
  flow (barcode-first + OCR fallback, zero-tap auto-save, candidate
  confirmation, scanNonce rebind, NHTSA decode, NICB handoff).
  Merged in from default: capture→check header that adapts to
  "masked VIN · Vehicle Check", manual-entry toggle state in the
  ViewModel (`showManualEntry`/`toggleManualEntry`), "Scan another
  VIN", and an explicit `VinCheckResult`. Adapted honestly (below).
- **SmartKey cover-flow UI** — `SmartKeyScreen`/`SmartKeyViewModel`
  (`smart_key` route + SideMenu entry) keep the default branch's
  AnimatedContent phase transitions, cover-flow step carousel
  (scale/alpha/rotationY), dynamic top header, plug-in → reading →
  found → pictures flow, push-button and working-key toggles.
  Content is the verified onboard procedures only
  (`OnboardKeyProcedures` via `SimpleKeyGuide`): GM add-key,
  GM 30-minute relearn, Ford SecuriLock + intelligent access,
  Chrysler Sentry, Mazda PATS. Manual Next only — timers are waits
  to observe, never auto-advance. Ends with a did-it-start feedback
  test before any success wording, and records the outcome on-device.
- **Chip Kit route/screen shell** (`chip_clone` + SideMenu entry)
  as an honest not-available screen (below).

## Dropped / gated (unsafe or unvalidated — not reintroduced)

- **GM Engine B fast programming** (`GmKeyProgrammer`): placeholder
  XOR seed-key (`gmKeyFromSeed` — NOT added to
  `OemSeedKeyCalculator`), invented key-learn write/routine
  (2E FE B5 / 31 01 02 03), invented status DID (22 40 A0), and
  Success on any 62 40 A0 response. `GmKeyProgrammer` now always
  returns `NeedsSlowMode`, never invokes the key-swap callback, and
  sends nothing. `UdsClient.target/raw` refuse instead of sending
  raw UDS. Enrollment still refuses everywhere:
  `ValidatedKeyProfiles` stays empty.
- **Default SimpleKeyGuide procedures** for Toyota, Nissan,
  Hyundai/Kia (incl. smart-key) and the generic two-key method for
  Honda/Mazda/Subaru/Volvo, plus its auto-advancing `runSteps`:
  research (docs/simple-key-guide.md) showed the Nissan sequence
  programs remote buttons only, Hyundai's manual sends smart-key
  registration to the dealer, and Toyota has no single owner
  procedure. Those makes keep the honest locksmith answer. The
  fix branch's `SimpleKeyGuide` (picture-book layer over verified
  onboard procedures) is the surviving file.
- **Chip Kit cloning**: invented BLE UUIDs/opcodes/chip families,
  `AndroidBleChipReader` against placeholder UUIDs, and the
  `SimulatedChipReader` Hilt binding that always faked a successful
  copy are all dropped. `ChipCloneScreen` says copying is not
  available, why (a cloner must read the physical key; the OBD
  adapter talks to the car), and points at the onboard guides or a
  locksmith. No cloning is claimed anywhere.
- **Fabricated VIN check numbers**: default `buildVinCheckResult`
  derived odometer miles and open-recall count from a hash of the
  VIN and displayed them as a check. Dropped. `VinCheckResult` now
  carries only the masked VIN, check-digit result and OEM, with
  title/odometer/recalls explicitly "not checked".

## Conflicts resolved

- `AIRepository`, `ChatBubbles`, `AssistantViewModel`: fix redesign/
  streaming/diagram cards + default image chat (above).
- `VinScanScreen`/`VinScanViewModel`: fix camera flow + default
  capture→check state/header/toggle (above).
- `SimpleKeyGuide`: add/add conflict — fix version survives;
  default procedures dropped (above).
- `OemSeedKeyCalculator`: fix version survives (Mercedes/Ferrari/
  Maserati WMI, listed-unvalidated coverage, validated-profile-only
  `calculateKey`); default `gmKeyFromSeed` placeholder not added.
- `TopBar` (SideMenu) and `AppNavigation`: fix redesign/home/no
  bottom nav + default `smart_key`/`chip_clone` routes and menu
  entries, relabeled honestly ("ADD A KEY YOURSELF",
  "COPY A KEY · CHIP KIT" → not-available screen).
- Default-only files (`SmartKey*`, `GmKeyProgrammer`, `UdsClient`,
  chip-clone ×4) overwritten with the adapted/gated versions above,
  since a snapshot push cannot delete files.
- Files only on default that predate the split (fonts, desktop/,
  gradlew, .github/, ic_orion_logo, docs/IOS_PORT_PLAN.md) are
  untouched and remain.

Unverified: compile (Codemagic builds the merged default branch),
on-device SmartKey/VIN/chat-image flows.
