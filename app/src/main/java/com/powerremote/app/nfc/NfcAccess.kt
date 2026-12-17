package com.powerremote.app.nfc

import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.nfc.NfcManager

/** NFC hardware and adapter helpers, kept separate from the reader UI. */
object NfcAccess {
    fun hasHardware(context: Context): Boolean =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC)

    fun adapter(context: Context): NfcAdapter? = try {
        context.getSystemService(NfcManager::class.java)?.defaultAdapter
    } catch (error: Exception) {
        null
    }

    fun isEnabled(adapter: NfcAdapter?): Boolean = try {
        adapter?.isEnabled == true
    } catch (error: Exception) {
        false
    }
}
