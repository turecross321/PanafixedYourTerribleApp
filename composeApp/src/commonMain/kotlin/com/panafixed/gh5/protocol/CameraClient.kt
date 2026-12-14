package com.panafixed.gh5.protocol

import kotlinx.coroutines.flow.StateFlow

interface CameraClient {
    val connectionState: StateFlow<ConnectionPipelineState>
    val cameraStatus: StateFlow<CameraStatus>
    val exposureSettings: StateFlow<ExposureSettings>
    val liveViewFrame: StateFlow<LiveViewFrame?>
    val videoPlaybackState: StateFlow<UdpVideoPlaybackState>
    val mediaItems: StateFlow<List<MediaItem>>
    val isLoadingMedia: StateFlow<Boolean>
    val isShowingCachedMedia: StateFlow<Boolean>
    val mediaCacheUpdatedEpochMs: StateFlow<Long?>
    val transferQueue: StateFlow<List<TransferTask>>
    val logs: StateFlow<List<ProtocolLogEntry>>
    val lastError: StateFlow<String?>

    suspend fun connectDirectIp(ip: String, label: String = "LUMIX DC-GH5")
    suspend fun connectSimulator()
    suspend fun disconnect()
    suspend fun powerOffCamera() = disconnect()
    fun reportConnectionPhase(
        phase: ConnectionPhase,
        errorReason: String? = null,
        cameraLabel: String? = null
    ) {}

    suspend fun refreshMedia(slot: SdSlot, forceRefresh: Boolean = false)
    fun loadCachedMediaForCamera(cameraCacheKey: String) {}
    fun enqueueDownload(
        items: List<MediaItem>,
        variant: DownloadVariant,
        exportPreset: ExportPreset = ExportPreset.ORIGINAL_ONLY,
        keepOriginal: Boolean = true,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null,
        keepFullQualityClip: Boolean = false
    )
    fun pauseTransfer(taskId: String)
    fun resumeTransfer(taskId: String)
    fun retryTransfer(taskId: String)
    fun clearCompletedTransfers()

    suspend fun setRating(item: MediaItem, rating: Int)
    suspend fun toggleProtect(item: MediaItem)
    suspend fun deleteItems(items: List<MediaItem>)

    suspend fun startLiveView()
    suspend fun stopLiveView()
    suspend fun startVideoPlayback(item: MediaItem) {}
    suspend fun pauseVideoPlayback() {}
    suspend fun toggleVideoPlaybackPause() {}
    suspend fun seekVideoPlayback(positionMs: Long, pauseAfterSeek: Boolean = false) {}
    suspend fun stopVideoPlayback() {}
    suspend fun triggerShutterCapture()
    suspend fun startBulb()
    suspend fun stopBulb()
    suspend fun toggleVideoRecording()
    suspend fun touchAf(xPerMille: Int, yPerMille: Int)
    suspend fun stepManualFocus(direction: String)
    suspend fun updateExposure(transform: (ExposureSettings) -> ExposureSettings)
    suspend fun syncTimeAndGps()
    fun clearLogs()
    fun clearError() {}
}
