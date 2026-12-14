package com.panafixed.gh5.protocol

data class CompressionResult(
    val success: Boolean,
    val outputPath: String? = null,
    val outputBytes: Long = 0L,
    val note: String? = null
)

expect object MediaCompressor {
    val supportsVideoCompression: Boolean

    suspend fun compressImage(
        inputPath: String,
        outputPath: String,
        preset: ExportPreset
    ): CompressionResult

    suspend fun compressVideo(
        inputPath: String,
        outputPath: String,
        preset: ExportPreset,
        durationSec: Int?,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null
    ): CompressionResult
}

internal val ExportPreset.supportsVideoCompression: Boolean
    get() = this != ExportPreset.ORIGINAL_ONLY && (maxBytes != null || maxVideoHeight > 0)

internal fun isVideoFilePath(path: String): Boolean {
    val ext = path.substringAfterLast('.', "").lowercase()
    return ext in VIDEO_EXTENSIONS
}

private val VIDEO_EXTENSIONS = setOf("mp4", "mov", "mts", "m2ts", "mkv", "avi", "webm", "3gp", "m4v")

fun calculateTargetVideoBitrateBps(maxBytes: Long, durationSec: Int): Long {
    val safeDuration = durationSec.coerceAtLeast(1)
    val totalBps = (maxBytes * 8L * 90L) / (100L * safeDuration)
    val audioBps = 128_000L
    return (totalBps - audioBps).coerceIn(64_000L, 12_000_000L)
}
