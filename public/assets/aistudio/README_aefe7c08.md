# Dock 0.2.0

Dock stores beta preferences in `%LOCALAPPDATA%\Dock\config-beta` (portable: `data/config-beta`). Alpha profiles and UI preferences are not imported or deleted. Existing recovery journals remain usable for interrupted-session safety. Run `dock.bat --version` to check the release.
Run dock.bat; Remote Monitor requires a separately configured Moonlight/Sunshine setup. Multi Monitor is a display configuration inside Dock Mode and requires two active displays. F2 Settings has separate Dock Mode Screen and Game Mode Screen preferences. Inherit uses Target Screen Source. Explicit display selection uses the Windows display device name, with primary fallback if disconnected. Switch screen temporarily overrides both defaults. Press F10 in Full Dock to open the bundled Extended Host Manager. Host Manager opens on demand and lets you choose when to start Host. Web Hub, USB tether and browser PC audio are available in Dock Extended. Full Dock supports PC-to-device audio through Moonlight/Artemis. Keep the Dock and Dock Extended folders side by side after extraction. Recovery journals remain shared for safety; do not run both editions concurrently.


### Game Mode library
The picker separates installed Android launchers (including emulators), games and other apps. Use L/G/R/A/V to switch views, / to search names or packages, S to refresh, Enter to launch and Esc to return. Game classification uses available Android package metadata and known package IDs; unclassified titles remain accessible in Other apps. App labels use scrcpy --list-apps where supported; no new Android app, ROM scanning, artwork download or PC launcher integration is required.

Remote Audio [A] directly launches PC-to-device streaming. Shift+A opens Audio Mode (device-to-PC audio selection) by default. PC to device uses a paired Moonlight/Artemis client and a running Sunshine or Vibeshine host with an app named `Remote Audio` in apps.json. Configure the virtual_sink endpoint and disable host playback in the client. Dock restores the previous Windows defaults on exit. The stream may still include video.

## Input and cursor selection

- Input Mode in Full and Lite offers All, Controller only, Mouse only, and Keyboard only. Individual selections use scrcpy's UHID support. Full still offers keyboard and mouse over USB OTG when UHID is unavailable.
- In Full, open F2 Settings and choose Dock Mode Cursor or Game Mode Cursor. Android uses UHID and Windows uses scrcpy's SDK mouse. Game Mode's Default follows the global cursor preference and keeps existing device choices. Dock's Auto uses the Windows cursor, including in Multi Monitor.
- Lite prompts for a cursor when starting Dock or Game Mode. Default uses Windows for Dock Mode and Android for Game Mode. The Android cursor captures the mouse. Press Left Alt to release it.

## Dock Mode display configuration
Open Dock Mode, toggle Display configuration between Single Monitor and Multi Monitor, then select Launch. Multi Monitor requires two active Windows displays and is never a separate main-menu entry. The selection is saved per device; if a monitor is missing, Single Monitor is used without overwriting the saved multi-monitor preference. Lite remains single-monitor only.

## Alternate mode shortcuts
On the full Dock main menu, hold Shift with a mode letter for a one-session alternative. Normal shortcuts and Enter keep their original behavior. Caps Lock is not Shift. Alternatives appear in the selected mode details. Shift+D: Multi Monitor with two active displays, otherwise single display capped at 1280px long side. Shift+M: left-side mirror with reserved work area. Shift+G: 720p game preset (still choose a game). Shift+I: UHID keyboard only, when supported. Shift+C: front camera. Shift+A: Audio Mode selection when device audio is supported. Shift+W: open the streaming client to choose an app manually (no topology changes by Dock). Saved configuration is not overwritten; last-used mode history still updates. Dock Lite retains its existing batch menu.

### Configurable alternate shortcuts
Open Settings (F2), then Alternate shortcuts [L]. Cycle each mode action with Left/Right or Enter. Choices are stored in the beta device profile and apply only to shifted launches; normal settings are unchanged. Disabled or unsupported actions do not launch. Dock resolution choices cap the longest display dimension and respect existing encoder limits. Reset alternate shortcuts restores defaults. Dock Lite and Extended are unchanged.

Audio Mode is available via Shift+A by default and retains system audio, microphone and simultaneous playback options where supported. Lite retains its original audio mode.


## Windows Terminal shortcut

Run **Add Dock to Windows Terminal.bat** from the top of the extracted ZIP. Open Windows Terminal and pick **Dock GUI** for the window or **Dock** for the console from the dropdown next to **+**. You can also run `install-terminal.bat` from this folder. After moving Dock, rerun setup to point the profiles at the new location. Use `install-terminal.bat -Remove` to remove the profiles.
