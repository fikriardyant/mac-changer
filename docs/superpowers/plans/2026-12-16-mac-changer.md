# MAC Changer (Material 3) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a native Material 3 Jetpack Compose Android app (targeting Android SDK 35 / Build Tools 35.0.0) that manages Wi-Fi MAC spoofing and saved profiles via root (`su`), with built-in root and MACsposed/Libresposed compatibility checks and tool links.

**Architecture:** A two-module Gradle Kotlin project separating pure-JVM domain logic (`:core` — MAC validation/randomization, safe shell command building, `ip` output parsing, profile serialization, and compatibility evaluation) from the Android Jetpack Compose + Material 3 UI and system integration (`:app` — `su` shell executor, DataStore persistence, `PackageManager` checks, boot receiver, and 3-tab Compose UI).

**Tech Stack:** Kotlin 2.0, Gradle 8.9 (Kotlin DSL), Android Gradle Plugin 8.7, Jetpack Compose BOM + Material 3 (Dynamic Color), Jetpack DataStore Preferences, `kotlinx.serialization-json`, Kotlin Coroutines, JUnit 5 (for `:core` JVM tests).

**Spec:** `docs/superpowers/specs/2026-12-16-mac-changer-spec.md`

## Global Constraints

- `compileSdk = 35`, `targetSdk = 35`, `buildToolsVersion = "35.0.0"`, `minSdk = 26`.
- UI must be 100% Jetpack Compose with Native Material 3 (`dynamicDarkColorScheme` / `dynamicLightColorScheme` on Android 12+, Material 3 fallback on Android 8–11).
- Root-only backend (`su -c`); no bundled Xposed/LSPosed hook code.
- Compatibility checks in Settings must test root (`su`), shell tools (`ip`/`ifconfig`), and detect MACsposed (`com.berdik.macsposed`) / Libresposed / LSPosed, with clickable links to MACsposed, Libresposed, and LSPosed.
- Pure-JVM `:core` module must have zero Android framework imports so all domain logic is unit-tested via JVM tests.

## Review Focus

1. **Invalid, multicast, broadcast, or all-zero MAC addresses** (e.g., `01:23:45:67:89:AB`, `00:00:00:00:00:00`, `FF:FF:FF:FF:FF:FF`, lowercase/hyphenated input) — must normalize valid inputs to uppercase colon-separated format, reject multicast/broadcast/zero MACs with a clear error, and guarantee random MACs are unicast + locally administered (`(b0 and 0xFE) or 0x02`). *(Pinned in Task 2)*
2. **Shell injection via malformed interface names** (e.g., `wlan0; rm -rf /`, spaces, backticks) — interface names must strictly match `^[a-zA-Z0-9._-]+$` before any shell command is built. *(Pinned in Task 3)*
3. **Android 12+ MAC randomization silently reverting a spoofed MAC** — `ip link set` may exit 0 while Android immediately resets the address; post-apply verification must compare the live re-read MAC against the requested MAC and report `RevertedBySystem` with guidance to check MACsposed/Libresposed. *(Pinned in Task 3 & Task 6)*
4. **Interface UP/busy failure or missing `ip` binary** — command builder must sequence `down -> set address -> up` and support `ifconfig` fallback when `ip` is absent, surfacing stderr cleanly. *(Pinned in Task 3)*
5. **Blank/duplicate profile names or corrupt stored JSON** — profile serialization/validation must reject blank names or invalid MACs and recover gracefully (empty list + error state) from malformed JSON without crashing. *(Pinned in Task 4)*

---

### Task 1: Project Scaffolding & Gradle Configuration

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `gradle/libs.versions.toml`
- Create: `core/build.gradle.kts`
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/proguard-rules.pro`

**Interfaces:**
- Consumes: None
- Produces: Multi-module Gradle project (`:core` Kotlin JVM + `:app` Android SDK 35, `buildToolsVersion = "35.0.0"`, Compose + Material 3).

- [ ] **Step 1: Create root Gradle files and version catalog**

Create `gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`, and `gradle.properties` pinning:
- `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, `buildToolsVersion = "35.0.0"`
- Kotlin `2.0.21`, AGP `8.7.2`, Compose BOM `2024.10.01`, `kotlinx-serialization-json 1.7.3`, `datastore-preferences 1.1.1`, `coroutines 1.9.0`, `junit-jupiter 5.11.3`.

- [ ] **Step 2: Create `:core` and `:app` Gradle build files and `AndroidManifest.xml`**

Configure `core/build.gradle.kts` as `kotlin("jvm")` + `kotlin("plugin.serialization")` with JUnit 5 `useJUnitPlatform()`.
Configure `app/build.gradle.kts` with `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, `buildToolsVersion = "35.0.0"`, `compose = true`, `implementation(project(":core"))`, Material 3, Material Icons Extended, Navigation Compose, Lifecycle ViewModel Compose, and DataStore Preferences.
Declare `RECEIVE_BOOT_COMPLETED`, `ACCESS_WIFI_STATE`, `ACCESS_NETWORK_STATE`, and `<queries>` entries for `com.berdik.macsposed` and Libresposed packages in `app/src/main/AndroidManifest.xml`.

- [ ] **Step 3: Verify project structure and Gradle files**

Verify all Gradle files and manifest syntax are consistent and free of unresolved catalog aliases.

- [ ] **Step 4: Commit**

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties gradle/libs.versions.toml core/build.gradle.kts app/build.gradle.kts app/src/main/AndroidManifest.xml app/proguard-rules.pro
git commit -m "chore: scaffold multi-module Android SDK 35 Compose project"
```

---

### Task 2: MAC Address Validation, Normalization & Randomizer (`:core`)

**Files:**
- Create: `core/src/main/kotlin/com/macchanger/core/MacAddress.kt`
- Test: `core/src/test/kotlin/com/macchanger/core/MacAddressTest.kt`

**Interfaces:**
- Consumes: None
- Produces:
  - `MacValidationResult` sealed interface (`Valid(val normalized: String)` | `Invalid(val reason: String)`)
  - `MacAddress.validate(input: String): MacValidationResult`
  - `MacAddress.isValid(input: String): Boolean`
  - `MacAddress.generateRandom(random: Random = Random.Default): String`

- [ ] **Step 1: Write failing tests in `core/src/test/kotlin/com/macchanger/core/MacAddressTest.kt`**

```kotlin
class MacAddressTest {
    @Test fun `normalizes lowercase and hyphenated valid unicast MAC`() {
        val result = MacAddress.validate("e4-c4-83-73-4e-b5")
        assertEquals(MacValidationResult.Valid("E4:C4:83:73:4E:B5"), result)
    }

    @Test fun `rejects all-zero and broadcast MACs`() {
        assertTrue(MacAddress.validate("00:00:00:00:00:00") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("FF:FF:FF:FF:FF:FF") is MacValidationResult.Invalid)
    }

    @Test fun `rejects multicast MAC where LSB of first octet is 1`() {
        assertTrue(MacAddress.validate("01:23:45:67:89:AB") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("33:33:00:00:00:01") is MacValidationResult.Invalid)
    }

    @Test fun `rejects malformed length or non-hex characters`() {
        assertTrue(MacAddress.validate("ZZ:11:22:33:44:55") is MacValidationResult.Invalid)
        assertTrue(MacAddress.validate("AA:BB:CC:DD:EE") is MacValidationResult.Invalid)
    }

    @Test fun `generateRandom always produces valid unicast locally-administered MAC`() {
        repeat(100) {
            val mac = MacAddress.generateRandom()
            assertEquals(MacValidationResult.Valid(mac), MacAddress.validate(mac))
            val firstByte = mac.substring(0, 2).toInt(16)
            assertEquals(0, firstByte and 0x01, "Must be unicast")
            assertEquals(0x02, firstByte and 0x02, "Must be locally administered")
        }
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run `:core` test suite and confirm failure due to missing `MacAddress`.

- [ ] **Step 3: Implement `MacAddress` in `core/src/main/kotlin/com/macchanger/core/MacAddress.kt`**

Implement `validate`, `isValid`, and `generateRandom` using regex `^([0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}$`, rejecting `00:00:00:00:00:00`, `FF:FF:FF:FF:FF:FF`, and multicast addresses (`(firstByte and 1) != 0`). In `generateRandom`, mask first byte with `(byte and 0xFE) or 0x02`.

- [ ] **Step 4: Run tests to verify they pass**

Run `:core` tests and verify all 5 test cases pass.

- [ ] **Step 5: Commit**

```bash
git add core/src/main/kotlin/com/macchanger/core/MacAddress.kt core/src/test/kotlin/com/macchanger/core/MacAddressTest.kt
git commit -m "feat(core): add MAC address validator, normalizer, and randomizer"
```

---

### Task 3: Safe Shell Command Builder & Network Interface Parser (`:core`)

**Files:**
- Create: `core/src/main/kotlin/com/macchanger/core/NetworkInterfaceInfo.kt`
- Create: `core/src/main/kotlin/com/macchanger/core/ShellCommandBuilder.kt`
- Create: `core/src/main/kotlin/com/macchanger/core/InterfaceParser.kt`
- Test: `core/src/test/kotlin/com/macchanger/core/ShellCommandBuilderTest.kt`
- Test: `core/src/test/kotlin/com/macchanger/core/InterfaceParserTest.kt`

**Interfaces:**
- Consumes: `MacAddress` from Task 2
- Produces:
  - `data class NetworkInterfaceInfo(val name: String, val currentMac: String, val isUp: Boolean, val ipv4Address: String? = null, val ssid: String? = null)`
  - `enum class ShellTool { IP_LINK, IFCONFIG }`
  - `ShellCommandBuilder.isValidInterfaceName(name: String): Boolean`
  - `ShellCommandBuilder.buildSetMacCommand(iface: String, newMac: String, tool: ShellTool = ShellTool.IP_LINK): Result<String>`
  - `ShellCommandBuilder.buildReadMacCommand(iface: String): Result<String>`
  - `InterfaceParser.parseIpLinkOutput(ipLinkOutput: String, ipAddrOutput: String = "", wifiOnly: Boolean = true): List<NetworkInterfaceInfo>`
  - `MacApplyVerification.evaluate(requestedMac: String, actualMacAfterApply: String?): MacApplyOutcome` (`Applied`, `RevertedBySystem`, `VerificationFailed`)

- [ ] **Step 1: Write failing tests for `ShellCommandBuilder` and `InterfaceParser`**

Test cases:
- Rejects shell injection interface names (`wlan0; id`, `wlan0 && reboot`, empty string).
- Rejects invalid MAC addresses in `buildSetMacCommand`.
- Builds `ip link set dev wlan0 down && ip link set dev wlan0 address E4:C4:83:73:4E:B5 && ip link set dev wlan0 up` for `IP_LINK`.
- Builds `ifconfig wlan0 down && ifconfig wlan0 hw ether E4:C4:83:73:4E:B5 && ifconfig wlan0 up` for `IFCONFIG`.
- Parses sample `ip -o link show` + `ip -o -4 addr show` output containing `lo`, `dummy0`, `wlan0`, `wifi-aware0` — filtering to `wlan*`/`wifi*` when `wifiOnly = true` and returning all non-loopback ethernet interfaces when `wifiOnly = false`.
- `MacApplyVerification.evaluate` returns `Applied` on case-insensitive match, `RevertedBySystem` when a different valid MAC is returned, and `VerificationFailed` when null/unreadable.

- [ ] **Step 2: Run tests to verify they fail**

- [ ] **Step 3: Implement `NetworkInterfaceInfo`, `ShellCommandBuilder`, and `InterfaceParser`**

- [ ] **Step 4: Run tests to verify they pass**

- [ ] **Step 5: Commit**

```bash
git add core/src/main/kotlin/com/macchanger/core/ core/src/test/kotlin/com/macchanger/core/
git commit -m "feat(core): add safe shell command builder, interface parser, and apply verification"
```

---

### Task 4: Profile Model, Validation & JSON Serializer (`:core`)

**Files:**
- Create: `core/src/main/kotlin/com/macchanger/core/MacProfile.kt`
- Create: `core/src/main/kotlin/com/macchanger/core/ProfileStoreSerializer.kt`
- Test: `core/src/test/kotlin/com/macchanger/core/ProfileStoreSerializerTest.kt`

**Interfaces:**
- Consumes: `MacAddress` (Task 2), `ShellCommandBuilder.isValidInterfaceName` (Task 3)
- Produces:
  - `data class MacProfile(val id: String, val name: String, val interfaceName: String, val macAddress: String)`
  - `ProfileValidator.validate(name: String, interfaceName: String, macAddress: String): Result<Unit>`
  - `ProfileStoreSerializer.encode(profiles: List<MacProfile>): String`
  - `ProfileStoreSerializer.decode(raw: String): Result<List<MacProfile>>`

- [ ] **Step 1: Write failing tests in `ProfileStoreSerializerTest.kt`**

Test cases:
- Round-trips a list of `MacProfile`s (`5001`, `5002`) cleanly through `encode` and `decode`.
- Rejects blank profile name, invalid interface name, or invalid MAC in `ProfileValidator.validate`.
- Returns `Result.failure` (never throws uncaught) on corrupt JSON input.
- Handles empty string `""` as empty list `emptyList()`.

- [ ] **Step 2: Run tests to verify they fail**

- [ ] **Step 3: Implement `MacProfile`, `ProfileValidator`, and `ProfileStoreSerializer`**

- [ ] **Step 4: Run tests to verify they pass**

- [ ] **Step 5: Commit**

```bash
git add core/src/main/kotlin/com/macchanger/core/MacProfile.kt core/src/main/kotlin/com/macchanger/core/ProfileStoreSerializer.kt core/src/test/kotlin/com/macchanger/core/ProfileStoreSerializerTest.kt
git commit -m "feat(core): add profile validation and JSON serialization"
```

---

### Task 5: Compatibility Diagnostics Evaluator & Tool Links (`:core`)

**Files:**
- Create: `core/src/main/kotlin/com/macchanger/core/CompatibilityEvaluator.kt`
- Test: `core/src/test/kotlin/com/macchanger/core/CompatibilityEvaluatorTest.kt`

**Interfaces:**
- Consumes: None
- Produces:
  - `enum class CheckStatus { PASS, WARN, FAIL }`
  - `data class CheckItem(val title: String, val status: CheckStatus, val detail: String)`
  - `data class ToolLink(val name: String, val description: String, val url: String)`
  - `data class EnvironmentSnapshot(val sdkInt: Int, val hasRoot: Boolean, val rootProviderHint: String?, val hasIpCommand: Boolean, val hasIfconfigCommand: Boolean, val installedMacHooks: List<String>)`
  - `CompatibilityEvaluator.evaluate(snapshot: EnvironmentSnapshot): CompatibilityReport`
  - `CompatibilityEvaluator.KNOWN_HOOK_PACKAGES: Map<String, String>` (MACsposed, Libresposed)
  - `CompatibilityEvaluator.RECOMMENDED_TOOLS: List<ToolLink>` (MACsposed, Libresposed, LSPosed GitHub URLs)

- [ ] **Step 1: Write failing tests in `CompatibilityEvaluatorTest.kt`**

Test cases:
- Android 15 (SDK 35) + Root + `ip` + `MACsposed` installed -> all checks `PASS`, `isReady = true`.
- Android 15 (SDK 35) + Root + `ip` + no MAC hook installed -> Hook check is `WARN` explaining Android 12+ MAC randomization requires MACsposed/Libresposed in LSPosed.
- Android 11 (SDK 30) + Root + `ip` + no MAC hook installed -> Hook check is `PASS` (not required below Android 12).
- No Root -> Root check is `FAIL`, `isReady = false`.
- Neither `ip` nor `ifconfig` available -> Shell tools check is `FAIL`, `isReady = false`.
- `RECOMMENDED_TOOLS` contains valid `https://github.com/...` URLs for MACsposed, Libresposed, and LSPosed.

- [ ] **Step 2: Run tests to verify they fail**

- [ ] **Step 3: Implement `CompatibilityEvaluator.kt`**

- [ ] **Step 4: Run tests to verify they pass**

- [ ] **Step 5: Commit**

```bash
git add core/src/main/kotlin/com/macchanger/core/CompatibilityEvaluator.kt core/src/test/kotlin/com/macchanger/core/CompatibilityEvaluatorTest.kt
git commit -m "feat(core): add root and MACsposed/Libresposed compatibility evaluator"
```

---

### Task 6: Android System Layer — Root Shell, Repositories, Diagnostics & Boot Receiver (`:app`)

**Files:**
- Create: `app/src/main/kotlin/com/macchanger/app/data/RootShellExecutor.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/data/MacSpooferRepository.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/data/ProfileRepository.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/data/SettingsRepository.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/data/AndroidCompatibilityChecker.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/receiver/BootRestoreReceiver.kt`

**Interfaces:**
- Consumes: `:core` (`MacAddress`, `ShellCommandBuilder`, `InterfaceParser`, `MacApplyVerification`, `MacProfile`, `ProfileStoreSerializer`, `CompatibilityEvaluator`)
- Produces:
  - `RootShellExecutor.execRoot(command: String, timeoutMs: Long = 5000): ShellResult`
  - `MacSpooferRepository.loadInterfaces(wifiOnly: Boolean): Result<List<NetworkInterfaceInfo>>`
  - `MacSpooferRepository.applyMac(iface: String, newMac: String): MacApplyResult`
  - `ProfileRepository` (`profiles: Flow<List<MacProfile>>`, `saveProfile`, `deleteProfile`)
  - `SettingsRepository` (`wifiOnly: Flow<Boolean>`, `restoreOnBoot: Flow<Boolean>`, `lastApplied: Flow<Pair<String, String>?>`)
  - `AndroidCompatibilityChecker.runDiagnostics(): CompatibilityReport`

- [ ] **Step 1: Implement `RootShellExecutor` and `MacSpooferRepository`**

Use `ProcessBuilder("su", "-c", command)` on `Dispatchers.IO` with timeout handling, stdout/stderr capture, `ip` -> `ifconfig` fallback, and post-apply live MAC verification via `MacApplyVerification.evaluate`.

- [ ] **Step 2: Implement `ProfileRepository`, `SettingsRepository`, and `BootRestoreReceiver`**

Back both repositories with Jetpack DataStore Preferences (`stringPreferencesKey`, `booleanPreferencesKey`). In `BootRestoreReceiver`, when `restoreOnBoot` is true and `lastApplied` exists, apply the saved `(interfaceName, macAddress)` via `goAsync()`.

- [ ] **Step 3: Implement `AndroidCompatibilityChecker`**

Check `su -c id`, `which ip`, `which ifconfig`, detect installed packages from `CompatibilityEvaluator.KNOWN_HOOK_PACKAGES` via `PackageManager.getPackageInfo`, and delegate scoring to `CompatibilityEvaluator.evaluate`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/kotlin/com/macchanger/app/data/ app/src/main/kotlin/com/macchanger/app/receiver/
git commit -m "feat(app): add root shell executor, DataStore repositories, diagnostics, and boot receiver"
```

---

### Task 7: Material 3 Theme, State Management & Compose UI (`:app`)

**Files:**
- Create: `app/src/main/kotlin/com/macchanger/app/ui/theme/Theme.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/ui/MainViewModel.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/ui/screens/InterfacesScreen.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/ui/screens/ProfilesScreen.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/ui/screens/SettingsScreen.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/ui/components/ProfileEditorDialog.kt`
- Create: `app/src/main/kotlin/com/macchanger/app/MainActivity.kt`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/values/themes.xml`

**Interfaces:**
- Consumes: All repositories and `AndroidCompatibilityChecker` from Task 6 + `:core` models
- Produces: Complete 3-tab Native Material 3 Jetpack Compose Android application (`Interfaces`, `Profiles`, `Settings`).

- [ ] **Step 1: Implement `MacChangerTheme` (Native Material 3)**

Use `dynamicDarkColorScheme` / `dynamicLightColorScheme` on API 31+ (`Build.VERSION.SDK_INT >= Build.VERSION_CODES.S`) with clean Material 3 fallback palettes and edge-to-edge `enableEdgeToEdge()` in `MainActivity`.

- [ ] **Step 2: Implement `MainViewModel`**

Expose `StateFlow<MainUiState>` combining interfaces, profiles, settings, compatibility report, loading flags, and one-shot snackbar events (`SharedFlow<String>`).

- [ ] **Step 3: Implement `InterfacesScreen`, `ProfilesScreen`, `ProfileEditorDialog`, and `SettingsScreen`**

- `InterfacesScreen`: Elevated Material 3 cards per interface showing current MAC, IP/SSID, validated `OutlinedTextField` for New MAC, Shuffle (randomize) + Save Profile icon buttons, and filled **Set MAC** button.
- `ProfilesScreen`: Material 3 cards per profile (`name`, `interfaceName`, `macAddress`) with **Set MAC**, **Edit**, **Delete** actions, plus FAB for **New Profile**.
- `SettingsScreen`:
  - Compatibility Check card with **Run Checks** button displaying status chips (`PASS` / `WARN` / `FAIL`) for Root, Shell Tools, and MACsposed/Libresposed.
  - **Required / Companion Tools** section with clickable cards opening GitHub links for MACsposed, Libresposed, and LSPosed.
  - Preferences switches: **Wi-Fi interfaces only** and **Restore last MAC on boot**.

- [ ] **Step 4: Wire `MainActivity` with Material 3 `Scaffold` + `NavigationBar` + `SnackbarHost`**

- [ ] **Step 5: Verify all `:core` unit tests pass and review Android source files for compilation cleanliness**

- [ ] **Step 6: Commit**

```bash
git add app/src/main/
git commit -m "feat(app): implement Material 3 Jetpack Compose UI for Interfaces, Profiles, and Settings"
```
