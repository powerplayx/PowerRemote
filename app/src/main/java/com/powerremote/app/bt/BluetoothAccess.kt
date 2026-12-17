package com.powerremote.app.bt

import android.annotation.SuppressLint
import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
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

    fun hasRuntimePermissions(context: Context): Boolean =
        requiredPermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun hasBluetoothFeature(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)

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
