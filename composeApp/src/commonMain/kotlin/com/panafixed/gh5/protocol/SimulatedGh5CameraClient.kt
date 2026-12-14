package com.panafixed.gh5.protocol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

/**
 * High-fidelity DC-GH5 simulator for offline development, UI verification,
 * and testing connection/transfer/live-view workflows without a physical camera.
 */
class SimulatedGh5CameraClient : CameraClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _connectionState = MutableStateFlow(ConnectionPipelineState())
    override val connectionState: StateFlow<ConnectionPipelineState> = _connectionState.asStateFlow()

    private val _cameraStatus = MutableStateFlow(CameraStatus())
    override val cameraStatus: StateFlow<CameraStatus> = _cameraStatus.asStateFlow()

    private val _exposureSettings = MutableStateFlow(ExposureSettings())
    override val exposureSettings: StateFlow<ExposureSettings> = _exposureSettings.asStateFlow()

    private val _liveViewFrame = MutableStateFlow<LiveViewFrame?>(null)
    override val liveViewFrame: StateFlow<LiveViewFrame?> = _liveViewFrame.asStateFlow()

    private val _videoPlaybackState = MutableStateFlow(UdpVideoPlaybackState())
    override val videoPlaybackState: StateFlow<UdpVideoPlaybackState> = _videoPlaybackState.asStateFlow()

    private val _mediaItems = MutableStateFlow<List<MediaItem>>(emptyList())
    override val mediaItems: StateFlow<List<MediaItem>> = _mediaItems.asStateFlow()

    private val _isLoadingMedia = MutableStateFlow(false)
    override val isLoadingMedia: StateFlow<Boolean> = _isLoadingMedia.asStateFlow()

    override val isShowingCachedMedia: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
    override val mediaCacheUpdatedEpochMs: StateFlow<Long?> = MutableStateFlow<Long?>(null).asStateFlow()

    private val _transferQueue = MutableStateFlow<List<TransferTask>>(emptyList())
    override val transferQueue: StateFlow<List<TransferTask>> = _transferQueue.asStateFlow()

    private val _logs = MutableStateFlow<List<ProtocolLogEntry>>(emptyList())
    override val logs: StateFlow<List<ProtocolLogEntry>> = _logs.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var liveViewJob: Job? = null
    private var videoPlaybackJob: Job? = null
    private var recTimerJob: Job? = null
    private var transferWorkerJob: Job? = null
    private var logSeq = 0L

    private val slot1SampleMedia = listOf(
        MediaItem(
            objectId = "1001",
            title = "P1040812",
            dateTime = "2026-12-13 09:14:22",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.RAW_JPEG,
            rating = 5,
            isProtected = true,
            jpegSizeBytes = 9_450_000L,
            rawSizeBytes = 24_800_000L,
            resolution = "5184x3888",
            jpegUrl = "http://192.168.54.1:50001/DO1001.JPG",
            rawUrl = "http://192.168.54.1:50001/DO1001.RW2",
            iso = "ISO 400",
            aperture = "F2.8",
            shutterSpeed = "1/250"
        ),
        MediaItem(
            objectId = "1002",
            title = "P1040813",
            dateTime = "2026-12-13 09:15:04",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.RAW_JPEG,
            rating = 4,
            jpegSizeBytes = 8_920_000L,
            rawSizeBytes = 24_150_000L,
            resolution = "5184x3888",
            jpegUrl = "http://192.168.54.1:50001/DO1002.JPG",
            rawUrl = "http://192.168.54.1:50001/DO1002.RW2",
            iso = "ISO 200",
            aperture = "F4.0",
            shutterSpeed = "1/500"
        ),
        MediaItem(
            objectId = "1003",
            title = "P1040814",
            dateTime = "2026-12-13 09:18:49",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.MOV,
            rating = 5,
            videoSizeBytes = 148_500_000L,
            durationSec = 24,
            resolution = "4096x2160 24p 10-bit 4:2:2",
            videoUrl = "http://192.168.54.1:50001/DO1003.MOV",
            iso = "ISO 400",
            aperture = "F2.8",
            shutterSpeed = "180d"
        ),
        MediaItem(
            objectId = "1004",
            title = "P1040815",
            dateTime = "2026-12-13 09:22:10",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.JPEG,
            rating = 0,
            jpegSizeBytes = 7_640_000L,
            resolution = "5184x3888",
            jpegUrl = "http://192.168.54.1:50001/DO1004.JPG",
            iso = "ISO 800",
            aperture = "F2.8",
            shutterSpeed = "1/125"
        ),
        MediaItem(
            objectId = "1005",
            title = "P1040816",
            dateTime = "2026-12-13 09:26:31",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.RAW,
            rating = 3,
            rawSizeBytes = 25_200_000L,
            resolution = "5184x3888",
            rawUrl = "http://192.168.54.1:50001/DO1005.RW2",
            iso = "ISO 1600",
            aperture = "F2.8",
            shutterSpeed = "1/60"
        ),
        MediaItem(
            objectId = "1006",
            title = "P1040817",
            dateTime = "2026-12-13 09:31:05",
            slot = SdSlot.SLOT_1,
            kind = MediaKind.MP4,
            rating = 0,
            videoSizeBytes = 64_200_000L,
            durationSec = 18,
            resolution = "3840x2160 60p",
            videoUrl = "http://192.168.54.1:50001/DO1006.MP4",
            iso = "ISO 400",
            aperture = "F3.5",
            shutterSpeed = "1/120"
        )
    )

    private val slot2SampleMedia = listOf(
        MediaItem(
            objectId = "2001",
            title = "P2010041",
            dateTime = "2026-12-12 17:44:12",
            slot = SdSlot.SLOT_2,
            kind = MediaKind.RAW_JPEG,
            rating = 5,
            isProtected = true,
            jpegSizeBytes = 9_100_000L,
            rawSizeBytes = 24_600_000L,
            resolution = "5184x3888",
            jpegUrl = "http://192.168.54.1:50001/DO2001.JPG",
            rawUrl = "http://192.168.54.1:50001/DO2001.RW2",
            iso = "ISO 200",
            aperture = "F5.6",
            shutterSpeed = "1/320"
        ),
        MediaItem(
            objectId = "2002",
            title = "P2010042",
            dateTime = "2026-12-12 18:02:55",
            slot = SdSlot.SLOT_2,
            kind = MediaKind.MOV,
            rating = 4,
            videoSizeBytes = 212_000_000L,
            durationSec = 36,
            resolution = "4096x2160 24p V-Log L",
            videoUrl = "http://192.168.54.1:50001/DO2002.MOV",
            iso = "ISO 400",
            aperture = "F2.8",
            shutterSpeed = "180d"
        )
    )

    override suspend fun connectDirectIp(ip: String, label: String) {
        connectSimulator()
    }

    override suspend fun connectSimulator() {
        val start = System.currentTimeMillis()
        val steps = listOf(
            ConnectionPhase.BLE_SCANNING to "Found DC-GH5 (0x003A, state=sleep_pow_on_fast)",
            ConnectionPhase.BLE_HANDOVER to "Wrote client UUID, decoded SoftAP creds, triggered action=3",
            ConnectionPhase.WIFI_CONNECTING to "Bound process to GH5-SIM-5GHz (192.168.54.1)",
            ConnectionPhase.SSDP_DISCOVERING to "SSDP M-SEARCH MediaServer:1 -> 192.168.54.1:60606",
            ConnectionPhase.SESSION_AUTH to "cam.cgi?mode=accctrl&type=req_acc -> ok,DC-GH5",
            ConnectionPhase.SYNCING_STATE to "Loaded capability, allmenu, curmenu, dual SD slot counts"
        )

        for ((phase, detail) in steps) {
            _connectionState.value = ConnectionPipelineState(
                phase = phase,
                cameraName = "LUMIX DC-GH5 (Simulator)",
                cameraIp = "192.168.54.1",
                ssid = "GH5-SIM-5GHz",
                detail = detail,
                elapsedMs = System.currentTimeMillis() - start,
                isSimulator = true
            )
            appendLog(LogLayer.SIM, "${phase.label}: $detail", latencyMs = 180L)
            delay(220L)
        }

        _cameraStatus.value = CameraStatus(
            modelName = "DC-GH5",
            batteryBars = 3,
            hasDualSlots = true,
            activeSlot = SdSlot.BOTH,
            slot1Count = slot1SampleMedia.size,
            slot1RemainShots = 1420,
            slot2Count = slot2SampleMedia.size,
            slot2RemainShots = 2180,
            cameraMode = "M"
        )
        _mediaItems.value = slot1SampleMedia + slot2SampleMedia
        _connectionState.value = ConnectionPipelineState(
            phase = ConnectionPhase.READY,
            cameraName = "LUMIX DC-GH5 (Simulator)",
            cameraIp = "192.168.54.1",
            ssid = "GH5-SIM-5GHz",
            detail = "Connected • Slot 1 (${slot1SampleMedia.size} items) & Slot 2 (${slot2SampleMedia.size} items)",
            elapsedMs = System.currentTimeMillis() - start,
            isSimulator = true
        )
    }

    override suspend fun disconnect() {
        liveViewJob?.cancel()
        videoPlaybackJob?.cancel()
        recTimerJob?.cancel()
        _liveViewFrame.value = null
        _videoPlaybackState.value = UdpVideoPlaybackState()
        _connectionState.value = ConnectionPipelineState()
        appendLog(LogLayer.SIM, "Disconnected from DC-GH5 Simulator")
    }

    override suspend fun refreshMedia(slot: SdSlot, forceRefresh: Boolean) {
        appendLog(LogLayer.DLNA, "ContentDirectory:1#Browse (${slot.label}) -> 200 OK", latencyMs = 42L)
        _cameraStatus.update { it.copy(activeSlot = slot) }
        _mediaItems.value = when (slot) {
            SdSlot.BOTH -> slot1SampleMedia + slot2SampleMedia
            SdSlot.SLOT_1 -> slot1SampleMedia
            SdSlot.SLOT_2 -> slot2SampleMedia
        }
    }

    override fun enqueueDownload(
        items: List<MediaItem>,
        variant: DownloadVariant,
        exportPreset: ExportPreset,
        keepOriginal: Boolean,
        trimStartMs: Long?,
        trimEndMs: Long?,
        keepFullQualityClip: Boolean
    ) {
        val newTasks = items.mapNotNull { item ->
            val total = when (variant) {
                DownloadVariant.JPEG -> item.jpegSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
                DownloadVariant.RAW -> item.rawSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
                DownloadVariant.VIDEO -> item.videoSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
                DownloadVariant.BOTH_RAW_AND_JPEG -> item.primarySizeBytes
            }
            if (total <= 0L) return@mapNotNull null
            val isVideoTask = variant == DownloadVariant.VIDEO || item.isVideo
            TransferTask(
                id = "${item.objectId}-${variant.name}-${System.currentTimeMillis()}-${Random.nextInt(1000)}",
                mediaItem = item,
                variant = variant,
                exportPreset = exportPreset,
                keepOriginal = keepOriginal,
                keepFullQualityClip = keepFullQualityClip && isVideoTask,
                status = TransferStatus.QUEUED,
                totalBytes = total,
                trimStartMs = trimStartMs.takeIf { isVideoTask },
                trimEndMs = trimEndMs.takeIf { isVideoTask }
            )
        }
        if (newTasks.isEmpty()) return
        _transferQueue.update { it + newTasks }
        appendLog(LogLayer.TRANSFER, "Queued ${newTasks.size} file(s) [${variant.label}, ${exportPreset.shortLabel}]")
        ensureTransferWorkerRunning()
    }

    override fun pauseTransfer(taskId: String) {
        _transferQueue.update { list ->
            list.map { if (it.id == taskId && (it.status == TransferStatus.QUEUED || it.status == TransferStatus.DOWNLOADING)) it.copy(status = TransferStatus.PAUSED, speedBytesPerSec = 0L) else it }
        }
    }

    override fun resumeTransfer(taskId: String) {
        _transferQueue.update { list ->
            list.map { if (it.id == taskId && it.status == TransferStatus.PAUSED) it.copy(status = TransferStatus.QUEUED) else it }
        }
        ensureTransferWorkerRunning()
    }

    override fun retryTransfer(taskId: String) {
        _transferQueue.update { list ->
            list.map { if (it.id == taskId && it.status == TransferStatus.FAILED) it.copy(status = TransferStatus.QUEUED, bytesTransferred = 0L, errorMessage = null) else it }
        }
        ensureTransferWorkerRunning()
    }

    override fun clearCompletedTransfers() {
        _transferQueue.update { list -> list.filterNot { it.status == TransferStatus.COMPLETED } }
    }

    private fun ensureTransferWorkerRunning() {
        if (transferWorkerJob?.isActive == true) return
        transferWorkerJob = scope.launch {
            while (isActive) {
                val next = _transferQueue.value.firstOrNull { it.status == TransferStatus.QUEUED } ?: break
                _transferQueue.update { list ->
                    list.map { if (it.id == next.id) it.copy(status = TransferStatus.DOWNLOADING) else it }
                }
                appendLog(LogLayer.TRANSFER, "GET ${next.mediaItem.title} (${next.variant.label})")

                val chunkBytes = 1_450_000L // ~14.5 MB/s simulated 5 GHz Wi-Fi throughput
                while (isActive) {
                    delay(100L)
                    val current = _transferQueue.value.firstOrNull { it.id == next.id } ?: break
                    if (current.status != TransferStatus.DOWNLOADING) break
                    val updatedBytes = (current.bytesTransferred + chunkBytes).coerceAtMost(current.totalBytes)
                    val downloaded = updatedBytes >= current.totalBytes
                    val needsCompress = current.exportPreset != ExportPreset.ORIGINAL_ONLY ||
                        (current.mediaItem.isVideo && current.hasTrim)
                    _transferQueue.update { list ->
                        list.map {
                            if (it.id == next.id) {
                                it.copy(
                                    bytesTransferred = updatedBytes,
                                    speedBytesPerSec = if (downloaded) 0L else chunkBytes * 10L,
                                    status = when {
                                        !downloaded -> TransferStatus.DOWNLOADING
                                        needsCompress -> TransferStatus.COMPRESSING
                                        else -> TransferStatus.COMPLETED
                                    },
                                    savedPath = if (downloaded && (!needsCompress || current.keepOriginal)) {
                                        val simPath = simulatorOutputFilePath("${next.mediaItem.title}.orig")
                                        writePlaceholderFile(simPath, "Simulated ${next.mediaItem.title}")
                                        simPath
                                    } else null
                                )
                            } else it
                        }
                    }
                    if (downloaded) {
                        if (needsCompress) {
                            appendLog(LogLayer.TRANSFER, "Compressing ${next.mediaItem.title} (${current.exportPreset.label})…")
                            delay(550L)
                            val targetLimit = current.exportPreset.maxBytes ?: (current.totalBytes / 4)
                            val compressedBytes = if (next.mediaItem.isVideo) {
                                (targetLimit * 78L / 100L).coerceAtMost(current.totalBytes)
                            } else {
                                (current.totalBytes * 18L / 100L).coerceAtMost(minOf(2_400_000L, targetLimit))
                            }
                            val suffix = if (current.hasTrim && current.exportPreset == ExportPreset.ORIGINAL_ONLY) {
                                "trimmed"
                            } else {
                                current.exportPreset.name.lowercase()
                            }
                            val compPath = simulatorOutputFilePath("${next.mediaItem.title}_$suffix")
                            writePlaceholderFile(compPath, "Simulated compressed ${next.mediaItem.title}")
                            val extra = if (current.keepFullQualityClip) simulatorOutputFilePath("${next.id}_trimmed").also {
                                writePlaceholderFile(it, "Simulated full-quality clip")
                            } else null
                            _transferQueue.update { list ->
                                list.map {
                                    if (it.id == next.id) {
                                        it.copy(
                                            status = TransferStatus.COMPLETED,
                                            compressedSizeBytes = compressedBytes,
                                            clipPath = extra,
                                            clipSizeBytes = extra?.let {
                                                val duration = (current.mediaItem.durationSec ?: 1).coerceAtLeast(1) * 1000L
                                                current.totalBytes * ((current.trimEndMs ?: duration) - (current.trimStartMs ?: 0L)) / duration
                                            },
                                            compressedPath = compPath
                                        )
                                    } else it
                                }
                            }
                        }
                        appendLog(LogLayer.TRANSFER, "Completed ${next.mediaItem.title}", latencyMs = 95L)
                        break
                    }
                }
            }
        }
    }

    override suspend fun setRating(item: MediaItem, rating: Int) {
        _mediaItems.update { list -> list.map { if (it.objectId == item.objectId) it.copy(rating = rating) else it } }
        appendLog(LogLayer.CGI, "cam.cgi?mode=editcmd&type=rating&value=$rating (${item.title})", latencyMs = 24L)
    }

    override suspend fun toggleProtect(item: MediaItem) {
        val next = !item.isProtected
        _mediaItems.update { list -> list.map { if (it.objectId == item.objectId) it.copy(isProtected = next) else it } }
        appendLog(LogLayer.CGI, "cam.cgi?mode=editcmd&type=${if (next) "protecton" else "protectoff"} (${item.title})", latencyMs = 21L)
    }

    override suspend fun deleteItems(items: List<MediaItem>) {
        val ids = items.map { it.objectId }.toSet()
        _mediaItems.update { list -> list.filterNot { it.objectId in ids } }
        appendLog(LogLayer.CGI, "cam.cgi?mode=delcmd&type=delete&value=${items.size}", latencyMs = 64L)
    }

    override suspend fun startLiveView() {
        if (liveViewJob?.isActive == true) return
        appendLog(LogLayer.UDP, "cam.cgi?mode=startstream&value=49152 -> ok")
        liveViewJob = scope.launch {
            var frame = 1L
            while (isActive) {
                val bins = List(24) { idx ->
                    val center = 11.0
                    val dist = abs(idx - center)
                    ((1.0 - (dist / 14.0)) * 85 + Random.nextInt(5, 22)).toInt().coerceIn(8, 100)
                }
                _liveViewFrame.value = LiveViewFrame(
                    frameNumber = frame++,
                    pts45k = frame * 1500L,
                    afBoxes = listOf(AfBox(420, 410, 160, 180, isFocused = true)),
                    histogramBins = bins,
                    audioLeftDb = -18 + Random.nextInt(-4, 5),
                    audioRightDb = -19 + Random.nextInt(-4, 5)
                )
                delay(66L) // ~15fps smooth UI telemetry tick in simulator
            }
        }
    }

    override suspend fun stopLiveView() {
        liveViewJob?.cancel()
        _liveViewFrame.value = null
        appendLog(LogLayer.UDP, "cam.cgi?mode=stopstream -> ok")
    }

    override suspend fun startVideoPlayback(item: MediaItem) {
        stopVideoPlayback()
        val durationMs = ((item.durationSec ?: 15).coerceAtLeast(1)) * 1000L
        _videoPlaybackState.value = UdpVideoPlaybackState(
            objectId = item.objectId,
            isLoading = false,
            isPlaying = true,
            positionMs = 0L,
            durationMs = durationMs
        )
        appendLog(LogLayer.UDP, "playcmd setplayscene+start (${item.title}, ${durationMs}ms)")
        videoPlaybackJob = scope.launch {
            while (isActive) {
                delay(200L)
                val current = _videoPlaybackState.value
                if (!current.isPlaying) continue
                val nextPos = (current.positionMs + 200L).coerceAtMost(current.durationMs)
                val stillPlaying = nextPos < current.durationMs
                _videoPlaybackState.update { it.copy(positionMs = nextPos, isPlaying = stillPlaying) }
            }
        }
    }

    override suspend fun toggleVideoPlaybackPause() {
        val current = _videoPlaybackState.value
        if (current.objectId == null) return
        val nextPlaying = !current.isPlaying
        _videoPlaybackState.update { it.copy(isPlaying = nextPlaying) }
        appendLog(
            LogLayer.CGI,
            if (nextPlaying) "cam.cgi?mode=playcmd&type=restart&value=${current.positionMs}&value2=play -> ok"
            else "cam.cgi?mode=playcmd&type=pause -> ok"
        )
    }

    override suspend fun seekVideoPlayback(positionMs: Long, pauseAfterSeek: Boolean) {
        val current = _videoPlaybackState.value
        if (current.objectId == null) return
        val clamped = positionMs.coerceIn(0L, current.durationMs.coerceAtLeast(0L))
        _videoPlaybackState.update { it.copy(positionMs = clamped, isPlaying = !pauseAfterSeek) }
        appendLog(LogLayer.CGI, "cam.cgi?mode=playcmd&type=restart&value=$clamped&value2=play -> ok")
    }

    override suspend fun stopVideoPlayback() {
        videoPlaybackJob?.cancel()
        videoPlaybackJob = null
        if (_videoPlaybackState.value.objectId != null) {
            appendLog(LogLayer.CGI, "cam.cgi?mode=playcmd&type=stop -> ok")
        }
        _videoPlaybackState.value = UdpVideoPlaybackState()
    }

    override suspend fun triggerShutterCapture() {
        appendLog(LogLayer.CGI, "cam.cgi?mode=camcmd&value=capture -> ok", latencyMs = 110L)
        _cameraStatus.update { it.copy(slot1RemainShots = (it.slot1RemainShots - 1).coerceAtLeast(0)) }
    }

    override suspend fun startBulb() {
        _cameraStatus.update { it.copy(isBulbActive = true) }
        appendLog(LogLayer.CGI, "cam.cgi?mode=camcmd&value=capture (Bulb started)")
    }

    override suspend fun stopBulb() {
        _cameraStatus.update { it.copy(isBulbActive = false) }
        appendLog(LogLayer.CGI, "cam.cgi?mode=camcmd&value=capture_cancel (Bulb ended)")
    }

    override suspend fun toggleVideoRecording() {
        val nextRec = !_cameraStatus.value.isRecording
        recTimerJob?.cancel()
        _cameraStatus.update { it.copy(isRecording = nextRec, recordingElapsedSec = 0) }
        appendLog(LogLayer.CGI, "cam.cgi?mode=camcmd&value=${if (nextRec) "video_recstart" else "video_recstop"} -> ok")
        if (nextRec) {
            recTimerJob = scope.launch {
                while (isActive) {
                    delay(1000L)
                    _cameraStatus.update { it.copy(recordingElapsedSec = it.recordingElapsedSec + 1) }
                }
            }
        }
    }

    override suspend fun touchAf(xPerMille: Int, yPerMille: Int) {
        _liveViewFrame.update { current ->
            (current ?: LiveViewFrame()).copy(
                afBoxes = listOf(
                    AfBox(
                        xPerMille = (xPerMille - 80).coerceIn(0, 840),
                        yPerMille = (yPerMille - 80).coerceIn(0, 840),
                        widthPerMille = 160,
                        heightPerMille = 160,
                        isFocused = true
                    )
                )
            )
        }
        appendLog(LogLayer.CGI, "cam.cgi?mode=camctrl&type=touchaf&value=$xPerMille/$yPerMille -> ok", latencyMs = 38L)
    }

    override suspend fun stepManualFocus(direction: String) {
        appendLog(LogLayer.CGI, "cam.cgi?mode=camctrl&type=focus&value=$direction -> ok", latencyMs = 19L)
    }

    override suspend fun updateExposure(transform: (ExposureSettings) -> ExposureSettings) {
        val updated = transform(_exposureSettings.value)
        _exposureSettings.value = updated
        appendLog(
            LogLayer.CGI,
            "setsetting -> ${updated.aperture} | ${updated.shutterSpeed} | ISO ${updated.iso} | ${updated.photoStyle}",
            latencyMs = 28L
        )
    }

    override suspend fun syncTimeAndGps() {
        appendLog(LogLayer.BLE, "Synced Time (10B LE) & GPS (16B LE) to GH5", latencyMs = 34L)
    }

    override fun clearLogs() {
        _logs.value = emptyList()
    }

    override fun clearError() {
        _lastError.value = null
    }

    private fun appendLog(layer: LogLayer, message: String, latencyMs: Long? = null, isError: Boolean = false) {
        val seq = ++logSeq
        val sec = (System.currentTimeMillis() / 1000) % 60
        val min = (System.currentTimeMillis() / 60000) % 60
        val ts = "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
        _logs.update { current ->
            (listOf(ProtocolLogEntry(seq, ts, layer, message, latencyMs, isError)) + current).take(200)
        }
    }
}
