# Controller routing

## Selecting a device

Connect a physical controller to Android first. In **Control**, choose an output and open **Share Input**. Select the source by Android device ID. One source feeds player 1. Releasing a source, leaving the pane, losing focus through pause or removing the device sends a neutral frame when the output is available.

| Output | Prerequisite | Input path |
|---|---|---|
| Bluetooth HID | Connected host and Windows, Android or Advanced pad profile | HID report with host calibration |
| Wireless ADB or scrcpy | Start Share Input with Android UHID and Controller or All | scrcpy virtual gamepad |
| Moonlight | Pair again on upgrade, start streaming, wait for ENet confirmation | Sunshine control v2, player 1 |
| VNC | RFB input | Pointer, text and keyboard only |

DSU can mirror the current pad state for subscribed clients. Device profiles with a different HID report layout, including wheels, cannot directly accept a generic physical pad.

## Bluetooth

In controller customization, select **Gamepad only** to omit mouse, keyboard, consumer and PID reports. A descriptor change reconnects the host. Some hosts cache the old descriptor until the device is paired again. Stick dead zone, minimum output, curve and full scale and trigger full scale are stored by connected host. The rate counter measures local successful report submissions. It cannot measure host latency.

## Interoperability checks

- Hold a stick and a trigger, press and release a face button, then unplug the controller. Check that the held axes survive the button press and all axes return to neutral on removal.
- On a paired PC test the standard and advanced descriptors, then change profiles during input. Check that keyboard and media controls disappear in gamepad-only mode.
- On an Android target verify that the UHID device appears before selecting the source. Test diagonal D-pad and simultaneous button presses.
- On a Sunshine host check pairing, launch, ENet acknowledgements, player 1, vibration and an interrupted connection. The local UDP fixture does not replace this test.
- The client handles Sunshine control v2 and basic H.264/HEVC frame assembly. It drops incomplete frames, without parity recovery. It does not implement legacy control encryption, AV1 or multiple players. A requested controller family is a hint to the host.

## Layout ideas

- **Phone FPS** — place fire and aim at the top edge for the index fingers and leave a wide right-thumb camera area.
- **Racing** — use the circular 900° dial with brake and accelerator on opposite sides. Keep the shift paddles reachable while steering.
- **Tablet** — anchor both thumb clusters near the edges and use the center for connection state and calibration.
- **Accessibility** — offer left-handed mirroring, larger touch targets and independently configurable hold or toggle behavior.
- **Button Box** — use 4 × 4 banks for shortcuts. Note names are optional labels for HID buttons and do not send MIDI.
