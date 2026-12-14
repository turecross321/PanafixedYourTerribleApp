package com.panafixed.gh5.protocol

import kotlinx.serialization.Serializable

@Serializable
data class ExportCopy(
    val path: String,
    val bytes: Long,
    val compressed: Boolean,
    val trimmed: Boolean,
    val variant: DownloadVariant,
    val trimStartMs: Long? = null,
    val trimEndMs: Long? = null
)

@Serializable
data class DownloadHistoryEntry(
    val id: String = "",
    val key: String,
    val title: String,
    val dateTime: String,
    val kindName: String,
    val variant: DownloadVariant,
    val copies: List<ExportCopy>,
    val downloadedAtEpochMs: Long = 0L
) {
    val entryId: String get() = id.ifBlank { key }
    fun toMediaItem(): MediaItem = MediaItem(
        objectId = key,
        title = title,
        dateTime = dateTime,
        slot = SdSlot.SLOT_1,
        kind = MediaKind.entries.firstOrNull { it.name == kindName } ?: when (variant) {
            DownloadVariant.VIDEO -> MediaKind.MP4
            DownloadVariant.RAW -> MediaKind.RAW
            else -> MediaKind.JPEG
        }
    )

    fun displayTitle(): String = formatDisplayTitle(title, dateTime, key)
}

internal fun formatDisplayTitle(title: String, dateTime: String, fallback: String = ""): String {
    val cleanTitle = title.trim()
    if (cleanTitle.isNotEmpty()) return cleanTitle
    val cleanedDate = dateTime.trim().replace('T', ' ')
    val formattedDate = if (cleanedDate.length >= 16 && cleanedDate[10] == ' ' && cleanedDate[13] == ':') {
        cleanedDate.substring(0, 16)
    } else {
        cleanedDate
    }
    return formattedDate.ifEmpty { fallback }
}

internal fun MediaItem.displayTitle(): String = formatDisplayTitle(title, dateTime, objectId)

internal fun MediaItem.exportKey() = cacheIdentity() + "\u0000$dateTime\u0000$primarySizeBytes"

internal fun TransferTask.copies(): List<ExportCopy> = buildList {
    if (status != TransferStatus.COMPLETED && !(status == TransferStatus.FAILED && errorMessage in setOf("EXPORT_FOLDER", "CUSTOM_LIMIT", "ENCODE_ERROR"))) return@buildList
    savedPath?.let { add(ExportCopy(it, totalBytes, false, false, variant)) }
    clipPath?.let { add(ExportCopy(it, clipSizeBytes ?: 0L, false, true, variant, trimStartMs ?: 0L, trimEndMs)) }
    compressedPath?.let {
        add(
            ExportCopy(
                path = it,
                bytes = compressedSizeBytes ?: 0L,
                compressed = exportPreset != ExportPreset.ORIGINAL_ONLY,
                trimmed = hasTrim,
                variant = variant,
                trimStartMs = if (hasTrim) (trimStartMs ?: 0L) else null,
                trimEndMs = if (hasTrim) trimEndMs else null
            )
        )
    }
}

internal expect fun exportFolders(): List<String>
internal expect fun openExportFolder(path: String): Boolean

internal expect fun openExportCopy(copy: ExportCopy): Boolean
internal expect fun shareExportCopy(copy: ExportCopy): Boolean
internal expect fun exportThumbnail(path: String): ByteArray?
internal expect fun exportDiagnosticReport(reportText: String): String?
internal expect fun deleteAllExportedFiles(knownPaths: Collection<String>, compressedOnly: Boolean = false): Int

internal fun buildDiagnosticReport(
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    activeCamera: SavedCameraProfile?,
    logs: List<ProtocolLogEntry>
): String = buildString {
    appendLine("=== PanaFixed Diagnostic Report ===")
    appendLine("Connection phase: ${connectionState.phase}")
    appendLine("Connected: ${connectionState.isConnected} | Simulator: ${connectionState.isSimulator}")
    appendLine("Camera name: ${connectionState.cameraName} | IP: ${connectionState.cameraIp ?: "none"}")
    if (!connectionState.errorReason.isNullOrBlank()) {
        appendLine("Error reason: ${connectionState.errorReason}")
    }
    if (activeCamera != null) {
        appendLine("Saved camera: id=${activeCamera.id} name='${activeCamera.displayName}' ssid='${activeCamera.ssid}' lastIp='${activeCamera.lastIp}' bleMac='${activeCamera.bleMac}' hasPassword=${activeCamera.password.isNotBlank()}")
    }
    appendLine("Camera status: model='${cameraStatus.modelName}' mode=${cameraStatus.cameraMode} battery=${cameraStatus.batteryBars}/${cameraStatus.batteryMax} slot=${cameraStatus.activeSlot} rssi=${cameraStatus.wifiRssiDbm} pingMs=${cameraStatus.pingMs} rec=${cameraStatus.isRecording}")
    val timings = runCatching { readConfigText("connection_phase_timings.json") }.getOrNull()
    if (!timings.isNullOrBlank()) {
        appendLine("Learned phase timings: $timings")
    }
    appendLine()
    appendLine("=== Protocol Logs (${logs.size}) ===")
    logs.forEach { entry ->
        val err = if (entry.isError) " [ERROR]" else ""
        val lat = entry.latencyMs?.let { " (${it}ms)" }.orEmpty()
        appendLine("[${entry.timestamp}] [${entry.layer}]$err$lat ${entry.message}")
    }
}
