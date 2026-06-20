# Cosmic iOS App — Native Swift/SwiftUI

A full native iOS port of the Cosmic (ORION) vehicle diagnostics app.

## Project Structure

```
ios/
└── CosmicApp/
    ├── CosmicApp.swift          # App entry point
    ├── ContentView.swift        # Root navigation (6 tabs)
    ├── Info.plist               # Permissions, bundle config
    ├── Theme/
    │   └── AppTheme.swift       # Cosmic color palette + modifiers
    ├── Models/
    │   ├── VehicleModels.swift  # VehicleInfo, Session, Connection types
    │   ├── DTCModels.swift      # DTC, ScanResult, health enums
    │   ├── LiveDataModels.swift # PID enum, LiveDataParameter
    │   └── SecurityModels.swift # SecurityStatus, EmissionsStatus
    ├── Services/
    │   ├── AIService.swift      # Gemini API integration
    │   ├── OBDCommands.swift    # OBD-II parser + AT command strings
    │   ├── WiFiOBDManager.swift # WiFi TCP connection (192.168.0.10:35000)
    │   ├── BLEOBDManager.swift  # CoreBluetooth BLE OBD adapter
    │   ├── ActiveOBDManager.swift # Routes WiFi/BLE/Demo, vehicle session
    │   └── VoiceManager.swift  # AVSpeechSynthesizer + SFSpeechRecognizer
    ├── ViewModels/
    │   ├── ConnectionViewModel.swift
    │   ├── AssistantViewModel.swift
    │   ├── DashboardViewModel.swift
    │   ├── DiagnosticsViewModel.swift
    │   ├── LiveDataViewModel.swift
    │   ├── EmissionsViewModel.swift
    │   └── SecurityViewModel.swift
    └── Views/
        ├── Components/
        │   ├── AIOrb.swift           # Animated orb (IDLE/LISTENING/THINKING/SPEAKING)
        │   ├── ChatBubble.swift      # Chat message bubbles
        │   └── CommonComponents.swift # Cards, badges, buttons, gauges
        ├── Connection/ConnectionView.swift
        ├── Assistant/AssistantView.swift
        ├── Dashboard/DashboardView.swift
        ├── Diagnostics/DiagnosticsView.swift
        ├── LiveData/LiveDataView.swift
        ├── Emissions/EmissionsView.swift
        └── Security/SecurityView.swift
```

## How to Open in Xcode

1. **Open Xcode** on your Mac (requires Xcode 15+)
2. **File → New → Project** → iOS → App
   - Product Name: `CosmicApp`
   - Bundle ID: `com.ais.cosmicapp`
   - Interface: `SwiftUI`
   - Language: `Swift`
   - Minimum Deployments: **iOS 16.0**
3. **Delete** the default `ContentView.swift` and `<AppName>App.swift` Xcode creates
4. **Drag all files** from `ios/CosmicApp/` into the Xcode project navigator
   - Make sure "Copy items if needed" is checked
   - Add to the CosmicApp target
5. **Set Info.plist values**:
   - In Build Settings → User-Defined, add `GEMINI_API_KEY = your_key_here`
6. **Add Frameworks** (Xcode links these automatically for iOS targets):
   - CoreBluetooth ✓
   - AVFoundation ✓
   - Speech ✓
   - Network ✓

## Configuration

### Gemini API Key
Add your key in two ways (pick one):

**Option A** — Build Setting:
```
GEMINI_API_KEY = AIza...your_key_here
```

**Option B** — Set directly in `AIService.swift`:
```swift
var apiKey: String = "AIza...your_key_here"
```

### WiFi OBD Adapter
Default IP: `192.168.0.10` port `35000` (standard ELM327 WiFi adapters).
- Connect iPhone to the adapter's WiFi hotspot first
- Then tap "Connect via WiFi" in the app

### Bluetooth OBD Adapter
Supports BLE (Bluetooth LE) adapters with standard GATT profile:
- OBDLink MX+ (recommended)
- Viecar OBD adapters
- OBDII BLE adapters

> **Note**: Classic Bluetooth (non-BLE) OBD adapters require MFi certification on iOS.
> Most modern ELM327-based adapters support WiFi or BLE — both work without restrictions.

## Features

| Feature | Status |
|---------|--------|
| AI Chat (ORION / Gemini 2.5 Flash) | ✅ |
| Voice input (STT) | ✅ |
| Voice output (TTS) | ✅ |
| WiFi OBD-II connection | ✅ |
| Bluetooth LE OBD-II | ✅ |
| Demo mode | ✅ |
| DTC reading & clearing | ✅ |
| Live sensor data (22 PIDs) | ✅ |
| Emissions readiness | ✅ |
| Security/immobilizer status | ✅ |
| Key code reading (UDS Mode 22) | ✅ |
| Immobilizer bypass (clear codes) | ✅ |
| Dark cosmic theme | ✅ |

## App Store Requirements

Before submitting to the App Store:
- [ ] Add app icons (1024×1024 + all required sizes) in Assets.xcassets
- [ ] Add launch screen / splash screen
- [ ] Test on physical device (Bluetooth/WiFi requires real hardware)
- [ ] Sign with your Apple Developer account
- [ ] Set correct bundle ID and Team in Xcode Signing & Capabilities
- [ ] Add Privacy Policy URL in App Store Connect
- [ ] Complete App Store metadata (screenshots, description)
