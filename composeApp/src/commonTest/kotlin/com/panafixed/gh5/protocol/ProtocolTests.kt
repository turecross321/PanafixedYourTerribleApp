package com.panafixed.gh5.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ProtocolTests {
    @Test
    fun unknownBrowseCountRequiresProgressAndStopsOnEmptyPage() {
        val seen = mutableSetOf<String>()
        val page = BrowsePage(emptyList(), listOf("folder"), 1, null)
        page.validateProgress(0, seen)
        assertEquals(1, page.nextIndex(0))
        kotlin.test.assertFailsWith<IllegalStateException> { page.validateProgress(1, seen) }
        val end = BrowsePage(emptyList(), emptyList(), 0, null)
        end.validateProgress(1, seen)
        assertEquals(null, end.nextIndex(1))
        kotlin.test.assertFailsWith<IllegalStateException> { end.copy(total = 3).validateProgress(1, seen) }
        kotlin.test.assertFailsWith<IllegalStateException> {
            LumixXmlParsers.parseBrowsePage("<Result/><NumberReturned>2</NumberReturned>", SdSlot.SLOT_1)
        }
    }

    @Test
    fun parseBleManufacturerAdvertisement() {
        val raw = byteArrayOf(0x3A, 0x00, 0x07, 10, 20, 30, 40, 50, 60)
        val parsed = LumixBleProtocol.parseManufacturerData(raw)
        assertNotNull(parsed)
        assertEquals(LumixBleProtocol.CameraBleState.SLEEP_POW_ON_FAST, parsed.state)
        assertEquals("102030405060", parsed.publicAddressKey)
    }

    @Test
    fun parseDidlLiteDetectsGh5RawJpegPairBySuffix() {
        val soap = """
            <DIDL-Lite xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:pana="urn:schemas-panasonic-com:pana">
              <item id="101">
                <dc:title>P1040812</dc:title>
                <dc:date>2026-12-13</dc:date>
                <pana:X_Rating>5</pana:X_Rating>
                <pana:X_Protect>1</pana:X_Protect>
                <res protocolInfo="http-get:*:image/jpeg:DLNA.ORG_PN=JPEG_TN;CAM_TN">http://192.168.54.1:50001/TN101.JPG</res>
                <res protocolInfo="http-get:*:image/jpeg:CAM_ORG" size="9450000">http://192.168.54.1:50001/DO101.JPG</res>
                <res protocolInfo="http-get:*:image/jpeg:CAM_ORG" size="24800000">http://192.168.54.1:50001/DO101.RW2</res>
              </item>
            </DIDL-Lite>
        """.trimIndent()
        val items = LumixXmlParsers.parseDidlLiteItems(soap, SdSlot.SLOT_1)
        assertEquals(1, items.size)
        val item = items.first()
        assertEquals(MediaKind.RAW_JPEG, item.kind)
        assertEquals(5, item.rating)
        assertTrue(item.isProtected)
        assertEquals("http://192.168.54.1:50001/DO101.JPG", item.jpegUrl)
        assertEquals("http://192.168.54.1:50001/DO101.RW2", item.rawUrl)
    }

    @Test
    fun parseUdpLiveViewPacketExtractsJpegPayload() {
        val packet = ByteArray(48)
        // totalLen = 48
        packet[0] = 0x00
        packet[1] = 48
        // payloadType = 33 (JPEG)
        packet[16] = 33
        // extLen = 8
        packet[30] = 0x00
        packet[31] = 8
        // extType = 1
        packet[32] = 0x00
        packet[33] = 0x01
        // JPEG SOI marker at offset 40 (32 + 8)
        packet[40] = 0xFF.toByte()
        packet[41] = 0xD8.toByte()
        packet[46] = 0xFF.toByte()
        packet[47] = 0xD9.toByte()

        val frame = LumixUdpLiveViewParser().parsePacket(packet)
        assertNotNull(frame)
        assertEquals(8, frame.jpegBytes?.size)
        assertEquals(0xFF.toByte(), frame.jpegBytes?.get(0))
        assertEquals(0xD8.toByte(), frame.jpegBytes?.get(1))
    }

    @Test
    fun targetVideoBitrateFitsUnderDiscord20MbLimit() {
        val durationSec = 24
        val videoBps = calculateTargetVideoBitrateBps(ExportPreset.DISCORD_20MB.maxBytes!!, durationSec)
        val estimatedTotalBytes = ((videoBps + 128_000L) * durationSec) / 8L
        assertTrue(estimatedTotalBytes < 20_000_000L, "Expected < 20MB, got $estimatedTotalBytes")
    }
}
