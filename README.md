# DockLink

**DockLink** is a low-latency Android control deck, remote streaming cockpit, and device-link hub for **Wireless ADB**, **scrcpy**, **Moonlight / Sunshine**, **TightVNC**, **Steam Link**, **FreeRDP**, **Bluetooth HID**, **Embedded Tailnet**, and a built-in **Local Web Hub** — built with Kotlin, Jetpack Compose, and Material 3 for phones, foldables, tablets, **Android TV**, and **Wear OS** (Android 7.0 API 24 through Android 17 API 37).

---

## Key Capabilities & Platform Support (API 24–37)

- **Multi-Protocol Streaming & Remote Desktop**:
  - **scrcpy / Wireless ADB**: Display mirroring, virtual displays, remote camera/audio, and UHID hardware input over Android 11+ SPAKE2+ Wireless Debugging or USB/TCP ADB.
  - **Moonlight / GameStream & Sunshine / Apollo**: Clean-room ENet UDP control, RTSP/RTP video pipeline, pairing PIN support, HDR/HEVC/AV1 codec selection, and low-latency gamepad/mouse/touchpad injection.
  - **VNC (RFB 3.8 + TightVNC)**: Clean-room Kotlin RFB client supporting Tight security (`16`) + `None`/`VNC Auth` tunneling, Tight/Zlib encodings, `:0..:99` display-number port mapping (`5900+N`), and external launcher options (`AVNC`, `bVNC Free`, `MultiVNC`).
  - **Steam Link / Steam Remote Play**: LAN host discovery (`:27036`), pairing PIN workflow, clean-room probe/control state, and external Steam Link intent / Moonlight Big Picture fallback.
  - **Windows RDP / FreeRDP**: Native JNI bridge (`docklink-rdp` optional ABI artifact) with graceful external client fallback (`aFreeRDP` / Windows App) when native JNI `.so` libraries are not bundled.
  - **Deskflow (Synergy / Input Leap)**: Clean-room Kotlin TCP `:24800` software KVM keyboard/mouse client.
- **Hardware Input & Independent Share Input**:
  - **Bluetooth HID Peripheral Host & DSU 6-Axis IMU Server**: Safe API 24–37 initialization (with graceful Android 7–8 Bluetooth HID service availability handling without startup crashes) and 16-byte gamepad + USB-HID PID rumble + Cemuhook DSU motion telemetry.
  - **Independent Share Input Routing**: Multi-target routing (`Bluetooth HID`, `ADB UHID`, `Moonlight Stream`, `scrcpy Stream`) managed in the `ViewModel` layer so physical controllers stay active across screens and tear down cleanly on disconnect.
- **Networking, SSH & Local Privacy**:
  - **Android 17 Local Network Permission Gating**: Runtime `ACCESS_LOCAL_NETWORK` checks on Android 17 (API 37+) before mDNS, LAN subnet sweeps, or Tailnet peer probes, with clear Settings/grant affordances.
  - **SSH / SFTP / FTP / WebDAV**: Clean-room host verification (TOFU `known_hosts`) using pure-Kotlin Base64 encoding/decoding compatible down to API 24 (`Android 7.0`).
  - **Embedded Tailnet & Unified Web Hub Bridge**: Self-hosted Tailscale/Headscale & WireGuard peer routing integrated alongside the Local Web Hub and Self-Hosted Services (`Jellyfin`, `Immich`, `Home Assistant`, `Syncthing`).
- **Adaptive UX, TV, Wear OS & Backups**:
  - **Dynamic Freeform Decks**: Customizable deck tiles and direct stream shortcuts (`VNC`, `RDP`, `Steam Remote`, scenes, and services) with multi-language translations (`EN`, `DE`, `ES`, `FR`, `JA`, `TR`).
  - **Android TV 10-ft Focus UI**: D-pad `tvFocusHighlight` focus rings and adaptive layouts across Dock banners, grid tiles, and Stream transport headers.
  - **Profile Backup & Migration**: JSON export/import via Android Storage Access Framework (`SAF`) with automatic redaction of sensitive credentials/secrets.

---

## Modular Architecture & Dependency Graph

DockLink is organized into 12 independent Gradle modules to maximize compilation speed, maintainability, and license/platform separation:

```
                  ┌──────────────┐
                  │   :ui-icons  │
                  └──────▲───────┘
                         │
         ┌───────────────┴───────────────┐
         │                               │
         │                        ┌──────┴─────────┐
         │                        │:core-foundation│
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

- **`:app`**: Phone, foldable, tablet, and Android TV application interface, ViewModel orchestration, and Navigation Compose host.
- **`:wear`**: Standalone Wear OS watch application with Wear-specific Compose UI and Data Layer sync.
- **`:ui-icons`**: Shared material and custom vector icon resources.
- **`:core-foundation`**: Shared utilities, Conscrypt TLS/SPAKE2+ helpers, scrcpy client, and base models.
- **`:core-link`**: Device communication, mDNS discovery, NearBy pairing, and Android 17 LAN permission checks.
- **`:core-remote`**: Clean-room remote desktop & file-transfer protocols (TightVNC RFB, optional native FreeRDP JNI bridge, Deskflow KVM, SSH/SFTP/FTP/WebDAV).
- **`:core-controller`**: Bluetooth HID peripheral host, USB-HID PID rumble, physical controller router, and DSU 6-axis IMU server.
- **`:core-automation`**: Scenes, macros, routines, and scheduled triggers.
- **`:data`**: Local persistence (Room database, DataStore preferences, profile backup JSON codec, repository layers).
- **`:engine-moonlight`**: GameStream / Moonlight streaming engine, Sunshine/Apollo HTTPS pairing, and ENet UDP control client.
- **`:engine-tailnet`**: Embedded networking and Tailscale/Headscale/WireGuard proxy engines.
- **`:engine-steam`**: Steam Remote Play discovery, pairing PIN client, and Steam app shortcut management.

---

## Git Branching Strategy

- **`main`**: Stable production source; triggers matching signed debug pre-releases (`debug-latest`) while production releases publish from `v*` tags.
- **`dev`**: Daily development, integration, and feature staging.
- **`feature/*`**: Individual feature development and experimentation.
- **`fix/*`**: Bug fixes and stability improvements.
- **`experimental/*`**: Experimental protocols and native library bindings (e.g., native FreeRDP JNI).
- **`release/*`**: Release preparation and version bumping.

---

## Build Variants & Distribution Channels

DockLink supports two distribution product flavors across `debug` and `release` build types:

1. **`googlePlay`**: Targets Google Play distribution (`applicationId = "com.aistudio.docklink.v7k2mx"`).
2. **`github`**: Targets sideloaded GitHub distribution (`applicationId = "com.dock.link"`), allowing side-by-side coexistence with Google Play installs while maintaining matching Wear Data Layer signatures.

### Local Build & Test Commands

```bash
# Run unit & Robolectric tests across all modules
./gradlew testDebugUnitTest

# Build phone & Wear OS debug APKs (GitHub distribution)
./gradlew :app:assembleGithubDebug :wear:assembleGithubDebug

# Build Universal AAB / APK bundles for release
./gradlew :app:assembleGithubRelease :wear:assembleGithubRelease
```

---

## GitHub Actions Workflows

Workflows are modularized under `.github/workflows/` with strict separation between Debug pre-releases and Stable production releases:

- **`test.yml`**: Runs unit and Robolectric tests across `:app`, `:wear`, `:core-*`, `:data`, and `:engine-*` on `push`/`pull_request` to `main` and `dev`.
- **`build-phone.yml`**: Path-triggered compilation for phone/tablet/TV changes.
- **`build-wear.yml`**: Path-triggered compilation for Wear OS changes.
- **`debug-release.yml`**: Triggered on `main` pushes and `debug-*` tags; builds matching Phone + Wear debug APKs (`github` & `googlePlay`), verifies matching Wear Data Layer signing certificates, and publishes a pre-release (`prerelease: true`, `make_latest: false`) tagged `debug-latest`.
- **`release.yml`**: Triggered only on `v*` tags (or manual dispatch); builds signed stable Phone & Wear APKs/AABs, verifies matching release certificates, and marks the GitHub release as **Latest** (`prerelease: false`, `make_latest: true`).
- **`docklink-rdp.yml`**: Manual workflow dispatch compiling native FreeRDP JNI `.so` libraries (`arm64-v8a`, `x86_64`) via `tools/rdp/build.sh`.
- **`experimental.yml`**: Manual workflow dispatch for experimental native library builds.

---

## Open-Source Attributions & Licensing

DockLink maintains strict architectural and license boundaries:
- **Bundled APK dependencies** use permissive **Apache-2.0**, **BSD-3-Clause**, or **Google Android SDK** licenses (zero GPL/AGPL code or native `.so` binaries compiled into the standard APK).
- **Built-in protocol clients** (Web Hub, QR, VNC/TightVNC, Moonlight/Sunshine, WireGuard, Syncthing, Deskflow, Steam probe/PIN, SSH/SFTP/FTP/WebDAV) are **clean-room Kotlin implementations** communicating over standard sockets and HTTP/HTTPS.
- **External GPL / AGPL / MPL / Proprietary companion apps** launch strictly as separate installed APKs or URLs via Android Intents.

### Attributed Projects (In-App Licenses Dialog)

| Project | Authors / Contributors | License | Role in DockLink | Source / Link |
| :--- | :--- | :--- | :--- | :--- |
| **Moonlight Android** | Cameron Gutman & Moonlight Stream Contributors | GPL-3.0 | Supported external app & GameStream / Sunshine protocol reference | [moonlight-android](https://github.com/moonlight-stream/moonlight-android) |
| **Moonlight V+ / Artemis** | ClassicOldSong & Community Fork Contributors | GPL-3.0 | Fork inspiration for Background Play, Adaptive Bitrate, Virtual Display, Frame Pacing, and Stats HUD | [ClassicOldSong/moonlight-android](https://github.com/ClassicOldSong/moonlight-android) |
| **Sunshine & Apollo / Vibepollo** | LizardByte, ClassicOldSong & Contributors | GPL-3.0 | Self-hosted low-latency PC streaming host, Web UI, and virtual display integration | [LizardByte/Sunshine](https://github.com/LizardByte/Sunshine) |
| **AVNC** | Gaurav Ujjwal & Contributors | GPL-3.0 | Open-source Android VNC client supported as a pickable external app launcher | [gujjwal00/avnc](https://github.com/gujjwal00/avnc) |
| **bVNC Free & MultiVNC** | iordan iordanov, Christian Beier & Contributors | GPL-2.0 / GPL-3.0 | Open-source Android VNC apps supported alongside DockLink's clean-room RFB client | [remote-desktop-clients](https://github.com/iiordanov/remote-desktop-clients) |
| **FreeRDP & aFreeRDP** | FreeRDP Contributors | Apache-2.0 | Open-source RDP specification reference & Android client supported under Windows RD | [FreeRDP/FreeRDP](https://github.com/FreeRDP/FreeRDP) |
| **RustDesk** | RustDesk Authors | AGPL-3.0 | Open-source remote desktop app & Web client supported via `rustdesk://` intents and TCP port checks | [rustdesk/rustdesk](https://github.com/rustdesk/rustdesk) |
| **Xpra & Xpra-HTML5** | Antoine Martin & Xpra Contributors | GPL-2.0 / MPL-2.0 | Rootless X11/desktop HTML5 streamer launched inside DockLink's Built-in Browser via HTTP/HTTPS | [Xpra-org/xpra](https://github.com/Xpra-org/xpra) |
| **Selkies (WebRTC)** | Selkies Project Contributors | Apache-2.0 | Browser-native GStreamer WebRTC desktop streamer opened in DockLink's Built-in Browser | [selkies-project/selkies](https://github.com/selkies-project/selkies) |
| **Deskflow (Synergy / Input Leap)** | Deskflow, Input Leap & Synergy Contributors | GPL-2.0 | Software KVM keyboard/mouse sharing protocol; DockLink implements a clean-room Kotlin TCP `:24800` client | [deskflow/deskflow](https://github.com/deskflow/deskflow) |
| **NoMachine NX** | NoMachine S.a r.l. | Proprietary (External App) | Proprietary NX desktop client & Web Player (`:4443`) launched separately via app intent or URL — zero binaries bundled | [nomachine.com](https://www.nomachine.com) |
| **Steam Link / Steam Remote Play** | Valve Corporation | Proprietary (External App) | Proprietary Steam Remote Play client (uses zlib-licensed SDL upstream) launched separately via Android intents + clean-room `:27036` probe; zero Valve SDK binaries bundled | [Steam Link](https://store.steampowered.com/app/353380/Steam_Link/) |
| **WireGuard** | Jason A. Donenfeld & WireGuard Contributors | GPL-2.0 / Apache-2.0 | Supported external WireGuard app & encrypted peer routing alongside DockLink's tunnel manager | [wireguard-android](https://git.zx2c4.com/wireguard-android) |
| **Syncthing & Syncthing-Fork** | The Syncthing Authors & Catfriend1 | MPL-2.0 | Decentralized folder sync controlled via REST API and external Android launcher | [syncthing/syncthing](https://github.com/syncthing/syncthing) |
| **Jellyfin** | Jellyfin Contributors | GPL-2.0 | Self-hosted media server linked in Hub Home Server telemetry and self-hosted shortcuts | [jellyfin/jellyfin](https://github.com/jellyfin/jellyfin) |
| **Immich** | Immich Contributors | AGPL-3.0 | Self-hosted photo and video backup service linked in Hub self-hosted shortcuts | [immich-app/immich](https://github.com/immich-app/immich) |
| **Home Assistant** | Home Assistant Contributors | Apache-2.0 | Open-source home automation platform linked in Hub self-hosted shortcuts | [home-assistant/core](https://github.com/home-assistant/core) |
| **OpenSSH & Termux** | OpenBSD Project & Termux Contributors | BSD / GPL-3.0 | External terminal/SSH ecosystem alongside DockLink's clean-room SSH, SFTP, FTP & WebDAV tools | [termux/termux-app](https://github.com/termux/termux-app) |
| **scrcpy** | Romain Vimont (Genymobile) & Contributors | Apache-2.0 | Android mirroring, virtual display, remote camera, audio, and UHID input protocol | [Genymobile/scrcpy](https://github.com/Genymobile/scrcpy) |
| **Tailscale** | Tailscale Inc. & Contributors | BSD-3-Clause | Mesh Tailnet, MagicDNS (`*.ts.net`) routing, and external Tailscale client integration | [tailscale/tailscale](https://github.com/tailscale/tailscale) |
| **Headscale** | Juan Font & Headscale Contributors | BSD-3-Clause | Open-source self-hosted Tailscale control server supported in Embedded Tailnet settings | [juanfont/headscale](https://github.com/juanfont/headscale) |
| **Shizuku** | RikkaApps & Contributors | Apache-2.0 | Bundled Apache-2.0 local privileged Android API bridge for non-root display and device link operations | [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) |
| **Conscrypt** | Google LLC | Apache-2.0 | Bundled TLS / `exportKeyingMaterial` provider for Android 11+ Wireless Debugging SPAKE2+ pairing | [google/conscrypt](https://github.com/google/conscrypt) |
| **OkHttp** | Square, Inc. | Apache-2.0 | Bundled HTTP/HTTPS client for Home Server telemetry, Sunshine pairing, Syncthing & Tailnet requests | [square/okhttp](https://github.com/square/okhttp) |
| **AndroidX, Jetpack Compose & Kotlin** | Google LLC & JetBrains s.r.o. | Apache-2.0 | Bundled Jetpack Compose Material 3, Room, DataStore, Navigation, WebKit, Wear OS & Kotlin Coroutines | [androidx/androidx](https://github.com/androidx/androidx) |

---

## Documentation & Troubleshooting

- **Target secondary display:** DockLink does **not** enable Android Developer Options' `overlay_display_devices`. If an older build left that overlay enabled, tap **Reset Display** in **Dock**.
- **Wear OS & ADB:** Wireless Debugging on watches requires active Wi-Fi and matching Phone + Wear signing certificates for Data Layer synchronization.
- **Gradle Performance Caching:** Configuration cache (`org.gradle.configuration-cache=true`) and parallel execution (`org.gradle.parallel=true`) are pre-configured in `gradle.properties`.
