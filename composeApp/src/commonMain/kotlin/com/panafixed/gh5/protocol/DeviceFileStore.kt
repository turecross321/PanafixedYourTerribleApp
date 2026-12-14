package com.panafixed.gh5.protocol

expect fun fileExistsOnDevice(path: String): Boolean

expect fun simulatorOutputFilePath(fileName: String): String

expect fun writePlaceholderFile(path: String, text: String)

expect fun systemLanguageCode(): String

expect fun readConfigText(fileName: String): String?

expect fun writeConfigText(fileName: String, content: String)

internal expect fun mediaDirectory(): String
internal expect fun thumbnailDirectory(): String
internal expect fun acquireCameraWifiLock(): () -> Unit
internal expect fun currentLumixClockParam(): Pair<String, Boolean>
internal expect fun publishMediaToGallery(
    filePath: String,
    isVideo: Boolean,
    isCompressed: Boolean = false
): String?
internal expect fun currentCameraWifiRssiDbm(): Int?

data class ExportStorageVolume(
    val id: String,
    val label: String,
    val isRemovable: Boolean,
    val availableBytes: Long? = null
)

internal expect fun availableExportVolumes(): List<ExportStorageVolume>
internal expect fun selectedExportVolumeId(): String
internal expect fun setSelectedExportVolumeId(volumeId: String)
internal expect fun availableExportStorageBytes(): Long?
expect fun currentEpochMillis(): Long

