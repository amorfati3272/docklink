# DockLink

**DockLink** is a low-latency Android control deck for **Wireless ADB**, **scrcpy**, **Bluetooth HID**, and a built-in **Local Web Hub** — built with Kotlin, Jetpack Compose, and Material 3 for phones, tablets, Android TV, and Wear OS.

## Features

- **Dock**
  - Quick **Dock Deck** and **Control Deck** launchers with matching mode icons
  - **Wireless Debugging** pairing (`Pair` with 6-digit code), mDNS discovery (`Scan`), manual `Add IP`, friendly names, and rename support
  - Collapsible **Pinned Remote Apps** card (compact when empty)
  - Recovery Journal banner for restoring target display settings after `Turn Target Screen Off`
- **Control**
  - **Bluetooth HID** & **ADB** wireless trackpad, **Air Mouse** (with press-and-hold Left Click and 1-finger vertical wheel scroll), keyboard, media/TV remote, virtual gamepad with macros, and peripheral pass-through
  - Separate saved sensitivities for **Pad Speed** (`1.4x` default) and **Air Speed** (`1.6x` default)
  - Rotate-to-fullscreen trackpad and AMOLED fullscreen mode with manual **Rotate** control
- **Stream**
  - Modes: **Dock** (virtual display via `--new-display`), **Mirror**, **Game**, **Camera**, and **Audio**
  - Bitrate slider from **0.5 Mbps (`500K`)** up to **64 Mbps**, FPS presets, codec selection, and **Turn Target Screen Off** across all modes
  - **UHID / SDK** cursor option on Dock, Mirror, and Game modes
  - Non-overlapping top telemetry bar and unobstructed video viewport
  - Per-device saved stream profiles
- **Hub**
  - Shortcuts for Moonlight (with fork picker), Sunshine, Tailscale, and custom URLs/apps
  - **Home PC** dashboard & Wake-on-LAN
  - **Local Web Hub** server (LAN / Tailscale / `/watch` mode) with rotating PIN and QR code
  - **ADB Remote Install** (install DockLink or push any `.apk` over Wireless ADB)
  - Collapsible **ADB Shell Console**
- **Settings**
  - Theme modes (System, Light, Dark, AMOLED), accent presets, dynamic color
  - **Shizuku Local Bridge** status & permission controls
  - Display restoration, network ports, Web Hub PIN rotation, decoder latency toggle, and session logs

## Localization

Localized `strings.xml` resources are included for:

- English (`values`)
- Turkish (`values-tr`)
- Spanish (`values-es`)
- German (`values-de`)
- French (`values-fr`)
- Japanese (`values-ja`)

> Note: Some secondary UI strings live inline in Compose screens and can be moved into `strings.xml` over time to expand translation coverage.

## GitHub Actions & APK Downloads

The workflow at `.github/workflows/android-build.yml` automatically:

1. Runs unit tests (`:app:testDebugUnitTest`) on every push and pull request to `main` or `master`
2. Only on **version tags** (e.g. `git tag v11.0 && git push origin v11.0`), builds **two separate universal APKs** (including both `arm64-v8a` and `armeabi-v7a`) without modifying the repo's Play Store package ID:
   - **`docklink-phone-*.apk`** — `com.dock.link` (Phone / Tablet / Android TV)
   - **`docklink-wear-*.apk`** — `com.dock.link` (Standalone Wear OS build labeled `DockLink Wear`)
3. Uploads both APKs as the **`docklink-apks`** artifact, and attaches both to a **GitHub Release** on `v*` tags

### Optional Release Signing Secrets

To publish properly signed release APKs on GitHub tags, add these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded contents of your `.jks` upload keystore |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key alias (`upload`) password |

If these secrets are not set, tagged releases fall back to debug-signed APKs so the workflow still succeeds.

## Package Names (Play Store vs. GitHub)

| Build | Package Name (`applicationId`) |
| :--- | :--- |
| Google Play (repo default) | `com.aistudio.docklink.v7k2mx` |
| GitHub Phone / Tablet / TV | `com.dock.link` |
| GitHub Wear OS (standalone) | `com.dock.link` |

- **Play Store vs. GitHub separation:** The repo's `app/build.gradle.kts` always stays on `com.aistudio.docklink.v7k2mx` so Google Play publishing never breaks. GitHub Actions swaps the `applicationId` to `com.dock.link` during CI builds, so GitHub installs stay completely separate from Google Play "My Apps" updates and can even coexist side-by-side.
- **Wear Data Layer Link:** Phone and Wear OS builds share the exact same `applicationId` (`com.dock.link` on GitHub, or `com.aistudio.docklink.v7k2mx` on Google Play) and signing key, which Google Play Services Wearable requires for phone ↔ watch Wear Link communication.

`ShizukuProvider` uses `${applicationId}.shizuku` in `AndroidManifest.xml`, so it adapts automatically to every build.

## Local Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Requirements: JDK 21 and Android SDK matching `compileSdk` in `app/build.gradle.kts`.

## Notes

- **Target secondary display:** DockLink does **not** enable Android Developer Options' `overlay_display_devices` ("Simulate secondary displays"). If an older build left that overlay enabled on a target device, tap **Reset Display** in **Dock** once to clear it.
- **Wear OS & ADB:** ADB Wireless Debugging requires Wi-Fi on the watch (Wear OS disables Wireless Debugging without Wi-Fi). Outbound apps like Moonlight can work over Bluetooth tethering, while inbound ADB pairing/connecting needs Wi-Fi.
