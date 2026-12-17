package com.powerremote.app.bt

/**
 * Normalized keys and mouse buttons exposed by the Bluetooth HID input mode.
 * Every input is sent as a standard HID report, so the phone works like a
 * Bluetooth keyboard, media remote or mouse without any app on the TV / PC.
 */
enum class BluetoothRemoteKey {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    OK,
    BACK,
    HOME,
    MENU,
    POWER,
    VOLUME_UP,
    VOLUME_DOWN,
    MUTE,
    CHANNEL_UP,
    CHANNEL_DOWN,
    PLAY_PAUSE,
    REWIND,
    FAST_FORWARD,
    PREVIOUS,
    NEXT,
}

enum class BluetoothMouseButton(val mask: Int) {
    LEFT(0x01),
    RIGHT(0x02),
    MIDDLE(0x04),
}

data class BluetoothHidReport(
    val reportId: Int,
    val data: ByteArray,
)

/**
 * HID report descriptor + report builders. Kept free of Android imports so the
 * wire format can be unit-tested on the JVM.
 *
 * Report 1 is an 8-byte boot-style keyboard report (modifiers, reserved, six
 * key slots). Report 2 is a 16-bit Consumer Control usage value for media,
 * volume, channel and power keys. Report 3 is a 4-byte relative mouse report
 * used by the touchpad mode: buttons, X, Y and wheel.
 */
object BluetoothHidReports {
    const val REPORT_ID_KEYBOARD = 1
    const val REPORT_ID_CONSUMER = 2
    const val REPORT_ID_MOUSE = 3
    const val KEYBOARD_REPORT_SIZE = 8
    const val CONSUMER_REPORT_SIZE = 2
    const val MOUSE_REPORT_SIZE = 4

    val descriptor: ByteArray = byteArrayOf(
        // Keyboard (Report ID 1)
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x06, // Usage (Keyboard)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x85.toByte(), 0x01, // Report ID (1)
        0x05, 0x07, // Usage Page (Keyboard/Keypad)
        0x19, 0xE0.toByte(), // Usage Minimum (Left Control)
        0x29, 0xE7.toByte(), // Usage Maximum (Right GUI)
        0x15, 0x00, // Logical Minimum (0)
        0x25, 0x01, // Logical Maximum (1)
        0x75, 0x01, // Report Size (1)
        0x95.toByte(), 0x08, // Report Count (8)
        0x81.toByte(), 0x02, // Input (Data, Variable, Absolute) - modifiers
        0x75, 0x08, // Report Size (8)
        0x95.toByte(), 0x01, // Report Count (1)
        0x81.toByte(), 0x01, // Input (Constant) - reserved byte
        0x95.toByte(), 0x06, // Report Count (6)
        0x15, 0x00, // Logical Minimum (0)
        0x25, 0x65, // Logical Maximum (101)
        0x05, 0x07, // Usage Page (Keyboard/Keypad)
        0x19, 0x00, // Usage Minimum (0)
        0x29, 0x65, // Usage Maximum (101)
        0x81.toByte(), 0x00, // Input (Data, Array) - six key slots
        0xC0.toByte(), // End Collection
        // Consumer Control (Report ID 2)
        0x05, 0x0C, // Usage Page (Consumer)
        0x09, 0x01, // Usage (Consumer Control)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x85.toByte(), 0x02, // Report ID (2)
        0x19, 0x00, // Usage Minimum (0)
        0x2A, 0xFF.toByte(), 0x03, // Usage Maximum (0x3FF)
        0x15, 0x00, // Logical Minimum (0)
        0x26, 0xFF.toByte(), 0x03, // Logical Maximum (0x3FF)
        0x75, 0x10, // Report Size (16)
        0x95.toByte(), 0x01, // Report Count (1)
        0x81.toByte(), 0x00, // Input (Data, Array)
        0xC0.toByte(), // End Collection
        // Mouse / touchpad (Report ID 3)
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x02, // Usage (Mouse)
        0xA1.toByte(), 0x01, // Collection (Application)
        0x85.toByte(), 0x03, // Report ID (3)
        0x09, 0x01, // Usage (Pointer)
        0xA1.toByte(), 0x00, // Collection (Physical)
        0x05, 0x09, // Usage Page (Button)
        0x19, 0x01, // Usage Minimum (Button 1)
        0x29, 0x03, // Usage Maximum (Button 3)
        0x15, 0x00, // Logical Minimum (0)
        0x25, 0x01, // Logical Maximum (1)
        0x95.toByte(), 0x03, // Report Count (3)
        0x75, 0x01, // Report Size (1)
        0x81.toByte(), 0x02, // Input (Data, Variable, Absolute)
        0x95.toByte(), 0x01, // Report Count (1)
        0x75, 0x05, // Report Size (5)
        0x81.toByte(), 0x01, // Input (Constant) - button padding
        0x05, 0x01, // Usage Page (Generic Desktop)
        0x09, 0x30, // Usage (X)
        0x09, 0x31, // Usage (Y)
        0x09, 0x38, // Usage (Wheel)
        0x15, 0x81.toByte(), // Logical Minimum (-127)
        0x25, 0x7F, // Logical Maximum (127)
        0x75, 0x08, // Report Size (8)
        0x95.toByte(), 0x03, // Report Count (3)
        0x81.toByte(), 0x06, // Input (Data, Variable, Relative)
        0xC0.toByte(), // End Collection
        0xC0.toByte(), // End Collection
    )

    private val keyboardUsages: Map<BluetoothRemoteKey, Int> = mapOf(
        BluetoothRemoteKey.UP to 0x52,
        BluetoothRemoteKey.DOWN to 0x51,
        BluetoothRemoteKey.LEFT to 0x50,
        BluetoothRemoteKey.RIGHT to 0x4F,
        BluetoothRemoteKey.OK to 0x28, // Enter
        BluetoothRemoteKey.BACK to 0x29, // Escape
        BluetoothRemoteKey.MENU to 0x65, // Application / context menu
    )

    private val consumerUsages: Map<BluetoothRemoteKey, Int> = mapOf(
        BluetoothRemoteKey.HOME to 0x0223, // AC Home
        BluetoothRemoteKey.POWER to 0x0030, // Power
        BluetoothRemoteKey.VOLUME_UP to 0x00E9,
        BluetoothRemoteKey.VOLUME_DOWN to 0x00EA,
        BluetoothRemoteKey.MUTE to 0x00E2,
        BluetoothRemoteKey.CHANNEL_UP to 0x009C,
        BluetoothRemoteKey.CHANNEL_DOWN to 0x009D,
        BluetoothRemoteKey.PLAY_PAUSE to 0x00CD,
        BluetoothRemoteKey.REWIND to 0x00B4,
        BluetoothRemoteKey.FAST_FORWARD to 0x00B3,
        BluetoothRemoteKey.PREVIOUS to 0x00B6,
        BluetoothRemoteKey.NEXT to 0x00B5,
    )

    fun usagesFor(key: BluetoothRemoteKey): Int =
        keyboardUsages[key] ?: consumerUsages[key] ?: error("No HID usage for $key")

    fun reportIdFor(key: BluetoothRemoteKey): Int =
        if (keyboardUsages.containsKey(key)) REPORT_ID_KEYBOARD else REPORT_ID_CONSUMER

    fun press(key: BluetoothRemoteKey): BluetoothHidReport {
        val usage = usagesFor(key)
        return if (keyboardUsages.containsKey(key)) {
            BluetoothHidReport(
                reportId = REPORT_ID_KEYBOARD,
                data = ByteArray(KEYBOARD_REPORT_SIZE).also { report ->
                    report[2] = usage.toByte()
                },
            )
        } else {
            BluetoothHidReport(
                reportId = REPORT_ID_CONSUMER,
                data = byteArrayOf(
                    (usage and 0xFF).toByte(),
                    ((usage shr 8) and 0xFF).toByte(),
                ),
            )
        }
    }

    fun release(key: BluetoothRemoteKey): BluetoothHidReport =
        if (keyboardUsages.containsKey(key)) {
            BluetoothHidReport(REPORT_ID_KEYBOARD, ByteArray(KEYBOARD_REPORT_SIZE))
        } else {
            BluetoothHidReport(REPORT_ID_CONSUMER, ByteArray(CONSUMER_REPORT_SIZE))
        }

    fun mouseMove(dx: Int, dy: Int, wheel: Int = 0): BluetoothHidReport =
        BluetoothHidReport(
            reportId = REPORT_ID_MOUSE,
            data = byteArrayOf(
                0x00,
                clampMouseDelta(dx),
                clampMouseDelta(dy),
                clampMouseDelta(wheel),
            ),
        )

    fun mouseButton(button: BluetoothMouseButton, down: Boolean): BluetoothHidReport =
        BluetoothHidReport(
            reportId = REPORT_ID_MOUSE,
            data = byteArrayOf(
                if (down) button.mask.toByte() else 0x00,
                0x00,
                0x00,
                0x00,
            ),
        )

    fun mouseRelease(): BluetoothHidReport =
        BluetoothHidReport(REPORT_ID_MOUSE, ByteArray(MOUSE_REPORT_SIZE))

    private fun clampMouseDelta(value: Int): Byte =
        value.coerceIn(-127, 127).toByte()
}
