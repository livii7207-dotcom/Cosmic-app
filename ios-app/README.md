# ORION iOS App (Separate Codebase)

This folder contains a **separate iOS SwiftUI app implementation** that mirrors the current Android APK UX/flows while staying isolated from the Android modules.

## What is mirrored

- Route/screen structure:
  - Connection, Dashboard, Diagnostics, Live Data, Security, Emissions
  - Assistant, VIN Scan, Pay Per Key, Smart Key, Chip Clone, Settings
- Cosmic purple/neon-blue visual style
- Bottom navigation behavior
- Assistant chat with **text + image** responses
- Smart Key flow with dynamic header + iPod-style card carousel vibe
- VIN flow with capture stage + result stage and scan-again reset

## Separation guarantee

- Android app remains under `app/`
- iOS app remains under `ios-app/`
- No cross-module coupling was introduced

## Open in Xcode

This repo environment cannot build iOS binaries (requires macOS + Xcode), but these files are structured for direct use in an iOS SwiftUI target:

1. Create a new iOS App project in Xcode (SwiftUI, iOS 17+ recommended).
2. Copy `ios-app/ORIONiOS/` into the Xcode project.
3. Ensure the files are added to the app target.

