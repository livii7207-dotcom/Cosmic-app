# ORION — iPhone (iOS) Port Plan

**Status: Active. A separate SwiftUI iOS clone now exists under `ios-app/`, while this document remains the longer-term parity/multiplatform roadmap.**

Date started: 2026-06-15
Target approach (approved): **Compose Multiplatform** (Kotlin Multiplatform), targeting **Android + iOS** from one codebase.
Target scope (approved): **Full feature parity** with the current Android app.

---

## 1. Honest reality check (read this first)

A few hard constraints shape everything below. None of these are opinions — they're platform rules.

1. **An iPhone app cannot be built or tested on Linux.** Compiling an iOS app requires **macOS + Xcode**. The cloud session this was started in is a Linux container, so iOS code can be *written* here but must be *built and run on a Mac* — locally or via the existing Codemagic Mac CI (`codemagic.yaml` already uses `mac_mini_m1`).

2. **On iPhone you need a BLE or WiFi OBD2 adapter.** iOS only allows app Bluetooth access to **BLE (CoreBluetooth)** or **MFi-certified** accessories — *not* the classic Bluetooth (RFCOMM/SPP) that the current Android app uses. So the iOS transport layer must be **BLE**, and the user needs a **BLE ELM327 / OBDLink-class adapter** (or a WiFi adapter).

3. **The KINGBOLEN "Ediag Elite" cannot be fully driven by this app — on any platform.** It is a proprietary, account-activated device whose full-system / bidirectional / ECU-coding functions are locked to KINGBOLEN's own **EDIAG** app and cloud servers. A third-party app can, at best, talk standard OBD2 to it *if* it exposes a generic mode. For full bidirectional control of that specific tool, the EDIAG app (which already supports iPhone) is the supported path. ORION's own diagnostics should target a **standard BLE OBD2 adapter**.

4. **The Android app does not currently build.** Gradle fails with
   `HiltGradlePlugin has been compiled by a more recent version of the Java Runtime (class file version 61.0)` —
   i.e. the build ran on **Java 11** but Hilt's plugin needs **Java 17**. Fix: run Gradle with a JDK 17 toolchain (set `JAVA_HOME` to a 17 JDK, or add a Gradle/Kotlin toolchain pinned to 17). This must be green *before* the KMP conversion to have a known-good baseline.

---

## 2. Target module structure

Convert the single `:app` Android module into a shared multiplatform module plus thin platform apps:

```
:shared            (Kotlin Multiplatform: androidMain / iosMain / commonMain)
   commonMain      domain models, repositories, OBD command set, parsers,
                   ViewModels, AI client, and Compose UI (screens/components)
   androidMain     actual: Bluetooth (classic SPP), USB, Android TTS/STT, Android HTTP engine
   iosMain         actual: BLE (CoreBluetooth), iOS Speech/AVSpeech, Darwin HTTP engine
:androidApp        Android entry point (Activity) — thin
:iosApp            Xcode project hosting Compose UIViewController — thin (built on Mac)
:desktop           existing desktop module (unchanged for now)
```

### Dependency swaps required for multiplatform
| Current (Android-only) | Multiplatform replacement |
|---|---|
| Hilt / KSP DI | **Koin** (KMP-friendly DI) |
| Retrofit + OkHttp + Gson | **Ktor client** (OkHttp engine on Android, Darwin engine on iOS) + **kotlinx.serialization** |
| Room | **SQLDelight** (or drop persistence in v1) |
| Jetpack Navigation Compose | **Compose Multiplatform navigation** (`org.jetbrains.androidx.navigation`) |
| DataStore (prefs) | **multiplatform-settings** |
| `android.bluetooth` classic SPP | `expect/actual` transport — BLE on iOS (see §3) |
| Android `SpeechRecognizer` / `TextToSpeech` | `expect/actual` voice — iOS `SFSpeechRecognizer` / `AVSpeechSynthesizer` |
| Vico charts | Compose Multiplatform charts (e.g. **Koala/koalaplot**) or custom Canvas |

---

## 3. The OBD transport abstraction (core of "make it work with OBD2")

Introduce one platform-agnostic interface in `commonMain`; the existing `ActiveOBDManager`/`OBDRepository` route through it unchanged.

```kotlin
// commonMain
interface ObdTransport {
    val connectionState: StateFlow<ConnectionState>
    val adapterCapability: StateFlow<AdapterCapability>
    suspend fun connect(deviceId: String): Result<Unit>
    suspend fun disconnect()
    suspend fun sendRaw(command: String, timeoutMs: Long): String
}
```

Implementations:
- **androidMain** — wrap the existing `BluetoothOBDManager` (classic SPP) and `UsbOBDManager`.
- **iosMain** — new **BLE** transport over CoreBluetooth. Recommended: use the **Kable** multiplatform BLE library (or raw CoreBluetooth via cinterop). ELM327-class BLE adapters expose a Nordic-UART-style write/notify characteristic pair; the manager writes AT/OBD commands and reassembles notification chunks up to the `>` prompt — then the existing ELM327 init sequence and `OBDResponseParser` are reused verbatim.

The ELM327 command layer, capability detection, DTC/live-data parsing, and all ViewModels are **already platform-agnostic Kotlin** and move to `commonMain` as-is. That is the bulk of the value and it ports cleanly.

### Ediag Elite handling
Add `"EDIAG"` / `"KINGBOLEN"` to the adapter-name detection in `detectCapability(...)`. If the device answers a standard `AT I` it will be recognized and basic OBD2 (read/clear codes, live data) works. The app must **not** claim to perform the Ediag's locked full-system functions — surface a clear note that those require the EDIAG app.

---

## 4. Phased roadmap

- **Phase 0 — Baseline (must do first):** Fix the Java 17 / Hilt build so Android is green. Tag a known-good commit.
- **Phase 1 — KMP skeleton:** Create `:shared`, move domain models + OBD command/parser layer to `commonMain`, stand up `androidApp` against it. Android still builds & runs identically.
- **Phase 2 — Cross-platform infra:** Swap DI→Koin, networking→Ktor, persistence→SQLDelight/settings. Keep Android green at each step.
- **Phase 3 — Move UI:** Migrate Compose screens/components/theme to `commonMain` (Material3 is supported in Compose Multiplatform).
- **Phase 4 — iOS transport & platform actuals:** Implement BLE `ObdTransport`, iOS voice, iOS HTTP engine. Create `iosApp` Xcode project.
- **Phase 5 — iOS build & device test (on a Mac):** Build via Xcode/Codemagic; test on a real iPhone with a **BLE OBD2 adapter** plugged into a car. Iterate.
- **Phase 6 — Parity polish:** Charts, security/seed-key screens, emissions, ORION voice/chat, store submission prep.

Realistic effort: **multiple weeks**, dominated by Phases 2–5.

---

## 5. What "testing" will actually require

- A **Mac** with Xcode (or the Codemagic `mac_mini_m1` workflow, which already exists for Android and can add an iOS workflow).
- An enrolled **Apple Developer account** to run on a physical iPhone / submit to the App Store.
- A **BLE OBD2 adapter** (BLE ELM327 / OBDLink-class) — the Ediag Elite won't serve this role for a custom app.
- A **real vehicle** (or an OBD2 simulator) — most diagnostics can't be validated without live ECU responses.

---

## 6. Immediate next steps

1. Fix the Android Java 17 build (Phase 0) and confirm green.
2. Create the `:shared` module and move the platform-agnostic OBD/domain code (Phase 1).
3. Stand up the BLE `ObdTransport` interface + iOS skeleton for first-light on a Mac.

This file is the source of truth for the port; update it as phases complete.
