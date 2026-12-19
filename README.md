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
2. Builds the APK and uploads it as the **`docklink-apk`** artifact only on **version tags** (e.g. `git tag v10.0 && git push origin v10.0`) or manual **Run workflow** dispatch
3. Publishes a **GitHub Release** when a `v*` tag is pushed

### Optional Release Signing Secrets

To publish a properly signed release APK on GitHub tags, add these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded contents of your `.jks` upload keystore |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key alias (`upload`) password |

If these secrets are not set, tagged releases fall back to uploading the debug APK so the workflow still succeeds.

## Using a Different Package Name on GitHub vs. Google Play

Yes — you can give your GitHub / sideloaded builds a different `applicationId` than the Google Play release so both apps can even be installed **side-by-side** on the same device without signature conflicts.

To do that in your GitHub repository:

1. Open `app/build.gradle.kts` in your GitHub branch.
2. Change `applicationId` inside `defaultConfig`:
   ```kotlin
   defaultConfig {
     applicationId = "com.yourname.docklink.github" // different from Play Store ID
     ...
   }
   ```
3. Optional: update `app_name` in `app/src/main/res/values/strings.xml` (e.g. `DockLink Dev` or `DockLink GH`) so you can tell the two icons apart on your home screen.

`ShizukuProvider` already uses `${applicationId}.shizuku` in `AndroidManifest.xml`, so it adapts automatically. Only if you later add Firebase would you need a matching `google-services.json` entry for the new package name.

## Local Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Requirements: JDK 21 and Android SDK matching `compileSdk` in `app/build.gradle.kts`.

## Notes

- **Target secondary display:** DockLink does **not** enable Android Developer Options' `overlay_display_devices` ("Simulate secondary displays"). If an older build left that overlay enabled on a target device, tap **Reset Display** in **Dock** once to clear it.
- **Wear OS & ADB:** ADB Wireless Debugging requires Wi-Fi on the watch (Wear OS disables Wireless Debugging without Wi-Fi). Outbound apps like Moonlight can work over Bluetooth tethering, while inbound ADB pairing/connecting needs Wi-Fi.
