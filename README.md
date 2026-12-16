# MAC Changer (Material 3 / Jetpack Compose)

A clean, modern Android MAC address spoofer built with **Kotlin**, **Jetpack Compose**, and **Native Material 3 (Dynamic Color / Material You)**, targeting **Android SDK 35** (`buildToolsVersion = "35.0.0"`, `minSdk = 26`).

## Features
- **Interfaces (Home):** Lists Wi-Fi interfaces (`wlan0`, `wifi-aware0`, etc.) with UP/DOWN status, current MAC, IPv4 info, validated MAC input, unicast locally-administered randomizer, save-as-profile, and one-tap **Set MAC** with post-apply verification.
- **Profiles:** Save, edit, delete, and apply named MAC profiles with local DataStore persistence.
- **Settings & Compatibility:**
  - Tests **Root access (`su`)**, **Network shell tools (`ip` / `ifconfig`)**, and detects **MACsposed** / **Libresposed** on Android 12+.
  - Direct links to **MACsposed**, **Libresposed**, and **LSPosed**.
  - Optional **Wi-Fi interfaces only** filter and **Restore last MAC on boot**.

## Requirements
- **Android Studio** (Ladybug or newer) with **JDK 17**
- **Android SDK Platform 35** and **Android SDK Build-Tools 35.0.0**
- **Rooted Android device** (Magisk / KernelSU / APatch)
- On **Android 12–17**: **MACsposed** or **Libresposed** installed and enabled in **LSPosed** so Android's framework MAC randomizer does not revert changes.

## Build & Test
```bash
# Run pure-JVM :core unit tests (no Android SDK required)
./gradlew :core:test

# Build debug APK (requires Android SDK 35 & Build-Tools 35.0.0)
./gradlew :app:assembleDebug
```
