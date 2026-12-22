# ORION dual-engine AI (cloud + on-device)

One ORION identity, two engines. Cloud = existing Gemini API.
Local = LiteRT-LM 0.20.0 running Qwen3-0.6B INT4 on the phone.

## Model
- File: `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm`
- Size: 343,490,560 bytes (328 MiB), downloaded on user tap only,
  never bundled in the APK. Resumable (.part + Range), SHA-256
  verified before install, atomic rename, delete in Settings.
- Pinned revision: `8d42ab5f1db14cad987fac57aeb17d070f9e180d`
  (huggingface.co/litert-community/Qwen3-0.6B)
- SHA-256: `bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0`
- License: Apache-2.0 (Qwen3-0.6B; quantized by litert-community).
  Keep this notice with redistributed copies.
- Stored in app-private `filesDir/models/`, excluded from backup.
- RAM gate: local stays off under 6 GB total RAM.

## Routing (Settings → ORION AI)
- Auto: cloud when internet validated; local when offline or the
  cloud call fails and the model is installed.
- Cloud: cloud only. Local: on-device only, no network; exchanges
  flagged localOnly and never resent to cloud as history.
- Every reply labelled "ORION · cloud" or "ORION · on-device".
- Shared VIN-scoped thread history; local gets short system prompt
  + last 8 short exchanges (4096-token context).
- Local cannot search web, see photos, or hear sounds; it says so.
  Vision/attachment/sound paths stay cloud.
- Voice: Local mode prefers on-device speech recognition
  (API 31+ where available) + EXTRA_PREFER_OFFLINE.

## Toolchain
Kotlin 2.1.0 → 2.3.21, KSP → 2.3.6, `-Xskip-metadata-version-check`,
`ksp(kotlin-metadata-jvm:2.4.21)`, Hilt 2.54 → 2.57.2 (2.54 KSP
processor crashes on Kotlin 2.3), AGP 8.9.1 → 8.13.2 + Gradle
8.11.1 → 8.13 (old D8 cannot dex LiteRT-LM's Java 25 classes).
No AGP 9 migration.
Bytecode stays Java 17; Codemagic builds with JDK 21.

## Not yet verified
Real tokens/sec, GPU/OpenCL behaviour, RAM beside OBD/camera,
answer quality, download speed, battery/heat, offline voice pack —
all need Liv's phone + model download + airplane-mode test.
