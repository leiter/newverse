# iOS Setup Guide

**Status:** setup steps current; **iOS itself is in progress with known issues.**
Before changing bundle IDs or Firebase wiring, read
`plans/build-identity-and-firebase-wiring.md`. Release readiness:
`reports/apple-store-release-status.md`.

## Overview

The iOS app uses SwiftUI wrapper with Kotlin Multiplatform shared code, Compose Multiplatform UI, and GitLive Firebase SDK.

## Prerequisites

- macOS Monterey+
- Xcode 15.0+
- CocoaPods: `sudo gem install cocoapods`

## First Time Setup (15 min)

### 1. Build Shared Framework

```bash
cd /path/to/newverse
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
```

### 2. Install CocoaPods

```bash
cd iosApp
pod install
```

### 3. Open in Xcode

```bash
open iosApp.xcworkspace  # NOT .xcodeproj
```

### 4. Configure Code Signing

1. Select iosApp target
2. Signing & Capabilities → Set Team
3. Xcode auto-manages signing

## Firebase Configuration

### Where the plists live

In the brand pack (`brands/README.md`), one per build configuration:

```
brands/<id>/firebase/ios/
├── GoogleService-Info-Debug-Buy.plist    # development project
├── GoogleService-Info-Debug-Sell.plist   # development project
└── GoogleService-Info-Release-Buy.plist  # release project (Release-Sell: not set up)
```

The "Copy Firebase Plist" build phase (`iosApp/copy-firebase-plist.sh`) copies the one
for `NEWVERSE_BRAND` and `CONFIGURATION` into the app as `GoogleService-Info.plist`; a
pack with `"firebaseFrom": "<other>"` in its `brand.json` uses that pack's plists. The
phase fails the build when the plist's `BUNDLE_ID` is not the build's bundle id, or
its `REVERSED_CLIENT_ID` is not `GOOGLE_REVERSED_CLIENT_ID`. For another brand, build
with `brands/build-ios.sh`, which sets both from the pack.

## Build Variants

| Variant | Bundle ID | Scheme |
|---------|-----------|--------|
| Buy | com.together.buy | iosApp-Buy |
| Sell | com.together.sell | iosApp-Sell |

## Build Commands

```bash
# Simulator (M1/M2)
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64

# Simulator (Intel)
./gradlew :shared:linkDebugFrameworkIosX64

# Real Device
./gradlew :shared:linkDebugFrameworkIosArm64
```

## Daily Development

1. Make changes to shared Kotlin code
2. Rebuild framework: `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`
3. Run in Xcode: ⌘R

Swift-only changes don't need framework rebuild.

## GitLive + Firebase Architecture

```
Your Kotlin Code (commonMain)
    ↓
GitLive Firebase SDK (dev.gitlive:firebase-*)
    ↓
Native Firebase SDK (CocoaPods)
```

Both GitLive AND native Firebase dependencies are required:
- **GitLive**: Cross-platform Kotlin API
- **Native Firebase**: Actual implementation

## Troubleshooting

### Framework not found
```bash
./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
```

### Module 'FirebaseAuth' not found
Open `.xcworkspace`, not `.xcodeproj`

### CocoaPods issues
```bash
cd iosApp
pod deintegrate && pod install
```

### Clean everything
```bash
./gradlew clean
cd iosApp
rm -rf Pods && pod install
# Xcode: Shift+⌘+K
```

## Key Directories

```
iosApp/
├── iosApp/
│   ├── NewverseApp.swift       # App entry
│   └── ContentView.swift       # Main view
├── iosApp.xcworkspace          # Open this
└── Podfile                     # Dependencies

shared/src/iosMain/kotlin/      # iOS-specific Kotlin
├── MainViewController.kt       # Compose wrapper
└── KoinInitializer.kt          # DI setup
```

## Success Indicators

- Xcode builds without errors
- App launches on simulator
- Firebase logs show initialization
- Can navigate between screens
