package com.powerremote.app.tv

import android.util.Log
import com.powerremote.app.data.ClientIdentity
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException
import javax.net.ssl.SSLSocket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TvConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED, ERROR }

data class TvClientSnapshot(
    val status: TvConnectionStatus = TvConnectionStatus.DISCONNECTED,
    val vendor: String = "",
    val model: String = "",
    val isOn: Boolean? = null,
    val volumeLevel: Int? = null,
    val volumeMax: Int? = null,
    val muted: Boolean? = null,
    val currentApp: String? = null,
    val error: String? = null,
)

/**
 * A live remote session with one Android TV / Google TV (port 6466).
 *
 * The TV drives the conversation: remote_configure, remote_set_active, pings
 * and remote_start arrive first; key presses are queued until the session is
 * ready and are then written as framed RemoteMessage protobufs.
 */
class AndroidTvClient(
    val host: String,
    private val identity: ClientIdentity,
    private val scope: CoroutineScope,
) : Closeable {
    private val _snapshot = MutableStateFlow(TvClientSnapshot())
    val snapshot: StateFlow<TvClientSnapshot> = _snapshot.asStateFlow()

    private val lock = Any()
    private var socket: SSLSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private var readerJob: Job? = null
    private var outboundJob: Job? = null
    private var outbound: Channel<ByteArray>? = null
    private var pending = ArrayDeque<ByteArray>()
    private var ready = false
    @Volatile
    private var closedByUser = false
    @Volatile
    private var failed = false
    private var activeFeatures = ACTIVE_FEATURES
    private var vendor = ""
    private var model = ""
    private var imeCounter = 0L
    private var fieldCounter = 0L

    fun connect() {
        synchronized(lock) {
            val status = _snapshot.value.status
            if (status == TvConnectionStatus.CONNECTING || status == TvConnectionStatus.CONNECTED) return
            closedByUser = false
            failed = false
            ready = false
            pending = ArrayDeque()
            stopOutboundLocked()
            _snapshot.value = TvClientSnapshot(status = TvConnectionStatus.CONNECTING)
            // Socket writes must never run on the main thread. The channel
            // preserves tap order and keeps all network I/O on Dispatchers.IO.
            val channel = Channel<ByteArray>(Channel.UNLIMITED)
            outbound = channel
            outboundJob = scope.launch(Dispatchers.IO) {
                for (message in channel) {
                    sendOrQueueInternal(message)
                }
            }
            readerJob = scope.launch(Dispatchers.IO) { runSession() }
        }
    }

    fun disconnect() {
        val socketToClose: SSLSocket?
        synchronized(lock) {
            closedByUser = true
            stopOutboundLocked()
            socketToClose = socket
            socket = null
            input = null
            output = null
            pending = ArrayDeque()
            ready = false
        }
        // Closing an SSL socket can emit a close_notify alert, so keep it off
        // the main thread; the reader sees closedByUser and exits quietly.
        if (socketToClose != null) {
            scope.launch(Dispatchers.IO) { runCatching { socketToClose.close() } }
        }
        _snapshot.value = TvClientSnapshot(status = TvConnectionStatus.DISCONNECTED)
    }

    override fun close() = disconnect()

    fun sendKey(keyCode: Int) {
        val message = ProtoWriter()
            .message(
                10,
                ProtoWriter()
                    .varint(1, keyCode)
                    .varint(2, TvKeys.DIRECTION_SHORT),
            )
        submitOutbound(message.toByteArray())
    }

    fun sendText(text: String) {
        if (text.isEmpty()) return
        val (ime, field) = synchronized(lock) { imeCounter to fieldCounter }
        val end = text.length.toLong()
        val textField = ProtoWriter()
            .varint(1, end)
            .varint(2, end)
            .string(3, text)
        val editInfo = ProtoWriter()
            .varint(1, 1)
            .message(2, textField)
        val batchEdit = ProtoWriter()
            .varint(1, ime)
            .varint(2, field)
            .message(3, editInfo)
        val message = ProtoWriter().message(21, batchEdit)
        submitOutbound(message.toByteArray())
    }

    fun launchApp(appLink: String) {
        if (appLink.isBlank()) return
        val message = ProtoWriter().message(90, ProtoWriter().string(1, appLink.trim()))
        submitOutbound(message.toByteArray())
    }

    private fun runSession() {
        try {
            val tls = TvTls.connect(
                host,
                TvTls.REMOTE_PORT,
                identity,
                connectTimeoutMs = 7_000,
                readTimeoutMs = 16_000,
            )
            synchronized(lock) {
                if (closedByUser) {
                    runCatching { tls.close() }
                    return
                }
                socket = tls
                input = tls.inputStream
                output = tls.outputStream
            }
            Log.d(TAG, "TLS session connected to $host")
            readLoop(tls)
            if (!closedByUser && !failed) {
                fail("The TV closed the remote connection")
            }
        } catch (error: Exception) {
            if (!closedByUser && !failed) {
                fail(friendlyError(error))
            }
        } finally {
            synchronized(lock) {
                closeSocketLocked()
                stopOutboundLocked()
                ready = false
            }
        }
    }

    private fun readLoop(tls: SSLSocket) {
        val stream = input ?: return
        while (!closedByUser) {
            val frame = try {
                Proto.readFrame(stream)
            } catch (error: SocketTimeoutException) {
                Log.w(TAG, "TV read timed out", error)
                if (!closedByUser) fail("The TV stopped responding")
                return
            } catch (error: IOException) {
                Log.w(TAG, "TV read failed", error)
                if (!closedByUser && !failed) fail("The connection to the TV was lost")
                return
            } ?: run {
                if (!closedByUser && !failed) fail("The TV closed the remote connection")
                return
            }
            val message = try {
                Proto.parse(frame)
            } catch (error: ProtoDecodeException) {
                Log.w(TAG, "Ignoring unreadable TV message", error)
                continue
            }
            handleMessage(message)
            if (failed) return
        }
    }

    private fun handleMessage(message: Map<Int, List<ProtoValue>>) {
        when {
            message.hasField(1) -> handleConfigure(message.messageValue(1))
            message.hasField(2) -> {
                val features = synchronized(lock) { activeFeatures }
                sendNow(ProtoWriter().message(2, ProtoWriter().varint(1, features.toLong())).toByteArray())
            }
            message.hasField(3) -> {
                val error = message.messageValue(3)
                Log.w(TAG, "TV reported remote_error code=${error?.longValue(1)}")
            }
            message.hasField(8) -> {
                val ping = message.messageValue(8)
                val value = ping?.longValue(1) ?: 0L
                sendNow(ProtoWriter().message(9, ProtoWriter().varint(1, value)).toByteArray())
            }
            message.hasField(10) -> {
                // remote_key_inject is sent by us, not by the TV.
            }
            message.hasField(20) -> handleImeKeyInject(message.messageValue(20))
            message.hasField(21) -> {
                val edit = message.messageValue(21) ?: return
                synchronized(lock) {
                    edit.longValue(1)?.let { imeCounter = it }
                    edit.longValue(2)?.let { fieldCounter = it }
                }
            }
            message.hasField(22) -> {
                val status = message.messageValue(22)?.messageValue(2) ?: return
                synchronized(lock) {
                    status.longValue(1)?.let { fieldCounter = it }
                }
            }
            message.hasField(23) -> Unit
            message.hasField(40) -> handleRemoteStart(message.messageValue(40))
            message.hasField(50) -> handleVolume(message.messageValue(50))
            else -> Log.d(TAG, "Unhandled TV message fields ${message.keys}")
        }
    }

    private fun handleConfigure(config: Map<Int, List<ProtoValue>>?) {
        if (config == null) return
        val supported = config.longValue(1)?.toInt() ?: 0
        val info = config.messageValue(2)
        val newVendor = info?.stringValue(2).orEmpty().trim()
        val newModel = info?.stringValue(1).orEmpty().trim()
        synchronized(lock) {
            activeFeatures = ACTIVE_FEATURES and supported
            if (newVendor.isNotBlank()) vendor = newVendor
            if (newModel.isNotBlank()) model = newModel
        }
        _snapshot.update {
            if (newVendor.isBlank() && newModel.isBlank()) {
                it
            } else {
                it.copy(
                    vendor = newVendor.ifBlank { it.vendor },
                    model = newModel.ifBlank { it.model },
                )
            }
        }
        val deviceInfo = ProtoWriter()
            .varint(3, 1)
            .string(4, "1")
            .string(5, "atvremote")
            .string(6, "1.0.0")
        val features = synchronized(lock) { activeFeatures }
        val reply = ProtoWriter().message(
            1,
            ProtoWriter()
                .varint(1, features.toLong())
                .message(2, deviceInfo),
        )
        sendNow(reply.toByteArray())
    }

    private fun handleRemoteStart(start: Map<Int, List<ProtoValue>>?) {
        val on = (start?.longValue(1) ?: 0L) != 0L
        Log.d(TAG, "remote_start isOn=$on")
        val queued: List<ByteArray>
        synchronized(lock) {
            queued = if (!ready) {
                ready = true
                pending.toList().also { pending.clear() }
            } else {
                emptyList()
            }
        }
        _snapshot.update { current ->
            current.copy(
                status = TvConnectionStatus.CONNECTED,
                isOn = on,
                error = null,
            )
        }
        queued.forEach { sendNow(it) }
    }

    private fun handleVolume(volume: Map<Int, List<ProtoValue>>?) {
        if (volume == null) return
        val max = volume.longValue(6)?.toInt() ?: 0
        if (max <= 0) return
        val level = volume.longValue(7)?.toInt() ?: 0
        val muted = (volume.longValue(8) ?: 0L) != 0L
        _snapshot.update {
            it.copy(
                volumeLevel = level.coerceIn(0, max),
                volumeMax = max,
                muted = muted,
            )
        }
    }

    private fun handleImeKeyInject(inject: Map<Int, List<ProtoValue>>?) {
        if (inject == null) return
        val appInfo = inject.messageValue(1)
        val textField = inject.messageValue(2)
        val packageName = appInfo?.stringValue(12)?.takeIf { it.isNotBlank() }
        synchronized(lock) {
            appInfo?.longValue(1)?.let { imeCounter = it }
            textField?.longValue(1)?.let { fieldCounter = it }
        }
        if (packageName != null) {
            _snapshot.update { it.copy(currentApp = packageName) }
        }
    }

    private fun submitOutbound(message: ByteArray) {
        val channel = synchronized(lock) { outbound } ?: return
        channel.trySend(message)
    }

    private fun stopOutboundLocked() {
        outboundJob?.cancel()
        outboundJob = null
        outbound?.close()
        outbound = null
    }

    /** Runs on the single outbound writer coroutine, never on the main thread. */
    private fun sendOrQueueInternal(message: ByteArray) {
        synchronized(lock) {
            if (closedByUser || failed) return
            if (ready && socket != null) {
                writeLocked(message)
                return
            }
            // Hold early key presses while the TLS session is still connecting
            // and during the handshake, then flush them after remote_start.
            val connecting = _snapshot.value.status == TvConnectionStatus.CONNECTING
            if (socket != null || connecting) {
                if (pending.size >= MAX_PENDING) return
                pending.add(message)
            }
        }
    }

    private fun sendNow(message: ByteArray) {
        synchronized(lock) {
            if (closedByUser || socket == null || failed) return
            writeLocked(message)
        }
    }

    private fun writeLocked(message: ByteArray) {
        try {
            val stream = output ?: return
            stream.write(frameProto(message))
            stream.flush()
        } catch (error: IOException) {
            failed = true
            runCatching { socket?.close() }
        }
    }

    private fun fail(message: String) {
        if (failed || closedByUser) return
        failed = true
        Log.w(TAG, "TV session failed: $message")
        _snapshot.update {
            it.copy(
                status = TvConnectionStatus.ERROR,
                error = message,
            )
        }
        synchronized(lock) {
            runCatching { socket?.close() }
        }
    }

    private fun closeSocketLocked() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }

    private fun friendlyError(error: Exception): String = when (error) {
        is SocketTimeoutException -> "The TV didn't respond. Make sure it is on and on the same Wi-Fi."
        else -> error.message?.takeIf { it.isNotBlank() }
            ?: "Couldn't reach the TV. Check that it is on and on the same Wi-Fi."
    }

    companion object {
        private const val TAG = "AndroidTvClient"
        private const val MAX_PENDING = 20

        const val FEATURE_PING = 1
        const val FEATURE_KEY = 2
        const val FEATURE_IME = 4
        const val FEATURE_POWER = 32
        const val FEATURE_VOLUME = 64
        const val FEATURE_APP_LINK = 512
        const val ACTIVE_FEATURES = FEATURE_PING or FEATURE_KEY or FEATURE_IME or
            FEATURE_POWER or FEATURE_VOLUME or FEATURE_APP_LINK
    }
}
