# PowerRemote Wi-Fi IR Bridge (ESP32)

This sketch turns an ESP32 into a LAN infrared transmitter **and learner** for PowerRemote. It is what lets a phone without an IR blaster send real infrared signals, and it is how PowerRemote captures the timings of a remote you point at the receiver.

## What you need

- An ESP32 development board (ESP32-WROOM / ESP32 DevKit; a classic ESP32 with 2.4 GHz Wi-Fi).
- An IR receiver module: TSOP38238, VS1838B, KY-022 or similar 38 kHz demodulating receiver.
- An IR LED (940 nm is typical) and an NPN transistor such as 2N2222 or 2N3904, a 100 Ω base resistor, a 33 Ω LED resistor, and optionally a 100 µF capacitor.
- The Arduino IDE with the **esp32** board package, plus these Library Manager packages:
  - **IRremoteESP8266** by crankyoldgit (2.8.x)
  - **ArduinoJson** by Benoit Blanchon (7.x)

## Wiring

### IR receiver

| Receiver module | ESP32 |
| --- | --- |
| OUT / DAT / S | GPIO 15 |
| VCC / V+ | 3V3 |
| GND | GND |

Put a 100 nF ceramic capacitor across the receiver's VCC and GND close to the part if reception is noisy. Keep the receiver away from the IR LED so it does not see its own transmissions.

### IR LED driver

Do not drive a high-current IR LED directly from a GPIO pin. Use a transistor:

```text
5V (or 3V3) ──[ 33 ohm ]── IR LED anode
                              IR LED cathode
                                   │
GPIO 4 ──[ 100 ohm ]── Base ── NPN (2N2222)
                                   │
                                  GND
```

- The emitter goes to GND, the collector goes to the IR LED cathode, and the LED anode goes through the 33 Ω resistor to the 5V rail. The ESP32 and the 5V supply must share a ground.
- A 100 µF electrolytic capacitor across 5V and GND near the LED helps deliver the short current pulses.
- A 33 Ω resistor with a 5V rail gives roughly 100 mA pulses with a typical IR LED; check your LED's ratings. If you only have 3.3V, use a smaller resistor (for example 10–22 Ω) and expect shorter range.

Pin numbers are at the top of `PowerRemoteIRBridge.ino` (`IR_SEND_PIN`, `IR_RECV_PIN`). GPIO 15 is commonly used for IR receivers, but it is also a boot strapping pin; if your board refuses to boot with the receiver attached, move `IR_RECV_PIN` to another input (for example GPIO 14 or 27) and rewire.

## Configure and upload

1. Open `PowerRemoteIRBridge.ino` in the Arduino IDE.
2. Set `WIFI_SSID` and `WIFI_PASSWORD` to a **2.4 GHz** network. `MDNS_HOSTNAME` defaults to `powerremote`.
3. Select your ESP32 board and port, then upload.
4. Open the Serial Monitor at **115200 baud**. After connecting, it prints the IP address, for example:

   ```text
   Ready at http://192.168.1.50:8080
   mDNS: http://powerremote.local:8080
   ```
5. In PowerRemote, open **Settings → Wi-Fi IR bridge**, enter `192.168.1.50:8080` (or `http://192.168.1.50:8080`) and tap **Save & test**. The status should turn **Online · emitter + learner**.
6. Open **Advanced capture** (IR tab → **Learn** → **Advanced capture**), press **Start listening**, point a remote at the receiver and press the button you want to capture.

## HTTP API

### `GET /ir/status`

```json
{"ok":true,"emitter":true,"learner":true,"device":"PowerRemote IR Bridge","version":"1.0.0","ip":"192.168.1.50","hostname":"powerremote","maxSegments":1024}
```

### `POST /ir/transmit`

Request:

```json
{"carrierHz":38000,"pattern":[9000,4500,560,1690,560,560,560,40000]}
```

Response: `{"ok":true}`. The pattern alternates mark/space durations in microseconds and must contain 2–1024 segments. Entries are clamped to 65,535 µs for IRremoteESP8266's 16-bit raw transmitter.

### `GET /ir/learn?timeout=15`

Blocks while listening for the first signal. On success:

```json
{"ok":true,"carrierHz":38000,"protocol":"NEC","pattern":[9000,4500,560,1690,560,56500]}
```

`protocol` is the decoder's name, or `"RAW"` when the signal was not recognized. Timings are real microseconds from the capture (not the uint16 rollover encoding some examples use), so long AC frames arrive intact. On timeout the bridge answers HTTP 408 with `{"ok":false,"error":"timeout"}`. Captures longer than 1024 segments are rejected; you can raise `MAX_RAW_SEGMENTS` if you have a specific long protocol, at the cost of RAM.

Quick checks from a computer on the same network:

```powershell
curl http://192.168.1.50:8080/ir/status
curl "http://192.168.1.50:8080/ir/learn?timeout=15"
curl -X POST http://192.168.1.50:8080/ir/transmit -H "Content-Type: application/json" -d '{"carrierHz":38000,"pattern":[9000,4500,560,1690,560,560,560,40000]}'
```

## Notes and troubleshooting

- **Plain HTTP on the LAN.** The bridge has no authentication. Use it only on a trusted home network and do not forward port 8080 to the internet.
- **Long transmission gaps.** The IRremoteESP8266 transmitter uses 16-bit microsecond entries; gaps above ~65 ms are clamped. The app's waveforms show the original timings, and the bundled presets still send correctly.
- **No signal seen:** Check that the receiver is powered from 3.3 V, its OUT pin goes to the configured GPIO, and the remote is pointed at the receiver's lens from 10–50 cm. Watch the Serial Monitor; you can add `Serial.println(results.rawlen)` inside the capture branch if needed.
- **Bridge unreachable:** The ESP32 and phone must be on the same network/VLAN. Make sure the router does not enable client isolation. Use the numeric IP if `.local` mDNS resolution is blocked on Android.
- **Learning blocks for the timeout window:** `/ir/learn` waits for up to the requested timeout (15 s from PowerRemote). Only one client should use the bridge at a time.
- **Capturing AC remotes:** Air-conditioner remotes can send long frames, but the bundled presets and typical button captures fit well within the 1024-segment limit.
