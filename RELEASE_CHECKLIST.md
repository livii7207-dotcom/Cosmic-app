# Release checklist — ORION / Cosmic-app

How to ship a signed release APK, and what is still missing. Nothing here
generates a keystore or changes a price — those steps need Liv's approval.

## Current state

- Codemagic builds a **debug** APK only (`./gradlew assembleDebug`).
  Debug APKs cannot go on Google Play.
- `app/build.gradle.kts` already has a `release` build type (minify + shrink
  enabled) and a `signingConfigs.release` block wired to environment
  variables. Without those variables set, `assembleRelease` produces an
  unsigned APK and the signing step fails — that is expected, not a bug.
- No keystore exists in the repo (and there never should be one committed).

## To ship a signed release APK (needs Liv's approval)

1. **Create a release keystore** (one time, keep it safe — losing it means
   the app can never be updated on the Play Store under the same listing):
   `keytool -genkeypair -v -keystore release.keystore -alias orion -keyalg RSA -keysize 2048 -validity 10000`
   Store the keystore password, key alias and key password somewhere safe
   (password manager, not in the repo, not in chat).
2. **Upload the keystore to Codemagic**: Codemagic → Teams / Personal
   account → Code signing identities → Android keystores → upload
   `release.keystore` with its passwords. Codemagic exposes it as
   `CM_KEYSTORE`, `CM_KEYSTORE_PASSWORD`, `CM_KEY_ALIAS`, `CM_KEY_PASSWORD`.
3. **Wire the variables**: in the `android-release-apk` workflow in
   `codemagic.yaml`, map those Codemagic variables to the names the Gradle
   signing config reads (`KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`,
   `KEY_PASSWORD`), or set them in a Codemagic environment variable group.
4. **Run the release workflow** from the Codemagic UI (it is manual-only —
   it has no push trigger on purpose). It runs `./gradlew assembleRelease`
   and uploads `app/build/outputs/apk/release/*.apk`.
5. **Test the release APK on a real phone** before publishing: install it,
   connect the OBD adapter, run a health scan, try the VIN scan and the
   pay-per-key screen. Release builds have minify/shrink on — verify the
   app still starts (ProGuard rules are in `app/proguard-rules.pro`).
6. **Google Play**: create the Play listing, upload the signed APK/AAB,
   fill in the data-safety form (the app uses Bluetooth, camera, location
   via Bluetooth scan, and sends data to Gemini), then roll out.

## Pay-per-key billing (not connected yet)

- The $19.99 pay-per-key screen and flow are built, but **no payment is
  connected**. The pay button stays disabled until Google Play Billing is
  integrated: add the Play Billing library, create a one-time in-app
  product priced $19.99 in Play Console, acknowledge the purchase, and call
  `PayPerKeyManager.markPaymentConfigured()` + grant a credit on purchase.
  Until then, only clearly-labelled free test credits work, and no card is
  ever charged.

## Merge note — main still does not build

- `main` (branch `claude/vehicle-diagnostics-app-9LZsH`) still fails to
  build: 6 Kotlin errors (missing `animateColorAsState`, `id`, `sp`
  imports). The working fixes live on
  `claude/ediag-elite-app-compatibility-pjz7mf` (commit `f84448c`), which
  built clean on Codemagic (build 32, 61.90 MB debug APK).
- This branch (`claude/camera-vin-scan`) is based on the ediag branch, so
  merging it into main brings the build fixes **and** the camera VIN scan
  work in one go. Merge step (do not run without Liv's go-ahead):
  `git checkout main && git merge claude/camera-vin-scan`
  then run a Codemagic build on main to confirm it is green.
