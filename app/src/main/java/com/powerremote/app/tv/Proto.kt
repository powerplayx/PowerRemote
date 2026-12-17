package com.powerremote.app.tv

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Minimal protobuf wire-format support for the Android TV Remote protocol.
 * The messages are tiny and schema-stable; a hand-written codec keeps the app
 * free of a protobuf runtime and makes the field numbers explicit.
 */
sealed interface ProtoValue {
    data class Varint(val value: Long) : ProtoValue
    data class Bytes(val data: ByteArray) : ProtoValue {
        override fun equals(other: Any?): Boolean = other is Bytes && data.contentEquals(other.data)
        override fun hashCode(): Int = data.contentHashCode()
    }
}

class ProtoDecodeException(message: String) : IOException(message)

object Proto {
    fun parse(data: ByteArray): Map<Int, List<ProtoValue>> {
        val result = LinkedHashMap<Int, MutableList<ProtoValue>>()
        var index = 0
        while (index < data.size) {
            val keyResult = readVarint(data, index, data.size)
                ?: throw ProtoDecodeException("Truncated protobuf key")
            val key = keyResult.first
            index = keyResult.second
            val field = (key ushr 3).toInt()
            val wireType = (key and 7L).toInt()
            if (field <= 0) throw ProtoDecodeException("Invalid protobuf field $field")
            val value: ProtoValue = when (wireType) {
                0 -> {
                    val valueResult = readVarint(data, index, data.size)
                        ?: throw ProtoDecodeException("Truncated varint")
                    index = valueResult.second
                    ProtoValue.Varint(valueResult.first)
                }
                1 -> {
                    if (index + 8 > data.size) throw ProtoDecodeException("Truncated fixed64")
                    val slice = data.copyOfRange(index, index + 8)
                    index += 8
                    ProtoValue.Bytes(slice)
                }
                2 -> {
                    val lengthResult = readVarint(data, index, data.size)
                        ?: throw ProtoDecodeException("Truncated length")
                    index = lengthResult.second
                    val length = lengthResult.first
                    if (length < 0 || length > data.size - index) {
                        throw ProtoDecodeException("Length-delimited field overruns buffer")
                    }
                    val slice = data.copyOfRange(index, index + length.toInt())
                    index += length.toInt()
                    ProtoValue.Bytes(slice)
                }
                5 -> {
                    if (index + 4 > data.size) throw ProtoDecodeException("Truncated fixed32")
                    val slice = data.copyOfRange(index, index + 4)
                    index += 4
                    ProtoValue.Bytes(slice)
                }
                else -> throw ProtoDecodeException("Unsupported wire type $wireType")
            }
            result.getOrPut(field) { ArrayList() }.add(value)
        }
        return result
    }

    /** Returns (value, nextIndex) or null when the buffer ends inside the varint. */
    fun readVarint(data: ByteArray, start: Int, end: Int = data.size): Pair<Long, Int>? {
        var result = 0L
        var shift = 0
        var index = start
        while (index < end) {
            if (shift > 63) throw ProtoDecodeException("Varint is too long")
            val byte = data[index++].toInt() and 0xFF
            result = result or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) return result to index
            shift += 7
        }
        return null
    }

    fun encodeVarint(value: Long): ByteArray {
        val out = ByteArrayOutputStream(10)
        var remaining = value
        while (remaining and 0x7FL.inv() != 0L) {
            out.write(((remaining and 0x7F) or 0x80).toInt())
            remaining = remaining ushr 7
        }
        out.write(remaining.toInt())
        return out.toByteArray()
    }

    /**
     * Android TV Remote frames each protobuf message with an unsigned varint
     * length. Returns null on a clean EOF before the first length byte.
     */
    fun readFrame(input: InputStream, maxBytes: Int = 4 * 1024 * 1024): ByteArray? {
        var length = 0L
        var shift = 0
        var index = 0
        while (true) {
            val byte = input.read()
            if (byte == -1) {
                if (index == 0) return null
                throw IOException("Connection closed inside a frame header")
            }
            index++
            length = length or ((byte and 0x7F).toLong() shl shift)
            if (byte and 0x80 == 0) break
            shift += 7
            if (shift > 35) throw IOException("Frame length varint is too long")
        }
        if (length < 0 || length > maxBytes) throw IOException("Frame is too large ($length bytes)")
        val payload = ByteArray(length.toInt())
        var offset = 0
        while (offset < payload.size) {
            val read = input.read(payload, offset, payload.size - offset)
            if (read == -1) throw IOException("Connection closed inside a frame")
            offset += read
        }
        return payload
    }
}

class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun varint(field: Int, value: Long): ProtoWriter = apply {
        key(field, 0)
        out.write(Proto.encodeVarint(value))
    }

    fun varint(field: Int, value: Int): ProtoWriter = varint(field, value.toLong())

    fun bool(field: Int, value: Boolean): ProtoWriter = varint(field, if (value) 1L else 0L)

    fun bytes(field: Int, value: ByteArray): ProtoWriter = apply {
        key(field, 2)
        out.write(Proto.encodeVarint(value.size.toLong()))
        out.write(value)
    }

    fun string(field: Int, value: String): ProtoWriter = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun message(field: Int, body: ProtoWriter): ProtoWriter = bytes(field, body.toByteArray())

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun key(field: Int, wireType: Int) {
        require(field > 0) { "field must be positive" }
        out.write(Proto.encodeVarint(((field shl 3) or wireType).toLong()))
    }
}

fun frameProto(message: ByteArray): ByteArray =
    Proto.encodeVarint(message.size.toLong()) + message

fun Map<Int, List<ProtoValue>>.hasField(field: Int): Boolean = containsKey(field)

fun Map<Int, List<ProtoValue>>.longValue(field: Int): Long? =
    (this[field]?.firstOrNull() as? ProtoValue.Varint)?.value

fun Map<Int, List<ProtoValue>>.bytesValue(field: Int): ByteArray? =
    (this[field]?.firstOrNull() as? ProtoValue.Bytes)?.data

fun Map<Int, List<ProtoValue>>.stringValue(field: Int): String? =
    bytesValue(field)?.toString(Charsets.UTF_8)

fun Map<Int, List<ProtoValue>>.messageValue(field: Int): Map<Int, List<ProtoValue>>? =
    bytesValue(field)?.let { runCatching { Proto.parse(it) }.getOrNull() }

fun Map<Int, List<ProtoValue>>.messageValues(field: Int): List<Map<Int, List<ProtoValue>>> =
    this[field].orEmpty().mapNotNull { value ->
        (value as? ProtoValue.Bytes)?.data?.let { runCatching { Proto.parse(it) }.getOrNull() }
    }
