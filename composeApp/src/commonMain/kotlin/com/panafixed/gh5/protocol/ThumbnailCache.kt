package com.panafixed.gh5.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

internal const val MAX_THUMBNAIL_BYTES = 1024 * 1024

internal fun MediaItem.cacheIdentity() =
    listOf(cameraKey, slot.id, objectId, title).joinToString("\u0000")

/** Visible cells own their requests. Cached reads never wait behind an original download. */
class ThumbnailCache internal constructor(
    private val directory: String,
    private val memoryLimit: Int = 6 * 1024 * 1024,
    private val onMetadataNeeded: ((MediaItem) -> Unit)? = null,
    private val fetch: suspend (String) -> ByteArray?
) {
    private val memory = linkedMapOf<String, ByteArray>()
    private var memorySize = 0
    private val memoryLock = Mutex()
    private val stripes = Array(64) { Mutex() }
    private val exclusiveLock = Mutex()
    private val permits = Semaphore(3)
    private val pauseCount = MutableStateFlow(0)
    private val suppressed = MutableStateFlow(false)

    internal fun setNetworkSuppressed(value: Boolean) {
        suppressed.value = value
    }

    internal suspend fun <T> duringOriginal(block: suspend () -> T): T {
        // Serialize exclusive callers so two workers can never deadlock each holding partial permits,
        // and use a refcount so overlapping exits never prematurely resume port-50001 traffic.
        return exclusiveLock.withLock {
            pauseCount.update { it + 1 }
            try {
                permits.withPermit { permits.withPermit { permits.withPermit { block() } } }
            } finally {
                pauseCount.update { (it - 1).coerceAtLeast(0) }
            }
        }
    }

    internal suspend fun <T> withNetworkPermit(block: suspend () -> T): T {
        while (true) {
            pauseCount.first { it == 0 }
            suppressed.first { !it }
            permits.withPermit {
                if (pauseCount.value == 0 && !suppressed.value) return block()
            }
        }
    }

    private suspend fun network(url: String): ByteArray? = withNetworkPermit { fetch(url) }

    suspend fun load(item: MediaItem): ByteArray? {
        val url = item.thumbUrl
        if (url.isBlank()) return null
        val key = storageKey(item.cacheIdentity() + "\u0000" + url)
        val bytes = loadCached(key, url)
        if (item.needsMetadataProbe()) {
            onMetadataNeeded?.invoke(item)
        }
        return bytes
    }

    suspend fun loadLarge(cameraKey: String, objectId: String, url: String): ByteArray? {
        if (url.isBlank()) return null
        val key = storageKey("$cameraKey|lrg|$objectId")
        return loadCached(key, url)
    }

    private fun MediaItem.needsMetadataProbe(): Boolean =
        primarySizeBytes <= 0L ||
            primarySizeBytes == PANASONIC_DUMMY_SIZE_BYTES ||
            jpegSizeBytes == PANASONIC_DUMMY_SIZE_BYTES ||
            rawSizeBytes == PANASONIC_DUMMY_SIZE_BYTES ||
            videoSizeBytes == PANASONIC_DUMMY_SIZE_BYTES

    private suspend fun loadCached(key: String, url: String): ByteArray? = withContext(Dispatchers.IO) {
        fun cached() = memory.remove(key)?.also { memory[key] = it }
        memoryLock.withLock { cached() }?.let { return@withContext it }
        stripes[(key.hashCode() and Int.MAX_VALUE) % stripes.size].withLock {
            memoryLock.withLock { cached() }?.let { return@withContext it }
            val file = Path(directory, "$key.jpg")
            val disk = runCatching {
                val size = SystemFileSystem.metadataOrNull(file)?.size ?: 0
                if (size in 1..MAX_THUMBNAIL_BYTES.toLong()) {
                    SystemFileSystem.source(file).buffered().use { it.readByteArray(size.toInt()) }
                } else null
            }.getOrNull()?.takeIf { it.isJpeg() }
            val bytes = disk ?: network(url)?.takeIf { it.isJpeg() } ?: return@withContext null
            if (disk == null) runCatching {
                SystemFileSystem.createDirectories(Path(directory))
                val temp = Path(directory, "$key.part")
                SystemFileSystem.sink(temp).buffered().use { it.write(bytes) }
                SystemFileSystem.atomicMove(temp, file)
            }
            memoryLock.withLock {
                memory[key] = bytes
                memorySize += bytes.size
                while (memorySize > memoryLimit && memory.isNotEmpty()) {
                    memorySize -= memory.remove(memory.keys.first())!!.size
                }
            }
            bytes
        }
    }

    private fun ByteArray.isJpeg() = size in 4..MAX_THUMBNAIL_BYTES &&
        this[0] == 0xff.toByte() && this[1] == 0xd8.toByte() &&
        this[size - 2] == 0xff.toByte() && last() == 0xd9.toByte()
}
