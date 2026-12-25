# Dock22 Preview for Android

An isolated Android app and reusable Compose panel for the Dock22 PC Companion. This directory has its own Gradle settings. It uses the DockLink version catalog and does not change the main build, app, saved credentials or Link protocol.

From the DockLink root with the project's Android toolchain and SDK 37 installed, run:

```sh
./gradlew -p experimental/dock22-companion assembleDebug
./gradlew -p experimental/dock22-companion installDebug
```

On Windows use gradlew.bat. Open **Dock22 Preview**. Allow local network access on Android 17+ and camera access for scanning. On the PC follow [the companion instructions](https://github.com/amorfati3272/dock22/tree/main/Companion). Generate a QR and scan it directly from your trusted PC. Approve the request on that PC within 120 seconds. Keep the app foregrounded during pairing.

The phone saves one PC's addresses, certificate fingerprint and random bearer token encrypted with Android Keystore in app-private no-backup storage. It tries the last working address, then the remaining authorized addresses in PC order. Optional LAN mDNS can recover a changed address. Discovery results still require the same pinned TLS identity. A real VPN route is required for VPN addresses. The preview does not start a VPN.

The dashboard refreshes while visible. It mirrors only selected services, opens HTTP(S) profiles in the browser and lets you copy other endpoints. The service's independent credentials and TLS requirements still apply. The companion is not an RDP, SSH or streaming proxy. To remove trust, use both **Forget PC** here and **Revoke** on the PC.

## Later integration

Reuse Dock22Client.kt and Dock22Panel from MainActivity.kt inside the main DockLink theme. Supply the optional onReview callback to open a profile editor for the chosen Endpoint. Require confirmation before saving changes to existing profiles. Keep permissions, QR dependency and OkHttp dependency aligned with this preview. Do not include this standalone launcher activity in the main app. No production profile is modified automatically.

## Manual checks

1. Reject a scan, reuse the old QR, then approve a new one. Only the fresh approved request should succeed.
2. Restart both sides with the same PC identity. Verify the phone reconnects and hidden profiles stay absent.
3. Select both LAN and Tailscale on the PC. Disconnect phone Wi-Fi with Tailscale connected and verify the displayed PC address changes on retry.
4. Revoke the phone while the dashboard is open. The next poll should remove the report. Check that a replacement PC certificate requires new pairing.
