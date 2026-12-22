# DockLink

**DockLink** is a low-latency Android control deck for **Wireless ADB**, **scrcpy**, **Bluetooth HID**, and a built-in **Local Web Hub** — built with Kotlin, Jetpack Compose, and Material 3 for phones, tablets, Android TV, and Wear OS.

---

## Modular Architecture & Dependency Graph

DockLink is organized into clean, independent Gradle modules to maximize compilation speed, maintainability, and platform separation:

```
                  ┌──────────────┐
                  │   :ui-icons  │
                  └──────▲───────┘
                         │
         ┌───────────────┴───────────────┐
         │                               │
         │                        ┌──────┴─────────┐
         │                        │ :core-foundation│
         │                        └──────▲─────────┘
         │                               │
         ├───────────────────────┬───────┴─────────┬──────────────────────┐
         │                       │                 │                      │
   ┌─────┴───────┐         ┌─────┴─────┐     ┌─────┴──────┐         ┌─────┴────────┐
   │ :core-link  │         │ :core-rem │     │ :core-ctrl │         │ :core-autom  │
   └─────────────┘         └─────▲─────┘     └────────────┘         └──────────────┘
                                 │
                         ┌───────┴─────────┬──────────────────────┬──────────────────────┐
                         │                 │                      │                      │
                  ┌──────┴─────┐    ┌──────┴─────────┐     ┌──────┴──────┐        ┌──────┴──────┐
                  │   :data    │    │ :engine-moonl  │     │ :engine-tai │        │ :engine-st  │
                  └──────▲─────┘    └──────────────────────┘     └─────────────┘        └─────────────┘
                         │
                  ┌──────┴────────────────────────┐
                  │             :app              │  (Phone / Tablet / TV)
                  └───────────────────────────────┘

                  ┌───────────────────────────────┐
                  │             :wear             │  (Standalone Wear OS)
                  └───────────────────────────────┘
```

- **`:app`**: Phone, tablet, and Android TV application interface and navigation host.
- **`:wear`**: Standalone Wear OS watch application with Wear-specific Compose UI and Data Layer sync.
- **`:core-foundation`**: Shared utilities, cryptographic generators, and common base models.
- **`:core-link`**: Device communication, mDNS discovery, and NearBy pairing layers.
- **`:core-remote`**: Remote desktop protocols (VNC RFB, FreeRDP bridge, Extra Remotes).
- **`:core-controller`**: Bluetooth HID peripheral host, USB-HID PID rumble, and DSU 6-axis IMU server.
- **`:core-automation`**: Scenes, macros, routines, and scheduled tasks.
- **`:data`**: Local persistence (Room database, DataStore preferences, repository data layers).
- **`:ui-icons`**: Shared material and custom icon resources.
- **`:engine-moonlight`**: GameStream / Moonlight streaming engine and ENet UDP control client.
- **`:engine-tailnet`**: Embedded networking and Tailscale/WireGuard proxy engines.
- **`:engine-steam`**: Steam remote integration and app ID shortcut management.

---

## Git Branching Strategy

- **`main`**: Stable and release-ready production builds.
- **`dev`**: Daily development, integration, and feature staging.
- **`feature/*`**: Individual feature development and experimentation.
- **`fix/*`**: Bug fixes and stability improvements.
- **`experimental/*`**: Experimental protocols and native library bindings (e.g., native FreeRDP JNI).
- **`release/*`**: Release preparation and version bumping.

---

## Build Variants & Distribution Channels

DockLink supports two distribution flavor dimensions across `debug` and `release` build types:

1. **`googlePlay`**: Targets Google Play distribution (`applicationId = "com.aistudio.docklink.v7k2mx"`).
2. **`github`**: Targets sideloaded GitHub distribution (`applicationId = "com.dock.link"`), allowing side-by-side coexistence with Google Play installs while maintaining matching Wear Data Layer IDs.

### Local Build Commands

```bash
# Run unit & Robolectric tests across modules
./gradlew testDebugUnitTest

# Build phone & Wear OS debug APKs (GitHub distribution)
./gradlew :app:assembleGithubDebug :wear:assembleGithubDebug

# Build Universal AAB / APK bundles for release
./gradlew :app:assembleGithubRelease :wear:assembleGithubRelease
```

---

## GitHub Actions Workflows

Workflows are modularized under `.github/workflows/`:
- **`test.yml`**: Runs unit and Robolectric tests on push/PR.
- **`build-phone.yml`**: Path-triggered compilation for phone/tablet/TV changes.
- **`build-wear.yml`**: Path-triggered compilation for Wear OS changes.
- **`release.yml`**: Tag-triggered (`v*`) release build producing signed phone and watch APKs/AABs.
- **`experimental.yml`**: Manual workflow dispatch for native library and experimental RDP JNI builds.

---

## Documentation & Troubleshooting

- **Target secondary display:** DockLink does **not** enable Android Developer Options' `overlay_display_devices`. If an older build left that overlay enabled, tap **Reset Display** in **Dock**.
- **Wear OS & ADB:** Wireless Debugging on watches requires active Wi-Fi.
- **Gradle Performance Caching:** Configuration cache (`org.gradle.configuration-cache=true`) and parallel execution (`org.gradle.parallel=true`) are pre-configured in `gradle.properties`.
