package com.panafixed.gh5.protocol

import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class ConnectivityTests {
    @Test
    fun advertisingAndLegacyCredentials() {
        for (code in 0..7) {
            val payload = byteArrayOf(code.toByte(), 1, 2, 3, 4, 5, 6)
            val parsed = LumixBleProtocol.parseManufacturerData(payload)
            assertEquals(code, parsed?.state?.code)
            assertEquals(parsed, LumixBleProtocol.parseManufacturerData(byteArrayOf(58, 0) + payload))
        }
        assertNull(LumixBleProtocol.parseManufacturerData(ByteArray(9)))
        assertNull(LumixBleProtocol.parseManufacturerData(ByteArray(0)))
        val shortPayload = LumixBleProtocol.parseManufacturerData(byteArrayOf(6, 1, 2, 3, 4, 5), isStripped = true)
        assertEquals(LumixBleProtocol.CameraBleState.SLEEP_POW_OFF_FAST, shortPayload?.state)
        assertEquals("12345", shortPayload?.normalizedCameraId)
        val extendedPayload = LumixBleProtocol.parseManufacturerData(byteArrayOf(7, 9, 1, 2, 3, 4, 5, 99, 88), isStripped = true)
        assertEquals(LumixBleProtocol.CameraBleState.SLEEP_POW_ON_FAST, extendedPayload?.state)
        assertEquals("12345", extendedPayload?.normalizedCameraId)
        assertEquals("abcd1234", LumixBleProtocol.decodeLegacyPassword("abcd1234\u0000x".encodeToByteArray()))
    }

    @Test
    fun allKnownErrorMessagesLocalizeToSwedish() {
        val samples = listOf(
            "Could not reach camera over Bluetooth (Timed out waiting for 6000 ms). Make sure Bluetooth / Remote Wakeup is enabled on the camera.",
            "Bluetooth connection dropped while waking camera (status 147). Tap Try Again now that the camera is awake.",
            "Camera Wi-Fi (GH5-000000) not found and Bluetooth wake did not respond.",
            "Camera not found over Bluetooth. Make sure it is awake and nearby.",
            "BLE scan failed (2)",
            "Android failed to open Bluetooth GATT connection",
            "Camera Bluetooth Wi-Fi handover service not found",
            "Bluetooth Remote Shutter characteristic not found",
            "No matching Lumix advertisement",
            "No active Wi-Fi network for STA mode",
            "Camera joined home Wi-Fi but could not be discovered",
            "Video playback failed: err_critical",
            "No live view port available",
            "Timed out waiting for 20000 ms",
            "Connect failed: Camera is busy processing another operation (err_busy)."
        )
        for (raw in samples) {
            val sv = com.panafixed.gh5.ui.theme.localizeErrorMessage(raw, com.panafixed.gh5.ui.theme.SwedishStrings)
            assertNotEquals(raw, sv, "Expected Swedish localization for: $raw")
        }
    }

    @Test
    fun cameraStateAndAccessReplies() {
        assertEquals("ok_under_research", LumixXmlParsers.extractResultCode("ok_under_research,wait"))
        assertEquals("err_non_support", LumixXmlParsers.extractResultCode("<result>err_non_support</result>"))
        val url = LumixXmlParsers.buildCamCgiUrl("host", mapOf("name" to "A & B"))
        assertTrue("%26" in url && " " !in url)
        val cap = LumixXmlParsers.parseCapabilities("<modelname>DC-GH5</modelname><camspec>slotnum_2 mult_del_enable rating_enable</camspec>")
        assertTrue(cap.rawSend && cap.dualSlots && cap.rating && cap.multiDelete)
        val second = LumixXmlParsers.parseGetState("""
            <batt>4/5</batt><rec>on</rec><current_sd>sd2</current_sd><sd_memory>unset</sd_memory>
            <rectime><hour>1</hour><min>9</min><sec>8</sec></rectime>
        """)
        assertTrue(second.hasDualSlots)
        assertEquals(SdSlot.SLOT_2, second.activeSlot)
        assertEquals(false, second.slot1Present)
        assertEquals(4148, second.recordingElapsedSec)
        assertEquals(4, second.batteryBars)
        assertEquals(5, second.batteryMax)
        val first = "<current_sd>sd1</current_sd>"
        assertEquals(SdSlot.SLOT_1, LumixXmlParsers.parseGetState(first, second).activeSlot)
        assertFalse(LumixXmlParsers.parseGetState(first).hasDualSlots)
    }

    @Test
    fun emptySecondSlotTagsDoNotImplyDualSlots() {
        // Reported by a DMC-GX80, which has one slot.
        val gx80 = LumixXmlParsers.parseGetState("""
            <camrply><result>ok</result><state><batt>2/3</batt><cammode>play</cammode>
            <sdcardstatus>write_enable</sdcardstatus><sd_memory>set</sd_memory>
            <sd2_cardstatus>write_enable</sd2_cardstatus><sd2_memory>unset</sd2_memory></state></camrply>
        """)
        assertFalse(gx80.hasDualSlots)
        assertEquals(true, gx80.slot1Present)
        assertEquals(false, gx80.slot2Present)
        assertTrue(LumixXmlParsers.parseGetState("<sd2_memory>set</sd2_memory>").hasDualSlots)
        // A dual-slot body with an empty second slot is still known from its capabilities.
        assertTrue(LumixXmlParsers.parseGetState("<sd2_memory>unset</sd2_memory>", CameraStatus(hasDualSlots = true)).hasDualSlots)
    }

    @Test
    fun didlPaginationProtectAndProxySelection() {
        val page = LumixXmlParsers.parseBrowsePage("""
            <Result><container id="burst"></container><item id="a">
              <upnp:writeStatus>PROTECTED</upnp:writeStatus>
              <res protocolInfo="video/vnd.dlna.mpeg-tts:CAM_AVC_TS_HP_1080_50" size="4294967297" duration="1:02:03.001">orig</res>
              <res protocolInfo="video/mp4:CAM_AVC_MP4_HP_848x480_30P_AAC" size="500">proxy</res>
              <res protocolInfo="image/jpeg:CAM_TN">thumbnail</res>
            </item></Result><TotalMatches>105</TotalMatches><NumberReturned>2</NumberReturned>
        """, SdSlot.SLOT_2)
        assertEquals(listOf("burst"), page.groups)
        assertEquals(102, page.nextIndex(100))
        assertNull(page.nextIndex(103))
        assertNull(page.copy(returned = 0).nextIndex(0))
        val item = page.items.single()
        assertTrue(item.isProtected && item.isVideo)
        assertEquals(MediaKind.AVCHD, item.kind)
        assertEquals(4294967297L, item.primarySizeBytes)
        assertEquals(3723, item.durationSec)
        assertEquals("orig", item.videoUrl)
        assertEquals("proxy", item.videoStreamUrl)
        assertEquals("thumbnail", item.thumbUrl)
    }

    @Test
    fun videoDurationAndProxyStreamSelection() {
        assertEquals(12, LumixXmlParsers.parseDurationSec("0:00:12"))
        assertEquals(12, LumixXmlParsers.parseDurationSec("00:00:12.000"))
        assertEquals(83, LumixXmlParsers.parseDurationSec("0:01:23.45"))
        assertEquals(12, LumixXmlParsers.parseDurationSec("12"))
        assertNull(LumixXmlParsers.parseDurationSec("0:00:00"))

        val item = LumixXmlParsers.parseDidlLiteItems("""
            <item id="v1"><dc:title>P1000001.MP4</dc:title>
              <res protocolInfo="http-get:*:image/jpeg:CAM_TN" duration="0:00:00">http://cam/thumb.jpg</res>
              <res protocolInfo='http-get:*:video/mp4:CAM_AVC_MP4_BL_L31_HD_AAC;DLNA.ORG_CI=1' resolution='640x360' size='2500000' DURATION='0:01:23.45'>http://cam/proxy.mp4</res>
              <res protocolInfo="http-get:*:video/mp4:CAM_ORG" resolution="3840x2160" size="150000000">http://cam/orig4k.mp4</res>
            </item>
        """, SdSlot.SLOT_1).single()
        assertEquals(83, item.durationSec)
        assertEquals("http://cam/orig4k.mp4", item.videoUrl)
        assertEquals("http://cam/proxy.mp4", item.videoStreamUrl)
    }

    @Test
    fun rawPairHasTwoDistinctTasksAndNoRawCompression() {
        val item = LumixXmlParsers.parseDidlLiteItems("""
            <item id="x"><dc:title>P100.jpg</dc:title>
            <res protocolInfo="CAM_HSP_RAW_JPG">p.jpg</res>
            <res protocolInfo="CAM_ORG">p.RW2?x=3&amp;y=4</res></item>
        """, SdSlot.SLOT_1).single()
        assertEquals("p.RW2?x=3&y=4", item.rawUrl)
        val tasks = item.downloadTasks(DownloadVariant.BOTH_RAW_AND_JPEG, ExportPreset.DISCORD_20MB, false)
        assertEquals(listOf("P100.rw2", "P100.jpg"), tasks.map { it.outputName() })
        assertEquals(ExportPreset.ORIGINAL_ONLY, tasks.first().exportPreset)
        assertTrue(tasks.first().keepOriginal)
        assertEquals(ExportPreset.DISCORD_20MB, tasks.last().exportPreset)
        assertNotEquals(tasks.first().id, tasks.last().id)
    }

    @Test
    fun extensionOffsetsStrideAndDelta() {
        val parser = LumixUdpLiveViewParser()
        for (type in listOf(10, 12, 1)) {
            val stride = if (type == 1) 12 else 16
            val afterBoxes = 48 + 2 * stride
            val jpeg = afterBoxes + if (type == 1) 0 else 46
            val buf = ByteArray(jpeg + 4)
            buf[1] = buf.size.toByte()
            buf[16] = 33
            buf[31] = (jpeg - 32).toByte()
            buf[33] = type.toByte()
            buf[42] = 6
            buf[43] = 7
            buf[47] = 2
            for (offset in listOf(48, 48 + stride)) {
                buf[offset + 1] = type.toByte()
                buf[offset + 5] = 90
                buf[offset + 7] = 110
                buf[offset + 9] = -1
            }
            if (type != 1) {
                buf[afterBoxes + 43] = 2
                buf[afterBoxes + 44] = 20
                buf[afterBoxes + 45] = -1
            }
            val frame = assertNotNull(parser.parsePacket(buf))
            assertEquals(90, frame.orientationDegrees)
            assertTrue(frame.isLiveViewPaused)
            assertEquals(2, frame.afBoxes.size)
            assertEquals(type, frame.afBoxes.last().xPerMille)
            assertTrue(frame.afBoxes.last().isFocused)
            assertEquals(listOf(20, 255), frame.histogramBins)
        }
    }

    @Test
    fun priorityAndCancellation() = runTest {
        val dispatcher = PriorityCgiDispatcher()
        val order = mutableListOf<Int>()
        val gate = CompletableDeferred<Unit>()
        fun schedule(n: Int, lane: PriorityCgiDispatcher.Lane) = launch(start = CoroutineStart.UNDISPATCHED) {
            dispatcher.submit(lane) { gate.await(); order += n }
        }
        val first = schedule(1, PriorityCgiDispatcher.Lane.LOW)
        val last = schedule(2, PriorityCgiDispatcher.Lane.LOW)
        schedule(3, PriorityCgiDispatcher.Lane.HIGH).cancelAndJoin()
        val next = schedule(4, PriorityCgiDispatcher.Lane.HIGH)
        gate.complete(Unit)
        joinAll(first, last, next)
        assertEquals(listOf(1, 4, 2), order)
    }

    @Test
    fun discoveryFiltersUnrelatedServersAndStaleNetworks() {
        val local = byteArrayOf(-64, -88, 54, 2)
        assertTrue(sameSubnet(local, 24, "192.168.54.1"))
        assertFalse(sameSubnet(local, 24, "192.168.1.1"))
        assertFalse(sameSubnet(local, 24, "host"))
        assertFalse(isCameraDescription("<manufacturer>NAS</manufacturer>MediaServer:1"))
        assertTrue(isCameraDescription("<manufacturer>Panasonic</manufacturer>ContentDirectory:1"))
    }

    @Test
    fun mediaCacheStoreRoundTripAndCorruptJson() {
        val cameraId = "unit-test-media-cache-roundtrip"
        val photo = MediaItem(
            objectId = "img-001",
            title = "P1000001.JPG",
            dateTime = "2026-04-01 10:00:00",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.RAW_JPEG,
            rating = 3,
            isProtected = false,
            jpegSizeBytes = 5_000_000L,
            rawSizeBytes = 24_000_000L,
            thumbUrl = "http://cam/thumb1.jpg",
            jpegUrl = "http://cam/p1.jpg",
            rawUrl = "http://cam/p1.rw2",
            cameraKey = cameraId
        )
        val video = MediaItem(
            objectId = "vid-002",
            title = "P1000002.MP4",
            dateTime = "2026-04-01 12:34:56",
            slot = SdSlot.SLOT_2,
            kind = MediaKind.MP4,
            rating = 5,
            isProtected = true,
            videoSizeBytes = 150_000_000L,
            durationSec = 125,
            thumbUrl = "http://cam/thumb2.jpg",
            videoUrl = "http://cam/orig.mp4",
            videoStreamUrl = "http://cam/proxy.mp4",
            cameraKey = cameraId
        )
        val cache = PersistedMediaCache(
            cachedAtEpochMs = 1_700_000_000_000L,
            hasDualSlots = true,
            slot1 = listOf(photo.toCachedEntry()),
            slot2 = listOf(video.toCachedEntry())
        )
        MediaCacheStore.save(cameraId, cache)

        val loaded = assertNotNull(MediaCacheStore.load(cameraId))
        assertEquals(1_700_000_000_000L, loaded.cachedAtEpochMs)
        assertTrue(loaded.hasDualSlots)
        assertEquals(1, loaded.slot1.size)
        assertEquals(1, loaded.slot2.size)

        val restoredPhoto = loaded.slot1.single().toMediaItem(cameraKey = cameraId)
        assertEquals(photo.objectId, restoredPhoto.objectId)
        assertEquals(photo.slot, restoredPhoto.slot)
        assertEquals(photo.kind, restoredPhoto.kind)
        assertEquals(photo.rating, restoredPhoto.rating)
        assertEquals(photo.isProtected, restoredPhoto.isProtected)

        val restoredVideo = loaded.slot2.single().toMediaItem(cameraKey = cameraId)
        assertEquals(video.objectId, restoredVideo.objectId)
        assertEquals(video.slot, restoredVideo.slot)
        assertEquals(video.kind, restoredVideo.kind)
        assertEquals(video.durationSec, restoredVideo.durationSec)
        assertEquals(video.videoStreamUrl, restoredVideo.videoStreamUrl)
        assertEquals(video.isProtected, restoredVideo.isProtected)
        assertEquals(video.rating, restoredVideo.rating)
        assertEquals(cameraId, restoredVideo.cameraKey)

        val corruptId = "unit-test-media-cache-corrupt"
        writeConfigText(MediaCacheStore.cacheFileName(corruptId), "{not valid json!!!")
        assertNull(MediaCacheStore.load(corruptId))
    }

    @Test
    fun savedCameraProfilePersistsNormalizedCameraIdAndSoftApOpenBackwardsCompatibly() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val legacyJson = """{"cameras":[{"id":"cam1","nickname":"GH5","ssid":"GH5-123456","bleMac":"AA:BB:CC:DD:EE:FF"}],"activeCameraId":"cam1"}"""
        val legacy = json.decodeFromString<SavedCamerasState>(legacyJson)
        val cam = legacy.cameras.single()
        assertEquals("", cam.normalizedCameraId)
        assertFalse(cam.softApOpen)

        val updated = legacy.copy(cameras = listOf(cam.copy(normalizedCameraId = "12345", softApOpen = true)))
        val roundTripped = json.decodeFromString<SavedCamerasState>(json.encodeToString(SavedCamerasState.serializer(), updated))
        assertEquals("12345", roundTripped.cameras.single().normalizedCameraId)
        assertTrue(roundTripped.cameras.single().softApOpen)
    }
}
