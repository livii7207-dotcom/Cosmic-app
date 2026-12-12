# Honda coverage plan

Status: identification + guidance shipped; programming NOT supported.
Honda's immobilizer algorithm is not publicly documented and Honda
codes require NASTF Security Professional registration. Do not
claim Honda programming until a credentialed route exists and the
flow is verified on real cars.

## What is in the app now
- VIN detection (Honda/Acura) + model year.
- HondaKeyGuide: chip era by year, blank guidance (V vs G stamp),
  add-a-spare vs all-keys-lost guidance, locksmith preparation.
- Coverage gate refuses the pay-per-key flow for Honda with an
  honest explanation; no credit is taken.

## Coverage data model (when programming becomes possible)
year_from, year_to, model, immobilizer_type, transponder,
add_key_supported, akl_supported, max_keys,
requires_battery_support, timing_sensitive, notes, risk_level

Honda changes transponder family at facelifts, not generations
(e.g. CR-V ID46 to ~2014, ID47 from ~2015), so entries must be
year+model specific and verified, never extrapolated.

## Eras
- Late 1990s-~2005: early systems, red learning key on many models.
- ~2003-2014: ID46 (Hitag 2) — highest pre-2018 volume.
- ~2015-2021: ID47 / Honda G (Hitag 3), turn-key base trims.
- Smart key: trim-dependent from mid-2010s; separate, lower priority.

## Phases
1. Research & data: verified coverage table for Civic/Accord/CR-V.
2. Add Key only, highest-volume models, real-car tested.
3. All Keys Lost with erase warnings and extra safeguards.
4. Expand years/models once core flows are stable.

## Rules
- Never claim a year/model until verified on a real car.
- Mark erase-existing-keys procedures clearly before starting.
- Prefer refusing a job over risking a no-start.
- Credit only after verified success (security light out + start).
- Full-tier adapter only; battery support on sensitive models.
- No transponder-crypto attacks, ever — legitimate route is
  vehicle-side diagnostic access with proper credentials.

## Authentication: the two paths
- Dealer (i-HDS): per-VIN PCM/immobilizer code via Honda/NASTF,
  VSP credential required. Legitimate, gated, per-code cost.
- Aftermarket tools (Autel/Launch/OBDSTAR): authenticate directly
  with the immobilizer over OBD, no PIN on most pre-2018 models.
  This proves an offline protocol exists — but it is proprietary
  and unpublished. Those vendors reverse-engineered it over years
  with test fleets; their protocol is not available to license or
  copy, and the industry is tightening (Autel SDRM validation
  began 2026-09-01). "Tools can do it offline" does not make it
  implementable for Cosmic without clean-room research on real
  cars plus legal review, or a credentialed dealer-path tier.

## State machine: deferred
A Honda programming state machine is only worth building once an
authentication route (credentialed dealer path or clean-room
protocol) is chosen and verified. Building the UI flow around an
unimplemented ProgramCurrentKey step, or around invented timed
ignition sequences, would be theater and could mislead users into
procedures that erase keys. The generic ProgrammingStateMachine
already covers the flow shape when that day comes.

## Decision 2026-12-12: clean-room research
Liv chose clean-room research to get Honda programming into Cosmic.
Guardrails:
- Legal review before any implementation ships: DMCA repair
  exemption covers the repair act, not trafficking circumvention
  tools; counsel must clear the distribution model.
- Research only on cars/keys Liv owns, with her own adapter.
- No extracting secret algorithms from the Launch programmer or
  any vendor tool; menus/coverage/prompts may be photographed.
- No transponder-crypto attacks; vehicle-side diagnostic access only.
- Add Key first (ID46 era, Civic/Accord/CR-V), AKL later.
- Nothing claimed in-app until verified repeatedly on real cars.

Phases:
0. Legal consult + test-car acquisition (ID46-era Honda, spare
   blanks, battery maintainer, Full-tier adapter).
1. Identification: confirm immobilizer type / key count / status
   reads are reachable and repeatable.
2. Protocol research on owned vehicles; document findings in a
   research log separate from app code.
3. Prototype behind a developer-only flag; add-key only.
4. Legal review of prototype + distribution; repeatability tests.
5. Limited release with honesty flags; expand by verified models.
