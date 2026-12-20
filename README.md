# PowerRemote

**One dark, focused Android app for Android TV over Wi-Fi, universal infrared, Bluetooth HID remotes, and NFC tag reading.**

[Repository](https://github.com/powerplayx/PowerRemote) · [Releases](https://github.com/powerplayx/PowerRemote/releases) · **Version 0.82** (build 11)

PowerRemote pairs with Android TV / Google TV devices using the Android TV Remote v2 protocol, replaces physical infrared remotes with a protocol-aware TV library and full-state air-conditioner states, walks through bundled IR test signals step by step to find a working remote, learns new infrared signals through a small Wi-Fi IR bridge or raw-timing input, can act as a standard Bluetooth HID keyboard, media remote and touchpad for TVs, consoles and computers, reads NDEF NFC tags on NFC-capable phones, and scans nearby Bluetooth Low Energy advertisements with a built-in analyzer.

<img src="docs/screenshots/home.png" alt="PowerRemote home screen" width="300" />
<img src="docs/screenshots/tv-remote.png" alt="Android TV remote" width="300" />
<img src="docs/screenshots/ir-library.png" alt="IR library" width="300" />

## What is included

| Requirement | How PowerRemote delivers it |
| --- | --- |
| Android TV control over Wi-Fi | Native Android TV Remote v2 client: mDNS discovery + manual IP pairing, TLS with a generated client identity, 6-character code entry, D-pad, volume/channel, transport keys, quick app links, TV keyboard text input, live power and volume feedback. |
| Infrared universal remote | Built-in `ConsumerIrManager` transmitter for phones with an IR blaster, a bundled library of TV and air-conditioner presets, plus a Wi-Fi IR bridge transport for phones without one. |
| Guided IR remote finder | **Find my remote** tests candidate signals from the bundled library step by step. Pick TV or air conditioner, narrow by brand (or choose **I'm not sure**), press **Test signal**, then answer **Did your TV respond?** with **Yes, save** or **No, try next**. If nothing matches, it falls back to Advanced capture. |
| IR remote backup | **Export file** in **IR → My remotes** writes saved remotes and learned buttons to a JSON file. **Import file** merges a backup on another phone: new IDs are added, matching IDs are updated and existing remotes not in the file stay. TV pairing keys and Wi-Fi/bridge settings are not included. |
| Bluetooth remote (Android 9+) | Registers the phone as a standard Bluetooth HID combo device (keyboard + consumer control + relative mouse) so it can pair directly with TVs, consoles and computers. Remote mode has D-pad, OK, Back, Home, Menu, volume, channel, playback and power keys; Touchpad mode adds pointer movement, Left/Middle/Right buttons and two-finger scrolling. An editable device name controls what the TV/PC shows while pairing. No app is needed on the target device. |
| Bluetooth LE analyzer | Scans nearby BLE advertisements and lists devices by signal strength. Each device can be expanded to show its address, RSSI, packet count, connectable flag, TX power, first/last seen time, service UUIDs, manufacturer and service data, parsed AD structures and the raw advertisement bytes. Scan results are kept in memory and never saved or uploaded. |
| NFC tag reader | On NFC-capable devices, read NDEF tags: UID, detected technologies and text, link, MIME and external records. Read-only; tags are never written, formatted or erased. The NFC tab stays in the bottom bar and is disabled without NFC hardware. |
| Hardware-group navigation | The bottom bar is grouped by hardware: **Wi-Fi**, **IR**, **Bluetooth** and **NFC**, plus Home. **Learn** is reached from the IR group (the Learn pill in the IR header) rather than a separate tab. Groups the phone cannot use stay in the bar but are disabled (dimmed, not tappable): IR without an emitter or bridge, NFC without NFC hardware. |
| Portrait-only interface | `MainActivity` is locked with `android:screenOrientation="portrait"`, so the app stays upright when the device is rotated. Android 17+ may ignore this restriction on large displays (smallest width > 600dp) for apps targeting API 37+, and the app then follows the system orientation. |
| Blue / Dark theme | Two low-light Material 3 themes: **Blue** (deep navy with electric-blue accents) or **Dark** (graphite black with cool-blue accents), switchable in Settings → Appearance. Edge-to-edge layout and a custom adaptive icon. |
| Advanced IR capture | Capture through the companion Wi-Fi IR bridge, or paste alternating microsecond timings / Flipper-style raw blocks. Inspect the pulse train, test it, name it and save it as a button on a new or existing custom remote. |

Extra details:

- **Works without an IR blaster.** When no emitter is detected and no bridge is configured, signals are shown as a clearly labelled **Preview only** waveform; the app never pretends a signal was sent.
- **Guided remote finder.** The main **Learn** entry opens **Find my remote**: choose TV or air conditioner, choose a brand or **I'm not sure**, and test candidate signals one at a time. **Yes, save** adds the matched preset to My remotes; **No, try next** advances through the list. The bundled library covers Samsung, LG and Sony TVs and 15 air-conditioner models. Raw capture remains under Advanced capture.
- **IR backup and transfer.** Under **IR → My remotes**, **Export file** saves all saved remotes and learned buttons to a JSON file; **Import file** merges a backup on another phone. Import adds new remote IDs and updates matching ones; other saved remotes are kept. The file contains no TV pairing keys, Wi-Fi credentials, bridge address or theme.
- **Android TV session recovery.** Returning to an open TV remote reconnects automatically after the app was in the background. Connection failures retry in the foreground with a 2–30 second backoff.
- **Pulse-train monitor.** Every press displays the generated carrier frequency, protocol, segment count, duration and a waveform.
- **Private by design.** No account, no analytics, no cloud relay. Paired TVs, the client key, remotes and learned signals are stored only in the app's private data directory. An exported IR backup is written only to the file location you choose and contains remote names, labels and timings but no TV keys or Wi-Fi/bridge settings.
- **Blue and Dark themes.** Pick the look in **Settings → Appearance**; the choice applies instantly and survives restarts.
- **Bluetooth HID remote.** On Android 9+, open the **Bluetooth** tab to register the phone as a standard Bluetooth keyboard/media remote or HID mouse, pair it from the TV/PC's Bluetooth settings, then control the D-pad, media keys, volume, channel, power or the Touchpad. **Set name** changes the phone name shown while pairing. Android 8.0/8.1 devices keep Wi-Fi and IR control.
- **Bluetooth LE analyzer.** The **Bluetooth** tab has a **Bluetooth LE analyzer** card. Scan for nearby BLE advertisements, sort by signal strength and expand a device to inspect its address, services, manufacturer/service data, AD structures and raw bytes. Android 12+ uses Nearby devices and the app declares `neverForLocation`; Android 11 and older request Location permission solely because the platform gates BLE scans behind it. Scanning stops when the screen or app is left.
- **Touchpad button order.** The mouse buttons under the touchpad are arranged **Left, Middle, Right**.
- **NFC tag reading.** On devices with NFC, the NFC tab reads NDEF tags and displays text, links, MIME and external records together with the tag UID and technologies. No data is sent anywhere and tags are never modified.
- **Hardware menus stay put.** The bottom bar always shows Home, Wi-Fi, IR, Bluetooth and NFC. When this phone cannot use IR (no emitter and no bridge) or lacks NFC hardware, that tab stays visible but is dimmed and does nothing. The Home **IR library** and **Learn IR** shortcuts are disabled the same way; the Home IR remotes section is still shown only when IR is available. Configure a bridge under Settings and those controls become active; removing the bridge while on an IR screen returns you to Home and re-disables IR.
- **Always portrait.** The app is locked to portrait and does not rotate into landscape. On Android 17+ tablets and other large displays, the platform may ignore this lock for apps targeting API 37+.
- **Android 17 ready.** Targets API 37 and requests the new local-network runtime permission with an in-app explanation.

## Screenshots

| TV remote | Air conditioner + IR monitor | Guided remote finder |
| --- | --- | --- |
| ![TV remote](docs/screenshots/tv-remote.png) | ![AC remote](docs/screenshots/ac-remote.png) | ![Guided IR setup](docs/screenshots/guided.png) |

More: [Advanced IR capture](docs/screenshots/learn.png) · [Captured signal](docs/screenshots/learn-captured.png) · [Settings](docs/screenshots/settings.png) · [IR library](docs/screenshots/ir-library.png) · [TV preset remote](docs/screenshots/ir-remote.png) · [Bluetooth remote](docs/screenshots/bluetooth.png)

Themes: [Blue home](docs/screenshots/home.png) · [Dark home](docs/screenshots/home-dark.png) · [Appearance picker](docs/screenshots/settings-dark.png)

The NFC reader is not pictured because no NFC tag was available for a scan screenshot.

## Install

The ready-to-sideload builds are in [`dist/`](dist) and attached to the [latest GitHub release](https://github.com/powerplayx/PowerRemote/releases/latest):

- `PowerRemote-0.82.apk` — release build (R8 minified, signed with the debug keystore so it installs directly)
- `PowerRemote-0.82-debug.apk` — debuggable build
- `SHA256SUMS.txt` — checksums

Requirements: **Android 8.0 (API 26) or newer**, a 2.4/5 GHz Wi-Fi network shared with the TV for Android TV control, and either a phone with an IR blaster, a Wi-Fi IR bridge, or a TV. Bluetooth remote control additionally requires **Android 9 (API 28)** and a TV/PC/console that accepts standard Bluetooth HID keyboards or remotes. The BLE analyzer requires Bluetooth LE hardware and Bluetooth on; Android 11 and older also require location permission and location services for BLE scans. NFC tag reading requires NFC hardware and NFC turned on.

```powershell
adb install -r "dist\PowerRemote-0.82.apk"
```

You can also copy the APK to the phone and open it with the system package installer. On MIUI/HyperOS, `adb install` may be blocked unless **Developer options → Install via USB** (and, on some builds, **USB debugging (Security settings)**) is enabled; installing the APK manually from a file manager works as a fallback. On MIUI/HyperOS builds without a SIM (where those toggles can be unavailable), this fallback is the practical route: push the APK to Download (`adb push "dist\PowerRemote-0.82.apk" /sdcard/Download/`), open it from a file manager or with `termux-open` from Termux, choose **Package installer**, and allow installs from that source when prompted. The release APK is currently signed with the Android debug key for easy sideloading. Replace the signing config with your own keystore before distributing it on a store.

## Using PowerRemote

### Hardware groups

The bottom navigation is grouped by hardware:

- **Wi-Fi** — Android TV / Google TV remotes.
- **IR** — IR remotes, the universal library and the IR settings. The **Learn** pill in the IR header (and Home's **Learn IR** shortcut when IR is available) opens **Find my remote**; there is no longer a separate Learn tab.
- **Bluetooth** — Bluetooth HID remote and touchpad, plus the BLE analyzer.
- **NFC** — the read-only NFC tag reader.
- **Home** — dashboard and paired-device overview.

Groups the phone cannot use are disabled rather than removed: the IR and NFC tabs stay in the bottom bar, dimmed and non-tappable, when their hardware is absent. IR needs a built-in emitter or a Wi-Fi IR bridge; NFC needs NFC hardware. Because Learn now lives inside IR, its Home shortcut and the Learn screen are unavailable while IR is disabled.

### Android TV over Wi-Fi

1. Turn the TV on, connect it to the same Wi-Fi network, and make sure **Android TV Remote Service** is enabled on the TV (it is present on Google TV and most Android TV devices).
2. Open the **Wi-Fi** tab. Tap **Scan** to discover TVs advertising `_androidtvremote2._tcp`, or enter the TV's IP address under **Pair by IP address** when multicast discovery is blocked.
3. The TV displays a 6-character code (digits and A–F). Enter it in PowerRemote. The app validates the code locally against the exchanged public keys before sending the pairing secret.
4. The TV remote opens automatically. Use the D-pad, volume/channel rockers (hold to repeat), transport row, app shortcuts and the **TV keyboard** card. Text is sent to whichever text field has focus on the TV.
5. When the app goes to the background, the TV session is closed to save battery. Returning to an open TV remote reconnects automatically; if the TV cannot be reached, the session retries automatically with a 2–30 second backoff while the app is in the foreground. The TV shows as connected in the Home quick-control card while the session is active.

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
4. Once connected, choose **Remote** or **Touchpad**. Remote mode has power, home, back, menu, D-pad with OK, volume and channel rockers, and playback/mute keys. Touchpad mode sends relative pointer movement (drag to move, tap for left click, two-finger tap for right click, two-finger drag to scroll) plus the **Left**, **Middle** and **Right** buttons in that order. Tap **Stop remote** to release the HID profile.

The descriptor exposes report 1 as an 8-byte keyboard report, report 2 as a 16-bit consumer-control report (volume, media, channel, home and power) and report 3 as a 4-byte relative mouse report (buttons, X, Y, wheel). D-pad directions, OK, Back and Menu use standard keyboard usages. No app or driver is required on the TV/PC. Support varies by target firmware: some TVs only accept their own brand's Bluetooth remote, in which case use **Android TV** over Wi-Fi or **IR**.

Use **Set name** in the Bluetooth status card to choose the name the TV/PC shows while pairing (up to 48 characters). The Android Bluetooth name is updated immediately; stop and start the remote to apply the new name to the HID profile.

### Bluetooth LE analyzer

The Bluetooth tab's analyzer lists nearby Bluetooth Low Energy advertisements without connecting to the devices:

1. Open **Bluetooth** → **Bluetooth LE analyzer**.
2. On Android 12+, allow **Nearby devices**; on Android 11 and older, allow **Location** and turn on location services. Turn Bluetooth on if it is off.
3. Tap **Start scan**. Devices appear sorted by signal strength. Tap a device to expand its address, RSSI, packet count, connectable state, TX power, first/last seen time, service UUIDs, manufacturer data, service data, parsed AD structures and raw advertisement bytes.
4. Tap **Stop scan** to end the scan, or **Clear** to erase the list. Scanning also stops when you leave this screen or the app is not visible.

PowerRemote does not connect to scanned devices or read their GATT characteristics. On Android 12+ it declares `BLUETOOTH_SCAN` with `neverForLocation`, so Android may filter advertisements that could reveal location. On Android 11 and older, location permission and location services are required by the platform for BLE scan results; the analyzer does not derive or store location. Scan results stay in memory only.

### Infrared remotes

> When this phone has no IR emitter and no Wi-Fi IR bridge configured, the IR tab stays in the bar but is disabled, the Home **IR library** and **Learn IR** shortcuts are disabled, and the Home IR remotes section is hidden. Add a bridge in Settings and those controls become active.

Open the **IR** tab. The status card at the top shows which transport will be used:

| Hardware | Behaviour |
| --- | --- |
| Phone with an IR emitter | Signals are sent with `ConsumerIrManager.transmit(frequency, pattern)`. |
| No phone emitter, bridge configured | Signals are sent to the bridge's `POST /ir/transmit` endpoint. This is automatic. |
| Emitter present + bridge configured | The phone emitter is tried first. The bridge is used if the emitter rejects the signal, or always when **Prefer the bridge** is enabled. |
| Neither | Signals are previewed on screen with the **Preview only** pill and waveform. |

The universal library contains:

- **TV presets:** Samsung (Samsung32, address `0x07`), LG (NEC, address `0x04`), Sony (SIRC12, address `0x01`). Buttons are generated from the protocol encoders at add time and include the usual power, volume, channel, navigation, home/menu and transport keys.
- **Air-conditioner presets:** 15 full-state presets. Fourteen are raw captures: Hisense Generic, Daikin FTXM20M, Daikin FTXC35DV1B, **Daikin FTE35KV1 (cool only)**, Mitsubishi MSZ-AP25VGK, Mitsubishi SRK63HE, LG PC07SQR, Samsung AR-EH04, Carrier 42QHB12D8S, Panasonic CS-E9HKR, Fujitsu ASYG24KMTB, AUX YKR-H/006E, Electrolux EACM-16 HP/N3 and **Sharp AH-X9VEW (cool only)**. The fifteenth, **Mitsubishi Heavy Jet Flow** (MHI 88-bit, 38 kHz), is generated from the remote protocol rather than a capture. Each sends power off, dry, cool high/low and, where supported, heat high/low. Air conditioners remember their state, so every button sends one complete state rather than a single key code. Give the unit a moment between presses.

The captured AC data comes from the open Flipper Zero universal AC asset (GPL-3.0); the Mitsubishi Heavy Jet Flow preset is implemented in Kotlin from the MHI 88-bit protocol. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

#### Backup and transfer IR remotes

The **Backup or transfer IR remotes** card under **IR → My remotes** moves saved remotes between phones:

1. Tap **Export file**, choose a folder and filename in Android's file picker. The JSON file contains every saved remote (preset and custom/learned) with its name, category, buttons and IR timings.
2. On the other phone, tap **Import file** and choose the backup. New remote IDs are added; remotes whose IDs already exist are updated; saved remotes not in the file are kept.
3. The backup does not contain TV pairing keys, Wi-Fi credentials, the IR bridge address or the theme. No storage permission is required: Android's Storage Access Framework grants access only to the file you choose.

The card is in the IR tab, so the IR group must be available (a built-in emitter or a configured bridge). Export is disabled when no remotes are saved.

### Find your remote (guided test)

Open **Find my remote** from the **Learn** pill in the IR header or the Home **Learn IR** shortcut. The goal is to find a signal that works without dealing with raw timings:

1. **Choose the device type** — Television or Air conditioner.
2. **Choose a brand**, or tap **I'm not sure** to try every signal in the library. The library currently has Samsung, LG and Sony TV presets and 15 air-conditioner models.
3. **Test a signal** — point the phone at the device and tap **Test signal**. For TVs the test sends **Power**; for air conditioners it sends **Power off**, and the button being tested is shown on screen. A beep alone is not a match: with the AC on, the test should actually turn it off.
4. **Answer the question** — if the device responds, tap **Yes, save** to add that remote to My remotes; otherwise tap **No, try next** to test the next signal.
5. If nothing matches, **Find my remote** offers **Open advanced capture** for bridge capture, raw timings and saved signals.

Phones do not expose an API for receiving arbitrary IR, so the guided finder cannot listen to an unknown remote. It finds a working remote by sending candidate codes from the bundled library and asking for your confirmation. Each test reports whether the signal went to the IR blaster or the Wi-Fi bridge, or whether it was preview-only or rejected.

### Advanced IR capture

Use Advanced capture for signals that are not in the bundled library. It is the **IR Signal Lab**, opened from **Advanced capture** in the guided flow or **Teach a new button** in a remote's menu:

1. **Wi-Fi bridge capture** — with a bridge running the sketch in [`firmware/ir-bridge`](firmware/ir-bridge), tap **Start listening**, point any remote at the bridge's receiver and press the button. The bridge returns real carrier frequency, protocol label and microsecond timings.
2. **Paste raw timings** — paste alternating mark/space microseconds, or a Flipper-style block such as:

   ```text
   frequency: 38000
   data: 9000 4500 560 560 560 1690 ...
   ```

   **Use sample** fills in a real LG TV NEC power signal. A missing frequency defaults to 38 kHz; odd-length captures get a 30 ms trailing gap automatically.
3. **Inspect and test** — the captured signal appears in the Signal Monitor with its waveform, carrier, segment count and duration. Use **Test signal** to send it (or see the Preview-only result).
4. **Save** — give the button a label, create a new custom remote (TV, air conditioner, audio, projector, fan or other) or add the button to an existing custom remote.
5. **Replay** — custom remotes appear under **IR** → **My remotes** and as generic button grids; learned buttons can also be deleted individually from Advanced IR capture.

### Wi-Fi IR bridge

Settings → **Wi-Fi IR bridge** accepts an IP/host and optional port, for example `192.168.1.50:8080`. The address is saved as `http://192.168.1.50:8080`. The bridge API is intentionally tiny:

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/ir/status` | Returns `{ "ok": true, "emitter": true, "learner": true }`. |
| `POST` | `/ir/transmit` | Body: `{ "carrierHz": 38000, "pattern": [9000, 4500, …] }`. |
| `GET` | `/ir/learn?timeout=15` | Blocks for up to 15 s and returns `{ "ok": true, "carrierHz": 38000, "protocol": "NEC", "pattern": [ … ] }`, or an error (`"timeout"` on HTTP 408). |

Cleartext HTTP is allowed in the manifest specifically for this LAN bridge. Do not expose a bridge to the internet.

See [`firmware/ir-bridge/README.md`](firmware/ir-bridge/README.md) for the ESP32 wiring, library versions and setup instructions.

### NFC tags

The **NFC** tab appears only on devices with NFC hardware. It uses Android's reader mode and is intentionally read-only:

1. Turn NFC on. The status card shows **Reader active**, or **NFC off** with a button to open system NFC settings.
2. Hold an NDEF NFC tag against the back of the phone.
3. PowerRemote shows the tag UID, detected technologies and every NDEF record: text, links (URI), MIME data, external types and other payloads. Long values are selectable.

PowerRemote never writes, formats or erases NFC tags. Encrypted and proprietary tags may not expose NDEF data; their UID and technologies are still shown. Reader mode stops when the app leaves the foreground. NFC tag data stays in memory and is not sent anywhere.

## Permissions and privacy

| Permission | Why |
| --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | Local network sockets, mDNS discovery and multicast lock. |
| `ACCESS_LOCAL_NETWORK` | Android 17+ runtime permission for local-network traffic. PowerRemote requests it from the home/TV screens when needed. |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` (Android 11 and older) | Legacy Bluetooth access for the HID remote and the BLE analyzer. |
| `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE` (Android 12+) | Android 12+ Bluetooth permissions for the HID remote; `BLUETOOTH_CONNECT` also lets the analyzer read names and addresses from scan results. |
| `BLUETOOTH_SCAN` (Android 12+, declared `neverForLocation`) | Scan nearby BLE advertisements in the analyzer without requesting location permission. |
| `ACCESS_FINE_LOCATION` (Android 11 and older) | Android 8-11 require location permission, and location services, for BLE scan results. Requested only when opening the BLE analyzer. |
| `NFC` | Read NDEF tags through the NFC reader. This is a normal install-time permission; the app only uses reader mode while the NFC screen is in the foreground. |
| `TRANSMIT_IR` | Send infrared patterns through the phone's built-in IR blaster. This is a normal install-time permission; some OEMs (Huawei/EMUI) reject transmissions without it. |

PowerRemote has no analytics, crash reporting or remote servers. Pairing keys, TV records, IR remotes, learned signals and bridge settings are stored in app-private `SharedPreferences` (`powerremote_store.xml`). The app has `allowBackup="false"`. Uninstalling the app removes everything. BLE analyzer results stay in memory and are not saved or uploaded. On Android 11 and older, permission is labeled Location only because the platform gates BLE scan results behind it; the analyzer does not derive or store location.

## Build from source

Tooling used for the verified build:

- Android SDK Platform **37**, Build-Tools **36.0.0**
- Gradle Wrapper **9.6.0**, Android Gradle Plugin **9.5.3**
- Kotlin **2.2.10** with Compose Compiler plugin; Compose BOM **2026.02.01**; Material 3 **1.4.0**
- JDK 17+ (the build was verified with Android Studio's bundled JBR 25)

```powershell
# Debug APK
.\gradlew.bat :app:assembleDebug

# All JVM tests (protocol, IR encoders, Bluetooth HID, NFC NDEF, certificate/pairing hash, persistence, AC asset)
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

The build number is resolved from `-PbuildNumber=N`, the `BUILD_NUMBER` environment variable, then `build-number.txt` (currently `11`, for version `0.82`). APKs are named `PowerRemote-<version>.apk` and `PowerRemote-<version>-debug.apk`.

## Tests and verification

The test suite lives in `app/src/test`:

- `ProtoTest` — protobuf varints, nested messages, framing and malformed input.
- `IrProtocolsTest` — NEC, Samsung32 and SIRC12 pulse-distance decoding, normalized/repeat behaviour, raw parser (plain, Flipper block, invalid input) and TV preset coverage.
- `IrGuidedTest` — guided test-button selection (Power for TVs, Power off for ACs, fallback for other kinds) and the guided transmission source key.
- `TvIdentityTest` — generated X.509 self-signed certificate, key parsing, pairing-hash layout and only-the-last-four-code-chars semantics.
- `BluetoothHidReportsTest` — HID report descriptor shape, keyboard/consumer/mouse report IDs, press/release payloads, mouse movement/button reports and every remote key mapping.
- `BleAnalyzerTest` — BLE advertisement merging by address, RSSI sorting, AD structure parsing and uppercase hex formatting.
- `NfcNdefParserTest` — NDEF text (UTF-8), URI prefixes, MIME, absolute URI, binary preview and malformed payload handling.
- `UiStateIrVisibilityTest` — IR UI visibility follows the built-in emitter and configured bridge state; the NFC hardware flag is exposed and unavailable hardware groups stay in the menu but report disabled.
- `AcAssetTest` — bundled AC library parsing/presence.
- `IrAcPresetsTest` — Mitsubishi Heavy 88-bit timing and byte layout (including a captured RKX502A007P test vector) and the protocol-generated Jet Flow preset.
- `IrBackupCodecTest` — IR backup JSON round-trip, merge semantics, invalid/duplicate backup rejection and the oversized-file guard.
- `TvReconnectPolicyTest` — automatic retry backoff from 2 seconds up to the 30-second cap.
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
- Version `0.75`: navigation is grouped by hardware. On the Android 17 emulator the tabs were Home, Wi-Fi and Bluetooth without IR or NFC; configuring a bridge restored the IR tab and Home IR/Learn shortcuts. On the Mi 10T Pro the 0.75 release shows all five tabs (Home, Wi-Fi, IR, Bluetooth, NFC). On the Pad 5 the 0.75 release shows Home, Wi-Fi and Bluetooth; adding a bridge restored IR and the Learn pill, Learn opened from IR with a back arrow and no bottom bar, and removing the bridge returned to Home and hid IR.
- Version `0.76`: unavailable hardware groups are shown and disabled instead of removed. On the emulator all five tabs were present; IR and NFC were disabled and the Home **IR library** / **Learn IR** quick actions were disabled; adding a bridge activated IR and those shortcuts while NFC stayed disabled. On the Mi 10T Pro all five groups were enabled. On the Pad 5 all five tabs were present with IR and NFC disabled; enabling and removing a bridge toggled IR and the Home shortcuts.
- Version `0.77`: `MainActivity` is locked to portrait; the APK manifest reports `screenOrientation=portrait`. The app rendered at 1080×2400 on the Android 17 emulator. On the Xiaomi Pad 5, with system rotation forced to landscape (launcher 2560×1600), PowerRemote launched and stayed at 1600×2560 portrait.
- Version `0.78`: the Bluetooth touchpad button row is ordered **Left, Middle, Right**. No Bluetooth HID host was connected, so the connected-state touchpad layout was not rendered during the emulator run.
- Version `0.79`: added the guided IR finder. On the **Huawei P50 Pro** (IR + NFC, Android 12 / EMUI 14.2) the flow tested Samsung, LG and Sony TV signals, reported **Sent · blaster**, offered Yes/No after each test, advanced through the candidate list to **No signal worked**, and saved a matched Samsung remote after **Yes**. The test remote was deleted. NFC was enabled and the NFC tab showed **Reader active**. An early build was rejected with **Requires TRANSMIT_IR permission**; adding the normal `TRANSMIT_IR` permission fixed it. No NFC tag was available to complete a scan.

### Required real-device checks

Every release is installed and smoke-tested on the physical devices available for the build. The P50 Pro is the IR/NFC reference phone; when it is unavailable, the gap is recorded below:

- **Xiaomi Mi 10T Pro** (`M2007J3SG`, Android 12 / MIUI 14). It reports both IR and NFC hardware, so all five groups are enabled. MIUI still blocks shell input injection (`INJECT_EVENTS`) and shell settings writes, so UI automation and dynamic rotation tests on this phone are limited unless **USB debugging (Security settings)** is enabled; the portrait request is present in the installed APK manifest.
- **Xiaomi Pad 5** (`21051182G`, Android 13 / HyperOS `V816.0.6.0.TKXMIXM`). It has neither IR nor NFC hardware, so all five tabs remain visible, with IR and NFC disabled (dimmed, non-tappable). Adding a bridge enables IR and the Home shortcuts; removing it returns to Home and disables them again. Portrait lock was verified by forcing the system rotation to landscape.
- **Huawei P50 Pro** (`JAD-LX9`, Android 12 / EMUI 14.2). It has both an IR blaster and NFC hardware, and is used as the reference device for IR-transmit and NFC tests. IR transmission requires the normal `TRANSMIT_IR` permission. In 0.80 its IR blaster was confirmed against a real Mitsubishi Heavy Jet Flow air conditioner. NFC was enabled and later exercised with physical MIFARE Classic access cards; no NDEF tag was available to validate record display.

The `0.77` release was checked on both: installed and launched on the Mi 10T Pro and the Pad 5. On the Pad 5, with the tablet's system rotation forced to landscape (launcher 2560×1600), PowerRemote launched and stayed in portrait at 1600×2560. The Mi 10T Pro's dynamic rotation could not be forced because MIUI blocks shell settings writes and the screen was asleep, but its installed APK manifest reports `screenOrientation=portrait`. NFC tag scanning itself still could not be exercised: no physical NFC tag was available, and the Mi 10T Pro's input-injection restriction prevented opening the NFC screen automatically.

The `0.78` release was installed and launched on both devices. Its only change is the Bluetooth touchpad button order; the connected touchpad controls are shown only while a HID host is connected, and no host was available to exercise that screen on either device.

The `0.79` release was installed and launched on the Mi 10T Pro and Pad 5, and exercised on the unlocked P50 Pro. The P50 Pro's guided flow sent Samsung/LG/Sony TV test signals with **Sent · blaster**, advanced through **No, try next** to **No signal worked**, and saved a Samsung remote after **Yes** (the test remote was then deleted). The NFC tab showed **Reader active** with NFC on. No physical NFC tag was available, so an end-to-end tag scan remains untested.

The `0.80` release was installed and launched on the Mi 10T Pro and Pad 5. The Mi 10T Pro's screen was asleep and MIUI blocked shell input injection, so the UI could not be exercised there; the Pad 5 rendered Home. On the P50 Pro the new **Mitsubishi Heavy Jet Flow** preset (remote label **RKX502A007B**, 88-bit MHI protocol at 38 kHz) started the real air conditioner with **Cool · High**, and **Power off** turned it off during hardware testing. The PJA502A704AA 36 kHz test remote was deleted from My remotes.

The `0.81` release was installed and launched on the Mi 10T Pro and Pad 5. On the Pad 5 the **Backup or transfer IR remotes** card exported a JSON file, imported a backup with a new profile (My remotes 1 → 2) and re-imported to update an existing profile. Returning to the Pad 5's open TV remote after backgrounding reconnected automatically to the paired TCL Smart TV Pro and showed **Connected**. The P50 Pro was not connected during the final 0.81 build.

The `0.82` release was installed and launched on the Mi 10T Pro, Pad 5 and P50 Pro. On the P50 Pro (Android 12) and Pad 5 (Android 13), the **Bluetooth LE analyzer** used Nearby devices and found 18 and 8 BLE devices respectively within six seconds, sorted by signal strength; expanding a device on the P50 showed manufacturer data and parsed AD structures. The 0.82 debug build was used to verify raw advertisement bytes, **Clear**, and that scanning stops when the screen or app is left. Switching Bluetooth off stopped the scan and showed the Bluetooth-off card; switching it back on restored the analyzer. On the Mi 10T Pro the app rendered Home, but MIUI still blocked shell input injection, so the analyzer could not be navigated there.

Earlier physical-device walkthrough on a **Xiaomi Pad 5** (`21051182G`, Android 13 / HyperOS `V816.0.6.0.TKXMIXM`, 2560×1600 native landscape, 360 dpi, system font scale 1.4, no IR or NFC hardware), done on `0.6+1` and later updated through `0.79`:

- Installed the `0.6+1` release APK through the on-device package installer (with the MIUI/HyperOS fallback above) and confirmed the installed package reported `versionName=0.6+1`; later updated the same tablet through `0.71` and `0.73`, confirming the new version strings with the on-device installer.
- Home, Android TV, IR library, IR remote, IR Signal Lab, IR settings and bridge configuration screens rendered correctly in landscape.
- Samsung TV preset added and transmitted in **Preview only** mode; manual raw-timing capture, save as a learned button, and test all worked.
- Wi-Fi IR bridge over the LAN: **Online** status, capture/learn, test and transmit; the mock bridge received a 68-segment `RAW` payload.
- Android TV paired and controlled over real Wi-Fi against a mock TV on the LAN: live code entry, connection, power/D-pad/OK/volume/channel keys, volume feedback, app shortcut launch and text input all reached the mock TV in order.
- Force-stop/restart persistence of paired TV, IR remotes, learned signal and bridge settings; no app crashes or ANRs during the walkthrough.
- Bluetooth HID on `0.73`: registered the HID combo profile after the vendor-stack registration fix and reached **Waiting for a TV or PC**; no host was available to complete pairing.
- Hardware groups on `0.75`: installed the release APK; Home showed Home, Wi-Fi and Bluetooth when no IR bridge was present; adding, using and removing a bridge exercised the IR tab, Learn pill, Learn back navigation and IR auto-hide.
- Hardware groups on `0.76`: all five tabs were present on the no-IR/no-NFC tablet; IR and NFC were disabled and untappable, adding a bridge enabled IR and the Home shortcuts, and removing it returned Home and disabled them again.
- Portrait lock on `0.77`: with system rotation locked to landscape (launcher rendered 2560×1600), PowerRemote launched and stayed at 1600×2560 portrait.
- Touchpad layout on `0.78`: installed and launched; the connected-state touchpad layout could not be displayed without a Bluetooth HID host.
- Guided IR setup on `0.79`: installed and launched on the no-IR/no-NFC tablet; the guided finder is not reachable there because IR is disabled.

The normal test run executes 69 tests and skips only the opt-in UI fixture (70 tests total).

Still not covered by hardware testing in this environment:

- A full command-by-command session with a physical Android TV / Google TV. The protocol was validated against a mock peer from the public protocol description, and a live connection plus automatic foreground reconnect to a TCL Smart TV Pro was observed on the Pad 5; sending every command to that TV was not exercised. Pairing behaviour can also vary by TV model/firmware.
- An actual TV confirming that a sent IR signal reaches it, and an actual ESP32 bridge. The Huawei P50 Pro's built-in emitter was confirmed against a real Mitsubishi Heavy Jet Flow air conditioner in 0.80 (both **Cool · High** and **Power off**), and the 0.79 guided TV tests reported **Sent · blaster**; no TV or physical IR bridge was available for a physical response test.
- A physical TV, computer or console paired as a Bluetooth HID host. The HID profile registered on the Android 17 emulator and on a Xiaomi Pad 5, but no host was available to complete pairing and verify key/mouse delivery or render the connected Touchpad layout over Bluetooth.
- An end-to-end physical NDEF tag scan. The NDEF parser is unit-tested and the P50 Pro detected physical MIFARE Classic access cards (showing their UID and technologies, with no NDEF records), but no physical NDEF tag was available to scan.

## Project structure

```text
app/src/main/java/com/powerremote/app/
  MainActivity.kt
  data/          models, JSON codecs, repository, AC preset loader, IR backup
  tv/            Android TV Remote v2: protobuf, TLS identity, pairing, session client, mDNS
  ir/            protocol encoders, raw parser, TV presets, bridge client, transmitter
  bt/            Bluetooth HID report descriptor, key mapping, profile wrapper, BLE analyzer
  nfc/           NFC hardware access, tag reader and NDEF parser
  ui/            Compose theme, shared components, screens, AppViewModel
app/src/main/assets/ir_presets.json   14 captured AC presets (plus the generated MHI 88-bit preset in ir/IrAcPresets.kt)
app/src/test/    JVM tests + mock TV / UI fixture
firmware/ir-bridge/                    ESP32 Wi-Fi IR bridge sketch + wiring guide
docs/screenshots/                      README screenshots
dist/                                  built APKs and checksums
```

## Known limits and tips

- **Android TV discoverability:** Some routers/VLANs block mDNS multicast. Use **Pair by IP address**; the TV's IP is under Settings → Network on most Android TV devices.
- **TV power commands:** A TV that is fully off may stop accepting network commands. Wake-on-LAN / HDMI-CEC is outside the remote protocol's scope.
- **App links and text:** App shortcuts depend on link handlers installed on the TV. TV keyboard input works best when a text field is focused and the TV shows its remote-keyboard prompt.
- **IR protocol coverage:** TV presets intentionally cover three widely used IR protocols. For other brands, use Advanced capture (IR tab → Learn → Advanced capture) with a bridge or raw data. The bundled AC captures are model-specific; if your air conditioner is not listed, capture six states from its own remote or use the preset's raw timings as a starting point. The generated Mitsubishi Heavy Jet Flow preset covers the MHI 88-bit remote family (RKX502A007); other Mitsubishi Heavy remotes can use different protocols (for example PJA502A704AA uses a 64-bit/36 kHz protocol), so a shared brand name does not mean a shared code set.
- **NFC reader scope:** the NFC group is a read-only NDEF reader. It does not write, format or erase tags, and encrypted or proprietary tags may expose only their UID and technology list. NFC tag data is displayed in memory and is not saved or uploaded.
- **BLE analyzer scope:** it lists advertisements only; it does not connect to devices or read GATT services. RSSI is approximate. Android 12+ may filter advertisements that could reveal location because the app declares `neverForLocation`, and Android 11 and older require location permission and location services for BLE scan results.
- **Guided finder coverage:** **Find my remote** tests only the bundled presets — Samsung, LG and Sony TVs plus 15 air-conditioner models. Devices outside that library need Advanced capture with a Wi-Fi IR bridge or raw timings.
- **Portrait lock on Android 17+ large screens:** because the app targets API 37, the platform may ignore `screenOrientation="portrait"` on displays with a smallest width greater than 600dp (tablets, unfolded foldables, desktop windows). The lock works on the Android 13 Pad 5 and on smaller displays; on Android 17+ large screens the app follows system orientation. See [Android 17 orientation and resizability changes](https://developer.android.com/about/versions/17/changes/ff-restrictions-ignored).
- **Bridge timing clamp:** The ESP32 bridge sketch clamps individual transmission timings to 65,535 µs because IRremoteESP8266 stores timings as 16-bit values. Long inter-frame gaps are shortened; this does not affect the decoded command for the bundled presets.
- **Local network permission (Android 17+):** If you denied it, re-enable it from Settings → Local network access or the prompt card on Home/TV screens.
- **Release signing:** Replace the debug signing config in `app/build.gradle.kts` with a private keystore before publishing.

## License and credits

PowerRemote is released under the **GNU General Public License v3.0**; see [LICENSE](LICENSE). This is required in part because the bundled air-conditioner raw captures come from the GPL-3.0 Flipper Zero universal AC asset. Details and other references are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

PowerRemote is an independent project and is not affiliated with Google, Android TV, Flipper Devices or any TV manufacturer.
