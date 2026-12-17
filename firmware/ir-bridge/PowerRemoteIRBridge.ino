/*
 * PowerRemote Wi-Fi IR Bridge
 * -------------------------------------------------------------------------
 * Turns an ESP32 into a small LAN infrared front end for the PowerRemote app:
 *
 *   GET  /ir/status              -> { "ok": true, "emitter": true, "learner": true }
 *   POST /ir/transmit            <- { "carrierHz": 38000, "pattern": [9000, 4500, ...] }
 *   GET  /ir/learn?timeout=15    -> blocks until a signal is heard, then returns
 *                                   { "ok": true, "carrierHz": 38000, "protocol": "NEC",
 *                                     "pattern": [ ... microseconds ... ] }
 *                                   or HTTP 408 { "ok": false, "error": "timeout" }
 *
 * Hardware
 *   IR receiver (TSOP38238 / VS1838B): OUT -> GPIO 15, VCC -> 3V3, GND -> GND
 *   IR LED: GPIO 4 -> 100 ohm -> base of NPN transistor (e.g. 2N2222),
 *           LED cathode -> collector? See the wiring notes in README.md for a
 *           safe low-side driver. A 100 uF capacitor across 3V3/GND helps.
 *
 * Libraries (Arduino IDE Library Manager)
 *   IRremoteESP8266 by crankyoldgit   (tested with 2.8.x)
 *   ArduinoJson by Benoit Blanchon    (v7.x)
 * Board: "ESP32 Dev Module" or your ESP32 board. Use a 2.4 GHz Wi-Fi network.
 */

#include <Arduino.h>
#include <WiFi.h>
#include <WebServer.h>
#include <ESPmDNS.h>
#include <IRremoteESP8266.h>
#include <IRrecv.h>
#include <IRsend.h>
#include <IRutils.h>
#include <ArduinoJson.h>

// ----------------------------- Configuration -----------------------------
const char* WIFI_SSID = "YOUR_WIFI_SSID";
const char* WIFI_PASSWORD = "YOUR_WIFI_PASSWORD";
const char* MDNS_HOSTNAME = "powerremote";  // http://powerremote.local:8080
const uint16_t HTTP_PORT = 8080;

const uint16_t IR_SEND_PIN = 4;   // IR LED driver
const uint16_t IR_RECV_PIN = 15;  // IR receiver output
const uint16_t DEFAULT_CARRIER_HZ = 38000;
const uint16_t MAX_RAW_SEGMENTS = 1024;
const uint16_t MAX_LEARN_SECONDS = 30;

// ----------------------------- Globals -----------------------------------
WebServer server(HTTP_PORT);
IRsend irsend(IR_SEND_PIN);
IRrecv irrecv(IR_RECV_PIN, 1024, 15, true);
decode_results results;

// A static buffer keeps large AC patterns off the small loop-task stack.
uint16_t sendBuffer[MAX_RAW_SEGMENTS];

// ----------------------------- Helpers -----------------------------------
void sendJson(int statusCode, const String& body) {
  server.sendHeader("Access-Control-Allow-Origin", "*");
  server.sendHeader("Cache-Control", "no-store");
  server.send(statusCode, "application/json", body);
}

void sendError(int statusCode, const char* message) {
  JsonDocument doc;
  doc["ok"] = false;
  doc["error"] = message;
  String body;
  serializeJson(doc, body);
  sendJson(statusCode, body);
}

/** A JSON body can be large for AC screens; reserve enough before building it. */
void sendRawCapture(uint32_t* raw, uint16_t length, uint16_t carrierHz, String protocol) {
  JsonDocument doc;
  doc["ok"] = true;
  doc["carrierHz"] = carrierHz;
  doc["protocol"] = protocol;
  JsonArray pattern = doc["pattern"].to<JsonArray>();
  for (uint16_t i = 0; i < length; i++) pattern.add(raw[i]);
  String body;
  body.reserve(96 + length * 7);
  serializeJson(doc, body);
  sendJson(200, body);
}

// ----------------------------- Handlers ----------------------------------
void handleStatus() {
  JsonDocument doc;
  doc["ok"] = true;
  doc["emitter"] = true;
  doc["learner"] = true;
  doc["device"] = "PowerRemote IR Bridge";
  doc["version"] = "1.0.0";
  doc["ip"] = WiFi.localIP().toString();
  doc["hostname"] = MDNS_HOSTNAME;
  doc["maxSegments"] = MAX_RAW_SEGMENTS;
  String body;
  serializeJson(doc, body);
  sendJson(200, body);
}

void handleTransmit() {
  if (!server.hasArg("plain")) {
    sendError(400, "missing JSON body");
    return;
  }
  JsonDocument doc;
  if (deserializeJson(doc, server.arg("plain")) != DeserializationError::Ok) {
    sendError(400, "invalid JSON");
    return;
  }
  JsonArray pattern = doc["pattern"].as<JsonArray>();
  if (pattern.isNull()) {
    sendError(400, "pattern is required");
    return;
  }
  size_t length = pattern.size();
  if (length < 2 || length > MAX_RAW_SEGMENTS) {
    sendError(400, "pattern must have 2 to 1024 segments");
    return;
  }
  for (size_t i = 0; i < length; i++) {
    long value = pattern[i].as<long>();
    if (value < 20 || value > 1000000L) {
      sendError(400, "each timing must be between 20 and 1000000 microseconds");
      return;
    }
    // IRremoteESP8266 stores raw timings as 16-bit microseconds. Very long
    // gaps are clamped; this is harmless for gaps at the end of a frame.
    sendBuffer[i] = (uint16_t)min(value, 65535L);
  }

  long carrier = doc["carrierHz"] | (long)DEFAULT_CARRIER_HZ;
  if (carrier < 15000 || carrier > 60000) {
    sendError(400, "carrierHz must be between 15000 and 60000");
    return;
  }
  irsend.sendRaw(sendBuffer, (uint16_t)length, (uint16_t)carrier);
  sendJson(200, "{\"ok\":true}");
}

void handleLearn() {
  long timeoutSeconds = 15;
  if (server.hasArg("timeout")) {
    timeoutSeconds = server.arg("timeout").toInt();
  }
  timeoutSeconds = constrain(timeoutSeconds, 1L, (long)MAX_LEARN_SECONDS);

  // Drop a stale capture that may have arrived before this request.
  if (irrecv.decode(&results)) {
    irrecv.resume();
    delay(10);
  }

  unsigned long deadline = millis() + (unsigned long)timeoutSeconds * 1000UL;
  bool captured = false;
  while (millis() < deadline) {
    if (irrecv.decode(&results)) {
      if (results.rawlen > 1) {
        captured = true;
        break;
      }
      irrecv.resume();
    }
    delay(15);
  }

  if (!captured) {
    sendError(408, "timeout");
    return;
  }

  // rawbuf[0] is the gap before the first mark; [1..rawlen-1] alternate
  // mark/space durations in ticks. Send real microseconds (not the uint16
  // "skip" encoding of resultToRawArray) so the phone can replay long AC gaps.
  uint16_t length = (uint16_t)(results.rawlen - 1);
  if (length < 2) {
    irrecv.resume();
    sendError(422, "capture was too short");
    return;
  }
  if (length > MAX_RAW_SEGMENTS) {
    irrecv.resume();
    sendError(422, "capture too long; increase MAX_RAW_SEGMENTS if needed");
    return;
  }

  uint32_t* pattern = (uint32_t*)malloc(sizeof(uint32_t) * length);
  uint16_t carrierHz = results.freq > 0 ? (uint16_t)results.freq : DEFAULT_CARRIER_HZ;
  String protocol = typeToString(results.decode_type, results.repeat);
  if (protocol.length() == 0 || protocol == "UNKNOWN") protocol = "RAW";
  if (pattern == nullptr) {
    irrecv.resume();
    sendError(500, "out of memory");
    return;
  }
  for (uint16_t i = 0; i < length; i++) {
    pattern[i] = (uint32_t)results.rawbuf[i + 1] * kRawTick;
  }
  irrecv.resume();  // ready for the next signal
  sendRawCapture(pattern, length, carrierHz, protocol);
  free(pattern);
}

void handleNotFound() {
  sendError(404, "not found");
}

// ----------------------------- Arduino entry points ----------------------
void setup() {
  Serial.begin(115200);
  delay(200);
  Serial.println();
  Serial.println("PowerRemote IR Bridge");

  irsend.begin();
  irrecv.enableIRIn();

  WiFi.mode(WIFI_STA);
  WiFi.setHostname(MDNS_HOSTNAME);
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD);
  Serial.print("Connecting to Wi-Fi");
  uint8_t attempts = 0;
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
    if (++attempts > 60) {
      Serial.println();
      Serial.println("Wi-Fi failed. Check SSID/password and that the network is 2.4 GHz.");
      ESP.restart();
    }
  }
  Serial.println();
  Serial.print("Ready at http://");
  Serial.print(WiFi.localIP());
  Serial.print(":");
  Serial.println(HTTP_PORT);

  if (MDNS.begin(MDNS_HOSTNAME)) {
    MDNS.addService("http", "tcp", HTTP_PORT);
    Serial.println("mDNS: http://powerremote.local:8080");
  }

  server.on("/ir/status", HTTP_GET, handleStatus);
  server.on("/ir/transmit", HTTP_POST, handleTransmit);
  server.on("/ir/learn", HTTP_GET, handleLearn);
  server.onNotFound(handleNotFound);
  server.begin();
}

void loop() {
  server.handleClient();
  delay(2);
}
