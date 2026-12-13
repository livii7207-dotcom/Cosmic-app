# Simple Key Guide (picture-book) — sources and limits

Dec 12, 2026. Liv brought in a picture-book design (plug in ->
found your car -> giant picture/sentence/button steps). Integrated
as the UI over the existing verified onboard procedures
(`OnboardKeyProcedures`, docs/onboard-key-procedures.md):
GM add-key (one working key, 10 s swap), GM 30-minute relearn
(three 10-min cycles — kept distinct, not conflated), Ford
SecuriLock + intelligent access, Chrysler Sentry, Mazda PATS.
Manual Next only; timers only for waits, never auto-advance.
Feedback loop records started/did-not-start per procedure+VIN in
on-device SharedPreferences only, never uploaded.
Battery: AT RV first (OBDLink/STN), Mode 01 PID 42 fallback.

## Brought-in procedures research-checked and NOT included
- Toyota: brought-in ignition-cycle steps do not match documented
  procedures. Documented onboard sequences are era/model-specific
  (e.g. some 2003-2008 Corolla/Matrix master-key + door cycles;
  many door/key sequences program remote buttons only). No single
  owner procedure -> NeedsLocksmith.
- Nissan: six-insertions-in-10 s + ACC + button is the documented
  REMOTE-button learn mode (roughly 1993-2015 standard remotes);
  it does not register the immobilizer chip. -> NeedsLocksmith.
- Hyundai/Kia: brought-in smart-key sequence is not in owner
  manuals; Hyundai's manual directs smart-key registration to the
  dealer (max 2 keys). -> NeedsLocksmith.
- Honda: unchanged, NeedsLocksmith.

Unverified: compile (Codemagic), on-device flow, AT RV on MX+.
