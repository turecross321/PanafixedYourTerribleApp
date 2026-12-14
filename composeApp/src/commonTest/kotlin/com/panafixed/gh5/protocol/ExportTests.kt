package com.panafixed.gh5.protocol

import kotlinx.serialization.json.Json
import kotlin.test.*

class ExportTests {
    private val video = MediaItem("1", "video.mp4", "today", SdSlot.SLOT_1, MediaKind.MP4,
        videoSizeBytes = 120_000_000L, videoUrl = "http://camera/video.mp4", cameraKey = "camera-a")
    private val task = TransferTask("task", video, DownloadVariant.VIDEO, ExportPreset.custom(8),
        bytesTransferred = video.videoSizeBytes, totalBytes = video.videoSizeBytes)

    @Test fun customLimitsArePerFileAndDoNotChangePresets() {
        assertEquals(8_000_000L, task.exportPreset.maxBytes)
        assertEquals(12_000_000L, ExportPreset.custom(12).maxBytes)
        assertEquals(8_000_000L, task.exportPreset.maxBytes)
        assertFailsWith<IllegalArgumentException> { ExportPreset.custom(0) }
        assertEquals(19_000_000L, ExportPreset.DISCORD_20MB.maxBytes)
    }

    @Test fun progressFinishesOnlyWhenPublished() {
        for (status in TransferStatus.entries) {
            val current = task.copy(status = status)
            assertEquals(status == TransferStatus.COMPLETED, current.progress == 1f)
            assertEquals(status in listOf(TransferStatus.COMPRESSING, TransferStatus.SAVING), current.processing)
        }
    }

    @Test fun repeatedCopiesRetainTheirOwnSizesAndQuality() {
        val both = task.copy(status = TransferStatus.COMPLETED, savedPath = "original",
            compressedPath = "small", compressedSizeBytes = 7_000_000L)
        val again = both.copy(savedPath = null, compressedPath = "smaller", compressedSizeBytes = 4_000_000L, trimEndMs = 8000)
        val copies = both.copies() + again.copies()
        assertEquals(listOf(120_000_000L, 7_000_000L, 4_000_000L), copies.map { it.bytes })
        assertEquals(listOf(false, true, true), copies.map { it.compressed })
        assertTrue(copies.last().trimmed)
        val history = mapOf(video.exportKey() to copies)
        assertEquals(history, Json.decodeFromString<Map<String, List<ExportCopy>>>(Json.encodeToString(history)))
        assertNotEquals(video.exportKey(), video.copy(cameraKey = "camera-b").exportKey())
        assertTrue(both.copy(status = TransferStatus.SAVING).copies().isEmpty())
    }

    @Test fun clipAndWholeVideoAreIndependent() {
        for (whole in listOf(false, true)) for (clip in listOf(false, true)) {
            val request = video.downloadTasks(DownloadVariant.VIDEO, ExportPreset.custom(10),
                whole, 1000, 4000, clip).single()
            assertEquals(whole, request.keepOriginal)
            assertEquals(clip, request.keepFullQualityClip)
            val copies = request.copy(status = TransferStatus.COMPLETED,
                savedPath = "whole".takeIf { whole },
                compressedPath = "small", compressedSizeBytes = 1_000_000L,
                clipPath = "clip".takeIf { clip }, clipSizeBytes = 20_000_000L).copies()
            assertEquals(whole, copies.any { !it.trimmed && !it.compressed })
            assertEquals(clip, copies.any { it.trimmed && !it.compressed })
            assertEquals(1, copies.count { it.trimmed && it.compressed })
        }
        assertFalse(video.downloadTasks(DownloadVariant.VIDEO, ExportPreset.ORIGINAL_ONLY,
            false, 1000, 4000, true).single().keepFullQualityClip)
    }
}
