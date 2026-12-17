package com.powerremote.app.bt

import android.annotation.SuppressLint
import android.annotation.TargetApi
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import androidx.core.content.ContextCompat

/**
 * Thin wrapper around the API 28+ [BluetoothHidDevice] profile. All calls into
 * the HID device profile live in this class so it is only loaded on Android 9+
 * (the app still supports Android 8.0/8.1 for Wi-Fi TV and IR control).
 */
@TargetApi(Build.VERSION_CODES.P)
internal class BluetoothHidPlatform(
    context: Context,
    deviceName: String,
    private val listener: Listener,
) {
    interface Listener {
        fun onRegistered()
        fun onUnregistered()
        fun onConnected(name: String, address: String)
        fun onDisconnected()
        fun onFailure(message: String)
    }

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)
    private val sdpSettings = BluetoothHidDeviceAppSdpSettings(
        deviceName.ifBlank { "PowerRemote Remote" },
        "Bluetooth keyboard, media remote and touchpad",
        "PowerRemote",
        BluetoothHidDevice.SUBCLASS1_COMBO,
        BluetoothHidReports.descriptor,
    )

    private var adapter: BluetoothAdapter? = null
    private var hidDevice: BluetoothHidDevice? = null
    private var connectedDevice: BluetoothDevice? = null
    private var registered = false
    private var closing = false

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            if (closing) return
            this@BluetoothHidPlatform.registered = registered
            if (registered) {
                listener.onRegistered()
                announceExistingConnection()
            } else {
                connectedDevice = null
                listener.onUnregistered()
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            if (closing) return
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectedDevice = device
                    val (name, address) = describe(device)
                    listener.onConnected(name, address)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (connectedDevice == null || connectedDevice == device) {
                        connectedDevice = null
                        listener.onDisconnected()
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
            if (closing) return
            val payload = when (id.toInt() and 0xFF) {
                BluetoothHidReports.REPORT_ID_KEYBOARD -> ByteArray(BluetoothHidReports.KEYBOARD_REPORT_SIZE)
                BluetoothHidReports.REPORT_ID_CONSUMER -> ByteArray(BluetoothHidReports.CONSUMER_REPORT_SIZE)
                BluetoothHidReports.REPORT_ID_MOUSE -> ByteArray(BluetoothHidReports.MOUSE_REPORT_SIZE)
                else -> null
            }
            if (payload != null && type == BluetoothHidDevice.REPORT_TYPE_INPUT) {
                hidDevice?.replyReport(device, type, id, payload)
            } else {
                hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
            }
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice) {
            if (closing) return
            if (connectedDevice == null || connectedDevice == device) {
                connectedDevice = null
                listener.onDisconnected()
            }
        }
    }

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (closing || profile != BluetoothProfile.HID_DEVICE) return
            val device = proxy as? BluetoothHidDevice
            if (device == null) {
                listener.onFailure("This device doesn't expose the Bluetooth HID Device profile.")
                return
            }
            hidDevice = device
            connectedDevice = runCatching { device.connectedDevices.firstOrNull() }.getOrNull()
            try {
                device.registerApp(sdpSettings, null, null, mainExecutor, hidCallback)
            } catch (error: SecurityException) {
                listener.onFailure("Bluetooth permission is required to register the HID profile.")
                return
            } catch (error: Exception) {
                listener.onFailure("Couldn't register the Bluetooth HID profile. Close any other HID remote app and try again.")
                return
            }
            // Some vendor Bluetooth stacks return false from registerApp() even
            // though registration is still pending. Do not tear the connection down
            // here: wait for onAppStatusChanged() or the controller's start timeout.
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = null
            connectedDevice = null
            if (!closing) listener.onFailure("The Bluetooth HID profile disconnected.")
        }
    }

    /** Opens the HID profile proxy. Registration completes through the callbacks. */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (closing) return false
        val localAdapter = try {
            BluetoothAccess.adapter(appContext)
        } catch (error: SecurityException) {
            null
        } ?: return false
        adapter = localAdapter
        return try {
            localAdapter.getProfileProxy(appContext, serviceListener, BluetoothProfile.HID_DEVICE)
        } catch (error: SecurityException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun send(key: BluetoothRemoteKey, down: Boolean): Boolean {
        val report = if (down) BluetoothHidReports.press(key) else BluetoothHidReports.release(key)
        return send(report)
    }

    @SuppressLint("MissingPermission")
    fun sendMouseMove(dx: Int, dy: Int, wheel: Int = 0): Boolean =
        send(BluetoothHidReports.mouseMove(dx, dy, wheel))

    @SuppressLint("MissingPermission")
    fun sendMouseButton(button: BluetoothMouseButton, down: Boolean): Boolean =
        send(BluetoothHidReports.mouseButton(button, down))

    @SuppressLint("MissingPermission")
    private fun send(report: BluetoothHidReport): Boolean {
        if (closing) return false
        val device = connectedDevice ?: return false
        val hid = hidDevice ?: return false
        return try {
            hid.sendReport(device, report.reportId, report.data)
        } catch (error: SecurityException) {
            false
        } catch (error: IllegalArgumentException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun close() {
        if (closing) return
        closing = true
        val hid = hidDevice
        val localAdapter = adapter
        if (hid != null) {
            if (registered) runCatching { hid.unregisterApp() }
            runCatching { localAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid) }
        }
        hidDevice = null
        connectedDevice = null
        adapter = null
        registered = false
    }

    @SuppressLint("MissingPermission")
    private fun announceExistingConnection() {
        val device = runCatching { hidDevice?.connectedDevices?.firstOrNull() }.getOrNull() ?: return
        connectedDevice = device
        val (name, address) = describe(device)
        listener.onConnected(name, address)
    }

    @SuppressLint("MissingPermission")
    private fun describe(device: BluetoothDevice): Pair<String, String> {
        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Bluetooth host"
        val address = runCatching { device.address }.getOrNull() ?: ""
        return name to address
    }
}
