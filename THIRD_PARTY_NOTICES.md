# Open-Source Licenses & Third-Party Credits

DockLink integrates, interoperates with, and builds upon the work of open-source software communities. All respective copyrights and licenses belong to their authors.

## Project & Copyleft Notice (GPL-3.0-or-later)

Components in DockLink implementing or derived from GPL-3.0-licensed streaming protocols or clients (including the optional `:feature_moonlight` dynamic module) are governed by the **GNU General Public License v3.0 (GPL-3.0-or-later)**.
Full license text: https://www.gnu.org/licenses/gpl-3.0.html

---

## Credited Open-Source Projects & Protocols

| Project | Authors / Maintainers | License | Role in DockLink |
| :--- | :--- | :--- | :--- |
| **Moonlight Android** | Cameron Gutman & Moonlight Stream Contributors | GPL-3.0 | GameStream / Sunshine protocol, pairing & streaming client architecture |
| **Moonlight V+ / Artemis** | ClassicOldSong & Community Fork Contributors | GPL-3.0 | Inspiration for Background Play, Adaptive Bitrate, Virtual Display, Frame Pacing & Stats HUD |
| **Sunshine & Apollo / Vibepollo** | LizardByte, ClassicOldSong & Contributors | GPL-3.0 | Self-hosted PC streaming host, Web UI & virtual display integration |
| **Jellyfin** | Jellyfin Contributors | GPL-2.0 | Media server integration & built-in browser bookmarks |
| **scrcpy** | Romain Vimont (Genymobile) & Contributors | Apache-2.0 | Android display mirroring, virtual display, remote camera & UHID input protocol (bundled `scrcpy-server-v3.3.4.jar`, pushed temporarily to `/data/local/tmp/` over ADB) |
| **sndcpy** | Romain Vimont (`rom1v`) & Contributors | MIT | Android 10 (API 29+) internal audio forwarding via ADB (embedded `localabstract:sndcpy` host in DockLink/Dock Scrcpy/Dock Control; legacy `sndcpy.apk` fallback bundled only in GitHub flavor & `dock-scrcpy`) |
| **Tailscale** | Tailscale Inc. & WireGuard Contributors | BSD-3-Clause | WireGuard Tailnet, MagicDNS (`*.ts.net`) & mesh peer status |
| **Headscale** | Juan Font & Headscale Contributors | BSD-3-Clause | Self-hosted Tailscale control server support |
| **Shizuku** | RikkaApps & Contributors | Apache-2.0 | Non-root local privileged Android API bridge |
| **NanoHTTPD** | NanoHTTPD Contributors | BSD-3-Clause | Embedded HTTP server for Local Web Hub |
| **Bouncy Castle Crypto APIs** | Legion of the Bouncy Castle Inc. | MIT | X.509 certificate & RSA cryptography for ADB TLS and Sunshine pairing |
| **ZXing (Zebra Crossing)** | ZXing Authors | Apache-2.0 | QR code generation for Auto-PIN Web Hub pairing |
| **OkHttp** | Square, Inc. | Apache-2.0 | HTTP/HTTPS networking & Tailnet proxy routing |
| **AndroidX, Jetpack Compose & Kotlin** | Google LLC & JetBrains s.r.o. | Apache-2.0 | Material 3 UI, Room, DataStore, Navigation, WebKit, Play Feature Delivery & Coroutines |
