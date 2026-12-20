package com.powerremote.app.bt

import android.annotation.SuppressLint
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BleAdStructure(
    val type: Int,
    val name: String,
    val dataHex: String,
)

data class BleManufacturerData(
    val companyId: Int,
    val dataHex: String,
)

data class BleServiceData(
    val uuid: String,
    val dataHex: String,
)

data class BleDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val txPower: Int?,
    val connectable: Boolean?,
    val serviceUuids: List<String>,
    val manufacturerData: List<BleManufacturerData>,
    val serviceData: List<BleServiceData>,
    val adStructures: List<BleAdStructure>,
    val rawHex: String,
    val firstSeenAt: Long,
    val lastSeenAt: Long,
    val seenCount: Int,
)

data class BleScanState(
    val scanning: Boolean = false,
    val devices: List<BleDevice> = emptyList(),
    val error: String? = null,
)

internal data class BleObservation(
    val address: String,
    val name: String?,
    val rssi: Int,
    val txPower: Int?,
    val connectable: Boolean?,
    val serviceUuids: List<String>,
    val manufacturerData: List<BleManufacturerData>,
    val serviceData: List<BleServiceData>,
    val adStructures: List<BleAdStructure>,
    val rawHex: String,
    val seenAt: Long,
)

/**
 * Merges repeated advertisements for one address. Advertisements often split
 * their data across packets, so names, UUIDs and manufacturer data are kept
 * once seen while RSSI and raw data follow the newest packet.
 */
internal class BleScanAccumulator {
    private val devices = LinkedHashMap<String, BleDevice>()

    @Synchronized
    fun update(observation: BleObservation): List<BleDevice> {
        val previous = devices[observation.address]
        val serviceUuids = buildList {
            addAll(previous?.serviceUuids.orEmpty())
            addAll(observation.serviceUuids)
        }.distinct().sorted()
        val manufacturers = LinkedHashMap<Int, BleManufacturerData>()
        previous?.manufacturerData?.forEach { manufacturers[it.companyId] = it }
        observation.manufacturerData.forEach { manufacturers[it.companyId] = it }
        val serviceData = LinkedHashMap<String, BleServiceData>()
        previous?.serviceData?.forEach { serviceData[it.uuid] = it }
        observation.serviceData.forEach { serviceData[it.uuid] = it }

        val updated = BleDevice(
            address = observation.address,
            name = observation.name?.takeIf { it.isNotBlank() } ?: previous?.name,
            rssi = observation.rssi,
            txPower = observation.txPower ?: previous?.txPower,
            connectable = observation.connectable ?: previous?.connectable,
            serviceUuids = serviceUuids,
            manufacturerData = manufacturers.values.sortedBy { it.companyId },
            serviceData = serviceData.values.sortedBy { it.uuid },
            adStructures = observation.adStructures,
            rawHex = observation.rawHex,
            firstSeenAt = previous?.firstSeenAt ?: observation.seenAt,
            lastSeenAt = observation.seenAt,
            seenCount = (previous?.seenCount ?: 0) + 1,
        )
        devices[observation.address] = updated
        return devices.values.sortedWith(
            compareByDescending<BleDevice> { it.rssi }.thenBy { it.address },
        )
    }

    @Synchronized
    fun clear() {
        devices.clear()
    }
}

internal object BleAdStructureParser {
    fun parse(bytes: ByteArray): List<BleAdStructure> {
        val structures = ArrayList<BleAdStructure>()
        var index = 0
        while (index < bytes.size) {
            val length = bytes[index].toInt() and 0xFF
            if (length == 0) break
            val end = index + 1 + length
            if (end > bytes.size) break
            val type = bytes[index + 1].toInt() and 0xFF
            val data = bytes.copyOfRange(index + 2, end)
            structures += BleAdStructure(
                type = type,
                name = adTypeName(type),
                dataHex = data.toHex(),
            )
            index = end
        }
        return structures
    }

    private fun adTypeName(type: Int): String = when (type) {
        0x01 -> "Flags"
        0x02 -> "Incomplete 16-bit UUIDs"
        0x03 -> "Complete 16-bit UUIDs"
        0x04 -> "Incomplete 32-bit UUIDs"
        0x05 -> "Complete 32-bit UUIDs"
        0x06 -> "Incomplete 128-bit UUIDs"
        0x07 -> "Complete 128-bit UUIDs"
        0x08 -> "Shortened local name"
        0x09 -> "Complete local name"
        0x0A -> "TX power level"
        0x0D -> "Class of device"
        0x0E -> "Simple pairing hash"
        0x0F -> "Simple pairing randomizer"
        0x10 -> "Device ID"
        0x16 -> "Service data (16-bit UUID)"
        0x19 -> "Appearance"
        0x1A -> "Advertising interval"
        0x1B -> "LE Bluetooth device address"
        0x1C -> "LE role"
        0x20 -> "Service data (32-bit UUID)"
        0x21 -> "Service data (128-bit UUID)"
        0x24 -> "URI"
        0x2D -> "Broadcast name"
        0x3D -> "3D information data"
        0xFF -> "Manufacturer-specific data"
        else -> "AD type 0x${type.toString(16).uppercase().padStart(2, '0')}"
    }
}

internal fun ByteArray.toHex(): String {
    if (isEmpty()) return ""
    val digits = "0123456789ABCDEF"
    return buildString(size * 3 - 1) {
        this@toHex.forEachIndexed { index, byte ->
            if (index > 0) append(' ')
            val value = byte.toInt() and 0xFF
            append(digits[value ushr 4])
            append(digits[value and 0x0F])
        }
    }
}

@SuppressLint("MissingPermission")
class BleAnalyzerController(context: Context) {
    private val appContext = context.applicationContext
    private val accumulator = BleScanAccumulator()
    private val _state = MutableStateFlow(BleScanState())
    val state: StateFlow<BleScanState> = _state.asStateFlow()
    private var scanner: android.bluetooth.le.BluetoothLeScanner? = null

    private val callback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!_state.value.scanning) return
            handleResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            if (!_state.value.scanning) return
            results.forEach(::handleResult)
        }

        override fun onScanFailed(errorCode: Int) {
            val message = when (errorCode) {
                SCAN_FAILED_ALREADY_STARTED -> "A BLE scan is already running."
                SCAN_FAILED_APPLICATION_REGISTRATION_FAILED ->
                    "BLE scanning could not register. Turn Bluetooth off and on, then try again."
                SCAN_FAILED_INTERNAL_ERROR -> "Bluetooth LE scanning failed with an internal error."
                SCAN_FAILED_FEATURE_UNSUPPORTED ->
                    "This phone does not support the requested BLE scan mode."
                else -> "Bluetooth LE scanning failed (code $errorCode)."
            }
            _state.update { it.copy(scanning = false, error = message) }
        }
    }

    fun startScan() {
        if (_state.value.scanning) return
        if (!BluetoothAccess.hasBluetoothLe(appContext)) {
            setError("Bluetooth LE is not available on this phone.")
            return
        }
        if (!BluetoothAccess.hasBleScanPermissions(appContext)) {
            setError("Nearby devices permission is required to scan BLE advertisements.")
            return
        }
        if (!BluetoothAccess.isBluetoothEnabled(appContext)) {
            setError("Bluetooth is off. Turn it on to scan.")
            return
        }
        if (!BluetoothAccess.isLocationReadyForBleScan(appContext)) {
            setError("Location services are off. They are required for BLE scans on this Android version.")
            return
        }
        val adapter = BluetoothAccess.adapter(appContext)
        val leScanner = try {
            adapter?.bluetoothLeScanner
        } catch (error: SecurityException) {
            null
        }
        if (leScanner == null) {
            setError("Bluetooth LE scanning is unavailable.")
            return
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        callback.let { scanCallback ->
            try {
                scanner = leScanner
                _state.update { it.copy(scanning = true, error = null) }
                leScanner.startScan(null, settings, scanCallback)
            } catch (error: SecurityException) {
                scanner = null
                setError("Nearby devices permission is required to scan BLE advertisements.")
            } catch (error: IllegalStateException) {
                scanner = null
                setError("Bluetooth LE scanning could not start.")
            }
        }
    }

    fun stopScan() {
        val currentScanner = scanner
        scanner = null
        if (currentScanner != null) {
            try {
                currentScanner.stopScan(callback)
            } catch (error: SecurityException) {
                // Permission was revoked; the scan is already unusable.
            }
        }
        _state.update { it.copy(scanning = false) }
    }

    fun clear() {
        accumulator.clear()
        _state.update { it.copy(devices = emptyList()) }
    }

    fun close() {
        stopScan()
    }

    private fun handleResult(result: ScanResult) {
        try {
            val device = result.device
            val record = result.scanRecord
            val raw = record?.bytes ?: ByteArray(0)
            val address = runCatching { device.address }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "Unknown address"
            val recordName = record?.deviceName?.takeIf { it.isNotBlank() }
            val deviceName = recordName ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
            val txPower = result.txPower.takeIf { it != 127 }
                ?: record?.txPowerLevel?.takeIf { it != 127 && it != Int.MIN_VALUE }
            val manufacturerData = buildList {
                record?.manufacturerSpecificData?.let { data ->
                    for (index in 0 until data.size()) {
                        add(
                            BleManufacturerData(
                                companyId = data.keyAt(index),
                                dataHex = (data.valueAt(index) ?: ByteArray(0)).toHex(),
                            ),
                        )
                    }
                }
            }.sortedBy { it.companyId }
            val serviceData = record?.serviceData
                ?.map { (uuid, value) ->
                    BleServiceData(
                        uuid = uuid.uuid.toString(),
                        dataHex = (value ?: ByteArray(0)).toHex(),
                    )
                }
                ?.sortedBy { it.uuid }
                .orEmpty()
            val serviceUuids = record?.serviceUuids
                ?.map { it.uuid.toString() }
                ?.distinct()
                ?.sorted()
                .orEmpty()
            val observation = BleObservation(
                address = address,
                name = deviceName,
                rssi = result.rssi,
                txPower = txPower,
                connectable = result.isConnectable,
                serviceUuids = serviceUuids,
                manufacturerData = manufacturerData,
                serviceData = serviceData,
                adStructures = if (raw.isNotEmpty()) BleAdStructureParser.parse(raw) else emptyList(),
                rawHex = raw.toHex(),
                seenAt = System.currentTimeMillis(),
            )
            val sorted = accumulator.update(observation)
            _state.update { it.copy(devices = sorted, error = null) }
        } catch (error: SecurityException) {
            runCatching { scanner?.stopScan(callback) }
            scanner = null
            _state.update {
                it.copy(
                    scanning = false,
                    error = "Bluetooth permission was denied. Allow Nearby devices and try again.",
                )
            }
        } catch (_: Exception) {
            // A malformed advertisement should not end an otherwise healthy scan.
        }
    }

    private fun setError(message: String) {
        _state.update { it.copy(scanning = false, error = message) }
    }
}
