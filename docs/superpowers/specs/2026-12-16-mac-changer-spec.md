# MAC Changer (Material 3) — Design Spec

**Date:** 2026-12-16
**Target Platform:** Android (`compileSdk = 35`, `targetSdk = 35`, `buildToolsVersion = "35.0.0"`, `minSdk = 26`)
**UI Stack:** Kotlin, Jetpack Compose, Native Material 3 (Dynamic Color / Material You + Light/Dark themes)

## 1. Purpose
A modern, lightweight Android replacement for *Change My Mac* built with Jetpack Compose and Material 3. It focuses strictly on the high-value MAC spoofing workflow and is designed to pair with **MACsposed** or **Libresposed** running under **LSPosed** on rooted Android 12–17 devices (while also working on rooted Android 8–11).

## 2. Core Screens & Navigation
Bottom Navigation Bar (`NavigationBar` in Material 3) with **3 destinations**:
1. **Interfaces (Home)**
   - Lists detected wireless/network interfaces (e.g., `wlan0`, `wifi-aware0`, etc.) parsed from `ip -o link show` / `/sys/class/net`.
   - Each interface card displays:
     - Interface name (`wlan0`), UP/DOWN state badge
     - Current MAC address (read live)
     - Network info (IPv4 address and Wi-Fi SSID when connected, if available)
     - Editable **New MAC** field (auto-formatted uppercase `XX:XX:XX:XX:XX:XX`, live validation)
     - Inline icon buttons: **Randomize MAC** (generates valid unicast locally-administered MAC) and **Save as Profile**
     - Primary button: **Set MAC** (applies via root shell, then re-reads live MAC to verify whether it stuck or was reverted by Android MAC randomization)
   - Pull-to-refresh / top-bar Refresh button to re-read interfaces.
2. **Profiles**
   - Displays saved MAC profiles (e.g., `5001`, `5002`, etc.) with interface name (`wlan0`) and MAC address (`E4:C4:83:73:4E:B5`).
   - Each profile card provides:
     - **Set MAC** (one-tap apply + verification snackbar)
     - **Edit** (opens Material 3 dialog to update name, interface, or MAC, with randomize button)
     - **Delete** (confirmation or undoable snackbar)
   - Floating Action Button (**New Profile**) to create a profile.
   - Local persistence using Jetpack DataStore (JSON-serialized list via `kotlinx.serialization`) so profiles survive app restarts without heavy Room annotation overhead.
3. **Settings & Compatibility**
   - **Environment & Compatibility Diagnostics** (with a **Run All Checks** button):
     - **Root Access (`su`)**: Tests `su -c id` and displays Magisk / KernelSU / APatch root status.
     - **Shell Tools (`ip` / `ifconfig`)**: Verifies `ip` (iproute2) or `ifconfig` availability for changing interface link addresses.
     - **MACsposed / Libresposed / LSPosed Detection**: Checks installed packages (`com.berdik.macsposed`, `io.github.libresposed` / known Libresposed package IDs, and LSPosed/Zygisk indicators) and notes whether Android >= 12 (API 31+) requires a randomization-blocking hook.
     - **Live MAC Change Test (Safe Dry-Run / Verify)**: Optional diagnostic action explaining/testing whether a MAC change persists on the selected interface without being overwritten by Android's randomizer.
   - **Recommended Tools & Links**:
     - Clickable external links (opened via `ACTION_VIEW`) to:
       - **MACsposed** (`https://github.com/DavidBerdik/MACsposed`)
       - **Libresposed** (`https://github.com/matu6968/libresposed`)
       - **LSPosed** (`https://github.com/LSPosed/LSPosed`)
   - **Preferences**:
     - **Restore last spoofed MAC on boot** (toggle, backed by `BOOT_COMPLETED` BroadcastReceiver + DataStore).
     - **Show only Wi-Fi interfaces (`wlan*` / `wifi*`)** (toggle, default ON, so loopback/dummy interfaces don't clutter Home).

## 3. Architecture
Two-module Gradle project:
- `:core` — Pure Kotlin/JVM module (no Android framework dependencies) containing:
  - `MacAddress` value validation, normalization, and unicast locally-administered randomizer
  - `NetworkInterfaceInfo` & `MacProfile` data models
  - `ShellCommandBuilder` (safe `ip link` / `ifconfig` command construction with strict interface-name validation)
  - `InterfaceParser` (parses `ip -o link show` & `ip -4 addr show` output)
  - `CompatibilityEvaluator` (evaluates root, shell tool, Android API level, and MACsposed/Libresposed installation status into structured diagnostic results)
  - `ProfileStoreSerializer` (JSON serialization/deserialization + validation for profiles)
- `:app` — Android application module (`compileSdk = 35`, `targetSdk = 35`, `buildToolsVersion = "35.0.0"`, `minSdk = 26`):
  - `RootShellExecutor` (executes `su -c` commands with timeout and stdout/stderr capture)
  - `AndroidCompatibilityChecker` (uses `PackageManager`, `Build.VERSION.SDK_INT`, and `RootShellExecutor` + `:core` `CompatibilityEvaluator`)
  - `DataStoreProfileRepository` & `SettingsRepository`
  - `BootRestoreReceiver` (`RECEIVE_BOOT_COMPLETED`)
  - Jetpack Compose + Material 3 UI (`MacChangerTheme`, `InterfacesScreen`, `ProfilesScreen`, `SettingsScreen`, `MainViewModel`)

## 4. Non-Goals
- No bundled Xposed/LSPosed module hooks inside this app (assumes MACsposed or Libresposed is installed in LSPosed).
- No network scanner or ARP/device discovery tab.
- No ads, analytics, or telemetry.
