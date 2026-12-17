package com.powerremote.app.bt

enum class BluetoothRemoteStage {
    CHECKING,
    UNSUPPORTED,
    PERMISSION_REQUIRED,
    BLUETOOTH_OFF,
    IDLE,
    STARTING,
    WAITING_FOR_HOST,
    CONNECTED,
    ERROR,
}

data class BluetoothRemoteState(
    val stage: BluetoothRemoteStage = BluetoothRemoteStage.CHECKING,
    /** The phone's Bluetooth name, shown so it can be paired from a TV / PC. */
    val localName: String = "",
    val hostName: String = "",
    val hostAddress: String = "",
    val message: String = "",
)
