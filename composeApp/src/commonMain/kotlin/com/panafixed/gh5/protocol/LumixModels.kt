package com.panafixed.gh5.protocol

import kotlinx.serialization.Serializable

enum class ConnectionPhase(val stepIndex: Int, val totalSteps: Int, val label: String) {
    IDLE(0, 11, "Disconnected"),
    BLE_SCANNING(1, 11, "Scanning Bluetooth"),
    BLE_WAKING(2, 11, "Waking Camera from Sleep"),
    BLE_CONNECTING(2, 11, "Connecting Bluetooth"),
    BLE_DISCOVERING(3, 11, "Reading Bluetooth Services"),
    BLE_AUTHENTICATING(4, 11, "Authenticating Bluetooth"),
    BLE_HANDOVER(5, 11, "Starting Camera Wi-Fi"),
    WIFI_WAITING_BEACON(6, 11, "Waiting for Camera Wi-Fi"),
    WIFI_FALLBACK(7, 11, "Switching to Direct Wi-Fi"),
    WIFI_CONNECTING(7, 11, "Joining Camera Wi-Fi"),
    WIFI_WAITING_IP(8, 11, "Waiting for IP Address"),
    SSDP_DISCOVERING(9, 11, "Discovering Camera"),
    SESSION_AUTH(10, 11, "Authenticating Session"),
    SYNCING_STATE(11, 11, "Syncing Camera State"),
    READY(11, 11, "Connected"),
    ERROR(0, 11, "Connection Error")
}

data class ConnectionPipelineState(
    val phase: ConnectionPhase = ConnectionPhase.IDLE,
    val cameraName: String = "",
    val cameraIp: String? = null,
    val ssid: String? = null,
    val detail: String = "Ready to connect via BLE, Wi-Fi, QR, or Simulator",
    val elapsedMs: Long = 0L,
    val isSimulator: Boolean = false,
    val errorReason: String? = null,
    val recoveryHint: String? = null
) {
    val isConnected: Boolean get() = phase == ConnectionPhase.READY
    val isBusy: Boolean
        get() = phase != ConnectionPhase.IDLE &&
            phase != ConnectionPhase.READY &&
            phase != ConnectionPhase.ERROR
    val progressFraction: Float
        get() = when (phase) {
            ConnectionPhase.IDLE, ConnectionPhase.ERROR -> 0f
            ConnectionPhase.READY -> 1f
            else -> phase.stepIndex.toFloat() / phase.totalSteps.toFloat()
        }
}

enum class SdSlot(val id: Int, val label: String) {
    BOTH(0, "Both"),
    SLOT_1(1, "Slot 1"),
    SLOT_2(2, "Slot 2")
}

data class CameraStatus(
    val modelName: String = "",
    val batteryBars: Int = 3,
    val batteryMax: Int = 3,
    val isTemperatureHigh: Boolean = false,
    val hasDualSlots: Boolean = false,
    val activeSlot: SdSlot = SdSlot.SLOT_1,
    val slot1Count: Int? = null,
    val slot1RemainShots: Int = 0,
    val slot2Count: Int? = null,
    val slot2RemainShots: Int = 0,
    val isRecording: Boolean = false,
    val recordingElapsedSec: Int = 0,
    val isBulbActive: Boolean = false,
    val cameraMode: String = "M",
    val lensName: String = "",
    val slot1Present: Boolean? = null,
    val slot2Present: Boolean? = null,
    val canLiveView: Boolean = true,
    val wifiRssiDbm: Int? = null,
    val pingMs: Long? = null,
    val remainVideoSec: Int? = null,
    val slot1Full: Boolean = false,
    val slot2Full: Boolean = false,
    val slot1WriteLocked: Boolean = false,
    val slot2WriteLocked: Boolean = false,
    val slotFunction: String? = null,
    val lensInfo: String? = null
) {
    val signalBars: Int?
        get() {
            val rssi = wifiRssiDbm?.takeIf { it in -120..-10 }
            if (rssi != null) {
                return when {
                    rssi >= -62 -> 4
                    rssi >= -72 -> 3
                    rssi >= -82 -> 2
                    else -> 1
                }
            }
            val ping = pingMs?.takeIf { it > 0L } ?: return null
            return when {
                ping <= 50L -> 4
                ping <= 120L -> 3
                ping <= 250L -> 2
                else -> 1
            }
        }
}

enum class MediaKind {
    JPEG,
    RAW,
    RAW_JPEG,
    MP4,
    MOV,
    AVCHD
}

data class MediaItem(
    val objectId: String,
    val title: String,
    val dateTime: String,
    val slot: SdSlot,
    val kind: MediaKind,
    val rating: Int = 0,
    val isProtected: Boolean = false,
    val jpegSizeBytes: Long = 0L,
    val rawSizeBytes: Long = 0L,
    val videoSizeBytes: Long = 0L,
    val durationSec: Int? = null,
    val resolution: String = "",
    val thumbUrl: String = "",
    val largeThumbUrl: String = "",
    val jpegUrl: String? = null,
    val rawUrl: String? = null,
    val videoUrl: String? = null,
    val videoStreamUrl: String? = null,
    val iso: String = "",
    val aperture: String = "",
    val shutterSpeed: String = "",
    val cameraKey: String = "",
    val thumbnails: ThumbnailCache? = null
) {
    val primarySizeBytes: Long
        get() = when (kind) {
            MediaKind.RAW -> rawSizeBytes
            MediaKind.RAW_JPEG -> jpegSizeBytes + rawSizeBytes
            MediaKind.MP4, MediaKind.MOV, MediaKind.AVCHD -> videoSizeBytes
            MediaKind.JPEG -> jpegSizeBytes
        }

    val hasRaw: Boolean get() = rawUrl != null || kind == MediaKind.RAW || kind == MediaKind.RAW_JPEG
    val hasJpeg: Boolean get() = jpegUrl != null || kind == MediaKind.JPEG || kind == MediaKind.RAW_JPEG
    val isVideo: Boolean get() = kind == MediaKind.MP4 || kind == MediaKind.MOV || kind == MediaKind.AVCHD
}

enum class DownloadVariant(val label: String) {
    JPEG("JPEG"),
    RAW("RAW (.RW2)"),
    VIDEO("Video"),
    BOTH_RAW_AND_JPEG("RAW + JPEG")
}

@ConsistentCopyVisibility
data class ExportPreset private constructor(
    val name: String,
    val label: String,
    val shortLabel: String,
    val maxBytes: Long?,
    val maxImageDimension: Int,
    val jpegQuality: Int,
    val maxVideoHeight: Int
) {
    val custom: Boolean get() = name.startsWith("CUSTOM_")

    companion object {
        val ORIGINAL_ONLY = ExportPreset("ORIGINAL_ONLY", "Original Only", "Original", null, 0, 100, 0)
        val MESSENGER_100MB = ExportPreset("MESSENGER_100MB", "Messenger (< 100 MB)", "Messenger 100MB", 95_000_000L, 2560, 90, 1080)
        val DISCORD_20MB = ExportPreset("DISCORD_20MB", "Discord (< 20 MB)", "Discord 20MB", 19_000_000L, 1920, 84, 720)
        val DISCORD_NITRO_50MB = ExportPreset("DISCORD_NITRO_50MB", "Discord Nitro (< 50 MB)", "Nitro 50MB", 48_000_000L, 2560, 88, 1080)
        val entries = listOf(ORIGINAL_ONLY, MESSENGER_100MB, DISCORD_20MB, DISCORD_NITRO_50MB)

        fun custom(mb: Int): ExportPreset {
            require(mb in 1..999999)
            return ExportPreset("CUSTOM_${mb}MB", "$mb MB", "$mb MB", mb * 1_000_000L,
                3840, 94, if (mb < 20) 720 else 1080)
        }
    }
}

enum class TransferStatus {
    QUEUED,
    DOWNLOADING,
    COMPRESSING,
    SAVING,
    PAUSED,
    COMPLETED,
    FAILED
}

data class TransferTask(
    val id: String,
    val mediaItem: MediaItem,
    val variant: DownloadVariant,
    val exportPreset: ExportPreset = ExportPreset.ORIGINAL_ONLY,
    val keepOriginal: Boolean = true,
    val status: TransferStatus = TransferStatus.QUEUED,
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val compressedSizeBytes: Long? = null,
    val savedPath: String? = null,
    val compressedPath: String? = null,
    val errorMessage: String? = null,
    val trimStartMs: Long? = null,
    val trimEndMs: Long? = null,
    val keepFullQualityClip: Boolean = false,
    val clipPath: String? = null,
    val clipSizeBytes: Long? = null
) {
    val hasTrim: Boolean get() = (trimStartMs ?: 0L) > 0L || trimEndMs != null

    val processing: Boolean get() = status == TransferStatus.COMPRESSING || status == TransferStatus.SAVING

    val progress: Float
        get() = when {
            status == TransferStatus.COMPLETED -> 1f
            processing || totalBytes <= 0L -> 0f
            else -> (bytesTransferred.toFloat() / totalBytes).coerceIn(0f, 0.99f)
        }

    val etaSeconds: Long?
        get() = if (status == TransferStatus.DOWNLOADING && speedBytesPerSec > 0L && totalBytes > bytesTransferred) {
            (totalBytes - bytesTransferred) / speedBytesPerSec
        } else {
            null
        }
}

data class AfBox(
    val xPerMille: Int,
    val yPerMille: Int,
    val widthPerMille: Int,
    val heightPerMille: Int,
    val isFocused: Boolean
)

data class LiveViewFrame(
    val frameNumber: Long = 0L,
    val jpegBytes: ByteArray? = null,
    val pts45k: Long = 0L,
    val orientationDegrees: Int = 0,
    val afBoxes: List<AfBox> = emptyList(),
    val histogramBins: List<Int> = emptyList(),
    val audioLeftDb: Int = -48,
    val audioRightDb: Int = -48,
    val isLiveViewPaused: Boolean = false
)

data class UdpVideoPlaybackState(
    val objectId: String? = null,
    val isLoading: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val frameJpeg: ByteArray? = null,
    val orientationDegrees: Int = 0,
    val error: String? = null
)

data class ExposureSettings(
    val aperture: String = "F2.8",
    val shutterSpeed: String = "1/125",
    val iso: String = "400",
    val ev: String = "0.0",
    val whiteBalance: String = "AWB",
    val afMode: String = "1-Area",
    val driveMode: String = "Single",
    val photoStyle: String = "V-Log L",
    val peaking: String = "Low",
    val shutterAngleMode: Boolean = false
)

enum class LogLayer {
    BLE, WIFI, SSDP, CGI, DLNA, UDP, TRANSFER, SIM
}

data class ProtocolLogEntry(
    val id: Long,
    val timestamp: String,
    val layer: LogLayer,
    val message: String,
    val latencyMs: Long? = null,
    val isError: Boolean = false
)

@Serializable
data class SavedCameraProfile(
    val id: String,
    val nickname: String,
    val modelName: String = "LUMIX Camera",
    val ssid: String = "",
    val password: String = "",
    val bleMac: String = "",
    val normalizedCameraId: String = "",
    val softApOpen: Boolean = false,
    val lastIp: String = "192.168.54.1",
    val hasDualSlots: Boolean = false,
    val lastConnectedEpochMs: Long = 0L
) {
    val displayName: String get() = nickname.ifBlank { modelName.ifBlank { "LUMIX Camera" } }
}

@Serializable
data class SavedCamerasState(
    val cameras: List<SavedCameraProfile> = emptyList(),
    val activeCameraId: String? = null
)

data class BleDiscoveredCamera(
    val name: String,
    val bleMac: String,
    val isPairingMode: Boolean = false,
    val rssi: Int = -60
)

data class BleConnectOutcome(
    val ip: String,
    val ssid: String,
    val password: String,
    val bleMac: String,
    val displayName: String,
    val normalizedCameraId: String = "",
    val softApOpen: Boolean = false
)
