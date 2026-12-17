package com.powerremote.app.bt

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lifecycle owner for the Bluetooth HID remote. The phone registers itself as a
 * Bluetooth HID device (keyboard, consumer control and relative mouse) and
 * sends standard HID reports to whichever TV, console or computer pairs with it.
 *
 * The HID profile is only available on Android 9 (API 28) and newer; older
 * devices still get Wi-Fi Android TV and IR control.
 */
class BluetoothHidRemote(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(BluetoothRemoteState())
    val state: StateFlow<BluetoothRemoteState> = _state

    private var platform: BluetoothHidPlatform? = null
    private var registered = false
    private var hostName = ""
    private var hostAddress = ""
    private var preferredLocalName = ""
    private var startTimeoutJob: Job? = null
    private var closing = false
    private val reportMutex = Mutex()

    private val listener = object : BluetoothHidPlatform.Listener {
        override fun onRegistered() {
            if (closing) return
            startTimeoutJob?.cancel()
            registered = true
            hostName = ""
            hostAddress = ""
            _state.value = BluetoothRemoteState(
                stage = BluetoothRemoteStage.WAITING_FOR_HOST,
                localName = _state.value.localName.ifBlank { currentLocalName() },
            )
        }

        override fun onUnregistered() {
            if (closing) return
            registered = false
            hostName = ""
            hostAddress = ""
            _state.update {
                it.copy(
                    stage = BluetoothRemoteStage.IDLE,
                    hostName = "",
                    hostAddress = "",
                    message = "",
                )
            }
        }

        override fun onConnected(name: String, address: String) {
            if (closing) return
            startTimeoutJob?.cancel()
            registered = true
            hostName = name
            hostAddress = address
            _state.value = BluetoothRemoteState(
                stage = BluetoothRemoteStage.CONNECTED,
                localName = _state.value.localName.ifBlank { currentLocalName() },
                hostName = name,
                hostAddress = address,
            )
        }

        override fun onDisconnected() {
            if (closing) return
            hostName = ""
            hostAddress = ""
            _state.update {
                it.copy(
                    stage = if (registered) BluetoothRemoteStage.WAITING_FOR_HOST else BluetoothRemoteStage.IDLE,
                    hostName = "",
                    hostAddress = "",
                    message = "",
                )
            }
        }

        override fun onFailure(message: String) {
            fail(message)
        }
    }

    init {
        refresh()
    }

    /** Re-evaluates permissions and Bluetooth state. Safe to call from onResume. */
    fun refresh() {
        if (closing) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            setUnsupported("Bluetooth remote needs Android 9 (API 28) or newer.")
            return
        }
        if (!BluetoothAccess.hasBluetoothFeature(appContext)) {
            setUnsupported("This device doesn't have Bluetooth.")
            return
        }
        if (!BluetoothAccess.hasRuntimePermissions(appContext)) {
            dropPlatform()
            _state.update {
                it.copy(
                    stage = BluetoothRemoteStage.PERMISSION_REQUIRED,
                    hostName = "",
                    hostAddress = "",
                    message = "",
                )
            }
            return
        }
        val adapter = BluetoothAccess.adapter(appContext)
        if (adapter == null) {
            setUnsupported("Bluetooth isn't available on this device.")
            return
        }
        val localName = BluetoothAccess.localName(adapter)
        val enabled = runCatching { adapter.isEnabled }.getOrDefault(false)
        if (!enabled) {
            dropPlatform()
            _state.value = BluetoothRemoteState(
                stage = BluetoothRemoteStage.BLUETOOTH_OFF,
                localName = localName,
            )
            return
        }
        if (_state.value.stage == BluetoothRemoteStage.STARTING) {
            _state.update { it.copy(localName = localName) }
            return
        }
        if (registered && platform != null) {
            _state.value = BluetoothRemoteState(
                stage = if (hostAddress.isNotBlank()) {
                    BluetoothRemoteStage.CONNECTED
                } else {
                    BluetoothRemoteStage.WAITING_FOR_HOST
                },
                localName = localName,
                hostName = hostName,
                hostAddress = hostAddress,
            )
            return
        }
        val keepError = _state.value.stage == BluetoothRemoteStage.ERROR
        _state.value = BluetoothRemoteState(
            stage = if (keepError) BluetoothRemoteStage.ERROR else BluetoothRemoteStage.IDLE,
            localName = localName,
            message = if (keepError) _state.value.message else "",
        )
    }

    /** Registers this phone as a HID device. Host pairing is done from the TV / PC. */
    @SuppressLint("NewApi")
    fun start() {
        if (closing) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            setUnsupported("Bluetooth remote needs Android 9 (API 28) or newer.")
            return
        }
        if (!BluetoothAccess.hasBluetoothFeature(appContext)) {
            setUnsupported("This device doesn't have Bluetooth.")
            return
        }
        if (!BluetoothAccess.hasRuntimePermissions(appContext)) {
            refresh()
            return
        }
        val adapter = BluetoothAccess.adapter(appContext)
        if (adapter == null) {
            setUnsupported("Bluetooth isn't available on this device.")
            return
        }
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) {
            refresh()
            return
        }
        if (_state.value.stage == BluetoothRemoteStage.STARTING) return
        if (registered && platform != null) {
            refresh()
            return
        }

        dropPlatform()
        val localName = preferredLocalName.ifBlank { BluetoothAccess.localName(adapter) }
        preferredLocalName = ""
        _state.value = BluetoothRemoteState(
            stage = BluetoothRemoteStage.STARTING,
            localName = localName,
        )
        startTimeoutJob?.cancel()
        startTimeoutJob = scope.launch {
            delay(START_TIMEOUT_MS)
            if (!closing && _state.value.stage == BluetoothRemoteStage.STARTING) {
                fail("Bluetooth HID didn't start. This phone may not support the Bluetooth HID Device profile.")
            }
        }
        val newPlatform = BluetoothHidPlatform(appContext, localName, listener)
        platform = newPlatform
        if (!newPlatform.start()) {
            fail("Couldn't open the Bluetooth HID profile. Make sure Bluetooth is on and try again.")
        }
    }

    fun stop() {
        if (closing) return
        dropPlatform()
        _state.update {
            it.copy(
                stage = BluetoothRemoteStage.IDLE,
                hostName = "",
                hostAddress = "",
                message = "",
            )
        }
        refresh()
    }

    /**
     * Sends one press/release pair. Returns false when no host is connected.
     * Reports are serialized so rapid taps don't interleave press and release.
     */
    fun tap(key: BluetoothRemoteKey): Boolean {
        if (closing || _state.value.stage != BluetoothRemoteStage.CONNECTED) return false
        val currentPlatform = platform ?: return false
        scope.launch {
            reportMutex.withLock {
                if (!currentPlatform.send(key, down = true)) return@withLock
                delay(TAP_RELEASE_DELAY_MS)
                currentPlatform.send(key, down = false)
            }
        }
        return true
    }

    /**
     * Sends relative pointer movement. Positive X moves right, positive Y moves
     * down; wheel ticks follow the HID convention (positive scrolls up).
     */
    fun moveMouse(dx: Int, dy: Int, wheel: Int = 0): Boolean {
        if (closing || _state.value.stage != BluetoothRemoteStage.CONNECTED) return false
        val currentPlatform = platform ?: return false
        scope.launch {
            reportMutex.withLock {
                currentPlatform.sendMouseMove(dx, dy, wheel)
            }
        }
        return true
    }

    /** Sends a mouse button click (press, short delay, release). */
    fun clickMouse(button: BluetoothMouseButton): Boolean {
        if (closing || _state.value.stage != BluetoothRemoteStage.CONNECTED) return false
        val currentPlatform = platform ?: return false
        scope.launch {
            reportMutex.withLock {
                if (!currentPlatform.sendMouseButton(button, down = true)) return@withLock
                delay(TAP_RELEASE_DELAY_MS)
                currentPlatform.sendMouseButton(button, down = false)
            }
        }
        return true
    }

    fun scrollMouse(wheel: Int): Boolean = moveMouse(0, 0, wheel)

    /**
     * Renames the Bluetooth adapter, which is the name a TV/PC shows while
     * pairing. The new name is used for the HID SDP record the next time the
     * remote is started.
     */
    fun renameLocalDevice(rawName: String): Boolean {
        if (closing) return false
        val name = rawName.trim()
        if (name.isEmpty() || name.length > BluetoothAccess.MAX_DEVICE_NAME_LENGTH) return false
        if (!BluetoothAccess.hasBluetoothFeature(appContext)) return false
        if (!BluetoothAccess.hasRuntimePermissions(appContext)) {
            refresh()
            return false
        }
        val adapter = BluetoothAccess.adapter(appContext) ?: return false
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) {
            refresh()
            return false
        }
        if (!BluetoothAccess.setLocalName(adapter, name)) return false

        preferredLocalName = name
        _state.update { it.copy(localName = name) }
        val active = _state.value.stage == BluetoothRemoteStage.STARTING ||
            _state.value.stage == BluetoothRemoteStage.WAITING_FOR_HOST ||
            _state.value.stage == BluetoothRemoteStage.CONNECTED
        if (!active) {
            refresh()
            _state.update { it.copy(localName = name) }
        }
        return true
    }

    fun close() {
        if (closing) return
        closing = true
        startTimeoutJob?.cancel()
        startTimeoutJob = null
        platform?.close()
        platform = null
        registered = false
        scope.cancel()
    }

    private fun fail(message: String) {
        if (closing) return
        val localName = _state.value.localName
        dropPlatform()
        _state.value = BluetoothRemoteState(
            stage = BluetoothRemoteStage.ERROR,
            localName = localName,
            message = message,
        )
    }

    private fun dropPlatform() {
        startTimeoutJob?.cancel()
        startTimeoutJob = null
        platform?.close()
        platform = null
        registered = false
        hostName = ""
        hostAddress = ""
    }

    private fun setUnsupported(message: String) {
        dropPlatform()
        _state.update {
            it.copy(
                stage = BluetoothRemoteStage.UNSUPPORTED,
                hostName = "",
                hostAddress = "",
                message = message,
            )
        }
    }

    private fun currentLocalName(): String = try {
        BluetoothAccess.adapter(appContext)?.let(BluetoothAccess::localName).orEmpty()
    } catch (error: SecurityException) {
        ""
    }

    private companion object {
        const val START_TIMEOUT_MS = 7_000L
        const val TAP_RELEASE_DELAY_MS = 45L
    }
}
