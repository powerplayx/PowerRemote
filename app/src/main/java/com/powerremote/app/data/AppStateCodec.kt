package com.powerremote.app.data

import org.json.JSONArray
import org.json.JSONObject

object AppStateCodec {
    private const val VERSION = 1

    fun encode(state: AppState): String {
        val root = JSONObject()
        root.put("version", VERSION)
        state.identity?.let { identity ->
            root.put(
                "identity",
                JSONObject()
                    .put("cert", identity.certPem)
                    .put("key", identity.keyPem),
            )
        }
        root.put("bridgeUrl", state.bridgeUrl)
        root.put("preferBridge", state.preferBridge)
        root.put("theme", state.theme.name)
        root.put("tvs", JSONArray().apply { state.tvs.forEach { put(encodeTv(it)) } })
        root.put("remotes", JSONArray().apply { state.remotes.forEach { put(encodeRemote(it)) } })
        return root.toString()
    }

    fun decode(raw: String?): AppState {
        if (raw.isNullOrBlank()) return AppState()
        return runCatching {
            val root = JSONObject(raw)
            val identity = root.optJSONObject("identity")?.let {
                ClientIdentity(
                    certPem = it.optString("cert"),
                    keyPem = it.optString("key"),
                )
            }?.takeIf { it.certPem.isNotBlank() && it.keyPem.isNotBlank() }
            val tvs = root.optJSONArray("tvs").objects().mapNotNull(::decodeTv)
            val remotes = root.optJSONArray("remotes").objects().mapNotNull(::decodeRemote)
            AppState(
                tvs = tvs,
                remotes = remotes,
                identity = identity,
                bridgeUrl = root.optString("bridgeUrl").trim(),
                preferBridge = root.optBoolean("preferBridge", false),
                theme = AppTheme.entries.firstOrNull { it.name == root.optString("theme") }
                    ?: AppTheme.BLUE,
            )
        }.getOrElse { AppState() }
    }

    private fun encodeTv(tv: TvDevice): JSONObject = JSONObject()
        .put("id", tv.id)
        .put("name", tv.name)
        .put("host", tv.host)
        .put("vendor", tv.vendor)
        .put("model", tv.model)
        .put("btId", tv.btId)
        .put("createdAt", tv.createdAt)

    private fun decodeTv(json: JSONObject): TvDevice? {
        val id = json.optString("id")
        val host = json.optString("host")
        if (id.isBlank() || host.isBlank()) return null
        return TvDevice(
            id = id,
            name = json.optString("name").ifBlank { "Android TV" },
            host = host,
            vendor = json.optString("vendor"),
            model = json.optString("model"),
            btId = json.optString("btId"),
            createdAt = json.optLong("createdAt"),
        )
    }

    internal fun encodeRemote(remote: IrRemote): JSONObject = JSONObject()
        .put("id", remote.id)
        .put("name", remote.name)
        .put("brand", remote.brand)
        .put("category", remote.category.name)
        .put("custom", remote.custom)
        .put("createdAt", remote.createdAt)
        .put("buttons", JSONArray().apply { remote.buttons.forEach { put(encodeButton(it)) } })

    internal fun decodeRemote(json: JSONObject): IrRemote? {
        val id = json.optString("id")
        if (id.isBlank()) return null
        val buttons = json.optJSONArray("buttons").objects().mapNotNull(::decodeButton)
        if (buttons.isEmpty()) return null
        return IrRemote(
            id = id,
            name = json.optString("name").ifBlank { "IR remote" },
            brand = json.optString("brand"),
            category = runCatching { DeviceCategory.valueOf(json.optString("category")) }
                .getOrDefault(DeviceCategory.CUSTOM),
            buttons = buttons,
            custom = json.optBoolean("custom", true),
            createdAt = json.optLong("createdAt"),
        )
    }

    fun encodeSignal(signal: IrSignal): JSONObject = JSONObject()
        .put("carrierHz", signal.carrierHz)
        .put("protocol", signal.protocol)
        .put("pattern", JSONArray().apply { signal.pattern.forEach { put(it) } })

    fun decodeSignal(json: JSONObject): IrSignal? {
        val patternJson = json.optJSONArray("pattern") ?: return null
        val pattern = ArrayList<Int>(patternJson.length())
        for (index in 0 until patternJson.length()) {
            val value = patternJson.opt(index) as? Number ?: continue
            pattern.add(value.toInt())
        }
        if (pattern.size < 2) return null
        return IrSignal(
            carrierHz = json.optInt("carrierHz", 38_000),
            pattern = pattern,
            protocol = json.optString("protocol", "RAW"),
        ).normalized()
    }

    private fun encodeButton(button: IrButton): JSONObject = JSONObject()
        .put("id", button.id)
        .put("label", button.label)
        .put("kind", button.kind.name)
        .put("signal", encodeSignal(button.signal))

    private fun decodeButton(json: JSONObject): IrButton? {
        val id = json.optString("id")
        val signalJson = json.optJSONObject("signal") ?: return null
        val signal = decodeSignal(signalJson) ?: return null
        if (id.isBlank()) return null
        return IrButton(
            id = id,
            label = json.optString("label").ifBlank { "Button" },
            kind = ButtonKind.fromName(json.optString("kind")),
            signal = signal,
        )
    }
}

private fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    val result = ArrayList<JSONObject>(length())
    for (index in 0 until length()) {
        optJSONObject(index)?.let { result.add(it) }
    }
    return result
}
