# Third-party notices and references

PowerRemote is licensed under the **GNU General Public License v3.0** (see `LICENSE`).

## Bundled data

### Flipper Zero universal AC asset

- **Files:** `app/src/main/assets/ir_presets.json` contains raw signal captures for 14 air-conditioner models selected from the `ac.ir` universal remote asset in the [flipperdevices/flipperzero-firmware](https://github.com/flipperdevices/flipperzero-firmware) repository (dev branch at the time of writing).
- **License:** GNU General Public License v3.0. The asset is distributed here under the same license; the full PowerRemote source is provided alongside this notice. Flipper Zero and Flipper Devices are trademarks of their respective owner; PowerRemote is not affiliated with or endorsed by Flipper Devices.
- **Changes:** Signals were extracted from Flipper IR files, decoded into JSON (microsecond timings), and renamed into the PowerRemote library. No signal timings were altered apart from normalising odd-length captures in the app at playback time.

## Protocol documentation and code references

PowerRemote's TV implementation is original Kotlin code. Its wire-level behaviour was developed against these public community resources:

- **androidtvremote2** by tronikos — Python implementation of the Android TV Remote v2 pairing and remote protocols: <https://github.com/tronikos/androidtvremote2>
- **Aymkdn/assistant-freebox-cloud wiki**, "Google TV (aka Android TV) Remote Control (v2)": <https://github.com/Aymkdn/assistant-freebox-cloud/wiki/Google-TV-(aka-Android-TV)-Remote-Control-(v2)>
- **hubitrep/hubitat** AndroidTVRemote driver — concise reference for the protobuf field numbers, pairing flow and IME/volume messages: <https://github.com/hubitrep/hubitat/blob/main/androidtv/AndroidTVRemote.groovy>

## Infrared code references

- **Tasmota docs, "Codes for IR Remotes"** — tabulated Samsung and LG TV remote codes used to cross-check the Samsung32 and NEC presets: <https://tasmota.github.io/docs/Codes-for-IR-Remotes/>
- **IRremoteESP8266** by crankyoldgit — protocol timing conventions, the `resultToRawArray` behaviour that informed the bridge firmware's capture format, and the bridge firmware library: <https://github.com/crankyoldgit/IRremoteESP8266>
- Sony SIRC12 command assignments follow widely published Sony IR tables (power, volume, channel, navigation, input, home).
- The Samsung/LG/Sony presets encode protocol frames at add time; only the protocol tables and command values are referenced, not any third-party source code.

## Libraries and tools

The app and tests use:

- **AndroidX / Jetpack Compose / Material 3** and **Material Icons Extended** — Apache License 2.0.
- **Kotlin** and **kotlinx.coroutines** — Apache License 2.0.
- **JUnit 4** (tests) — Eclipse Public License 1.0.
- **org.json** (JVM tests only; Android uses the platform copy) — public domain / JSON License.
- **ArduinoJson** and **IRremoteESP8266** (ESP32 bridge sketch, not linked into the APK) — MIT License and LGPL-2.1 respectively; see their upstream repositories for full terms.

## Trademarks

Android, Google TV and Google Play are trademarks of Google LLC. Samsung, LG, Sony, Hisense, Daikin, Mitsubishi, Carrier, Panasonic, Fujitsu, AUX, Electrolux and Sharp are trademarks of their respective owners. PowerRemote is an independent project and is not affiliated with, sponsored by or endorsed by any of these companies.
