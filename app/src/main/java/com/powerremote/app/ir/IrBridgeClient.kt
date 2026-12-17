package com.powerremote.app.ir

import com.powerremote.app.data.IrSignal
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class BridgeInfo(
    val emitter: Boolean = true,
    val learner: Boolean = true,
)

class IrBridgeException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Client for the tiny companion IR bridge API (see firmware/ir-bridge):
 *   GET  /ir/status
 *   POST /ir/transmit   {"carrierHz":38000,"pattern":[9000,4500,...]}
 *   GET  /ir/learn?timeout=15  -> blocks until a signal arrives or times out
 *
 * The API is intentionally plain HTTP/JSON so an ESP32, ESP8266 or a Linux
 * box with an IR receiver can act as the phone's IR front end.
 */
class IrBridgeClient {
    private fun endpoint(baseUrl: String, path: String): URL {
        val base = normalizeBaseUrl(baseUrl)
        if (base.isBlank()) throw IrBridgeException("Add a bridge address first.")
        return URL(base + path)
    }

    suspend fun status(baseUrl: String): Result<BridgeInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val url = endpoint(baseUrl, "/ir/status")
            val response = request(url, "GET", body = null, readTimeoutMs = 4_000)
            val json = parseJsonObject(response)
            if (!json.optBoolean("ok", true)) {
                throw IrBridgeException(json.optString("error").ifBlank { "The bridge reported an error." })
            }
            BridgeInfo(
                emitter = json.optBoolean("emitter", true),
                learner = json.optBoolean("learner", true),
            )
        }
    }

    suspend fun transmit(baseUrl: String, signal: IrSignal): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val url = endpoint(baseUrl, "/ir/transmit")
            val response = request(
                url = url,
                method = "POST",
                body = encodeTransmitPayload(signal),
                readTimeoutMs = 8_000,
            )
            val json = parseJsonObject(response)
            if (!json.optBoolean("ok", true)) {
                throw IrBridgeException(json.optString("error").ifBlank { "The bridge could not transmit the signal." })
            }
            Unit
        }
    }

    suspend fun learn(baseUrl: String, timeoutSeconds: Int = 15): Result<IrSignal> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeTimeout = timeoutSeconds.coerceIn(3, 30)
                val url = endpoint(baseUrl, "/ir/learn?timeout=$safeTimeout")
                val response = request(
                    url = url,
                    method = "GET",
                    body = null,
                    readTimeoutMs = (safeTimeout + 12) * 1_000,
                )
                val json = parseJsonObject(response)
                if (!json.optBoolean("ok", false)) {
                    val error = json.optString("error").ifBlank { "No signal was captured." }
                    throw IrBridgeException(
                        if (error.contains("timeout", ignoreCase = true) || error.contains("no signal", ignoreCase = true)) {
                            "No signal heard. Point the remote at the bridge receiver and try again."
                        } else {
                            error
                        },
                    )
                }
                parseLearnResponse(json)
            }
        }

    private fun parseLearnResponse(json: JSONObject): IrSignal {
        val patternJson = json.optJSONArray("pattern")
            ?: throw IrBridgeException("The bridge returned a capture without any timings.")
        val pattern = ArrayList<Int>(patternJson.length())
        for (index in 0 until patternJson.length()) {
            val value = patternJson.optInt(index, 0)
            if (value > 0) pattern.add(value)
        }
        if (pattern.size < 2) {
            throw IrBridgeException("The bridge returned an empty capture.")
        }
        val frequency = json.optInt("carrierHz", 38_000)
        return IrSignal(
            carrierHz = frequency,
            pattern = pattern,
            protocol = json.optString("protocol", "RAW").ifBlank { "RAW" },
        ).normalized()
    }

    private fun parseJsonObject(body: String): JSONObject {
        if (body.isBlank()) throw IrBridgeException("The bridge returned an empty response.")
        return try {
            JSONObject(body)
        } catch (error: Exception) {
            throw IrBridgeException("The bridge returned a response PowerRemote couldn't read.", error)
        }
    }

    private fun request(
        url: URL,
        method: String,
        body: String?,
        readTimeoutMs: Int,
    ): String {
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4_000
            readTimeout = readTimeoutMs
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "PowerRemote")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching { JSONObject(text).optString("error") }.getOrNull()
                throw IrBridgeException(
                    message?.takeIf { it.isNotBlank() }
                        ?: "The bridge answered with HTTP $code.",
                )
            }
            return text
        } catch (error: IrBridgeException) {
            throw error
        } catch (error: java.net.SocketTimeoutException) {
            throw IrBridgeException("The bridge timed out. Is it on and reachable?", error)
        } catch (error: IOException) {
            throw IrBridgeException("Couldn't reach the bridge. Check its URL and Wi-Fi connection.", error)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        /**
         * Accepts `192.168.1.50`, `192.168.1.50:8080` or a full URL and returns a
         * base URL without a trailing slash. Throws [IrBridgeException] for
         * anything that isn't a usable HTTP(S) address.
         */
        fun normalizeBaseUrl(input: String): String {
            var value = input.trim()
            if (value.isEmpty()) return ""
            if (!value.contains("://")) value = "http://$value"
            val parsed = try {
                URL(value)
            } catch (error: Exception) {
                throw IrBridgeException("Enter a bridge address like 192.168.1.50:8080", error)
            }
            if (parsed.protocol != "http" && parsed.protocol != "https") {
                throw IrBridgeException("The bridge address must start with http:// or https://")
            }
            if (parsed.host.isNullOrBlank()) {
                throw IrBridgeException("Enter a bridge address like 192.168.1.50:8080")
            }
            val port = if (parsed.port > 0) ":${parsed.port}" else ""
            val path = parsed.path.orEmpty().trimEnd('/')
            return "${parsed.protocol}://${parsed.host}$port$path"
        }

        fun encodeTransmitPayload(signal: IrSignal): String {
            val json = JSONObject()
            json.put("carrierHz", signal.carrierHz)
            json.put("pattern", org.json.JSONArray().apply { signal.pattern.forEach { put(it) } })
            json.put("protocol", signal.protocol)
            return json.toString()
        }
    }
}
