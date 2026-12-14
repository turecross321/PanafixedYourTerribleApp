package com.panafixed.gh5.protocol

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import platform.Foundation.NSDate
import platform.Foundation.NSHomeDirectory
import platform.Foundation.timeIntervalSince1970

private val configDir get() = Path(NSHomeDirectory(), "Library", "Application Support", "PanaFixed")

actual fun fileExistsOnDevice(path: String): Boolean = path.isNotBlank() && SystemFileSystem.exists(Path(path))

actual fun simulatorOutputFilePath(fileName: String): String = Path(NSHomeDirectory(), "tmp", fileName).toString()

actual fun writePlaceholderFile(path: String, text: String) {
    SystemFileSystem.sink(Path(path)).buffered().use { it.writeString(text) }
}

actual fun systemLanguageCode(): String = "en"

actual fun readConfigText(fileName: String): String? = runCatching {
    SystemFileSystem.source(Path(configDir, fileName)).buffered().use { it.readString() }
}.getOrNull()

actual fun writeConfigText(fileName: String, content: String) {
    SystemFileSystem.createDirectories(configDir)
    writePlaceholderFile(Path(configDir, fileName).toString(), content)
}

internal actual fun mediaDirectory(): String = Path(NSHomeDirectory(), "Documents", "PanaFixed").toString()
internal actual fun thumbnailDirectory(): String = Path(NSHomeDirectory(), "Library", "Caches", "thumbnails").toString()
internal actual fun acquireCameraWifiLock(): () -> Unit = {}
internal actual suspend fun discoverPlatformCamera(): String? = null
internal actual fun currentLumixClockParam(): Pair<String, Boolean> = "" to false
internal actual fun publishMediaToGallery(
    filePath: String,
    isVideo: Boolean,
    isCompressed: Boolean
): String? = filePath
internal actual fun currentCameraWifiRssiDbm(): Int? = null

internal actual fun exportFolders() = emptyList<String>()
internal actual fun openExportFolder(path: String) = false

internal actual fun openExportCopy(copy: ExportCopy) = false
internal actual fun shareExportCopy(copy: ExportCopy) = false
internal actual fun exportThumbnail(path: String): ByteArray? = null
internal actual fun exportDiagnosticReport(reportText: String): String? = null
internal actual fun deleteAllExportedFiles(knownPaths: Collection<String>, compressedOnly: Boolean): Int = 0

internal actual fun availableExportVolumes(): List<ExportStorageVolume> = emptyList()
internal actual fun selectedExportVolumeId(): String = ""
internal actual fun setSelectedExportVolumeId(volumeId: String) {}
internal actual fun availableExportStorageBytes(): Long? = null
actual fun currentEpochMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()
