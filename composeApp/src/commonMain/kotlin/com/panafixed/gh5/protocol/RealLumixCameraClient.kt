package com.panafixed.gh5.protocol

import com.panafixed.gh5.protocol.LumixXmlParsers.extractResultCode
import com.panafixed.gh5.protocol.LumixXmlParsers.extractTagValue
import com.panafixed.gh5.protocol.PriorityCgiDispatcher.Lane
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.*
import io.ktor.http.content.ByteArrayContent
import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.BoundDatagramSocket
import io.ktor.network.sockets.InetSocketAddress
import io.ktor.network.sockets.aSocket
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.io.IOException
import kotlinx.io.readByteArray
import kotlin.concurrent.Volatile
import kotlin.math.ln
import kotlin.math.round
import kotlin.time.TimeSource

internal fun cameraHttp(transfer: Boolean) = HttpClient(CIO) {
    followRedirects = false
    val timeout = if (transfer) HttpTimeoutConfig.INFINITE_TIMEOUT_MS else 4_000L
    engine {
        // CIO only returns GET sockets to its keep-alive pool when pipelining is enabled.
        // A depth of one avoids sending overlapping requests to the camera.
        pipelining = true
        requestTimeout = timeout
        endpoint.apply {
            keepAliveTime = 30_000L
            connectAttempts = 1
            maxConnectionsPerRoute = if (transfer) 4 else 1
            pipelineMaxSize = 1
        }
    }
    install(HttpTimeout) {
        connectTimeoutMillis = if (transfer) 5_000L else 3_000L
        requestTimeoutMillis = if (transfer) timeout else 10_000L
        socketTimeoutMillis = if (transfer) 15_000L else 8_000L
    }
}

internal fun cameraSoapHttp() = HttpClient(CIO) {
    followRedirects = false
    engine {
        pipelining = false
        requestTimeout = 12_000L
        endpoint.apply {
            keepAliveTime = 5_000L
            connectAttempts = 1
            maxConnectionsPerRoute = 1
        }
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 3_000L
        requestTimeoutMillis = 12_000L
        socketTimeoutMillis = 10_000L
    }
}

private class CameraError(val code: String) : IllegalStateException(when (code) {
    "err_critical" -> "Camera rejected the command ($code): it may still be starting up, in a restricted remote-wakeup state, or unable to switch to that mode. Turn the camera's physical power switch ON or wait a moment and retry."
    "err_busy" -> "Camera is busy processing another operation ($code). Wait a moment and retry."
    "err_reject" -> "Camera rejected the command ($code). Check the camera's current mode or state and retry."
    "err_param" -> "Camera rejected the command parameters ($code) as invalid or unsupported in the current mode."
    "err_non_support" -> "This feature or setting is not supported by the camera in its current mode ($code)."
    "err_noremain" -> "SD card is full or has no remaining capacity ($code). Free up space or insert another card."
    "err_sdcard_write_protected" -> "SD card is write-protected ($code). Unlock the physical write-protect switch on the card."
    "err_unsuitable_app" -> "This camera requires LUMIX Sync ($code)."
    "err_user_refused" -> "Access refused on camera ($code). Approve the connection request on the camera screen."
    "err_others_requesting" -> "Another device is requesting access to the camera ($code). Disconnect other devices and retry."
    "wifi_reset" -> "Camera restarted Wi-Fi ($code). Reconnect to the camera's Wi-Fi network to continue."
    else -> "Camera returned $code"
})

private class SoapFaultError(
    val errorCode: String?,
    val errorDescription: String?,
    message: String
) : IllegalStateException(message)

private val CONTENT_RANGE_TOTAL_REGEX = Regex("""bytes\s+\d+-\d+/(\d+)""", RegexOption.IGNORE_CASE)

internal fun parseLensSummary(raw: String): String? {
    val parts = raw.trim().split(',').map { it.trim() }
    if (parts.isEmpty() || !parts[0].equals("ok", ignoreCase = true)) return null
    val (minFocal, maxFocal) = when {
        // Panasonic 13-field CSV (Z1/v.java): index 7 = focal_length_max, index 8 = focal_length_min
        parts.size >= 9 -> parts[8].toIntOrNull() to parts[7].toIntOrNull()
        // Shorter 5-field CSV fallback: index 3 = minFocalMm, index 4 = maxFocalMm
        parts.size >= 5 -> parts[3].toIntOrNull() to parts[4].toIntOrNull()
        else -> return null
    }
    if (minFocal == null || maxFocal == null) return null
    if (minFocal !in 4..1200 || maxFocal !in minFocal..1200) return null
    return if (minFocal == maxFocal) "${minFocal}mm" else "${minFocal}–${maxFocal}mm"
}

class RealLumixCameraClient() : CameraClient, AutoCloseable {
    @Deprecated("Downloads now stream to the platform media directory")
    constructor(@Suppress("UNUSED_PARAMETER") onSaveBytes: suspend (String, ByteArray) -> String) : this()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val controlHttp = cameraHttp(false)
    private val soapHttp = cameraSoapHttp()
    private val transferHttp = cameraHttp(true)
    private val cgi = PriorityCgiDispatcher()
    private val lifecycleLock = Mutex()
    private val mediaLock = Mutex()
    private val liveViewLock = Mutex()
    private val exposureLock = Mutex()
    private val focusLock = Mutex()
    private val captureLock = Mutex()
    private data class PendingThumbnailMetadata(val fileSizeBytes: Long?, val recDateTime: String?)

    private val metadataUpdateLock = Mutex()
    private val metadataProbePermits = Semaphore(2)
    private val probedMetadataUrls = mutableSetOf<String>()
    private val pendingThumbnailMetadata = mutableMapOf<String, PendingThumbnailMetadata>()
    private var probeParentJob: CompletableJob = SupervisorJob()
    private var flushMetadataJob: Job? = null
    private var persistMetadataJob: Job? = null
    private val thumbnails = ThumbnailCache(
        directory = thumbnailDirectory(),
        onMetadataNeeded = ::scheduleMetadataProbe
    ) { url ->
        try {
            transferHttp.prepareGet(url) {
                timeout { requestTimeoutMillis = 4_000L }
            }.execute { response ->
                if (!response.status.isSuccess()) return@execute null
                handleThumbnailHeaders(url, response.headers)
                if ((response.contentLength() ?: 0) > MAX_THUMBNAIL_BYTES) null
                else response.bodyAsChannel().readRemaining(MAX_THUMBNAIL_BYTES + 1L).readByteArray()
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            null
        }
    }
    private val transfers = MediaTransfers(scope, transferHttp, thumbnails, ::prepareDownload) {
        appendLog(LogLayer.TRANSFER, it, isError = true)
        _lastError.value = it
    }
    override val transferQueue = transfers.tasks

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

    private val _isShowingCachedMedia = MutableStateFlow(false)
    override val isShowingCachedMedia: StateFlow<Boolean> = _isShowingCachedMedia.asStateFlow()

    private val _mediaCacheUpdatedEpochMs = MutableStateFlow<Long?>(null)
    override val mediaCacheUpdatedEpochMs: StateFlow<Long?> = _mediaCacheUpdatedEpochMs.asStateFlow()

    private val slotCache = MutableStateFlow<Map<SdSlot, List<MediaItem>>>(emptyMap())

    private val _logs = MutableStateFlow<List<ProtocolLogEntry>>(emptyList())
    override val logs: StateFlow<List<ProtocolLogEntry>> = _logs.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private var activeIp: String? = null
    private var statePollJob: Job? = null
    private var liveViewJob: Job? = null
    private var videoPlaybackJob: Job? = null
    private var videoPlaybackSocket: BoundDatagramSocket? = null
    private var videoPlaybackPort: Int = 0
    private var activeVideoItem: MediaItem? = null
    private var videoAudioPlayer: PcmAudioPlayer? = null
    private var videoAudioChannel: Channel<ShortArray>? = null
    private var videoAudioJob: Job? = null
    private var videoStartPts45k: Long = 0L
    private var videoDurationMs: Long = 0L
    @kotlin.concurrent.Volatile private var videoSessionReachedEof: Boolean = false
    @kotlin.concurrent.Volatile private var videoFrameSeq: Long = 0L
    private data class PendingSeek(val positionMs: Long, val pauseAfterSeek: Boolean)
    @kotlin.concurrent.Volatile private var pendingSeek: PendingSeek? = null
    @kotlin.concurrent.Volatile private var awaitingPausedSeekFrame: Boolean = false
    @kotlin.concurrent.Volatile private var liveViewActionInFlight: Boolean = false
    private var handshake: Job? = null
    private var hydration: Job? = null
    private var capabilities: CameraCapabilities? = null
    private var currentHardwareSlot: SdSlot? = null
    @Volatile private var playmodeEnteredInSession: Boolean = false
    @Volatile private var rawSendEnabledInSession: Boolean = false
    private var cameraKey = ""
    private var persistentCacheKey: String = ""
    @Volatile private var session = Any()
    @Volatile private var mediaJob: Job? = null
    @Volatile private var revalidateJob: Job? = null
    @Volatile private var revalidateTargets: Set<SdSlot> = emptySet()
    @Volatile private var activeRefreshJob: Job? = null

    private fun cancelAllMediaBrowsing() {
        cancelBackgroundRevalidation()
        activeRefreshJob?.cancel()
        activeRefreshJob = null
        _isLoadingMedia.value = false
    }

    private suspend fun cancelAllMediaBrowsingAndJoin() {
        val prevRevalidate = revalidateJob
        revalidateJob = null
        revalidateTargets = emptySet()
        val prevRefresh = activeRefreshJob
        activeRefreshJob = null
        _isLoadingMedia.value = false
        prevRevalidate?.cancel()
        prevRefresh?.cancel()
        prevRevalidate?.join()
        prevRefresh?.join()
    }

    private fun updateThumbnailSuppression() {
        val suppress = liveViewJob?.isActive == true ||
            videoPlaybackJob?.isActive == true ||
            _videoPlaybackState.value.objectId != null
        thumbnails.setNetworkSuppressed(suppress)
        if (suppress) {
            probeParentJob.cancel()
            probeParentJob = SupervisorJob()
        }
    }
    private var selector: SelectorManager? = null
    private val logSeq = MutableStateFlow(0L)

    private fun effectiveMediaKey(): String = persistentCacheKey.ifBlank { cameraKey }

    private fun resolveSlotTargets(slot: SdSlot, hasDualSlots: Boolean = _cameraStatus.value.hasDualSlots): Pair<SdSlot, List<SdSlot>> {
        val selected = if (hasDualSlots) slot else SdSlot.SLOT_1
        val targets = if (selected == SdSlot.BOTH) listOf(SdSlot.SLOT_1, SdSlot.SLOT_2) else listOf(selected)
        return selected to targets
    }

    private fun cancelBackgroundRevalidation() {
        revalidateJob?.cancel()
        revalidateJob = null
        revalidateTargets = emptySet()
        if (activeRefreshJob == null) _isLoadingMedia.value = false
    }

    private fun persistSlotCache() {
        val key = persistentCacheKey
        if (key.isBlank()) return
        val now = currentEpochMillis()
        val snapshot = slotCache.value
        MediaCacheStore.save(
            key,
            PersistedMediaCache(
                cachedAtEpochMs = now,
                hasDualSlots = _cameraStatus.value.hasDualSlots,
                slot1 = snapshot[SdSlot.SLOT_1]?.map { it.toCachedEntry() }.orEmpty(),
                slot2 = snapshot[SdSlot.SLOT_2]?.map { it.toCachedEntry() }.orEmpty()
            )
        )
        _mediaCacheUpdatedEpochMs.value = now
    }

    private fun scheduleDebouncedPersistSlotCache() {
        persistMetadataJob?.cancel()
        persistMetadataJob = scope.launch {
            delay(1_000L)
            metadataUpdateLock.withLock {
                persistSlotCache()
            }
        }
    }

    private fun MediaItem.originalMediaUrl(): String? =
        videoUrl?.takeIf { it.isNotBlank() }
            ?: jpegUrl?.takeIf { it.isNotBlank() }
            ?: rawUrl?.takeIf { it.isNotBlank() }

    private fun MediaItem.healStaleCachedSizes(): MediaItem {
        val healedVideo = if (videoSizeBytes in 1L..100_000L || videoSizeBytes == PANASONIC_DUMMY_SIZE_BYTES) 0L else videoSizeBytes
        val healedJpeg = if (jpegSizeBytes in 1L..25_000L || jpegSizeBytes == PANASONIC_DUMMY_SIZE_BYTES) 0L else jpegSizeBytes
        val healedRaw = if (rawSizeBytes == PANASONIC_DUMMY_SIZE_BYTES) 0L else rawSizeBytes
        return if (healedVideo != videoSizeBytes || healedJpeg != jpegSizeBytes || healedRaw != rawSizeBytes) {
            copy(jpegSizeBytes = healedJpeg, rawSizeBytes = healedRaw, videoSizeBytes = healedVideo)
        } else {
            this
        }
    }

    private fun MediaItem.withThumbnailMetadata(realSize: Long?, recDate: String?): MediaItem {
        var updated = this
        if (realSize != null && realSize > 0L && realSize != PANASONIC_DUMMY_SIZE_BYTES) {
            updated = when {
                updated.isVideo -> if (updated.videoSizeBytes != realSize) updated.copy(videoSizeBytes = realSize) else updated
                updated.kind == MediaKind.RAW || (updated.jpegUrl.isNullOrBlank() && !updated.rawUrl.isNullOrBlank()) ->
                    if (updated.rawSizeBytes != realSize) updated.copy(rawSizeBytes = realSize) else updated
                else -> {
                    val cleanRaw = if (updated.rawSizeBytes == PANASONIC_DUMMY_SIZE_BYTES) 0L else updated.rawSizeBytes
                    if (updated.jpegSizeBytes != realSize || updated.rawSizeBytes != cleanRaw) {
                        updated.copy(jpegSizeBytes = realSize, rawSizeBytes = cleanRaw)
                    } else {
                        updated
                    }
                }
            }
        }
        if (recDate != null && updated.dateTime.isBlank()) {
            updated = updated.copy(dateTime = recDate)
        }
        return updated
    }

    private fun preserveKnownMetadata(fresh: MediaItem, previous: MediaItem?): MediaItem {
        if (previous == null) return fresh
        val healedPrev = previous.healStaleCachedSizes()
        val jpeg = if (fresh.jpegSizeBytes == 0L && healedPrev.jpegSizeBytes > 0L) {
            healedPrev.jpegSizeBytes
        } else {
            fresh.jpegSizeBytes
        }
        val raw = if (fresh.rawSizeBytes == 0L && healedPrev.rawSizeBytes > 0L) {
            healedPrev.rawSizeBytes
        } else {
            fresh.rawSizeBytes
        }
        val video = if (fresh.videoSizeBytes == 0L && healedPrev.videoSizeBytes > 0L) {
            healedPrev.videoSizeBytes
        } else {
            fresh.videoSizeBytes
        }
        val date = fresh.dateTime.ifBlank { healedPrev.dateTime }
        return if (jpeg != fresh.jpegSizeBytes || raw != fresh.rawSizeBytes || video != fresh.videoSizeBytes || date != fresh.dateTime) {
            fresh.copy(jpegSizeBytes = jpeg, rawSizeBytes = raw, videoSizeBytes = video, dateTime = date)
        } else {
            fresh
        }
    }

    private fun handleThumbnailHeaders(url: String, headers: Headers) {
        // X-FILE_SIZE on DT/DL thumbnail URLs is the thumbnail's own byte size, not the original file's size.
        // Only extract X-REC_DATE_TIME here; real file sizes are probed from the original media URL.
        val recDate = headers["X-REC_DATE_TIME"]?.takeIf {
            it.isNotBlank() && !it.equals("0000-00-00T00:00:00", ignoreCase = true)
        }
        if (recDate != null) {
            applyThumbnailMetadata(url, realSize = null, recDate = recDate)
        }
    }

    private fun applyThumbnailMetadata(key: String, realSize: Long?, recDate: String?) {
        val token = session
        scope.launch {
            metadataUpdateLock.withLock {
                if (token !== session) return@withLock
                val existing = pendingThumbnailMetadata[key]
                pendingThumbnailMetadata[key] = PendingThumbnailMetadata(
                    fileSizeBytes = realSize ?: existing?.fileSizeBytes,
                    recDateTime = recDate ?: existing?.recDateTime
                )
                flushMetadataJob?.cancel()
                flushMetadataJob = scope.launch {
                    delay(200L)
                    flushPendingThumbnailMetadata(token)
                }
            }
        }
    }

    private suspend fun flushPendingThumbnailMetadata(token: Any) {
        var anyChanged = false
        metadataUpdateLock.withLock {
            if (token !== session || pendingThumbnailMetadata.isEmpty()) return@withLock
            val batch = pendingThumbnailMetadata.toMap()
            pendingThumbnailMetadata.clear()
            fun applyBatch(item: MediaItem): MediaItem {
                val thumbMeta = batch[item.thumbUrl] ?: batch[item.largeThumbUrl]
                val originalUrl = item.originalMediaUrl()
                val sizeMeta = originalUrl?.let { batch[item.objectId + "\u0000" + it] ?: batch[it] }
                val realSize = sizeMeta?.fileSizeBytes
                val recDate = thumbMeta?.recDateTime ?: sizeMeta?.recDateTime
                return if (realSize != null || recDate != null) {
                    item.withThumbnailMetadata(realSize, recDate)
                } else {
                    item
                }
            }
            slotCache.update { currentMap ->
                var mapChanged = false
                val nextMap = buildMap<SdSlot, List<MediaItem>>(currentMap.size) {
                    for ((slot, items) in currentMap) {
                        var slotChanged = false
                        val updated = items.map { item ->
                            val next = applyBatch(item)
                            if (next != item) slotChanged = true
                            next
                        }
                        if (slotChanged) {
                            mapChanged = true
                            put(slot, updated)
                        } else {
                            put(slot, items)
                        }
                    }
                }
                if (mapChanged) {
                    anyChanged = true
                    nextMap
                } else {
                    currentMap
                }
            }
            _mediaItems.update { current ->
                var listChanged = false
                val updated = current.map { item ->
                    val next = applyBatch(item)
                    if (next != item) listChanged = true
                    next
                }
                if (listChanged) {
                    anyChanged = true
                    updated
                } else {
                    current
                }
            }
        }
        if (anyChanged) {
            scheduleDebouncedPersistSlotCache()
        }
    }

    private fun scheduleMetadataProbe(item: MediaItem) {
        val originalUrl = item.originalMediaUrl()
        if (originalUrl.isNullOrBlank() || !connectionState.value.isConnected) return
        if (liveViewJob?.isActive == true || videoPlaybackJob?.isActive == true || _videoPlaybackState.value.objectId != null) return
        val hwSlot = currentHardwareSlot
        if (hwSlot != null && item.slot != hwSlot) return
        val probeKey = item.objectId + "\u0000" + originalUrl
        val token = session
        scope.launch(probeParentJob) {
            val shouldProbe = metadataUpdateLock.withLock {
                token === session && probedMetadataUrls.add(probeKey)
            }
            if (!shouldProbe) return@launch
            probeMetadata(item, token)
        }
    }

    private suspend fun probeMetadata(item: MediaItem, token: Any = session) {
        val originalUrl = item.originalMediaUrl()
        if (originalUrl.isNullOrBlank() || token !== session || !connectionState.value.isConnected) return
        if (liveViewJob?.isActive == true || videoPlaybackJob?.isActive == true || _videoPlaybackState.value.objectId != null) return
        val hwSlot = currentHardwareSlot
        if (hwSlot != null && item.slot != hwSlot) return
        try {
            metadataProbePermits.withPermit {
                thumbnails.withNetworkPermit {
                    if (token !== session || !connectionState.value.isConnected) return@withNetworkPermit
                    var discoveredSize: Long? = try {
                        val response = transferHttp.head(originalUrl) {
                            header(HttpHeaders.UserAgent, "Apache-HttpClient")
                            timeout { requestTimeoutMillis = 3_000L }
                        }
                        if (response.status.isSuccess()) {
                            response.contentLength()?.takeIf { it > 0L && it != PANASONIC_DUMMY_SIZE_BYTES }
                                ?: response.headers["X-FILE_SIZE"]?.toLongOrNull()?.takeIf { it > 0L && it != PANASONIC_DUMMY_SIZE_BYTES }
                        } else {
                            null
                        }
                    } catch (e: Exception) {
                        currentCoroutineContext().ensureActive()
                        null
                    }
                    if (discoveredSize == null && token === session && connectionState.value.isConnected) {
                        discoveredSize = try {
                            transferHttp.prepareGet(originalUrl) {
                                header(HttpHeaders.UserAgent, "Apache-HttpClient")
                                header(HttpHeaders.Range, "bytes=0-0")
                                timeout { requestTimeoutMillis = 4_000L }
                            }.execute { response ->
                                if (!response.status.isSuccess()) return@execute null
                                val contentRangeTotal = response.headers[HttpHeaders.ContentRange]
                                    ?.let { CONTENT_RANGE_TOTAL_REGEX.find(it)?.groupValues?.getOrNull(1)?.toLongOrNull() }
                                    ?.takeIf { it > 0L && it != PANASONIC_DUMMY_SIZE_BYTES }
                                val xFileSize = response.headers["X-FILE_SIZE"]
                                    ?.toLongOrNull()
                                    ?.takeIf { it > 0L && it != PANASONIC_DUMMY_SIZE_BYTES }
                                if (response.status == HttpStatusCode.PartialContent) {
                                    contentRangeTotal ?: xFileSize
                                } else {
                                    contentRangeTotal
                                        ?: xFileSize
                                        ?: response.contentLength()?.takeIf { it > 0L && it != PANASONIC_DUMMY_SIZE_BYTES }
                                }
                            }
                        } catch (e: Exception) {
                            currentCoroutineContext().ensureActive()
                            null
                        }
                    }
                    if (discoveredSize != null && discoveredSize > 0L && discoveredSize != PANASONIC_DUMMY_SIZE_BYTES) {
                        applyThumbnailMetadata(
                            key = item.objectId + "\u0000" + originalUrl,
                            realSize = discoveredSize,
                            recDate = null
                        )
                    }
                }
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
        }
    }

    override fun loadCachedMediaForCamera(cameraCacheKey: String) {
        persistentCacheKey = cameraCacheKey
        if (connectionState.value.isConnected) return
        val persisted = if (cameraCacheKey.isNotBlank()) MediaCacheStore.load(cameraCacheKey) else null
        if (persisted != null) {
            val effectiveKey = effectiveMediaKey()
            val slot1Items = persisted.slot1.map { it.toMediaItem(cameraKey = effectiveKey, thumbnails = thumbnails).healStaleCachedSizes() }
            val slot2Items = persisted.slot2.map { it.toMediaItem(cameraKey = effectiveKey, thumbnails = thumbnails).healStaleCachedSizes() }
            slotCache.value = buildMap {
                put(SdSlot.SLOT_1, slot1Items)
                if (persisted.hasDualSlots) {
                    put(SdSlot.SLOT_2, slot2Items)
                }
            }
            val activeSlot = if (persisted.hasDualSlots) _cameraStatus.value.activeSlot else SdSlot.SLOT_1
            _cameraStatus.update {
                it.copy(
                    hasDualSlots = persisted.hasDualSlots,
                    activeSlot = activeSlot,
                    slot1Count = persisted.slot1.size,
                    slot2Count = if (persisted.hasDualSlots) persisted.slot2.size else null
                )
            }
            _mediaItems.value = when (activeSlot) {
                SdSlot.SLOT_1 -> slot1Items
                SdSlot.SLOT_2 -> if (persisted.hasDualSlots) slot2Items else slot1Items
                SdSlot.BOTH -> if (persisted.hasDualSlots) slot1Items + slot2Items else slot1Items
            }
            _isShowingCachedMedia.value = true
            _mediaCacheUpdatedEpochMs.value = persisted.cachedAtEpochMs
        } else {
            slotCache.value = emptyMap()
            _mediaItems.value = emptyList()
            _isShowingCachedMedia.value = false
            _mediaCacheUpdatedEpochMs.value = null
        }
    }

    @Volatile private var wakeRecoveryStarted: kotlin.time.TimeMark? = null

    override fun reportConnectionPhase(
        phase: ConnectionPhase,
        errorReason: String?,
        cameraLabel: String?
    ) {
        if (phase == ConnectionPhase.BLE_WAKING) wakeRecoveryStarted = TimeSource.Monotonic.markNow()
        if (phase == ConnectionPhase.ERROR) wakeRecoveryStarted = null
        _connectionState.value = _connectionState.value.copy(
            phase = phase,
            errorReason = errorReason,
            cameraName = cameraLabel ?: _connectionState.value.cameraName,
            isSimulator = false
        )
        if (phase == ConnectionPhase.WIFI_WAITING_IP ||
            phase == ConnectionPhase.SESSION_AUTH ||
            phase == ConnectionPhase.SYNCING_STATE
        ) {
            val rssi = currentCameraWifiRssiDbm()
            if (rssi != null) {
                _cameraStatus.update { it.copy(wifiRssiDbm = rssi) }
            }
        }
        if (errorReason != null) {
            val layer = if (phase == ConnectionPhase.BLE_HANDOVER || phase == ConnectionPhase.BLE_SCANNING) {
                LogLayer.BLE
            } else {
                LogLayer.WIFI
            }
            appendLog(layer, errorReason, isError = true)
        }
    }

    override suspend fun connectDirectIp(ip: String, label: String) = withContext(Dispatchers.IO) {
        lifecycleLock.withLock {
            val recoveringWake = wakeRecoveryStarted?.elapsedNow()?.inWholeSeconds?.let { it < 120 } == true
            wakeRecoveryStarted = null
            tearDownSessionLocked(sendPowerOff = false)
            _lastError.value = null
            val start = currentEpochMillis()
            handshake = currentCoroutineContext().job
            _connectionState.value = ConnectionPipelineState(
                phase = ConnectionPhase.SESSION_AUTH, cameraName = label, cameraIp = ip, detail = "Requesting session access"
            )
            try {
                val address = if (ip.equals("auto", ignoreCase = true)) {
                    _connectionState.update { it.copy(phase = ConnectionPhase.SSDP_DISCOVERING, detail = "Discovering camera") }
                    discoverPlatformCamera() ?: error("No Lumix camera found")
                } else ip
                activeIp = address
                _connectionState.update { it.copy(phase = ConnectionPhase.SESSION_AUTH, cameraIp = address) }
                val model = withTimeoutOrNull(90_000L) { requestAccess(recoveringWake) ?: label }
                    ?: error("Timed out waiting for camera access. Check the camera screen and reconnect.")
                _connectionState.update { it.copy(phase = ConnectionPhase.SYNCING_STATE, cameraName = model, detail = "Reading camera state") }
                val t0 = TimeSource.Monotonic.markNow()
                val xml = try {
                    camCgi(mapOf("mode" to "getstate"), maxBusyRetries = 8)
                } catch (e: CameraError) {
                    if (e.code == "err_busy") {
                        appendLog(LogLayer.CGI, "Initial getstate stayed err_busy; attempting playmode recovery before retry")
                        runCatching { camCgi(mapOf("mode" to "camcmd", "value" to "playmode"), maxBusyRetries = 2) }
                        delay(500L)
                        camCgi(mapOf("mode" to "getstate"), maxBusyRetries = 3)
                    } else {
                        throw e
                    }
                }
                val rttMs = t0.elapsedNow().inWholeMilliseconds.coerceAtLeast(1L)
                val rssiDbm = currentCameraWifiRssiDbm()
                appendLog(LogLayer.CGI, "getstate: ${xml.replace("\n", " ").take(400)}")
                check(xml.contains("<camrply", true)) { "Invalid camera response" }
                val prevStatus = _cameraStatus.value
                val parsed = LumixXmlParsers.parseGetState(xml, CameraStatus(modelName = model))
                    .copy(pingMs = rttMs, wifiRssiDbm = rssiDbm)
                _cameraStatus.value = if (slotCache.value.isNotEmpty()) {
                    parsed.copy(
                        hasDualSlots = parsed.hasDualSlots || prevStatus.hasDualSlots,
                        activeSlot = prevStatus.activeSlot,
                        slot1Count = prevStatus.slot1Count,
                        slot2Count = prevStatus.slot2Count
                    )
                } else {
                    parsed
                }
                cameraKey = "$address|$model|$label"
                hydration = scope.launch(start = CoroutineStart.LAZY) { hydrate(model) }
                _connectionState.update {
                    it.copy(phase = ConnectionPhase.READY, detail = "Connected to $address", elapsedMs = currentEpochMillis() - start)
                }
                hydration?.start()
                startStatePolling()
            } catch (e: Exception) {
                activeIp = null
                _connectionState.value = ConnectionPipelineState(
                    phase = ConnectionPhase.ERROR, cameraName = label, cameraIp = ip, detail = "Camera connection failed",
                    elapsedMs = currentEpochMillis() - start, errorReason = e.message,
                    recoveryHint = if (e is CameraError) e.message else "Check camera Wi-Fi or the local network."
                )
                currentCoroutineContext().ensureActive()
                appendLog(LogLayer.CGI, "Connect failed: " + e.message, isError = true)
            } finally {
                handshake = null
            }
        }
    }

    private suspend fun requestAccess(recoveringWake: Boolean): String? {
        val wakeRefusalDelays = longArrayOf(500L, 1_000L)
        val bootCriticalDelays = longArrayOf(500L, 800L, 1_200L, 1_500L)
        val approvalPollDelays = longArrayOf(100L, 200L, 400L)
        var wakeRefusalRetries = 0
        var bootCriticalRetries = 0
        var approvalPolls = 0
        val params = mapOf("mode" to "accctrl", "type" to "req_acc", "value" to installationUuid, "value2" to "PanaFixed")
        var pending = false
        try {
            while (true) {
                val body = camCgi(params)
                val isXml = body.trimStart().startsWith('<')
                when (val code = extractResultCode(body)) {
                    "ok" -> return extractTagValue(body, "modelname")
                        ?: body.takeUnless { isXml }?.split(',')?.getOrNull(1)?.trim()?.ifBlank { null }
                    "ok_under_research", "ok_under_research_no_msg" -> {
                        pending = true
                        _connectionState.update { it.copy(detail = "Approve access on the camera") }
                        val pollDelay = approvalPollDelays[approvalPolls.coerceAtMost(approvalPollDelays.lastIndex)]
                        approvalPolls++
                        delay(pollDelay)
                    }
                    "err_non_support", "err_param", "err_reject" -> {
                        appendLog(LogLayer.CGI, "req_acc returned $code; continuing to getstate")
                        return null // Legacy/non-fatal accctrl responses allow proceeding to getstate.
                    }
                    "err_critical", "err_busy" -> {
                        if (isXml || code == "err_busy") {
                            if (bootCriticalRetries < bootCriticalDelays.size) {
                                val backoffMs = bootCriticalDelays[bootCriticalRetries++]
                                appendLog(
                                    LogLayer.CGI,
                                    "req_acc returned $code while camera initializes; retrying in ${backoffMs}ms (attempt $bootCriticalRetries/${bootCriticalDelays.size})"
                                )
                                delay(backoffMs)
                                continue
                            }
                            appendLog(LogLayer.CGI, "req_acc returned $code after retries; continuing to getstate")
                            return null
                        }
                        throw CameraError(code)
                    }
                    "err_user_refused", "err_others_requesting", "err_unsuitable_app" -> {
                        // A just-booted GH5 can refuse before displaying an approval prompt.
                        if (recoveringWake && !pending && code == "err_user_refused" && wakeRefusalRetries < wakeRefusalDelays.size) {
                            val backoffMs = wakeRefusalDelays[wakeRefusalRetries++]
                            appendLog(
                                LogLayer.CGI,
                                "Initial refusal after BLE wake, retrying in ${backoffMs}ms (attempt $wakeRefusalRetries/${wakeRefusalDelays.size})"
                            )
                            delay(backoffMs)
                            continue
                        }
                        appendLog(LogLayer.CGI, "req_acc rejected ($code): ${body.replace("\n", " ").take(200)}", isError = true)
                        throw CameraError(code)
                    }
                    else -> throw CameraError(code ?: "unknown access response")
                }
            }
        } catch (e: CancellationException) {
            if (pending) withContext(NonCancellable) {
                withTimeoutOrNull(1_500L) {
                    runCatching { camCgi(params + ("type" to "req_acc_can") - "value2") }
                }
            }
            throw e
        }
    }

    private suspend fun info(type: String): String? = try {
        camCgi(mapOf("mode" to "getinfo", "type" to type), Lane.LOW)
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        appendLog(LogLayer.CGI, "$type unavailable: " + e.message, isError = true)
        null
    }

    private suspend fun hydrate(hint: String) {
        val cacheKey = storageKey("cap_v1_${hint.lowercase().trim()}")
        val cachedXml = readConfigText(cacheKey)?.takeIf { it.isNotBlank() && extractResultCode(it) == "ok" }
        val capXml = cachedXml ?: info("capability")?.also { fetched ->
            if (fetched.isNotBlank() && extractResultCode(fetched) == "ok") {
                writeConfigText(cacheKey, fetched)
            }
        } ?: return
        val cap = LumixXmlParsers.parseCapabilities(capXml)
        val model = cap.model.ifBlank { hint }
        capabilities = cap
        _cameraStatus.update { it.copy(modelName = model, hasDualSlots = cap.dualSlots || it.hasDualSlots) }
        _connectionState.update { it.copy(cameraName = model) }
    }

    override fun close() {
        probeParentJob.cancel()
        scope.cancel()
        selector?.close()
        controlHttp.close()
        soapHttp.close()
        transferHttp.close()
    }

    override suspend fun connectSimulator() = Unit

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        lifecycleLock.withLock { tearDownSessionLocked(sendPowerOff = true, fullPowerOff = false) }
    }
    override suspend fun powerOffCamera() = withContext(Dispatchers.IO) {
        lifecycleLock.withLock { tearDownSessionLocked(sendPowerOff = true, fullPowerOff = true) }
    }

    private suspend fun tearDownSession(sendPowerOff: Boolean) = lifecycleLock.withLock {
        tearDownSessionLocked(sendPowerOff)
    }

    private suspend fun tearDownSessionLocked(sendPowerOff: Boolean, fullPowerOff: Boolean = false) {
        handshake?.cancelAndJoin()
        stopVideoPlayback()
        liveViewJob?.cancelAndJoin()
        liveViewJob = null
        statePollJob?.cancelAndJoin()
        val pendingRevalidate = revalidateJob
        revalidateJob = null
        revalidateTargets = emptySet()
        pendingRevalidate?.cancel()
        activeRefreshJob?.cancel()
        activeRefreshJob = null
        probeParentJob.cancel()
        probeParentJob = SupervisorJob()
        thumbnails.setNetworkSuppressed(false)
        // Only send camcmd=poweroff when the user explicitly requests powering off the camera.
        // Never send camcmd=wifioff on normal disconnect: on a BLE-woken GH5 (physical switch OFF),
        // wifioff leaves the camera in a headless limbo where flipping the physical switch ON is ignored
        // and subsequent reconnects hit err_critical / err_busy. Matching the official Panasonic app,
        // a normal disconnect simply stops streaming/polling and drops the Wi-Fi link cleanly.
        if (sendPowerOff && fullPowerOff && activeIp != null) {
            withTimeoutOrNull(5_000L) {
                for (attempt in 0 until 3) {
                    try {
                        camCgi(mapOf("mode" to "camcmd", "value" to "poweroff"), Lane.HIGH)
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: CameraError) {
                        if (e.code == "err_busy" && attempt < 2) {
                            delay(400L)
                        } else {
                            break
                        }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }
        session = Any()
        flushMetadataJob?.cancel()
        flushMetadataJob = null
        val hadPendingPersist = persistMetadataJob?.isActive == true
        persistMetadataJob?.cancel()
        persistMetadataJob = null
        metadataUpdateLock.withLock {
            pendingThumbnailMetadata.clear()
            if (hadPendingPersist && slotCache.value.isNotEmpty()) {
                persistSlotCache()
            }
            probedMetadataUrls.clear()
        }
        transfers.pause()
        mediaJob?.cancelAndJoin()
        pendingRevalidate?.join()
        hydration?.cancelAndJoin()
        selector?.close()
        selector = null
        activeIp = null
        activeVideoItem = null
        videoPlaybackPort = 0
        pendingSeek = null
        awaitingPausedSeekFrame = false
        liveViewActionInFlight = false
        cameraKey = ""
        capabilities = null
        currentHardwareSlot = null
        playmodeEnteredInSession = false
        rawSendEnabledInSession = false
        _isLoadingMedia.value = false
        _lastError.value = null
        val cachedSnapshot = slotCache.value
        if (persistentCacheKey.isNotBlank() && cachedSnapshot.isNotEmpty()) {
            val prev = _cameraStatus.value
            val activeSlot = if (prev.hasDualSlots) prev.activeSlot else SdSlot.SLOT_1
            _cameraStatus.value = CameraStatus(
                hasDualSlots = prev.hasDualSlots,
                activeSlot = activeSlot,
                slot1Count = prev.slot1Count ?: cachedSnapshot[SdSlot.SLOT_1]?.size,
                slot2Count = if (prev.hasDualSlots) (prev.slot2Count ?: cachedSnapshot[SdSlot.SLOT_2]?.size) else null
            )
            _isShowingCachedMedia.value = true
        } else {
            slotCache.value = emptyMap()
            _cameraStatus.value = CameraStatus()
            _mediaItems.value = emptyList()
            _isShowingCachedMedia.value = false
        }
        _liveViewFrame.value = null
        _connectionState.value = ConnectionPipelineState()
    }

    private fun startStatePolling() {
        val pollToken = session
        statePollJob = scope.launch {
            var consecutiveFailures = 0
            var lastPollBusy = false
            while (isActive && pollToken === session) {
                val bulb = _cameraStatus.value.isBulbActive
                val streaming = liveViewJob?.isActive == true || videoPlaybackJob?.isActive == true
                delay(when {
                    bulb -> 500L
                    transfers.busy || mediaLock.isLocked || lastPollBusy -> 5_000L
                    streaming -> 3_000L
                    else -> 1_000L
                })
                if (pollToken !== session) break
                // Re-check after delay so a poll that woke up right after mediaLock was acquired
                // doesn't contend with selectSlot / Browse on port 80.
                if (!bulb && mediaLock.isLocked) continue
                val params = if (bulb) mapOf("mode" to "getstate", "type" to "keep_alive") else mapOf("mode" to "getstate")
                try {
                    val t0 = TimeSource.Monotonic.markNow()
                    val xml = camCgi(params, Lane.LOW, maxBusyRetries = 1)
                    val rttMs = t0.elapsedNow().inWholeMilliseconds.coerceAtLeast(1L)
                    val rssiDbm = currentCameraWifiRssiDbm()
                    consecutiveFailures = 0
                    lastPollBusy = false
                    _cameraStatus.update { old ->
                        LumixXmlParsers.parseGetState(xml, old).copy(
                            activeSlot = old.activeSlot,
                            pingMs = rttMs,
                            wifiRssiDbm = rssiDbm
                        )
                    }
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    if (pollToken !== session) break
                    appendLog(LogLayer.CGI, "State unavailable: " + e.message, isError = true)
                    val isBusy = e is CameraError &&
                        (e.code == "err_busy" || e.code == "err_reject" || e.code == "err_critical")
                    lastPollBusy = isBusy
                    val cameraBusyWithWork = transfers.busy || mediaLock.isLocked
                    if (!isBusy && !cameraBusyWithWork && ++consecutiveFailures >= 3) {
                        val lostName = _connectionState.value.cameraName
                        scope.launch {
                            lifecycleLock.withLock {
                                if (pollToken !== session) return@withLock
                                tearDownSessionLocked(sendPowerOff = false)
                                _connectionState.value = ConnectionPipelineState(
                                    phase = ConnectionPhase.ERROR,
                                    cameraName = lostName,
                                    errorReason = "Camera Wi-Fi lost"
                                )
                            }
                        }
                        break
                    }
                }
            }
        }
    }

    private suspend fun mediaOperation(block: suspend () -> Unit) {
        val token = session
        withContext(Dispatchers.IO) {
            try {
                mediaLock.withLock {
                    if (token !== session || !connectionState.value.isConnected) return@withLock
                    mediaJob = currentCoroutineContext().job
                    try {
                        hydration?.join()
                        if (token === session) block()
                    } finally {
                        mediaJob = null
                    }
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val msg = e.message ?: "Media operation failed"
                appendLog(LogLayer.DLNA, msg, isError = true)
                _lastError.value = msg
            }
        }
    }

    private suspend fun ensurePlaymode() {
        if (playmodeEnteredInSession && _cameraStatus.value.cameraMode == "play") return
        // On Lumix GH5 (especially after BLE remote wakeup), getstate can already report
        // <cammode>play</cammode> while the playback/DLNA subsystem is still uninitialized.
        // Panasonic's BrowserServiceCamera (p007b2/c.java:1007-1016) unconditionally sends
        // camcmd=playmode followed by getstate before get_content_info / Browse.
        initializePlayback()
    }

    private suspend fun initializePlayback() {
        playmodeEnteredInSession = false
        currentHardwareSlot = null
        camCgi(mapOf("mode" to "camcmd", "value" to "playmode"))
        val state = camCgi(mapOf("mode" to "getstate"))
        val mode = extractTagValue(state, "cammode")
        check(mode == null || mode == "play") { "Camera has not entered playback mode" }
        playmodeEnteredInSession = true
        _cameraStatus.update { it.copy(cameraMode = "play") }
    }

    private suspend fun selectSlot(
        slot: SdSlot,
        allowPlaymodeRetry: Boolean = true,
        drainThumbnails: Boolean = true
    ) {
        if (currentHardwareSlot == slot) return
        if (!_cameraStatus.value.hasDualSlots) {
            check(slot == SdSlot.SLOT_1)
            return
        }
        val primaryValue = "sd" + slot.id
        val params = mapOf("mode" to "setsetting", "type" to "current_sd", "value" to primaryValue)
        suspend fun switchSlot() {
            try {
                try {
                    camCgi(params)
                    currentHardwareSlot = slot
                    appendLog(LogLayer.CGI, "selectSlot(${slot.label}): current_sd=$primaryValue succeeded")
                } catch (e: CameraError) {
                    if (allowPlaymodeRetry && (e.code == "err_critical" || e.code == "err_reject" || e.code == "err_busy")) {
                        // Camera may have drifted out of playmode (e.g. after recording or live view); force playmode and retry once.
                        appendLog(LogLayer.CGI, "selectSlot(${slot.label}): retrying after playmode (${e.code})")
                        initializePlayback()
                        delay(150)
                        camCgi(params)
                        currentHardwareSlot = slot
                        appendLog(LogLayer.CGI, "selectSlot(${slot.label}): current_sd=$primaryValue succeeded after playmode")
                        return
                    }
                    appendLog(LogLayer.CGI, "selectSlot(${slot.label}): current_sd=$primaryValue failed (${e.code})", isError = true)
                    if (slot == SdSlot.SLOT_1 && e.code == "err_non_support" && _cameraStatus.value.slot2Present != true) {
                        // The body has no current_sd setting, so its only slot is already active.
                        currentHardwareSlot = slot
                        return
                    }
                    if (slot != SdSlot.SLOT_1 || e.code != "err_param") throw e
                    try {
                        camCgi(params + ("value" to "sd"))
                        currentHardwareSlot = slot
                        appendLog(LogLayer.CGI, "selectSlot(${slot.label}): current_sd=sd succeeded")
                    } catch (fallbackError: CameraError) {
                        appendLog(LogLayer.CGI, "selectSlot(${slot.label}): current_sd=sd failed (${fallbackError.code})", isError = true)
                        throw fallbackError
                    }
                }
            } catch (e: CameraError) {
                if (e.code == "err_critical" || e.code == "err_non_support") {
                    throw IllegalStateException(
                        "Camera refused to switch to SD slot ${slot.id} (${e.code}): ensure two cards are inserted and neither card is locked.",
                        e
                    )
                }
                throw e
            }
        }
        // Drain in-flight port-50001 thumbnail/HEAD requests before switching current_sd;
        // GH5 rejects current_sd with err_critical if any port-50001 transfer is active on the other slot.
        if (drainThumbnails) {
            thumbnails.duringOriginal { switchSlot() }
        } else {
            switchSlot()
        }
    }

    private suspend fun contentReady(): Int? {
        repeat(10) {
            val xml = try {
                camCgi(mapOf("mode" to "get_content_info"))
            } catch (e: CameraError) {
                if (e.code == "err_non_support" || e.code == "err_param") return null
                throw e
            }
            val totalContentNumber = extractTagValue(xml, "total_content_number")
            val totalCount = extractTagValue(xml, "totalCount")
            if (totalContentNumber != "-1" && totalCount != "-1") {
                appendLog(LogLayer.CGI, "content_info: ${xml.replace("\n", " ").take(200)}")
                return totalContentNumber?.toIntOrNull() ?: totalCount?.toIntOrNull()
            }
            delay(300)
        }
        error("Camera content is still loading")
    }

    private suspend fun soap(action: String, body: String): String {
        val ip = checkNotNull(activeIp)
        val start = currentEpochMillis()
        appendLog(LogLayer.DLNA, "SOAP $action start")
        suspend fun postSoap(soapAction: String): Pair<HttpStatusCode, String> {
            val response = soapHttp.post("http://$ip:60606/Server0/CDS_control") {
                header("SOAPAction", soapAction)
                header(HttpHeaders.UserAgent, "Panasonic MIL DLNA CP UPnP/1.0")
                header(HttpHeaders.Connection, "close")
                header(HttpHeaders.AcceptCharset, "UTF-8")
                timeout {
                    socketTimeoutMillis = 10_000L
                    requestTimeoutMillis = 12_000L
                }
                setBody(ByteArrayContent(body.encodeToByteArray(), ContentType.parse("text/xml; charset=\"utf-8\"")))
            }
            return response.status to response.bodyAsChannel().readRemaining().readByteArray().decodeToString()
        }
        val unquoted = "urn:schemas-upnp-org:service:ContentDirectory:1#$action"
        var (status, text) = try {
            postSoap(unquoted)
        } catch (e: CancellationException) {
            appendLog(LogLayer.DLNA, "SOAP $action cancelled", latencyMs = currentEpochMillis() - start)
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            appendLog(
                LogLayer.DLNA,
                "SOAP $action transport error: ${e::class.simpleName}: ${e.message}",
                latencyMs = currentEpochMillis() - start,
                isError = true
            )
            throw e
        }
        if (status == HttpStatusCode.InternalServerError || status == HttpStatusCode.BadRequest) {
            val retry = postSoap("\"$unquoted\"")
            status = retry.first
            text = retry.second
        }
        val elapsed = currentEpochMillis() - start
        if (!status.isSuccess() || text.contains(":Fault") || text.contains("<errorCode>")) {
            val errorCode = extractTagValue(text, "errorCode") ?: extractTagValue(text, "upnp:errorCode")
            val errorDescription = extractTagValue(text, "errorDescription") ?: extractTagValue(text, "upnp:errorDescription")
            if (errorCode != "701") {
                appendLog(
                    LogLayer.DLNA,
                    "SOAP $action HTTP ${status.value}: ${text.replace("\n", " ").take(400)}",
                    latencyMs = elapsed,
                    isError = true
                )
            }
            throw SoapFaultError(
                errorCode = errorCode,
                errorDescription = errorDescription,
                message = buildString {
                    append("$action failed (HTTP ${status.value}")
                    if (!errorCode.isNullOrBlank()) append(", UPnP $errorCode")
                    if (!errorDescription.isNullOrBlank()) append(": $errorDescription")
                    append(")")
                }
            )
        }
        appendLog(LogLayer.DLNA, "SOAP $action ok (${text.length}B)", latencyMs = elapsed)
        return text
    }

    private suspend fun browseSlot(
        target: SdSlot,
        token: Any,
        status: CameraStatus,
        yieldToTransfers: Boolean = false,
        onNewItems: (List<MediaItem>) -> Unit = {}
    ): List<MediaItem>? {
        if (token !== session || (yieldToTransfers && transfers.busy)) return null
        if ((if (target == SdSlot.SLOT_1) status.slot1Present else status.slot2Present) == false) {
            return emptyList()
        }
        val groups = ArrayDeque(listOf("0"))
        val visited = mutableSetOf<String>()
        val ids = mutableSetOf<String>()
        val slotItems = mutableListOf<MediaItem>()
        val mediaKey = effectiveMediaKey()
        // Hold a single continuous port-50001 pause across selectSlot, get_content_info, and UPnP
        // BrowseDirectChildren so no thumbnail/HEAD request can slip in between steps and stall or
        // wedge the GH5's shared DLNA media engine.
        var emptySlot = false
        thumbnails.duringOriginal {
            selectSlot(target, drainThumbnails = false)
            val totalCount = contentReady()
            if (totalCount == 0) {
                emptySlot = true
                return@duringOriginal
            }
            while (groups.isNotEmpty()) {
                val group = groups.removeFirst()
                if (!visited.add(group)) continue
                var index = 0
                val children = mutableSetOf<String>()
                while (token === session) {
                    if (yieldToTransfers && transfers.busy) return@duringOriginal
                    val body = LumixXmlParsers.buildContentDirectoryBrowseSoap(group, index, 60)
                    val responseXml = try {
                        soap("Browse", body)
                    } catch (e: SoapFaultError) {
                        if (e.errorCode == "701" && group != "0") {
                            appendLog(
                                LogLayer.DLNA,
                                "Browse $group on ${target.label}: UPnP 701 (${e.errorDescription ?: "No such object"}); skipping container"
                            )
                            break
                        }
                        throw e
                    }
                    val page = LumixXmlParsers.parseBrowsePage(responseXml, target)
                    if (token !== session || (yieldToTransfers && transfers.busy)) return@duringOriginal
                    page.validateProgress(index, children)
                    groups.addAll(page.groups)
                    val newItems = page.items.filter { ids.add(it.objectId) }.map {
                        it.copy(cameraKey = mediaKey, thumbnails = thumbnails)
                    }
                    slotItems += newItems
                    onNewItems(newItems)
                    index = page.nextIndex(index) ?: break
                }
            }
        }
        if (emptySlot) return emptyList()
        if (token !== session || (yieldToTransfers && transfers.busy)) return null
        return slotItems.toList()
    }

    private fun launchBackgroundRevalidation(slot: SdSlot) {
        if (slotCache.value.isEmpty()) {
            _isShowingCachedMedia.value = false
            return
        }
        val (_, requestedTargets) = resolveSlotTargets(slot)
        val requestedSet = requestedTargets.toSet()
        if (revalidateJob?.isActive == true && revalidateTargets.containsAll(requestedSet)) {
            return
        }
        cancelBackgroundRevalidation()
        val token = session
        revalidateTargets = requestedSet
        _isLoadingMedia.value = true
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                if (transfers.busy || !connectionState.value.isConnected || token !== session) return@launch
                mediaLock.withLock {
                    if (transfers.busy || !connectionState.value.isConnected || token !== session) return@withLock
                    hydration?.join()
                    if (transfers.busy || !connectionState.value.isConnected || token !== session) return@withLock
                    val status = _cameraStatus.value
                    val (resolvedSelected, resolvedTargets) = resolveSlotTargets(slot, status.hasDualSlots)
                    revalidateTargets = resolvedTargets.toSet()
                    ensurePlaymode()
                    for (target in resolvedTargets) {
                        currentCoroutineContext().ensureActive()
                        if (transfers.busy || token !== session) return@withLock
                        val existingById = slotCache.value[target].orEmpty().associateBy { it.cacheIdentity() }
                        val freshItems = browseSlot(target, token, status, yieldToTransfers = true)
                            ?.map { preserveKnownMetadata(it, existingById[it.cacheIdentity()]) }
                            ?: return@withLock
                        slotCache.update { it + (target to freshItems) }
                        _cameraStatus.update {
                            if (target == SdSlot.SLOT_1) it.copy(slot1Count = freshItems.size) else it.copy(slot2Count = freshItems.size)
                        }
                        val active = _cameraStatus.value.activeSlot
                        val (_, activeTargets) = resolveSlotTargets(active, _cameraStatus.value.hasDualSlots)
                        val snapshot = slotCache.value
                        _mediaItems.value = activeTargets.flatMap { snapshot[it].orEmpty() }
                    }
                    if (token !== session || transfers.busy) return@withLock
                    persistSlotCache()
                    _isShowingCachedMedia.value = false
                    appendLog(LogLayer.DLNA, "Revalidated ${resolvedSelected.label} (${_mediaItems.value.size} items)")
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                appendLog(LogLayer.DLNA, "Background revalidation skipped: ${e.message ?: "error"}")
            } finally {
                if (slotCache.value.isEmpty()) {
                    _isShowingCachedMedia.value = false
                }
                if (revalidateJob === currentCoroutineContext().job) {
                    revalidateJob = null
                    revalidateTargets = emptySet()
                    if (activeRefreshJob == null) {
                        _isLoadingMedia.value = false
                    }
                }
            }
        }
        revalidateJob = job
        job.start()
    }

    override suspend fun refreshMedia(slot: SdSlot, forceRefresh: Boolean) {
        if (forceRefresh) cancelBackgroundRevalidation()
        val (selected, targets) = resolveSlotTargets(slot)
        _cameraStatus.update { it.copy(activeSlot = selected) }
        val initialCache = slotCache.value
        if (!connectionState.value.isConnected) {
            _mediaItems.value = targets.flatMap { initialCache[it].orEmpty() }
            if (initialCache.isEmpty()) {
                _isShowingCachedMedia.value = false
            }
            return
        }
        if (!forceRefresh && targets.all { initialCache.containsKey(it) }) {
            _mediaItems.value = targets.flatMap { initialCache[it].orEmpty() }
            if (initialCache.isEmpty()) {
                _isShowingCachedMedia.value = false
            } else if (!transfers.busy) {
                // Always revalidate in the background when entering Media so newly filmed/captured
                // items (from Live View or the camera itself) appear without wiping the current grid.
                launchBackgroundRevalidation(slot)
            }
            return
        }
        cancelBackgroundRevalidation()
        val myJob = currentCoroutineContext().job
        val previousRefresh = activeRefreshJob
        if (previousRefresh != null && previousRefresh !== myJob) {
            previousRefresh.cancel()
        }
        activeRefreshJob = myJob
        _isLoadingMedia.value = true
        try {
            mediaOperation {
                val token = session
                val status = _cameraStatus.value
                val (resolvedSelected, resolvedTargets) = resolveSlotTargets(slot, status.hasDualSlots)
                if (resolvedSelected != selected) {
                    _cameraStatus.update { it.copy(activeSlot = resolvedSelected) }
                }
                val currentCache = slotCache.value
                if (!forceRefresh && !_isShowingCachedMedia.value && resolvedTargets.all { currentCache.containsKey(it) }) {
                    _mediaItems.value = resolvedTargets.flatMap { currentCache[it].orEmpty() }
                    return@mediaOperation
                }
                ensurePlaymode()
                var firstFailure: Exception? = null
                for (target in resolvedTargets) {
                    if (token !== session) return@mediaOperation
                    if (!forceRefresh && !_isShowingCachedMedia.value && slotCache.value.containsKey(target)) {
                        continue
                    }
                    val existingForSlot = slotCache.value[target].orEmpty()
                    val existingById = existingForSlot.associateBy { it.cacheIdentity() }
                    // Publish progressive results to the UI only. Cancellation or a failed later
                    // page must never turn an incomplete slot into a cache hit on the next visit.
                    val streamed = linkedMapOf<String, MediaItem>()
                    val slotItems = try {
                        browseSlot(target, token, status) { rawNewItems ->
                            for (item in rawNewItems) {
                                val id = item.cacheIdentity()
                                streamed[id] = preserveKnownMetadata(item, existingById[id])
                            }
                            val active = _cameraStatus.value.activeSlot
                            val (_, activeTargets) = resolveSlotTargets(active, _cameraStatus.value.hasDualSlots)
                            val snap = slotCache.value
                            _mediaItems.value = activeTargets.flatMap { visible ->
                                if (visible != target) snap[visible].orEmpty()
                                else streamed.values + existingForSlot.filterNot { it.cacheIdentity() in streamed }
                            }
                        }?.let { freshSlotItems ->
                            val latestById = slotCache.value[target].orEmpty().associateBy { it.cacheIdentity() }
                            freshSlotItems.map { preserveKnownMetadata(it, latestById[it.cacheIdentity()]) }
                        }
                    } catch (e: Exception) {
                        currentCoroutineContext().ensureActive()
                        if (resolvedTargets.size > 1) {
                            if (firstFailure == null) firstFailure = e
                            appendLog(LogLayer.DLNA, "Skipping ${target.label} during Both refresh: ${e.message ?: "error"}", isError = true)
                            continue
                        }
                        throw e
                    } ?: return@mediaOperation
                    slotCache.update { it + (target to slotItems) }
                    _cameraStatus.update {
                        if (target == SdSlot.SLOT_1) it.copy(slot1Count = slotItems.size) else it.copy(slot2Count = slotItems.size)
                    }
                    val active = _cameraStatus.value.activeSlot
                    val (_, activeTargets) = resolveSlotTargets(active, _cameraStatus.value.hasDualSlots)
                    val snap = slotCache.value
                    _mediaItems.value = activeTargets.flatMap { snap[it].orEmpty() }
                }
                if (token !== session) return@mediaOperation
                firstFailure?.let { throw it }
                _cameraStatus.update { it.copy(activeSlot = resolvedSelected, cameraMode = "play") }
                val finalSnapshot = slotCache.value
                val finalItems = resolvedTargets.flatMap { finalSnapshot[it].orEmpty() }
                _mediaItems.value = finalItems
                persistSlotCache()
                _isShowingCachedMedia.value = false
                appendLog(LogLayer.DLNA, "Browse " + resolvedSelected.label + " (" + finalItems.size + " items)")
            }
        } finally {
            if (activeRefreshJob === myJob) {
                activeRefreshJob = null
            }
            if (activeRefreshJob == null && revalidateJob == null) {
                _isLoadingMedia.value = false
            }
        }
    }

    private suspend fun prepareDownload(task: TransferTask) = mediaLock.withLock {
        val item = task.mediaItem
        val currentKey = effectiveMediaKey()
        check(connectionState.value.isConnected && (item.cameraKey == currentKey || item.cameraKey == cameraKey)) {
            "Reconnect to the original camera"
        }
        hydration?.join()
        stopVideoPlayback()
        ensurePlaymode()
        selectSlot(item.slot, drainThumbnails = true)
        if (task.variant == DownloadVariant.RAW && capabilities?.rawSend == true && !rawSendEnabledInSession) {
            try {
                camCgi(mapOf("mode" to "setsetting", "type" to "raw_img_send", "value" to "enable"))
                rawSendEnabledInSession = true
            } catch (e: CameraError) {
                if (e.code != "err_non_support" && e.code != "err_param") throw e
            }
        }
        val url = when (task.variant) {
            DownloadVariant.VIDEO -> item.videoUrl
            DownloadVariant.JPEG -> item.jpegUrl
            DownloadVariant.RAW -> item.rawUrl
            else -> null
        }
        appendLog(LogLayer.TRANSFER, "Downloading ${item.title} (${item.slot.label}) from $url")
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
        cancelBackgroundRevalidation()
        val activeSlot = currentHardwareSlot
        val ordered = if (activeSlot != null && items.size > 1) {
            items.sortedBy { if (it.slot == activeSlot) 0 else 1 }
        } else {
            items
        }
        transfers.enqueue(ordered.flatMap { it.downloadTasks(variant, exportPreset, keepOriginal, trimStartMs, trimEndMs, keepFullQualityClip) })
    }

    override fun pauseTransfer(taskId: String) = transfers.pause(taskId)
    override fun resumeTransfer(taskId: String) = transfers.resume(taskId, TransferStatus.PAUSED)
    override fun retryTransfer(taskId: String) = transfers.resume(taskId, TransferStatus.FAILED)
    override fun clearCompletedTransfers() = transfers.clear()

    private fun currentItem(item: MediaItem) = _mediaItems.value.first {
        (it.cameraKey == effectiveMediaKey() || it.cameraKey == cameraKey) && it.cacheIdentity() == item.cacheIdentity()
    }

    override suspend fun setRating(item: MediaItem, rating: Int) {
        cancelBackgroundRevalidation()
        mediaOperation {
            check(capabilities?.rating != false) { "Rating unsupported by this camera" }
            val original = currentItem(item)
            stopVideoPlayback()
            ensurePlaymode()
            val value = rating.coerceIn(0, 5)
            thumbnails.duringOriginal {
                selectSlot(item.slot, drainThumbnails = false)
                camCgi(mapOf("mode" to "editcmd", "type" to "rating", "value" to item.objectId, "value2" to value.toString()))
            }
            slotCache.update { current ->
                val cached = current[original.slot] ?: return@update current
                current + (original.slot to cached.map { if (it == original) it.copy(rating = value) else it })
            }
            _mediaItems.update { list -> list.map { if (it == original) it.copy(rating = value) else it } }
            persistSlotCache()
        }
    }

    override suspend fun toggleProtect(item: MediaItem) {
        cancelBackgroundRevalidation()
        mediaOperation {
            val original = currentItem(item)
            stopVideoPlayback()
            ensurePlaymode()
            val next = !original.isProtected
            thumbnails.duringOriginal {
                selectSlot(item.slot, drainThumbnails = false)
                camCgi(mapOf("mode" to "editcmd", "type" to if (next) "protecton" else "protectoff", "value" to item.objectId))
            }
            slotCache.update { current ->
                val cached = current[original.slot] ?: return@update current
                current + (original.slot to cached.map { if (it == original) it.copy(isProtected = next) else it })
            }
            _mediaItems.update { list -> list.map { if (it == original) it.copy(isProtected = next) else it } }
            persistSlotCache()
        }
    }

    override suspend fun deleteItems(items: List<MediaItem>) {
        cancelBackgroundRevalidation()
        mediaOperation {
            val deletable = items.map(::currentItem).filterNot { it.isProtected }.distinct()
            if (deletable.isEmpty()) return@mediaOperation
            stopVideoPlayback()
            ensurePlaymode()
            for ((slot, batch) in deletable.groupBy { it.slot }) {
                thumbnails.duringOriginal {
                    selectSlot(slot, drainThumbnails = false)
                    if (capabilities?.multiDelete == true) {
                        val ids = batch.map { it.objectId }
                        require(ids.none { it.isBlank() || '\r' in it || '\n' in it })
                        camCgi(mapOf("mode" to "delcmd", "type" to "delete", "value" to ids.size.toString()),
                            post = ids.joinToString("\r\n", postfix = "\r\n"))
                        withTimeout(60_000L) {
                            while (true) {
                                delay(500)
                                val result = camCgi(mapOf("mode" to "getprogress", "type" to "mult_del"))
                                val state = extractTagValue(result, "state")
                                if (state.equals("finish", true) || extractTagValue(result, "progress") == "100" ||
                                    extractTagValue(result, "num")?.toIntOrNull() == ids.size) break
                                check(state.equals("exec", true)) { "Deletion not confirmed" }
                            }
                        }
                        val removedIds = batch.map { it.objectId }.toSet()
                        slotCache.update { current ->
                            val cached = current[slot] ?: return@update current
                            current + (slot to cached.filterNot { it.objectId in removedIds })
                        }
                        _mediaItems.update { it - batch.toSet() }
                        persistSlotCache()
                    } else {
                        for (item in batch) {
                            soap("DestroyObject", LumixXmlParsers.destroyObjectSoap(item.objectId))
                            slotCache.update { current ->
                                val cached = current[slot] ?: return@update current
                                current + (slot to cached.filterNot { it.objectId == item.objectId })
                            }
                            _mediaItems.update { it - item }
                            persistSlotCache()
                        }
                    }
                }
            }
        }
    }

    private suspend fun bindLiveSocket(start: Int): Pair<Int, BoundDatagramSocket> {
        val manager = selector ?: SelectorManager(Dispatchers.IO).also { selector = it }
        for (port in start..65535) {
            currentCoroutineContext().ensureActive()
            try {
                return port to aSocket(manager).udp().bind(InetSocketAddress("0.0.0.0", port)) {
                    reuseAddress = true
                    receiveBufferSize = 1024 * 1024
                }
            } catch (e: kotlinx.io.IOException) {
                if (port == 65535) throw e
            }
        }
        error("No live view port available")
    }

    override suspend fun startLiveView() = liveViewLock.withLock {
        cancelAllMediaBrowsingAndJoin()
        if (videoPlaybackJob?.isActive == true || _videoPlaybackState.value.objectId != null) {
            stopVideoPlayback()
        }
        val ip = activeIp ?: return@withLock
        if (liveViewJob?.isActive == true) return@withLock
        val token = session
        liveViewJob = scope.launch {
            updateThumbnailSuppression()
            val release = acquireCameraWifiLock()
            val parser = LumixUdpLiveViewParser()
            try {
                var port = 49152
                var misses = 0
                suspend fun start() = camCgi(mapOf("mode" to "startstream", "value" to port.toString()))
                suspend fun recordMode() {
                    try {
                        camCgi(mapOf("mode" to "camcmd", "value" to (capabilities?.recordingCommand ?: "recmode")))
                        playmodeEnteredInSession = false
                        _cameraStatus.update { it.copy(cameraMode = "rec") }
                    } catch (e: CameraError) {
                        if (e.code == "err_critical") {
                            _cameraStatus.update { it.copy(canLiveView = false) }
                        }
                        throw e
                    }
                }
                mediaLock.withLock {
                    check(token === session && connectionState.value.isConnected) { "Camera disconnected" }
                    hydration?.join()
                    if (_cameraStatus.value.cameraMode != "rec") {
                        thumbnails.duringOriginal { recordMode() }
                    }
                }
                launch { info("lens")?.let { lens ->
                    val parsed = parseLensSummary(lens)
                    _cameraStatus.update {
                        it.copy(
                            lensName = lens.split(',').getOrNull(1).orEmpty(),
                            lensInfo = parsed
                        )
                    }
                } }
                while (isActive) {
                    val (bound, socket) = bindLiveSocket(port)
                    port = bound
                    try {
                        start()
                        appendLog(LogLayer.UDP, "Streaming on UDP $port")
                        while (isActive) {
                            val wait = when {
                                _liveViewFrame.value?.isLiveViewPaused == true || liveViewActionInFlight -> 1_800L
                                misses == 0 -> 1_200L
                                else -> 1_500L
                            }
                            val packet = withTimeoutOrNull(wait) { socket.receive() }
                            if (packet == null) {
                                if (liveViewActionInFlight) continue
                                misses++
                                if (misses >= 3) break
                                if (misses == 2) {
                                    val xml = camCgi(mapOf("mode" to "getstate"), maxBusyRetries = 1)
                                    if (extractTagValue(xml, "cammode") != "rec") recordMode()
                                }
                                delay(300L * misses)
                                start()
                                continue
                            }
                            if ((packet.address as? InetSocketAddress)?.hostname != ip) continue
                            parser.parsePacket(packet.packet.readByteArray())?.let {
                                misses = 0
                                _liveViewFrame.value = it
                            }
                        }
                    } finally {
                        socket.close()
                    }
                    port = if (port == 65535) 49152 else port + 1
                    delay(500L shl (misses - 3).coerceIn(0, 3))
                }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                val msg = "Live view failed: " + (e.message ?: "Unknown error")
                appendLog(LogLayer.UDP, msg, isError = true)
                _lastError.value = msg
            } finally {
                release()
                if (liveViewJob === currentCoroutineContext().job) {
                    liveViewJob = null
                }
                updateThumbnailSuppression()
            }
        }
    }

    override suspend fun stopLiveView() = liveViewLock.withLock {
        val job = liveViewJob
        liveViewJob = null
        job?.cancelAndJoin()
        _liveViewFrame.value = null
        updateThumbnailSuppression()
        if (activeIp != null) {
            withTimeoutOrNull(2_000L) {
                runCatching { camCgi(mapOf("mode" to "stopstream"), maxBusyRetries = 1) }
            }
        }
    }

    override suspend fun startVideoPlayback(item: MediaItem) = videoControlLock.withLock {
        val token = session
        cancelAllMediaBrowsingAndJoin()
        stopVideoPlaybackLocked()
        if (liveViewJob?.isActive == true) {
            stopLiveView()
        }
        val ip = activeIp ?: return@withLock
        activeVideoItem = item
        pendingSeek = null
        awaitingPausedSeekFrame = false
        _videoPlaybackState.value = UdpVideoPlaybackState(
            objectId = item.objectId,
            isLoading = true,
            isPlaying = false
        )
        updateThumbnailSuppression()
        videoPlaybackJob = scope.launch {
            val releaseWifiLock = acquireCameraWifiLock()
            try {
                // Serialize playback setup with mediaLock after cancelling any in-flight refreshMedia
                // so browseSlot / selectSlot can never collide with setplayscene / playcmd start.
                // Acquire mediaLock directly (instead of mediaOperation) so setup failures propagate
                // to _videoPlaybackState.error instead of being swallowed while the UDP loop spins.
                var port = 0
                var boundSocketRef: BoundDatagramSocket? = null
                var sceneXml = ""
                mediaLock.withLock {
                    check(token === session && connectionState.value.isConnected) { "Camera disconnected" }
                    mediaJob = currentCoroutineContext().job
                    try {
                        hydration?.join()
                        check(token === session && connectionState.value.isConnected) { "Camera disconnected" }
                        // Always force playmode before playback: leaving Live View (stopstream) can leave the
                        // camera in recmode even if cached cameraMode says "play", causing setplayscene/start err_critical.
                        initializePlayback()
                        val (boundPort, boundSocket) = bindLiveSocket(51000)
                        videoPlaybackSocket = boundSocket
                        videoPlaybackPort = boundPort
                        port = boundPort
                        boundSocketRef = boundSocket

                        suspend fun initSceneAndStart(): String = thumbnails.duringOriginal {
                            selectSlot(item.slot, drainThumbnails = false)
                            val xml = camCgi(
                                mapOf(
                                    "mode" to "playcmd",
                                    "type" to "setplayscene",
                                    "value" to boundPort.toString(),
                                    "value2" to item.objectId
                                )
                            )
                            camCgi(mapOf("mode" to "playcmd", "type" to "start"))
                            xml
                        }

                        sceneXml = try {
                            initSceneAndStart()
                        } catch (e: CameraError) {
                            if (e.code == "err_critical" || e.code == "err_busy") {
                                appendLog(LogLayer.UDP, "Video playback start got ${e.code}; re-entering playmode and retrying...")
                                initializePlayback()
                                delay(200)
                                currentHardwareSlot = null
                                initSceneAndStart()
                            } else {
                                throw e
                            }
                        }
                    } finally {
                        mediaJob = null
                    }
                }
                val socket = boundSocketRef ?: error("Failed to bind video playback UDP socket")
                val startPts = extractTagValue(sceneXml, "startpts")?.toLongOrNull() ?: 0L
                val endPts = extractTagValue(sceneXml, "endpts")?.toLongOrNull() ?: 0L
                val durationMs = ((endPts - startPts) / 45L).coerceAtLeast(0L)
                videoStartPts45k = startPts
                videoDurationMs = durationMs
                val learnedDurationSec = ((durationMs + 500L) / 1000L).toInt().takeIf { it > 0 }
                if (learnedDurationSec != null && item.durationSec != learnedDurationSec) {
                    slotCache.update { cache ->
                        val slotItems = cache[item.slot] ?: return@update cache
                        var changed = false
                        val updated = slotItems.map { existing ->
                            if (existing.objectId == item.objectId && existing.durationSec != learnedDurationSec) {
                                changed = true
                                existing.copy(durationSec = learnedDurationSec)
                            } else {
                                existing
                            }
                        }
                        if (changed) cache + (item.slot to updated) else cache
                    }
                    _mediaItems.update { list ->
                        list.map { existing ->
                            if (existing.objectId == item.objectId && existing.slot == item.slot) {
                                existing.copy(durationSec = learnedDurationSec)
                            } else existing
                        }
                    }
                    scheduleDebouncedPersistSlotCache()
                }
                videoSessionReachedEof = false
                videoFrameSeq = 0L

                val audioPlayer = PcmAudioPlayer(8000)
                videoAudioPlayer = audioPlayer
                val audioChannel = Channel<ShortArray>(capacity = 32, onBufferOverflow = BufferOverflow.DROP_OLDEST)
                videoAudioChannel = audioChannel
                videoAudioJob = launch(Dispatchers.IO) {
                    for (pcm in audioChannel) {
                        try {
                            audioPlayer.writePcm16(pcm, pcm.size)
                        } catch (_: Exception) {
                            if (!isActive) break
                        }
                    }
                }

                _videoPlaybackState.update {
                    it.copy(
                        isLoading = false,
                        isPlaying = true,
                        positionMs = 0L,
                        durationMs = durationMs,
                        error = null
                    )
                }
                appendLog(LogLayer.UDP, "Video playback on UDP $port (${item.title}, duration=${durationMs}ms)")

                while (isActive) {
                    val datagram = withTimeoutOrNull(1_000L) { socket.receive() }
                    if (datagram == null) {
                        val state = _videoPlaybackState.value
                        if (state.isPlaying && durationMs > 0L && state.positionMs >= durationMs - 2_000L) {
                            videoSessionReachedEof = true
                            videoAudioPlayer?.pause()
                            _videoPlaybackState.update {
                                it.copy(isPlaying = false, isLoading = false, positionMs = durationMs)
                            }
                        }
                        continue
                    }
                    if ((datagram.address as? InetSocketAddress)?.hostname != ip) continue
                    val packetBytes = datagram.packet.readByteArray()
                    // Drop trailing in-flight UDP packets when paused or seeking so playback freezes cleanly.
                    val acceptSingleFrame = awaitingPausedSeekFrame
                    if (!_videoPlaybackState.value.isPlaying && !acceptSingleFrame) continue
                    val parsed = LumixUdpPlaybackParser.parsePacket(packetBytes) ?: continue
                    val posMs = if (parsed.pts45k >= startPts) {
                        val computed = (parsed.pts45k - startPts) / 45L
                        if (durationMs > 0L) computed.coerceIn(0L, durationMs) else computed.coerceAtLeast(0L)
                    } else {
                        _videoPlaybackState.value.positionMs
                    }
                    val reachedEof = durationMs > 0L && posMs >= durationMs - 150L
                    if (acceptSingleFrame) {
                        if (parsed.jpegBytes != null) {
                            awaitingPausedSeekFrame = false
                            videoFrameSeq++
                            _videoPlaybackState.update {
                                it.copy(
                                    isLoading = false,
                                    isPlaying = false,
                                    positionMs = if (reachedEof) durationMs else posMs,
                                    durationMs = if (it.durationMs > 0L) it.durationMs else durationMs,
                                    frameJpeg = parsed.jpegBytes,
                                    orientationDegrees = parsed.orientationDegrees
                                )
                            }
                        }
                        continue
                    }
                    if (parsed.jpegBytes != null) {
                        videoFrameSeq++
                        _videoPlaybackState.update {
                            if (!it.isPlaying) return@update it
                            it.copy(
                                isLoading = false,
                                isPlaying = !reachedEof,
                                positionMs = if (reachedEof) durationMs else posMs,
                                durationMs = if (it.durationMs > 0L) it.durationMs else durationMs,
                                frameJpeg = parsed.jpegBytes,
                                orientationDegrees = parsed.orientationDegrees
                            )
                        }
                    } else if (parsed.pts45k >= startPts) {
                        _videoPlaybackState.update {
                            if (!it.isPlaying) return@update it
                            it.copy(
                                isLoading = if (reachedEof) false else it.isLoading,
                                isPlaying = !reachedEof,
                                positionMs = if (reachedEof) durationMs else posMs
                            )
                        }
                    } else if (reachedEof) {
                        _videoPlaybackState.update {
                            if (!it.isPlaying) return@update it
                            it.copy(isLoading = false, isPlaying = false, positionMs = durationMs)
                        }
                    }
                    if (reachedEof) {
                        videoSessionReachedEof = true
                        videoAudioPlayer?.pause()
                    } else if (_videoPlaybackState.value.isPlaying) {
                        for (chunk in parsed.audioChunks) {
                            val pcm = LumixUdpPlaybackParser.decodeMuLaw(chunk, 0, chunk.size)
                            audioChannel.trySend(pcm)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (token !== session) return@launch
                val msg = "Video playback failed: " + (e.message ?: "Unknown error")
                appendLog(LogLayer.UDP, msg, isError = true)
                _videoPlaybackState.update {
                    it.copy(isLoading = false, isPlaying = false, error = msg)
                }
            } finally {
                videoAudioChannel?.close()
                videoAudioChannel = null
                videoAudioJob?.cancel()
                videoAudioJob = null
                videoAudioPlayer?.close()
                videoAudioPlayer = null
                videoPlaybackSocket?.close()
                videoPlaybackSocket = null
                videoPlaybackPort = 0
                releaseWifiLock()
                if (videoPlaybackJob === currentCoroutineContext().job) {
                    videoPlaybackJob = null
                }
                updateThumbnailSuppression()
            }
        }
    }

    private val videoControlLock = Mutex()

    private suspend fun reinitVideoPlaybackSession(targetMs: Long, pauseBeforeRestart: Boolean) {
        val token = session
        val item = activeVideoItem ?: error("No active video item")
        val port = videoPlaybackPort.takeIf { it > 0 } ?: error("No active video playback port")
        mediaLock.withLock {
            check(token === session && activeVideoItem === item && videoPlaybackPort == port) {
                "Video playback stopped"
            }
            thumbnails.duringOriginal {
                // Cleanly tear down the ended playcmd session before creating a fresh one on the same UDP port.
                runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "stop")) }
                initializePlayback()
                selectSlot(item.slot, drainThumbnails = false)
                check(token === session && activeVideoItem === item && videoPlaybackPort == port) {
                    "Video playback stopped"
                }
                val sceneXml = camCgi(
                    mapOf(
                        "mode" to "playcmd",
                        "type" to "setplayscene",
                        "value" to port.toString(),
                        "value2" to item.objectId
                    )
                )
                val startPts = extractTagValue(sceneXml, "startpts")?.toLongOrNull()
                val endPts = extractTagValue(sceneXml, "endpts")?.toLongOrNull()
                if (startPts != null) {
                    videoStartPts45k = startPts
                    if (endPts != null) {
                        videoDurationMs = ((endPts - startPts) / 45L).coerceAtLeast(0L)
                    }
                }
                videoSessionReachedEof = false
                camCgi(mapOf("mode" to "playcmd", "type" to "start"))
                if (targetMs > 0L) {
                    if (pauseBeforeRestart) {
                        runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "pause")) }
                    }
                    camCgi(
                        mapOf(
                            "mode" to "playcmd",
                            "type" to "restart",
                            "value" to targetMs.toString(),
                            "value2" to "play"
                        )
                    )
                }
            }
        }
    }

    override suspend fun pauseVideoPlayback() {
        val state = _videoPlaybackState.value
        if (activeIp == null || state.objectId == null || videoPlaybackPort <= 0) return
        if (!state.isPlaying && !state.isLoading) return
        videoControlLock.withLock {
            command {
                val current = _videoPlaybackState.value
                if (videoPlaybackPort <= 0 || (!current.isPlaying && !current.isLoading)) return@command
                awaitingPausedSeekFrame = false
                _videoPlaybackState.update { it.copy(isPlaying = false, isLoading = false) }
                videoAudioPlayer?.pause()
                runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "pause"), maxBusyRetries = 1) }
            }
        }
    }

    override suspend fun toggleVideoPlaybackPause() {
        val state = _videoPlaybackState.value
        if (activeIp == null || state.objectId == null || videoPlaybackPort <= 0 || state.isLoading) return
        videoControlLock.withLock {
            command {
                val current = _videoPlaybackState.value
                if (current.objectId == null || videoPlaybackPort <= 0) return@command
                if (current.isPlaying) {
                    _videoPlaybackState.update { it.copy(isPlaying = false, isLoading = false) }
                    videoAudioPlayer?.pause()
                    runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "pause"), maxBusyRetries = 1) }
                } else {
                    val atEnd = current.durationMs > 0L && current.positionMs >= current.durationMs - 300L
                    val posMs = if (atEnd) 0L else current.positionMs.coerceAtLeast(0L)
                    _videoPlaybackState.update { it.copy(isLoading = true, positionMs = posMs, error = null) }
                    val seqBefore = videoFrameSeq
                    val forceReinit = videoSessionReachedEof || atEnd
                    if (forceReinit && activeVideoItem != null && videoPlaybackPort > 0) {
                        appendLog(LogLayer.UDP, "Video session reached EOF; re-initializing playback at ${posMs}ms")
                        reinitVideoPlaybackSession(targetMs = posMs, pauseBeforeRestart = false)
                    } else {
                        try {
                            camCgi(
                                mapOf(
                                    "mode" to "playcmd",
                                    "type" to "restart",
                                    "value" to posMs.toString(),
                                    "value2" to "play"
                                )
                            )
                        } catch (e: CameraError) {
                            if (activeVideoItem == null || videoPlaybackPort <= 0) throw e
                            appendLog(LogLayer.UDP, "Video restart rejected (${e.code}); re-initializing playback session at ${posMs}ms")
                            reinitVideoPlaybackSession(targetMs = posMs, pauseBeforeRestart = false)
                        }
                    }
                    videoAudioPlayer?.resume()
                    _videoPlaybackState.update { it.copy(isPlaying = true, positionMs = posMs, error = null) }
                    if (!forceReinit && activeVideoItem != null && videoPlaybackPort > 0) {
                        withTimeoutOrNull(1_200L) {
                            _videoPlaybackState.first { !it.isPlaying || videoFrameSeq != seqBefore }
                        }
                        if (_videoPlaybackState.value.isPlaying && videoFrameSeq == seqBefore && activeVideoItem != null && videoPlaybackPort > 0) {
                            appendLog(LogLayer.UDP, "No UDP frames after playcmd restart; re-initializing playback session at ${posMs}ms")
                            reinitVideoPlaybackSession(targetMs = posMs, pauseBeforeRestart = false)
                        }
                    }
                }
            }
        }
    }

    override suspend fun seekVideoPlayback(positionMs: Long, pauseAfterSeek: Boolean) {
        val state = _videoPlaybackState.value
        if (activeIp == null || state.objectId == null || videoPlaybackPort <= 0) return
        val clamped = if (videoDurationMs > 0L) {
            positionMs.coerceIn(0L, videoDurationMs)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        // Latest-wins conflation: if another seek is in flight, overwrite pendingSeek and return.
        pendingSeek = PendingSeek(clamped, pauseAfterSeek)
        if (!videoControlLock.tryLock()) return
        try {
            while (true) {
                val req = pendingSeek ?: break
                pendingSeek = null
                val targetMs = req.positionMs
                val pauseAfter = req.pauseAfterSeek
                if (activeIp == null || _videoPlaybackState.value.objectId == null || videoPlaybackPort <= 0) break
                command {
                    val wasPlaying = _videoPlaybackState.value.isPlaying
                    _videoPlaybackState.update {
                        it.copy(isLoading = true, isPlaying = false, positionMs = targetMs, error = null)
                    }
                    videoAudioPlayer?.pause()
                    val seqBefore = videoFrameSeq
                    val forceReinit = videoSessionReachedEof
                    awaitingPausedSeekFrame = pauseAfter
                    if (forceReinit && activeVideoItem != null && videoPlaybackPort > 0) {
                        appendLog(LogLayer.UDP, "Seeking after EOF; re-initializing playback session at ${targetMs}ms")
                        reinitVideoPlaybackSession(targetMs = targetMs, pauseBeforeRestart = true)
                    } else {
                        if (wasPlaying) {
                            runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "pause"), maxBusyRetries = 1) }
                        }
                        try {
                            camCgi(
                                mapOf(
                                    "mode" to "playcmd",
                                    "type" to "restart",
                                    "value" to targetMs.toString(),
                                    "value2" to "play"
                                )
                            )
                        } catch (e: CameraError) {
                            if (activeVideoItem == null || videoPlaybackPort <= 0) throw e
                            appendLog(LogLayer.UDP, "Video seek restart rejected (${e.code}); re-initializing playback session at ${targetMs}ms")
                            reinitVideoPlaybackSession(targetMs = targetMs, pauseBeforeRestart = true)
                        }
                    }
                    if (pauseAfter) {
                        if (pendingSeek == null && activeVideoItem != null && videoPlaybackPort > 0) {
                            withTimeoutOrNull(1_200L) {
                                _videoPlaybackState.first { videoFrameSeq != seqBefore || pendingSeek != null || it.objectId == null }
                            }
                            if (!forceReinit && pendingSeek == null && videoFrameSeq == seqBefore && activeVideoItem != null && videoPlaybackPort > 0) {
                                appendLog(LogLayer.UDP, "No UDP frames after paused seek restart; re-initializing playback session at ${targetMs}ms")
                                awaitingPausedSeekFrame = true
                                reinitVideoPlaybackSession(targetMs = targetMs, pauseBeforeRestart = true)
                                withTimeoutOrNull(1_200L) {
                                    _videoPlaybackState.first { videoFrameSeq != seqBefore || pendingSeek != null || it.objectId == null }
                                }
                            }
                        }
                        awaitingPausedSeekFrame = false
                        if (pendingSeek == null && activeVideoItem != null && videoPlaybackPort > 0) {
                            runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "pause"), maxBusyRetries = 1) }
                        }
                        _videoPlaybackState.update { it.copy(positionMs = targetMs, isPlaying = false, isLoading = false, error = null) }
                    } else {
                        videoAudioPlayer?.resume()
                        // Keep isLoading = true until the first new UDP video frame arrives from the new position.
                        _videoPlaybackState.update { it.copy(positionMs = targetMs, isPlaying = true, error = null) }
                        if (!forceReinit && pendingSeek == null && activeVideoItem != null && videoPlaybackPort > 0) {
                            withTimeoutOrNull(1_200L) {
                                _videoPlaybackState.first { !it.isPlaying || videoFrameSeq != seqBefore || pendingSeek != null }
                            }
                            if (pendingSeek == null && _videoPlaybackState.value.isPlaying && videoFrameSeq == seqBefore && activeVideoItem != null && videoPlaybackPort > 0) {
                                appendLog(LogLayer.UDP, "No UDP frames after seek restart; re-initializing playback session at ${targetMs}ms")
                                reinitVideoPlaybackSession(targetMs = targetMs, pauseBeforeRestart = true)
                            }
                        }
                    }
                }
            }
        } finally {
            awaitingPausedSeekFrame = false
            videoControlLock.unlock()
        }
    }

    override suspend fun stopVideoPlayback() = videoControlLock.withLock {
        stopVideoPlaybackLocked()
    }

    private suspend fun stopVideoPlaybackLocked() {
        pendingSeek = null
        awaitingPausedSeekFrame = false
        val job = videoPlaybackJob
        videoPlaybackJob = null
        val hadActivePlayback = job != null || _videoPlaybackState.value.objectId != null
        videoPlaybackSocket?.close()
        videoPlaybackSocket = null
        videoPlaybackPort = 0
        activeVideoItem = null
        videoAudioChannel?.close()
        videoAudioChannel = null
        videoAudioJob?.cancel()
        videoAudioJob = null
        videoAudioPlayer?.close()
        videoAudioPlayer = null
        job?.cancelAndJoin()
        videoStartPts45k = 0L
        videoDurationMs = 0L
        _videoPlaybackState.value = UdpVideoPlaybackState()
        updateThumbnailSuppression()
        if (hadActivePlayback && activeIp != null) {
            withTimeoutOrNull(2_000L) {
                runCatching { camCgi(mapOf("mode" to "playcmd", "type" to "stop"), maxBusyRetries = 1) }
            }
        }
    }

    private suspend fun command(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            val msg = e.message ?: "Command failed"
            appendLog(LogLayer.CGI, msg, isError = true)
            _lastError.value = msg
        }
    }

    override suspend fun triggerShutterCapture() {
        if (!captureLock.tryLock()) return
        try {
            cancelBackgroundRevalidation()
            liveViewActionInFlight = true
            command {
                camCgi(mapOf("mode" to "camcmd", "value" to "capture"))
            }
        } finally {
            liveViewActionInFlight = false
            captureLock.unlock()
        }
    }

    override suspend fun startBulb() {
        if (!captureLock.tryLock()) return
        try {
            if (_cameraStatus.value.isBulbActive) return
            cancelBackgroundRevalidation()
            liveViewActionInFlight = true
            command {
                camCgi(mapOf("mode" to "camcmd", "value" to "capture"))
                _cameraStatus.update { it.copy(isBulbActive = true) }
            }
        } finally {
            liveViewActionInFlight = false
            captureLock.unlock()
        }
    }

    override suspend fun stopBulb() {
        captureLock.withLock {
            if (!_cameraStatus.value.isBulbActive) return
            cancelBackgroundRevalidation()
            liveViewActionInFlight = true
            try {
                command {
                    camCgi(mapOf("mode" to "camcmd", "value" to "capture_cancel"))
                    _cameraStatus.update { it.copy(isBulbActive = false) }
                }
            } finally {
                liveViewActionInFlight = false
            }
        }
    }

    override suspend fun toggleVideoRecording() {
        if (!captureLock.tryLock()) return
        try {
            cancelBackgroundRevalidation()
            liveViewActionInFlight = true
            command {
                val next = !_cameraStatus.value.isRecording
                camCgi(mapOf("mode" to "camcmd", "value" to if (next) "video_recstart" else "video_recstop"))
                _cameraStatus.update { it.copy(isRecording = next) }
            }
        } finally {
            liveViewActionInFlight = false
            captureLock.unlock()
        }
    }

    override suspend fun touchAf(xPerMille: Int, yPerMille: Int) {
        if (!focusLock.tryLock()) return
        try {
            cancelBackgroundRevalidation()
            liveViewActionInFlight = true
            command {
                val coord = "$xPerMille/$yPerMille"
                // Newer Panasonic mirrorless bodies (GH5, G9, etc.) use touchscreen tap on/off (M1/s.java:205-217).
                try {
                    camCgi(mapOf("mode" to "camctrl", "type" to "touch", "value" to coord, "value2" to "on"), maxBusyRetries = 1)
                    camCgi(mapOf("mode" to "camctrl", "type" to "touch", "value" to coord, "value2" to "off"), maxBusyRetries = 1)
                } catch (e: CameraError) {
                    if (e.code != "err_non_support" && e.code != "err_param" && e.code != "err_critical" && e.code != "err_reject") throw e
                    // Fallback for older Lumix bodies that expect legacy touchaf.
                    try {
                        camCgi(mapOf("mode" to "camctrl", "type" to "touchaf", "value" to coord), maxBusyRetries = 1)
                    } catch (e2: CameraError) {
                        if (e2.code != "err_critical" && e2.code != "err_reject") throw e2
                        runCatching {
                            camCgi(mapOf("mode" to "camctrl", "type" to "touchaf_chg_pos", "value" to coord), maxBusyRetries = 1)
                        }
                        camCgi(mapOf("mode" to "camcmd", "value" to "oneshot_af"), maxBusyRetries = 1)
                    }
                }
            }
        } finally {
            liveViewActionInFlight = false
            focusLock.unlock()
        }
    }

    override suspend fun stepManualFocus(direction: String) {
        if (!focusLock.tryLock()) return
        try {
            cancelBackgroundRevalidation()
            command {
                camCgi(mapOf("mode" to "camctrl", "type" to "focus", "value" to direction), maxBusyRetries = 1)
            }
        } finally {
            focusLock.unlock()
        }
    }

    override suspend fun updateExposure(transform: (ExposureSettings) -> ExposureSettings) {
        exposureLock.withLock {
            cancelBackgroundRevalidation()
            command {
                val previous = _exposureSettings.value
                val updated = transform(previous)
                if (updated == previous) return@command
                _exposureSettings.value = updated
                try {
                    if (updated.aperture != previous.aperture) {
                        val value = when (updated.aperture) {
                            "F2.8" -> "768/256"
                            "F4.0" -> "1024/256"
                            "F5.6" -> "1280/256"
                            else -> {
                                val f = updated.aperture.trimStart('F', 'f').toDoubleOrNull()
                                if (f != null && f > 0.0) {
                                    "${round(2.0 * ln(f) / ln(2.0) * 256.0).toInt()}/256"
                                } else {
                                    updated.aperture
                                }
                            }
                        }
                        camCgi(mapOf("mode" to "setsetting", "type" to "focal", "value" to value))
                    }
                    if (updated.shutterSpeed != previous.shutterSpeed) {
                        if (updated.shutterSpeed.endsWith("d")) {
                            camCgi(
                                mapOf(
                                    "mode" to "setsetting",
                                    "type" to "shtrspeed_angle",
                                    "value" to updated.shutterSpeed.removeSuffix("d")
                                )
                            )
                        } else {
                            val value = when (updated.shutterSpeed) {
                                "1/125" -> "1792/256"
                                "1/250" -> "2048/256"
                                else -> {
                                    val n = updated.shutterSpeed.removePrefix("1/").toDoubleOrNull()
                                    if (updated.shutterSpeed.startsWith("1/") && n != null && n > 0.0) {
                                        "${round(ln(n) / ln(2.0) * 256.0).toInt()}/256"
                                    } else {
                                        updated.shutterSpeed
                                    }
                                }
                            }
                            camCgi(mapOf("mode" to "setsetting", "type" to "shtrspeed", "value" to value))
                        }
                    }
                    if (updated.iso != previous.iso) {
                        camCgi(mapOf("mode" to "setsetting", "type" to "iso", "value" to updated.iso.lowercase()))
                    }
                    if (updated.ev != previous.ev) {
                        val value = when (updated.ev) {
                            "+0.3" -> "1/3"
                            "-0.3" -> "-1/3"
                            "+0.7" -> "2/3"
                            "-0.7" -> "-2/3"
                            "+1.0" -> "1"
                            "-1.0" -> "-1"
                            "0.0", "0" -> "0"
                            else -> updated.ev.trimStart('+')
                        }
                        camCgi(mapOf("mode" to "setsetting", "type" to "exposure", "value" to value))
                    }
                    if (updated.photoStyle != previous.photoStyle) {
                        val value = when (updated.photoStyle) {
                            "V-Log L" -> "vlog_gamma"
                            "HLG" -> "hlg"
                            "Natural" -> "natural"
                            "CineLike D" -> "cinelike_d"
                            else -> updated.photoStyle.lowercase().replace(" ", "_")
                        }
                        camCgi(mapOf("mode" to "setsetting", "type" to "colormode", "value" to value))
                    }
                    if (updated.peaking != previous.peaking) {
                        camCgi(mapOf("mode" to "setsetting", "type" to "peaking", "value" to updated.peaking.lowercase()))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _exposureSettings.value = previous
                    throw e
                }
            }
        }
    }

    override suspend fun syncTimeAndGps() = command {
        val (clockValue, isDst) = currentLumixClockParam()
        if (clockValue.isBlank()) {
            appendLog(LogLayer.CGI, "Clock sync unavailable on this platform")
            return@command
        }
        val params = buildMap {
            put("mode", "setsetting")
            put("type", "clock")
            put("value", clockValue)
            if (isDst) put("value2", "on")
        }
        camCgi(params, Lane.LOW, maxBusyRetries = 1)
        appendLog(LogLayer.CGI, "Clock synced: $clockValue${if (isDst) " (DST)" else ""}")
    }

    override fun clearLogs() {
        _logs.value = emptyList()
    }

    override fun clearError() {
        _lastError.value = null
    }

    private suspend fun camCgi(
        params: Map<String, String>,
        lane: Lane = Lane.HIGH,
        post: String? = null,
        maxBusyRetries: Int = 4
    ): String {
        val token = session
        val ip = checkNotNull(activeIp)
        val url = LumixXmlParsers.buildCamCgiUrl(ip, params)
        val access = params["type"] == "req_acc"
        val maxConnectAttempts = if (access) 15 else 1
        for (attempt in 0..maxBusyRetries) {
            var result: Pair<HttpStatusCode, String>? = null
            for (connectAttempt in 0 until maxConnectAttempts) {
                currentCoroutineContext().ensureActive()
                check(token === session) { "Camera disconnected" }
                try {
                    result = cgi.submit(lane) {
                        check(token === session) { "Camera disconnected" }
                        val start = currentEpochMillis()
                        val response = controlHttp.request(url) {
                            header(HttpHeaders.UserAgent, "Apache-HttpClient")
                            if (access && connectAttempt < 6) {
                                timeout {
                                    connectTimeoutMillis = 700L
                                    socketTimeoutMillis = 1_500L
                                    requestTimeoutMillis = 2_000L
                                }
                            }
                            if (post != null) {
                                method = HttpMethod.Post
                                setBody(post)
                            }
                        }
                        val text = response.bodyAsChannel().readRemaining().readByteArray().decodeToString()
                        appendLog(LogLayer.CGI, params["mode"] + " " + (params["type"] ?: params["value"].orEmpty()),
                            latencyMs = currentEpochMillis() - start)
                        response.status to text
                    }
                    break
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    check(token === session) { "Camera disconnected" }
                    val transient = e is IOException || e is HttpRequestTimeoutException || e.cause is IOException
                    if (!access || !transient || connectAttempt >= maxConnectAttempts - 1) throw e
                    delay(100L)
                }
            }
            val (status, body) = checkNotNull(result)
            check(token === session) { "Camera disconnected" }
            val code = extractResultCode(body)
            if ((code == "err_busy" || code == "err_reject" || code == "err_retry") && attempt < maxBusyRetries) {
                delay((80L shl attempt.coerceAtMost(4)).coerceAtMost(1_500L))
                continue
            }
            if (access && (status.isSuccess() || status == HttpStatusCode.BadRequest)) return body
            if (code?.startsWith("err_") == true || code == "wifi_reset") throw CameraError(code)
            check(status.isSuccess()) { "HTTP " + status.value }
            check(code == "ok" || code == "ok_shoot_mode_changed") { "Unexpected camera reply" }
            return body
        }
        error("Camera busy")
    }

    private fun appendLog(layer: LogLayer, message: String, latencyMs: Long? = null, isError: Boolean = false) {
        println("PanaFixed[${layer.name}]${if (isError) " ERROR" else ""}: $message")
        val seq = logSeq.updateAndGet { it + 1 }
        val sec = (currentEpochMillis() / 1000) % 60
        val min = (currentEpochMillis() / 60000) % 60
        val ts = "${min.toString().padStart(2, '0')}:${sec.toString().padStart(2, '0')}"
        _logs.update { current ->
            (listOf(ProtocolLogEntry(seq, ts, layer, message, latencyMs, isError)) + current).take(200)
        }
    }
}
