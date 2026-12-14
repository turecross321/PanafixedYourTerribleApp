package com.panafixed.gh5.protocol

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentLength
import io.ktor.http.isSuccess
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.time.TimeSource

internal fun MediaItem.downloadTasks(
    request: DownloadVariant,
    preset: ExportPreset,
    keep: Boolean,
    trimStartMs: Long? = null,
    trimEndMs: Long? = null,
    keepFullQualityClip: Boolean = false
): List<TransferTask> {
    val variants = when {
        isVideo -> listOf(DownloadVariant.VIDEO)
        request == DownloadVariant.BOTH_RAW_AND_JPEG -> listOf(DownloadVariant.RAW, DownloadVariant.JPEG)
        rawUrl == null -> listOf(DownloadVariant.JPEG)
        jpegUrl == null -> listOf(DownloadVariant.RAW)
        else -> listOf(request)
    }
    return variants.mapNotNull { variant ->
        val size = when (variant) {
            DownloadVariant.VIDEO -> videoUrl?.let { videoSizeBytes }
            DownloadVariant.RAW -> rawUrl?.let { rawSizeBytes }
            DownloadVariant.JPEG -> jpegUrl?.let { jpegSizeBytes }
            else -> null
        } ?: return@mapNotNull null
        val raw = variant == DownloadVariant.RAW
        val isVideoTask = variant == DownloadVariant.VIDEO || isVideo
        val effectiveTrimStartMs = trimStartMs.takeIf { isVideoTask }
        val effectiveTrimEndMs = trimEndMs.takeIf { isVideoTask }
        val hasTrim = (effectiveTrimStartMs ?: 0L) > 0L || effectiveTrimEndMs != null
        val skipVideoCompression = isVideoTask &&
            (!preset.supportsVideoCompression || !MediaCompressor.supportsVideoCompression)
        val keepOriginalForTask = raw ||
            (skipVideoCompression && !(hasTrim && MediaCompressor.supportsVideoCompression)) ||
            keep
        TransferTask(
            id = io.ktor.util.generateNonce(), mediaItem = this, variant = variant,
            exportPreset = if (raw || skipVideoCompression) ExportPreset.ORIGINAL_ONLY else preset,
            keepOriginal = keepOriginalForTask, totalBytes = size,
            keepFullQualityClip = keepFullQualityClip && hasTrim && !skipVideoCompression && isVideoTask,
            trimStartMs = effectiveTrimStartMs,
            trimEndMs = effectiveTrimEndMs
        )
    }
}

private val TransferTask.url: String get() = checkNotNull(when (variant) {
    DownloadVariant.VIDEO -> mediaItem.videoUrl
    DownloadVariant.JPEG -> mediaItem.jpegUrl
    DownloadVariant.RAW -> mediaItem.rawUrl
    else -> null
})

internal fun TransferTask.outputName(): String {
    val suffix = url.substringBefore('?').substringBefore('#').substringAfterLast('.', "").lowercase()
    val extension = when (variant) {
        DownloadVariant.RAW -> if (suffix == "raw") "raw" else "rw2"
        DownloadVariant.JPEG -> "jpg"
        else -> when (mediaItem.kind) {
            MediaKind.MOV -> "mov"
            MediaKind.AVCHD -> if (suffix == "m2ts") "m2ts" else "mts"
            else -> "mp4"
        }
    }
    val stem = mediaItem.title.replace(Regex("""(?i)\.(jpe?g|rw2|raw|mp4|mov|m2?ts)$"""), "")
        .replace(Regex("""[^\p{L}\p{N}._ -]"""), "_").trim('.', ' ').take(60).ifBlank { "Lumix" }
    return "$stem.$extension"
}

private val rangePattern = Regex("""bytes (\d+)-(\d+)/(\d+)""", RegexOption.IGNORE_CASE)

internal data class SavedDownload(val path: String, val size: Long, val usedHardwareConvert: Boolean = false)

/** Only the single download worker writes parts. The original remains private until EOF is verified. */
internal suspend fun streamDownload(
    http: HttpClient, task: TransferTask, directory: String,
    progress: (bytes: Long, total: Long, speed: Long) -> Unit
): SavedDownload {
    val dir = Path(directory)
    SystemFileSystem.createDirectories(dir)
    val name = task.outputName()
    val key = storageKey(task.mediaItem.cacheIdentity() + "\u0000" + task.url)
    val originalPart = Path(dir, "$key.part")
    var offset = SystemFileSystem.metadataOrNull(originalPart)?.size ?: 0L
    var allowHardwareConvert = task.variant == DownloadVariant.JPEG && !task.exportPreset.custom &&
        !task.keepOriginal &&
        task.exportPreset != ExportPreset.ORIGINAL_ONLY
    val buffer = ByteArray(256 * 1024)
    while (true) {
        val useHardwareConvert = allowHardwareConvert && offset == 0L
        // X-CONVERT returns a different JPEG. Its partial bytes cannot prefix the original.
        val part = if (useHardwareConvert) Path(dir, "$key.converted.part") else originalPart
        val saved = http.prepareGet(task.url) {
            header(HttpHeaders.UserAgent, "Apache-HttpClient")
            if (useHardwareConvert) header("X-CONVERT", "MediumSize")
            if (offset > 0) header("Range", "bytes=$offset-")
        }.execute { response ->
            if (useHardwareConvert && !response.status.isSuccess()) {
                allowHardwareConvert = false
                return@execute null
            }
            if (response.status == HttpStatusCode.RequestedRangeNotSatisfiable && offset > 0) {
                offset = 0
                return@execute null
            }
            val total = when (response.status) {
                HttpStatusCode.OK -> {
                    offset = 0 // This camera ignored Range. Never append a full response.
                    response.contentLength() ?: if (useHardwareConvert) 0L else (response.headers["X-FILE_SIZE"]?.toLongOrNull() ?: task.totalBytes)
                }
                HttpStatusCode.PartialContent -> {
                    val range = rangePattern.matchEntire(response.headers["Content-Range"].orEmpty())
                        ?: error("Missing Content-Range")
                    val (start, end, size) = range.destructured
                    check(start.toLong() == offset && end.toLong() == size.toLong() - 1 && offset < size.toLong()) {
                        "Incorrect resume range"
                    }
                    size.toLong()
                }
                else -> error("Media request failed (HTTP " + response.status.value + ")")
            }
            val channel = response.bodyAsChannel()
            val clock = TimeSource.Monotonic.markNow()
            var lastMs = 0L
            var previous = offset
            var bytes = offset
            var speed = 0L
            SystemFileSystem.sink(part, append = offset > 0).buffered().use { sink ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = channel.readAvailable(buffer, 0, buffer.size)
                    if (count < 0) break
                    if (count == 0) continue
                    sink.write(buffer, 0, count)
                    bytes += count
                    val now = clock.elapsedNow().inWholeMilliseconds
                    if (now - lastMs >= 125) {
                        val sample = (bytes - previous) * 1000 / (now - lastMs)
                        speed = if (speed == 0L) sample else (7 * speed + 3 * sample) / 10
                        progress(bytes, total, speed)
                        lastMs = now
                        previous = bytes
                    }
                }
            }
            currentCoroutineContext().ensureActive()
            check(bytes > 0 && (total <= 0 || bytes == total)) { "Incomplete download ($bytes of $total bytes)" }
            var destination = Path(dir, name)
            var counter = 1
            while (SystemFileSystem.exists(destination)) {
                destination = Path(dir, name.substringBeforeLast('.') + "_"+ counter++ + "." + name.substringAfterLast('.'))
            }
            SystemFileSystem.atomicMove(part, destination)
            SavedDownload(destination.toString(), bytes, usedHardwareConvert = useHardwareConvert)
        }
        if (saved != null) return saved
    }
}

internal class MediaTransfers(
    scope: CoroutineScope,
    private val http: HttpClient,
    private val thumbnails: ThumbnailCache,
    private val prepare: suspend (TransferTask) -> Unit,
    private val log: (String) -> Unit
) {
    private val queue = MutableStateFlow<List<TransferTask>>(emptyList())
    val tasks = queue.asStateFlow()
    private val compression = Channel<TransferTask>(capacity = Channel.UNLIMITED)
    private val galleryPublish = Channel<TransferTask>(capacity = Channel.UNLIMITED)
    private val videoCompressLock = Mutex()
    val busy get() = tasks.value.any {
        it.status == TransferStatus.DOWNLOADING || it.status == TransferStatus.QUEUED
    }

    init {
        scope.launch {
            while (isActive) {
                queue.first { list -> list.any { it.status == TransferStatus.QUEUED } }
                val releaseWifiLock = acquireCameraWifiLock()
                try {
                    while (isActive) {
                        val task = queue.value.firstOrNull { it.status == TransferStatus.QUEUED } ?: break
                        change(task.id, TransferStatus.QUEUED) { it.copy(status = TransferStatus.DOWNLOADING) }
                        if (!isDownloading(task.id)) continue
                        // Cancelling a blocked socket read also flushes/closes the partial file.
                        val download = launch { download(task) }
                        val monitor = launch {
                            queue.first { list ->
                                list.any { it.id == task.id && (it.status == TransferStatus.PAUSED || it.status == TransferStatus.QUEUED) }
                            }
                            download.cancel()
                        }
                        download.join()
                        monitor.cancel()
                        val finalStatus = queue.value.firstOrNull { it.id == task.id }?.status
                        val abortedOrFailed = download.isCancelled ||
                            finalStatus == TransferStatus.PAUSED ||
                            finalStatus == TransferStatus.FAILED
                        if (abortedOrFailed && queue.value.any { it.status == TransferStatus.QUEUED }) {
                            // Only sleep when tearing down an aborted/failed port-50001 TCP socket.
                            delay(250L)
                        }
                    }
                } finally {
                    releaseWifiLock()
                }
            }
        }
        repeat(2) {
            scope.launch(Dispatchers.Default) {
                for (task in compression) compress(task)
            }
        }
        scope.launch(Dispatchers.IO) {
            for (request in galleryPublish) {
                publishToGallery(request)
            }
        }
    }

    private fun isDownloading(id: String) = queue.value.any { it.id == id && it.status == TransferStatus.DOWNLOADING }

    private suspend fun download(task: TransferTask) {
        try {
            // Run prepare() outside thumbnails.duringOriginal so lock order is strictly
            // mediaLock -> duringOriginal everywhere (avoiding AB-BA deadlock with browseSlot),
            // and shield its short CGI setup from mid-flight pause cancellation.
            withContext(NonCancellable) {
                withTimeout(15_000L) { prepare(task) }
            }
            currentCoroutineContext().ensureActive()
            val result = thumbnails.duringOriginal {
                streamDownload(http, task, mediaDirectory()) { bytes, total, speed ->
                    change(task.id, TransferStatus.DOWNLOADING) {
                        it.copy(bytesTransferred = bytes, totalBytes = total, speedBytesPerSec = speed)
                    }
                }
            }
            val isVideo = task.variant == DownloadVariant.VIDEO || task.mediaItem.isVideo
            val canTrimVideo = isVideo && task.hasTrim && MediaCompressor.supportsVideoCompression
            val alreadyFitsPreset = result.usedHardwareConvert &&
                !task.keepOriginal &&
                task.exportPreset.maxBytes?.let { result.size <= it } == true
            val compress = !alreadyFitsPreset && (canTrimVideo || (
                task.exportPreset != ExportPreset.ORIGINAL_ONLY &&
                    task.variant != DownloadVariant.RAW &&
                    (!isVideo || (task.exportPreset.supportsVideoCompression && MediaCompressor.supportsVideoCompression))
                ))
            val saved = task.copy(
                status = if (compress) TransferStatus.COMPRESSING else TransferStatus.SAVING,
                savedPath = result.path, bytesTransferred = result.size, totalBytes = result.size, speedBytesPerSec = 0
            )
            change(task.id, TransferStatus.DOWNLOADING) { saved }
            if (compress) compression.send(saved) else galleryPublish.send(saved)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            change(task.id, TransferStatus.DOWNLOADING) {
                it.copy(status = TransferStatus.FAILED, speedBytesPerSec = 0L, errorMessage = e.message)
            }
        }
    }

    private suspend fun compress(task: TransferTask) {
        val input = checkNotNull(task.savedPath)
        val isVideo = task.variant == DownloadVariant.VIDEO || task.mediaItem.isVideo || isVideoFilePath(input)
        val canProcessVideo = MediaCompressor.supportsVideoCompression &&
            (task.exportPreset.supportsVideoCompression || task.hasTrim)
        if (isVideo && !canProcessVideo) {
            queueForPublish(task)
            return
        }
        suspend fun render(preset: ExportPreset): CompressionResult {
            val suffix = if (preset == ExportPreset.ORIGINAL_ONLY) "_trimmed" else "_" + preset.name.lowercase()
            val stem = input.substringBeforeLast('.') + suffix
            val ext = if (isVideo) "mp4" else "jpg"
            var path = "$stem.$ext"
            var n = 1
            while (fileExistsOnDevice(path)) path = "${stem}_${n++}.$ext"
            val result = try {
                if (isVideo) videoCompressLock.withLock {
                    MediaCompressor.compressVideo(
                        input, path, preset, task.mediaItem.durationSec, task.trimStartMs, task.trimEndMs
                    )
                } else MediaCompressor.compressImage(input, path, preset)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                CompressionResult(false, note = e.message)
            }
            val valid = result.success && result.outputPath == path && result.outputBytes > 0 && fileExistsOnDevice(path)
            val oversized = preset.custom && result.outputBytes > checkNotNull(preset.maxBytes)
            if (valid && !oversized) return result
            runCatching { SystemFileSystem.delete(Path(path)) }
            log(result.note ?: "Could not render $suffix")
            return CompressionResult(false, note = if (oversized) "CUSTOM_LIMIT" else "ENCODE_ERROR")
        }

        // Both renders use the same camera download and the same in/out points.
        val primary = render(task.exportPreset)
        val clip = if (task.keepFullQualityClip) render(ExportPreset.ORIGINAL_ONLY) else null
        queueForPublish(task.copy(
            compressedPath = primary.outputPath,
            compressedSizeBytes = primary.outputBytes.takeIf { primary.success },
            clipPath = clip?.outputPath,
            clipSizeBytes = clip?.takeIf { it.success }?.outputBytes,
            errorMessage = when {
                !primary.success -> primary.note
                clip?.success == false -> clip.note
                else -> null
            }
        ))
    }

    private suspend fun queueForPublish(task: TransferTask) {
        val saving = task.copy(status = TransferStatus.SAVING)
        change(task.id, TransferStatus.COMPRESSING) { saving }
        galleryPublish.send(saving)
    }

    private fun publishToGallery(task: TransferTask) {
        val video = task.variant == DownloadVariant.VIDEO || task.mediaItem.isVideo
        val input = checkNotNull(task.savedPath)
        val keep = task.keepOriginal || (!task.hasTrim && task.exportPreset == ExportPreset.ORIGINAL_ONLY)
        fun publish(path: String, compressed: Boolean): String? =
            runCatching { publishMediaToGallery(path, video, compressed) }.getOrNull()
        val output = task.compressedPath?.let { publish(it, task.exportPreset != ExportPreset.ORIGINAL_ONLY) }
        val fullClip = task.clipPath?.let { publish(it, false) }
        val original = if (keep) publish(input, false) else null
        val failed = task.errorMessage != null || (keep && original == null) ||
            (task.compressedPath != null && output == null) || (task.clipPath != null && fullClip == null)
        if (!failed) {
            if (!keep || (original != null && original != input)) {
                runCatching { SystemFileSystem.delete(Path(input)) }
            }
            if (task.compressedPath != null && output != null && output != task.compressedPath) {
                runCatching { SystemFileSystem.delete(Path(task.compressedPath)) }
            }
            if (task.clipPath != null && fullClip != null && fullClip != task.clipPath) {
                runCatching { SystemFileSystem.delete(Path(task.clipPath)) }
            }
        }
        change(task.id, TransferStatus.SAVING) {
            it.copy(
                status = if (failed) TransferStatus.FAILED else TransferStatus.COMPLETED,
                savedPath = original,
                clipPath = fullClip,
                clipSizeBytes = task.clipSizeBytes.takeIf { fullClip != null },
                compressedPath = output,
                compressedSizeBytes = task.compressedSizeBytes.takeIf { output != null },
                errorMessage = task.errorMessage ?: if (failed) "EXPORT_FOLDER" else null
            )
        }
    }

    private fun change(id: String, status: TransferStatus, update: (TransferTask) -> TransferTask) {
        queue.update { list -> list.map { if (it.id == id && it.status == status) update(it) else it } }
    }

    fun enqueue(tasks: List<TransferTask>) = queue.update { it + tasks }
    fun clear() = queue.update { list -> list.filterNot { it.status == TransferStatus.COMPLETED } }
    fun pause(id: String? = null) = queue.update { list ->
        list.map {
            if ((id == null || it.id == id) && (it.status == TransferStatus.DOWNLOADING || it.status == TransferStatus.QUEUED))
                it.copy(status = TransferStatus.PAUSED, speedBytesPerSec = 0L) else it
        }
    }
    fun resume(id: String, status: TransferStatus) = change(id, status) {
        it.copy(status = TransferStatus.QUEUED, errorMessage = null,
            savedPath = null, compressedPath = null, compressedSizeBytes = null, clipPath = null, clipSizeBytes = null)
    }
}
