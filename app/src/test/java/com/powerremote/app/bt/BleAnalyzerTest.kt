package com.powerremote.app.bt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BleAnalyzerTest {
    @Test
    fun accumulatorMergesFieldsAndSortsBySignal() {
        val accumulator = BleScanAccumulator()

        accumulator.update(
            observation(
                address = "AA:BB:CC:DD:EE:01",
                name = "Desk sensor",
                rssi = -80,
                seenAt = 100L,
                txPower = -4,
                connectable = true,
                serviceUuids = listOf("0000180f-0000-1000-8000-00805f9b34fb"),
                manufacturerData = listOf(BleManufacturerData(0x004C, "01")),
                serviceData = listOf(BleServiceData("0000180f-0000-1000-8000-00805f9b34fb", "10")),
            ),
        )
        var devices = accumulator.update(
            observation(
                address = "AA:BB:CC:DD:EE:01",
                name = null,
                rssi = -40,
                seenAt = 200L,
                txPower = null,
                connectable = null,
                serviceUuids = listOf("0000180a-0000-1000-8000-00805f9b34fb"),
                manufacturerData = listOf(
                    BleManufacturerData(0x004C, "02"),
                    BleManufacturerData(0x0075, "03"),
                ),
                serviceData = listOf(
                    BleServiceData("0000180f-0000-1000-8000-00805f9b34fb", "20"),
                    BleServiceData("0000180a-0000-1000-8000-00805f9b34fb", "30"),
                ),
            ),
        )
        devices = accumulator.update(
            observation(
                address = "AA:BB:CC:DD:EE:02",
                name = "Second device",
                rssi = -60,
                seenAt = 300L,
            ),
        )

        assertEquals(listOf("AA:BB:CC:DD:EE:01", "AA:BB:CC:DD:EE:02"), devices.map { it.address })
        val merged = devices.first()
        assertEquals("Desk sensor", merged.name)
        assertEquals(-40, merged.rssi)
        assertEquals(-4, merged.txPower)
        assertEquals(true, merged.connectable)
        assertEquals(2, merged.seenCount)
        assertEquals(100L, merged.firstSeenAt)
        assertEquals(200L, merged.lastSeenAt)
        assertEquals(
            listOf(
                "0000180a-0000-1000-8000-00805f9b34fb",
                "0000180f-0000-1000-8000-00805f9b34fb",
            ),
            merged.serviceUuids,
        )
        assertEquals(listOf(0x004C to "02", 0x0075 to "03"), merged.manufacturerData.map { it.companyId to it.dataHex })
        assertEquals(
            listOf(
                "0000180a-0000-1000-8000-00805f9b34fb" to "30",
                "0000180f-0000-1000-8000-00805f9b34fb" to "20",
            ),
            merged.serviceData.map { it.uuid to it.dataHex },
        )
    }

    @Test
    fun accumulatorKeepsMissingNameNull() {
        val accumulator = BleScanAccumulator()
        val devices = accumulator.update(
            observation(
                address = "AA:BB:CC:DD:EE:03",
                name = null,
                rssi = -72,
                seenAt = 1L,
            ),
        )

        assertNull(devices.single().name)
    }

    @Test
    fun advertisementParserReadsCompleteStructuresAndStopsAtTruncatedData() {
        val structures = BleAdStructureParser.parse(
            byteArrayOf(
                0x02, 0x01, 0x06,
                0x03, 0x09, 0x41, 0x42,
                0x02, 0x0A, 0x04,
                0x05, 0x09, 0x41,
            ),
        )

        assertEquals(listOf(0x01, 0x09, 0x0A), structures.map { it.type })
        assertEquals(listOf("Flags", "Complete local name", "TX power level"), structures.map { it.name })
        assertEquals(listOf("06", "41 42", "04"), structures.map { it.dataHex })
    }

    @Test
    fun hexFormattingUsesUppercaseBytes() {
        assertEquals("00 7F 80 FF", byteArrayOf(0x00, 0x7F, 0x80.toByte(), 0xFF.toByte()).toHex())
        assertEquals("", ByteArray(0).toHex())
    }

    private fun observation(
        address: String,
        name: String?,
        rssi: Int,
        seenAt: Long,
        txPower: Int? = null,
        connectable: Boolean? = null,
        serviceUuids: List<String> = emptyList(),
        manufacturerData: List<BleManufacturerData> = emptyList(),
        serviceData: List<BleServiceData> = emptyList(),
        adStructures: List<BleAdStructure> = emptyList(),
        rawHex: String = "",
    ) = BleObservation(
        address = address,
        name = name,
        rssi = rssi,
        txPower = txPower,
        connectable = connectable,
        serviceUuids = serviceUuids,
        manufacturerData = manufacturerData,
        serviceData = serviceData,
        adStructures = adStructures,
        rawHex = rawHex,
        seenAt = seenAt,
    )
}
