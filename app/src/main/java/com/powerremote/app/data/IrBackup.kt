package com.powerremote.app.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A portable backup of the saved IR remotes (including learned buttons). */
data class IrBackup(
    val exportedAt: Long,
    val appVersion: String,
    val remotes: List<IrRemote>,
)

data class IrImportMerge(
    val remotes: List<IrRemote>,
    val added: Int,
    val updated: Int,
)

/**
 * Import adds remotes whose IDs are new and replaces saved remotes whose IDs
 * already exist. Remotes that are not in the file are kept.
 */
fun mergeIrRemotes(existing: List<IrRemote>, imported: List<IrRemote>): IrImportMerge {
    val importedById = imported.associateBy { it.id }
    val existingIds = existing.mapTo(HashSet()) { it.id }
    var updated = 0
    val kept = existing.map { current ->
        val replacement = importedById[current.id]
        if (replacement != null) {
            updated += 1
            replacement
        } else {
            current
        }
    }
    val added = imported.filter { it.id !in existingIds }
    return IrImportMerge(remotes = kept + added, added = added.size, updated = updated)
}

object IrBackupCodec {
    const val KIND = "powerremote-ir-backup"
    const val VERSION = 1
    const val MAX_FILE_BYTES = 4 * 1024 * 1024
    const val MAX_REMOTES = 500
    const val MAX_BUTTONS_PER_REMOTE = 500
    const val MAX_PATTERN_TIMINGS = 4_096
    private const val MAX_ID_LENGTH = 200
    private const val MAX_TEXT_LENGTH = 500
    private const val NOT_BACKUP = "This file is not a PowerRemote IR backup."

    fun encode(
        remotes: List<IrRemote>,
        appVersion: String,
        exportedAt: Long,
    ): String {
        require(remotes.isNotEmpty()) { "There are no IR remotes to export." }
        require(remotes.size <= MAX_REMOTES) { "Too many IR remotes to export." }
        val root = JSONObject()
        root.put("kind", KIND)
        root.put("version", VERSION)
        root.put("appVersion", appVersion)
        root.put("exportedAt", exportedAt)
        root.put(
            "remotes",
            JSONArray().apply {
                remotes.forEach { put(AppStateCodec.encodeRemote(it)) }
            },
        )
        val json = root.toString()
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_FILE_BYTES) {
            "The IR remotes are too large to fit in a backup file."
        }
        return json
    }

    /** Reads a backup from a stream without loading more than [MAX_FILE_BYTES]. */
    fun decode(input: InputStream): IrBackup {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_FILE_BYTES) {
                throw IllegalArgumentException("The IR backup file is too large (limit 4 MB).")
            }
            output.write(buffer, 0, read)
        }
        return decode(output.toByteArray().toString(Charsets.UTF_8))
    }

    fun decode(raw: String): IrBackup {
        val root = try {
            JSONObject(raw)
        } catch (_: JSONException) {
            throw IllegalArgumentException(NOT_BACKUP)
        }
        if (root.optString("kind") != KIND) throw IllegalArgumentException(NOT_BACKUP)
        if (root.optInt("version", -1) != VERSION) {
            throw IllegalArgumentException("This IR backup version is not supported by this app.")
        }
        val remoteArray = root.optJSONArray("remotes")
            ?: throw IllegalArgumentException("The IR backup contains no remotes.")
        if (remoteArray.length() == 0) {
            throw IllegalArgumentException("The IR backup contains no remotes.")
        }
        if (remoteArray.length() > MAX_REMOTES) {
            throw IllegalArgumentException("The IR backup contains too many remotes.")
        }
        val remotes = ArrayList<IrRemote>(remoteArray.length())
        val seenIds = HashSet<String>()
        for (index in 0 until remoteArray.length()) {
            val remoteJson = remoteArray.optJSONObject(index)
                ?: throw IllegalArgumentException("Remote ${index + 1} is invalid.")
            val remote = decodeValidatedRemote(remoteJson, index + 1)
            if (!seenIds.add(remote.id)) {
                throw IllegalArgumentException("The IR backup contains duplicate remote IDs.")
            }
            remotes.add(remote)
        }
        return IrBackup(
            exportedAt = root.optLong("exportedAt", 0L),
            appVersion = root.optString("appVersion"),
            remotes = remotes,
        )
    }

    private fun decodeValidatedRemote(json: JSONObject, number: Int): IrRemote {
        val id = json.optString("id")
        if (id.isBlank() || id.length > MAX_ID_LENGTH) {
            throw IllegalArgumentException("Remote $number has an invalid ID.")
        }
        if (json.optString("name").length > MAX_TEXT_LENGTH ||
            json.optString("brand").length > MAX_TEXT_LENGTH
        ) {
            throw IllegalArgumentException("Remote $number has a name that is too long.")
        }
        val buttons = json.optJSONArray("buttons")
            ?: throw IllegalArgumentException("Remote $number has no buttons.")
        if (buttons.length() == 0) {
            throw IllegalArgumentException("Remote $number has no buttons.")
        }
        if (buttons.length() > MAX_BUTTONS_PER_REMOTE) {
            throw IllegalArgumentException("Remote $number has too many buttons.")
        }
        for (buttonIndex in 0 until buttons.length()) {
            validateButton(buttons.optJSONObject(buttonIndex), number, buttonIndex + 1)
        }
        val remote = AppStateCodec.decodeRemote(json)
            ?: throw IllegalArgumentException("Remote $number is invalid.")
        if (remote.buttons.size != buttons.length()) {
            throw IllegalArgumentException("Remote $number has an invalid button.")
        }
        return remote
    }

    private fun validateButton(json: JSONObject?, remoteNumber: Int, buttonNumber: Int) {
        val context = "Remote $remoteNumber button $buttonNumber"
        val button = json ?: throw IllegalArgumentException("$context is invalid.")
        if (button.optString("id").isBlank() ||
            button.optString("id").length > MAX_ID_LENGTH ||
            button.optString("label").length > MAX_TEXT_LENGTH
        ) {
            throw IllegalArgumentException("$context is invalid.")
        }
        val signal = button.optJSONObject("signal")
            ?: throw IllegalArgumentException("$context has no signal.")
        val carrier = (signal.opt("carrierHz") as? Number)?.toInt()
            ?: throw IllegalArgumentException("$context has an invalid carrier frequency.")
        if (carrier !in 15_000..60_000) {
            throw IllegalArgumentException("$context has an invalid carrier frequency.")
        }
        val pattern = signal.optJSONArray("pattern")
            ?: throw IllegalArgumentException("$context has no timings.")
        if (pattern.length() < 2 || pattern.length() > MAX_PATTERN_TIMINGS) {
            throw IllegalArgumentException("$context has an invalid number of timings.")
        }
        for (index in 0 until pattern.length()) {
            val value = (pattern.opt(index) as? Number)?.toInt()
                ?: throw IllegalArgumentException("$context has an invalid timing value.")
            if (value !in 1..1_000_000) {
                throw IllegalArgumentException("$context has an invalid timing value.")
            }
        }
    }
}
