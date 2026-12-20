package com.powerremote.app.bt

import android.annotation.SuppressLint
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Small permission / adapter helper shared by the HID controller and its UI. */
object BluetoothAccess {
    const val MAX_DEVICE_NAME_LENGTH = 48

    fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_ADVERTISE,
        )
    } else {
        emptyArray()
    }

    /** Android 12+ uses Nearby devices; Android 8-11 gates BLE scans behind location. */
    fun bleScanPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasRuntimePermissions(context: Context): Boolean =
        requiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun hasBleScanPermissions(context: Context): Boolean =
        bleScanPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun hasBluetoothFeature(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)

    fun hasBluetoothLe(context: Context): Boolean =
        hasBluetoothFeature(context) &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    fun adapter(context: Context): BluetoothAdapter? = try {
        context.getSystemService(BluetoothManager::class.java)?.adapter
    } catch (error: SecurityException) {
        null
    }

    fun isEnabled(context: Context): Boolean {
        if (!hasRuntimePermissions(context)) return false
        return try {
            adapter(context)?.isEnabled == true
        } catch (error: SecurityException) {
            false
        }
    }

    fun isBluetoothEnabled(context: Context): Boolean = try {
        adapter(context)?.isEnabled == true
    } catch (error: SecurityException) {
        false
    }

    /** BLE scan results require location services on Android 11 and older. */
    fun isLocationReadyForBleScan(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(LocationManager::class.java) ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.isLocationEnabled
            } else {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        } catch (error: SecurityException) {
            false
        }
    }

    fun localName(adapter: BluetoothAdapter): String = try {
        adapter.name.orEmpty()
    } catch (error: SecurityException) {
        ""
    }

    @SuppressLint("MissingPermission")
    fun setLocalName(adapter: BluetoothAdapter, name: String): Boolean = try {
        adapter.setName(name)
    } catch (error: SecurityException) {
        false
    } catch (error: IllegalArgumentException) {
        false
    }
}
