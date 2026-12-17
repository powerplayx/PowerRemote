package com.powerremote.app.bt

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BluetoothHidReportsTest {
    @Test
    fun descriptorDefinesKeyboardConsumerAndMouseReports() {
        val descriptor = BluetoothHidReports.descriptor
        assertTrue(descriptor.isNotEmpty())
        assertArrayEquals(byteArrayOf(0x05, 0x01, 0x09, 0x06), descriptor.copyOfRange(0, 4))

        val reportIds = descriptor.indices
            .filter { descriptor[it] == 0x85.toByte() && it + 1 < descriptor.size }
            .map { descriptor[it + 1].toInt() and 0xFF }
        assertEquals(
            listOf(
                BluetoothHidReports.REPORT_ID_KEYBOARD,
                BluetoothHidReports.REPORT_ID_CONSUMER,
                BluetoothHidReports.REPORT_ID_MOUSE,
            ),
            reportIds,
        )
        assertTrue(descriptor.contains(0x05) && descriptor.contains(0x0C.toByte()))
    }

    @Test
    fun descriptorCollectionsAreBalanced() {
        val starts = BluetoothHidReports.descriptor.count { it == 0xA1.toByte() }
        val ends = BluetoothHidReports.descriptor.count { it == 0xC0.toByte() }
        assertEquals(starts, ends)
    }

    @Test
    fun keyboardPressUsesReportIdOneAndEightBytePayload() {
        val report = BluetoothHidReports.press(BluetoothRemoteKey.OK)
        assertEquals(BluetoothHidReports.REPORT_ID_KEYBOARD, report.reportId)
        assertEquals(BluetoothHidReports.KEYBOARD_REPORT_SIZE, report.data.size)
        assertEquals(0x28, report.data[2].toInt() and 0xFF)

        val up = BluetoothHidReports.press(BluetoothRemoteKey.UP)
        assertEquals(0x52, up.data[2].toInt() and 0xFF)
    }

    @Test
    fun keyboardReleaseClearsAllKeys() {
        val release = BluetoothHidReports.release(BluetoothRemoteKey.OK)
        assertEquals(BluetoothHidReports.REPORT_ID_KEYBOARD, release.reportId)
        assertArrayEquals(ByteArray(BluetoothHidReports.KEYBOARD_REPORT_SIZE), release.data)
    }

    @Test
    fun consumerPressUsesLittleEndianSixteenBitUsage() {
        val volumeUp = BluetoothHidReports.press(BluetoothRemoteKey.VOLUME_UP)
        assertEquals(BluetoothHidReports.REPORT_ID_CONSUMER, volumeUp.reportId)
        assertArrayEquals(byteArrayOf(0xE9.toByte(), 0x00), volumeUp.data)

        val home = BluetoothHidReports.press(BluetoothRemoteKey.HOME)
        assertArrayEquals(byteArrayOf(0x23, 0x02), home.data)

        val play = BluetoothHidReports.press(BluetoothRemoteKey.PLAY_PAUSE)
        assertArrayEquals(byteArrayOf(0xCD.toByte(), 0x00), play.data)
    }

    @Test
    fun everyRemoteKeyHasAValidReleaseReport() {
        BluetoothRemoteKey.entries.forEach { key ->
            val press = BluetoothHidReports.press(key)
            val release = BluetoothHidReports.release(key)
            assertEquals(press.reportId, release.reportId)
            assertTrue(press.data.isNotEmpty())
            assertTrue(release.data.all { it == 0.toByte() })
        }
    }

    @Test
    fun mouseMoveUsesReportIdThreeAndClampsRelativeValues() {
        val report = BluetoothHidReports.mouseMove(300, -300, 999)
        assertEquals(BluetoothHidReports.REPORT_ID_MOUSE, report.reportId)
        assertEquals(BluetoothHidReports.MOUSE_REPORT_SIZE, report.data.size)
        assertArrayEquals(
            byteArrayOf(0x00, 0x7F, 0x81.toByte(), 0x7F),
            report.data,
        )
    }

    @Test
    fun mouseButtonsUseStandardButtonBitsAndReleaseClearsThem() {
        val left = BluetoothHidReports.mouseButton(BluetoothMouseButton.LEFT, down = true)
        assertArrayEquals(byteArrayOf(0x01, 0x00, 0x00, 0x00), left.data)

        val right = BluetoothHidReports.mouseButton(BluetoothMouseButton.RIGHT, down = true)
        assertArrayEquals(byteArrayOf(0x02, 0x00, 0x00, 0x00), right.data)

        val middle = BluetoothHidReports.mouseButton(BluetoothMouseButton.MIDDLE, down = true)
        assertArrayEquals(byteArrayOf(0x04, 0x00, 0x00, 0x00), middle.data)

        val release = BluetoothHidReports.mouseButton(BluetoothMouseButton.LEFT, down = false)
        assertEquals(BluetoothHidReports.REPORT_ID_MOUSE, release.reportId)
        assertTrue(release.data.all { it == 0.toByte() })
    }

    @Test
    fun mouseReportFitsTheDescribedFourByteLayout() {
        val report = BluetoothHidReports.mouseMove(-127, 127, -127)
        assertArrayEquals(
            byteArrayOf(0x00, 0x81.toByte(), 0x7F, 0x81.toByte()),
            report.data,
        )
        assertTrue(BluetoothHidReports.mouseRelease().data.all { it == 0.toByte() })
    }
}
