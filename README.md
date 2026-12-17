# PowerRemote

**One dark, focused Android app for Android TV over Wi-Fi, universal infrared, and Bluetooth HID remotes.**

[Repository](https://github.com/powerplayx/PowerRemote) · [Releases](https://github.com/powerplayx/PowerRemote/releases) · **Version 0.74** (build 3)

PowerRemote pairs with Android TV / Google TV devices using the Android TV Remote v2 protocol, replaces physical infrared remotes with a protocol-aware TV library and full-state air-conditioner captures, learns new infrared signals through a small Wi-Fi IR bridge or raw-timing input, and can act as a standard Bluetooth HID keyboard, media remote and touchpad for TVs, consoles and computers.

<img src="docs/screenshots/home.png" alt="PowerRemote home screen" width="300" />
<img src="docs/screenshots/tv-remote.png" alt="Android TV remote" width="300" />
<img src="docs/screenshots/ir-library.png" alt="IR library" width="300" />

## What is included

| Requirement | How PowerRemote delivers it |
| --- | --- |
| Android TV control over Wi-Fi | Native Android TV Remote v2 client: mDNS discovery + manual IP pairing, TLS with a generated client identity, 6-character code entry, D-pad, volume/channel, transport keys, quick app links, TV keyboard text input, live power and volume feedback. |
| Infrared universal remote | Built-in `ConsumerIrManager` transmitter for phones with an IR blaster, a bundled library of TV and air-conditioner presets, plus a Wi-Fi IR bridge transport for phones without one. |
| Bluetooth remote (Android 9+) | Registers the phone as a standard Bluetooth HID combo device (keyboard + consumer control + relative mouse) so it can pair directly with TVs, consoles and computers. Remote mode has D-pad, OK, Back, Home, Menu, volume, channel, playback and power keys; Touchpad mode adds pointer movement, left/right/middle clicks and two-finger scrolling. An editable device name controls what the TV/PC shows while pairing. No app is needed on the target device. |
| IR UI follows hardware | The IR tab and its Home shortcuts are hidden automatically unless the phone has a built-in IR emitter or a Wi-Fi IR bridge is configured. Adding a bridge brings the IR screens back. |
| Blue / Dark theme | Two low-light Material 3 themes: **Blue** (deep navy with electric-blue accents) or **Dark** (graphite black with cool-blue accents), switchable in Settings → Appearance. Edge-to-edge layout and a custom adaptive icon. |
| Learn custom IR signals | Capture through the companion Wi-Fi IR bridge, or paste alternating microsecond timings / Flipper-style raw blocks. Inspect the pulse train, test it, name it and save it as a button on a new or existing custom remote. |

Extra details:

- **Works without an IR blaster.** When no emitter is detected and no bridge is configured, signals are shown as a clearly labelled **Preview only** waveform; the app never pretends a signal was sent.
- **Pulse-train monitor.** Every press displays the generated carrier frequency, protocol, segment count, duration and a waveform.
- **Private by design.** No account, no analytics, no cloud relay. Paired TVs, the client key, remotes and learned signals are stored only in the app's private data directory.
- **Blue and Dark themes.** Pick the look in **Settings → Appearance**; the choice applies instantly and survives restarts.
- **Bluetooth HID remote.** On Android 9+, open the **Bluetooth** tab to register the phone as a standard Bluetooth keyboard/media remote or HID mouse, pair it from the TV/PC's Bluetooth settings, then control the D-pad, media keys, volume, channel, power or the Touchpad. **Set name** changes the phone name shown while pairing. Android 8.0/8.1 devices keep Wi-Fi and IR control.
- **No dead IR menus.** With no IR emitter and no bridge configured, the IR tab, Home **IR library** shortcut and Home IR remotes section are hidden. Configure a bridge under Settings (or Learn → Setup) and they return; removing the bridge while on an IR screen returns you to Home.
- **Android 17 ready.** Targets API 37 and requests the new local-network runtime permission with an in-app explanation.

## Screenshots

| TV remote | Air conditioner + IR monitor | Learning a custom signal |
| --- | --- | --- |
| ![TV remote](docs/screenshots/tv-remote.png) | ![AC remote](docs/screenshots/ac-remote.png) | ![Learn captured](docs/screenshots/learn-captured.png) |

More: [IR Signal Lab](docs/screenshots/learn.png) · [Settings](docs/screenshots/settings.png) · [IR library](docs/screenshots/ir-library.png) · [TV preset remote](docs/screenshots/ir-remote.png) · [Bluetooth remote](docs/screenshots/bluetooth.png)

Themes: [Blue home](docs/screenshots/home.png) · [Dark home](docs/screenshots/home-dark.png) · [Appearance picker](docs/screenshots/settings-dark.png)

## Install

The ready-to-sideload builds are in [`dist/`](dist) and attached to the [latest GitHub release](https://github.com/powerplayx/PowerRemote/releases/latest):

- `PowerRemote-0.74.apk` — release build (R8 minified, signed with the debug keystore so it installs directly)
- `PowerRemote-0.74-debug.apk` — debuggable build
- `SHA256SUMS.txt` — checksums

Requirements: **Android 8.0 (API 26) or newer**, a 2.4/5 GHz Wi-Fi network shared with the TV for Android TV control, and either a phone with an IR blaster, a Wi-Fi IR bridge, or a TV. Bluetooth remote control additionally requires **Android 9 (API 28)** and a TV/PC/console that accepts standard Bluetooth HID keyboards or remotes.

```powershell
adb install -r "dist\PowerRemote-0.74.apk"
```

You can also copy the APK to the phone and open it with the system package installer. On MIUI/HyperOS, `adb install` may be blocked unless **Developer options → Install via USB** (and, on some builds, **USB debugging (Security settings)**) is enabled; installing the APK manually from a file manager works as a fallback. On MIUI/HyperOS builds without a SIM (where those toggles can be unavailable), this fallback is the practical route: push the APK to Download (`adb push "dist\PowerRemote-0.74.apk" /sdcard/Download/`), open it from a file manager or with `termux-open` from Termux, choose **Package installer**, and allow installs from that source when prompted. The release APK is currently signed with the Android debug key for easy sideloading. Replace the signing config with your own keystore before distributing it on a store.

## Using PowerRemote

### Android TV over Wi-Fi

1. Turn the TV on, connect it to the same Wi-Fi network, and make sure **Android TV Remote Service** is enabled on the TV (it is present on Google TV and most Android TV devices).
2. Open the **Android TV** tab. Tap **Scan** to discover TVs advertising `_androidtvremote2._tcp`, or enter the TV's IP address under **Pair by IP address** when multicast discovery is blocked.
3. The TV displays a 6-character code (digits and A–F). Enter it in PowerRemote. The app validates the code locally against the exchanged public keys before sending the pairing secret.
4. The TV remote opens automatically. Use the D-pad, volume/channel rockers (hold to repeat), transport row, app shortcuts and the **TV keyboard** card. Text is sent to whichever text field has focus on the TV.
5. When the app goes to the background, the TV session is closed to save battery. Reopen the remote to reconnect; the TV shows as connected in the Home quick-control card while the session is active.

Protocol notes:

- Pairing uses TLS on port **6467** and the protobuf pairing handshake (`pairing_request` → `options` → `configuration` → `secret`).
- Remote sessions use TLS with client-certificate authentication on port **6466**; the TV initiates `remote_configure`, pings and `remote_start`, and commands are framed `RemoteMessage` protobufs.
- The client identity is a self-signed 2048-bit RSA certificate generated on first use. It never leaves the phone.
- App shortcuts send deep links (for example `https://www.youtube.com`) with `remote_app_link_launch_request`. Which links each TV app handles depends on the apps installed on that TV.

### Bluetooth remote (Android 9+)

Android 9 introduced the `BluetoothHidDevice` profile, which lets an app present the phone as a standard Bluetooth keyboard. PowerRemote uses it to control TVs, consoles and computers that accept Bluetooth keyboards or HID remotes:

1. Open the **Bluetooth** tab. Tap **Allow Bluetooth access** if prompted, then **Turn on Bluetooth**.
2. Tap **Start Bluetooth remote**. The app registers a HID keyboard + consumer-control device and waits for a host.
3. Tap **Make discoverable**. On the TV, console or computer, open Bluetooth settings and pair with the phone name shown in the app.
4. Once connected, choose **Remote** or **Touchpad**. Remote mode has power, home, back, menu, D-pad with OK, volume and channel rockers, and playback/mute keys. Touchpad mode sends relative pointer movement (drag to move, tap for left click, two-finger tap for right click, two-finger drag to scroll) plus left/right/middle buttons. Tap **Stop remote** to release the HID profile.

The descriptor exposes report 1 as an 8-byte keyboard report, report 2 as a 16-bit consumer-control report (volume, media, channel, home and power) and report 3 as a 4-byte relative mouse report (buttons, X, Y, wheel). D-pad directions, OK, Back and Menu use standard keyboard usages. No app or driver is required on the TV/PC. Support varies by target firmware: some TVs only accept their own brand's Bluetooth remote, in which case use **Android TV** over Wi-Fi or **IR**.

Use **Set name** in the Bluetooth status card to choose the name the TV/PC shows while pairing (up to 48 characters). The Android Bluetooth name is updated immediately; stop and start the remote to apply the new name to the HID profile.

### Infrared remotes

> The IR tab and its Home shortcuts are hidden automatically when this phone has no IR emitter and no Wi-Fi IR bridge is configured. Add a bridge below or in Settings, and the IR screens return.

Open the **IR** tab. The status card at the top shows which transport will be used:

| Hardware | Behaviour |
| --- | --- |
| Phone with an IR emitter | Signals are sent with `ConsumerIrManager.transmit(frequency, pattern)`. |
| No phone emitter, bridge configured | Signals are sent to the bridge's `POST /ir/transmit` endpoint. This is automatic. |
| Emitter present + bridge configured | The phone emitter is tried first. The bridge is used if the emitter rejects the signal, or always when **Prefer the bridge** is enabled. |
| Neither | Signals are previewed on screen with the **Preview only** pill and waveform. |

The universal library contains:

- **TV presets:** Samsung (Samsung32, address `0x07`), LG (NEC, address `0x04`), Sony (SIRC12, address `0x01`). Buttons are generated from the protocol encoders at add time and include the usual power, volume, channel, navigation, home/menu and transport keys.
- **Air-conditioner presets:** 14 full-state raw captures: Hisense Generic, Daikin FTXM20M, Daikin FTXC35DV1B, **Daikin FTE35KV1 (cool only)**, Mitsubishi MSZ-AP25VGK, Mitsubishi SRK63HE, LG PC07SQR, Samsung AR-EH04, Carrier 42QHB12D8S, Panasonic CS-E9HKR, Fujitsu ASYG24KMTB, AUX YKR-H/006E, Electrolux EACM-16 HP/N3 and **Sharp AH-X9VEW (cool only)**. Each captures power off, dry, cool high/low and, where the model supports it, heat high/low. Air conditioners remember their state, so every button sends one complete captured state rather than a single key code. Give the unit a moment between presses.

The AC data comes from the open Flipper Zero universal AC asset (GPL-3.0); see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

### Learning custom infrared signals

Phones do not expose a standard API for their IR receiver (and most have none), so learning is built around the **IR Signal Lab**:

1. **Wi-Fi bridge capture** — with a bridge running the sketch in [`firmware/ir-bridge`](firmware/ir-bridge), tap **Start listening**, point any remote at the bridge's receiver and press the button. The bridge returns real carrier frequency, protocol label and microsecond timings.
2. **Paste raw timings** — paste alternating mark/space microseconds, or a Flipper-style block such as:

   ```text
   frequency: 38000
   data: 9000 4500 560 560 560 1690 ...
   ```

   **Use sample** fills in a real LG TV NEC power signal. A missing frequency defaults to 38 kHz; odd-length captures get a 30 ms trailing gap automatically.
3. **Inspect and test** — the captured signal appears in the Signal Monitor with its waveform, carrier, segment count and duration. Use **Test signal** to send it (or see the Preview-only result).
4. **Save** — give the button a label, create a new custom remote (TV, air conditioner, audio, projector, fan or other) or add the button to an existing custom remote.
5. **Replay** — custom remotes appear under **IR** → **My remotes** and as generic button grids; learned buttons can also be deleted individually from the Learn tab.

### Wi-Fi IR bridge

Settings → **Wi-Fi IR bridge** accepts an IP/host and optional port, for example `192.168.1.50:8080`. The address is saved as `http://192.168.1.50:8080`. The bridge API is intentionally tiny:

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/ir/status` | Returns `{ "ok": true, "emitter": true, "learner": true }`. |
| `POST` | `/ir/transmit` | Body: `{ "carrierHz": 38000, "pattern": [9000, 4500, …] }`. |
| `GET` | `/ir/learn?timeout=15` | Blocks for up to 15 s and returns `{ "ok": true, "carrierHz": 38000, "protocol": "NEC", "pattern": [ … ] }`, or an error (`"timeout"` on HTTP 408). |

Cleartext HTTP is allowed in the manifest specifically for this LAN bridge. Do not expose a bridge to the internet.

See [`firmware/ir-bridge/README.md`](firmware/ir-bridge/README.md) for the ESP32 wiring, library versions and setup instructions.

## Permissions and privacy

| Permission | Why |
| --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | Local network sockets, mDNS discovery and multicast lock. |
| `ACCESS_LOCAL_NETWORK` | Android 17+ runtime permission for local-network traffic. PowerRemote requests it from the home/TV screens when needed. |

PowerRemote has no analytics, crash reporting or remote servers. Pairing keys, TV records, IR remotes, learned signals and bridge settings are stored in app-private `SharedPreferences` (`powerremote_store.xml`). The app has `allowBackup="false"`. Uninstalling the app removes everything.

## Build from source

Tooling used for the verified build:

- Android SDK Platform **37**, Build-Tools **36.0.0**
- Gradle Wrapper **9.6.0**, Android Gradle Plugin **9.5.3**
- Kotlin **2.2.10** with Compose Compiler plugin; Compose BOM **2026.02.01**; Material 3 **1.4.0**
- JDK 17+ (the build was verified with Android Studio's bundled JBR 25)

```powershell
# Debug APK
.\gradlew.bat :app:assembleDebug

# All JVM tests (protocol, IR encoders, certificate/pairing hash, persistence, AC asset)
.\gradlew.bat :app:testDebugUnitTest

# Release + debug APKs with checksums into dist/ (advances the build number)
.\build-apk.ps1

# Rebuild the current version without advancing build-number.txt
.\build-apk.ps1 -Current
```

If PowerShell blocks local scripts on your machine, run the script through `powershell -ExecutionPolicy Bypass -File .\build-apk.ps1 -Current`.

`local.properties` (SDK location) is generated locally and is not tracked. The optional mock-TV UI fixture is enabled with the `POWERREMOTE_UI_FIXTURE=true` environment variable; see `app/src/test/.../MockTvUiFixtureTest.kt` for details.

### Versioning

The app version is `0.71` plus the integer build number divided by 100, shown with two decimals:

```text
versionName = 0.71 + build / 100, shown with two decimals
  (build 0 -> "0.71", build 1 -> "0.72", build 2 -> "0.73", ..., build 29 -> "1.00", build 30 -> "1.01")
versionCode = 2 + build
```

The build number is resolved from `-PbuildNumber=N`, the `BUILD_NUMBER` environment variable, then `build-number.txt` (currently `3`, for version `0.74`). APKs are named `PowerRemote-<version>.apk` and `PowerRemote-<version>-debug.apk`.

## Tests and verification

The test suite lives in `app/src/test`:

- `ProtoTest` — protobuf varints, nested messages, framing and malformed input.
- `IrProtocolsTest` — NEC, Samsung32 and SIRC12 pulse-distance decoding, normalized/repeat behaviour, raw parser (plain, Flipper block, invalid input) and TV preset coverage.
- `TvIdentityTest` — generated X.509 self-signed certificate, key parsing, pairing-hash layout and only-the-last-four-code-chars semantics.
- `BluetoothHidReportsTest` — HID report descriptor shape, keyboard/consumer/mouse report IDs, press/release payloads, mouse movement/button reports and every remote key mapping.
- `UiStateIrVisibilityTest` — IR UI visibility follows the built-in emitter and configured bridge state.
- `AcAssetTest` — bundled AC library parsing/presence.
- `AppStateCodecTest` — persistence round-trip for TVs, remotes, signals, keys and bridge settings.
- `AndroidTvProtocolIntegrationTest` — real loopback TLS + framed protobuf against a mock TV: pairing handshake, wrong-code rejection, completed pairing, queued key flushed after `remote_start`, pings, volume, app link and text.
- `MockTvUiFixtureTest` — development-only fixture (skipped unless `POWERREMOTE_UI_FIXTURE=true`) used for the manual emulator walkthrough described below.

Verified on an Android 17 (API 37) emulator:

- Android 17 local-network permission prompt → Home, TV, IR, Learn and Settings screens.
- Pairing against a local mock Android TV with real TLS, self-signed client certificate, live pairing code, connection, key presses, long-press repeats, app launch, text input, volume feedback and ping keep-alive. The TV session stayed connected while idle and delivered commands in order.
- Wi-Fi IR bridge: status check, transmit request, capture (learn) request, test, save and replay. The mock bridge received the expected 68-segment signal payloads.
- Persistence across force-stop/restart, and the no-IR-hardware preview path.
- Version `0.71` (two-decimal versioning plus Blue/Dark themes): installed `versionName=0.71` / `versionCode=2`; switched Blue ↔ Dark in Settings and confirmed the choice survived force-stop/restart; Home, Android TV, IR, AC, Learn and Settings screens rendered correctly.
- Version `0.72` Bluetooth remote: granted Nearby devices, registered the HID keyboard + consumer-control profile (`HID_DEVICE`), made the emulator discoverable, verified Bluetooth on/off setup and clean stop, and checked the Bluetooth setup screen. No physical Bluetooth host was available, so end-to-end key delivery to a TV/PC was not observed.
- Version `0.73`: fixed HID registration for vendor Bluetooth stacks that return `false` from `registerApp()` while registration is still pending, and added the touchpad/mouse mode. Verified on a **Xiaomi Pad 5** (Android 13): the HID combo profile registered and the app reached **Waiting for a TV or PC**. The mouse/keyboard/consumer reports are covered by JVM tests; no Bluetooth host was available for an end-to-end pairing test.
- Version `0.74`: with no IR emitter and no configured bridge, the IR tab, Home **IR library** quick action and Home IR section were hidden. Saving a bridge made them return; removing the bridge from the IR settings screen navigated back to Home and hid the IR tab again.

### Required real-device checks

Every release is installed and smoke-tested on both of these physical devices before publishing:

- **Xiaomi Mi 10T Pro** (`M2007J3SG`, Android 12 / MIUI 14). The system ConsumerIr service reports a built-in emitter, so the IR tab stays visible. MIUI still blocks shell input injection (`INJECT_EVENTS`), so UI automation on this phone is limited to installing, launching and reading screens unless **USB debugging (Security settings)** is enabled.
- **Xiaomi Pad 5** (`21051182G`, Android 13 / HyperOS `V816.0.6.0.TKXMIXM`). No built-in IR emitter; the IR tab and Home IR shortcuts are hidden by default. Saving a Wi-Fi IR bridge restores them; removing the bridge from the IR settings screen returns to Home and hides them again.

The `0.74` release was checked on both: installed and launched on the Mi 10T Pro (IR tab visible), and the IR auto-hide / bridge-return / bridge-remove flow was exercised on the Pad 5 with the `0.74` release build.

Earlier physical-device walkthrough on a **Xiaomi Pad 5** (`21051182G`, Android 13 / HyperOS `V816.0.6.0.TKXMIXM`, 2560×1600 landscape, 360 dpi, system font scale 1.4, no IR emitter), done on `0.6+1` and later updated through `0.73`:

- Installed the `0.6+1` release APK through the on-device package installer (with the MIUI/HyperOS fallback above) and confirmed the installed package reported `versionName=0.6+1`; later updated the same tablet through `0.71` and `0.73`, confirming the new version strings with the on-device installer.
- Home, Android TV, IR library, IR remote, IR Signal Lab, IR settings and bridge configuration screens rendered correctly in landscape.
- Samsung TV preset added and transmitted in **Preview only** mode; manual raw-timing capture, save as a learned button, and test all worked.
- Wi-Fi IR bridge over the LAN: **Online** status, capture/learn, test and transmit; the mock bridge received a 68-segment `RAW` payload.
- Android TV paired and controlled over real Wi-Fi against a mock TV on the LAN: live code entry, connection, power/D-pad/OK/volume/channel keys, volume feedback, app shortcut launch and text input all reached the mock TV in order.
- Force-stop/restart persistence of paired TV, IR remotes, learned signal and bridge settings; no app crashes or ANRs during the walkthrough.
- Bluetooth HID on `0.73`: registered the HID combo profile after the vendor-stack registration fix and reached **Waiting for a TV or PC**; no host was available to complete pairing.

The normal test run executes 41 tests and skips only the opt-in UI fixture.

Still not covered by hardware testing in this environment:

- A physical Android TV / Google TV (the protocol was validated against a mock peer built from the public protocol description; pairing with real firmware can vary by TV model/firmware).
- A phone with a working built-in IR emitter or an actual ESP32 bridge. Pattern generation, bridge wire format and the emit path are implemented and unit-tested, but the hardware-specific transmission was not physically observed.
- A physical TV, computer or console paired as a Bluetooth HID host. The HID profile registered on the Android 17 emulator and on a Xiaomi Pad 5, but no host was available to complete pairing and verify key/mouse delivery over Bluetooth.

## Project structure

```text
app/src/main/java/com/powerremote/app/
  MainActivity.kt
  data/          models, JSON codec, repository, AC preset loader
  tv/            Android TV Remote v2: protobuf, TLS identity, pairing, session client, mDNS
  ir/            protocol encoders, raw parser, TV presets, bridge client, transmitter
  bt/            Bluetooth HID report descriptor, key mapping, profile wrapper
  ui/            Compose theme, shared components, screens, AppViewModel
app/src/main/assets/ir_presets.json   14 AC raw-state captures
app/src/test/    JVM tests + mock TV / UI fixture
firmware/ir-bridge/                    ESP32 Wi-Fi IR bridge sketch + wiring guide
docs/screenshots/                      README screenshots
dist/                                  built APKs and checksums
```

## Known limits and tips

- **Android TV discoverability:** Some routers/VLANs block mDNS multicast. Use **Pair by IP address**; the TV's IP is under Settings → Network on most Android TV devices.
- **TV power commands:** A TV that is fully off may stop accepting network commands. Wake-on-LAN / HDMI-CEC is outside the remote protocol's scope.
- **App links and text:** App shortcuts depend on link handlers installed on the TV. TV keyboard input works best when a text field is focused and the TV shows its remote-keyboard prompt.
- **IR protocol coverage:** TV presets intentionally cover three widely used IR protocols. For other brands, use the Learn tab with a bridge or raw data. The bundled AC captures are model-specific; if your air conditioner is not listed, capture six states from its own remote or use the preset's raw timings as a starting point.
- **Bridge timing clamp:** The ESP32 bridge sketch clamps individual transmission timings to 65,535 µs because IRremoteESP8266 stores timings as 16-bit values. Long inter-frame gaps are shortened; this does not affect the decoded command for the bundled presets.
- **Local network permission (Android 17+):** If you denied it, re-enable it from Settings → Local network access or the prompt card on Home/TV screens.
- **Release signing:** Replace the debug signing config in `app/build.gradle.kts` with a private keystore before publishing.

## License and credits

PowerRemote is released under the **GNU General Public License v3.0**; see [LICENSE](LICENSE). This is required in part because the bundled air-conditioner raw captures come from the GPL-3.0 Flipper Zero universal AC asset. Details and other references are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

PowerRemote is an independent project and is not affiliated with Google, Android TV, Flipper Devices or any TV manufacturer.
