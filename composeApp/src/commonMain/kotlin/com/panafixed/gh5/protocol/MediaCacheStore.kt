package com.panafixed.gh5.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CachedMediaEntry(
    val objectId: String,
    val title: String,
    val dateTime: String,
    val slotName: String,
    val kindName: String,
    val jpegSizeBytes: Long = 0L,
    val rawSizeBytes: Long = 0L,
    val videoSizeBytes: Long = 0L,
    val durationSec: Int? = null,
    val rating: Int = 0,
    val isProtected: Boolean = false,
    val thumbnailUrl: String = "",
    val previewUrl: String = "",
    val jpegUrl: String? = null,
    val rawUrl: String? = null,
    val videoUrl: String? = null,
    val videoStreamUrl: String? = null,
    val resolution: String = "",
    val iso: String = "",
    val aperture: String = "",
    val shutterSpeed: String = ""
)

@Serializable
data class PersistedMediaCache(
    val cachedAtEpochMs: Long,
    val hasDualSlots: Boolean = false,
    val slot1: List<CachedMediaEntry> = emptyList(),
    val slot2: List<CachedMediaEntry> = emptyList()
)

object MediaCacheStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun cacheFileName(cameraId: String): String =
        "media_cache_" + storageKey(cameraId) + ".json"

    fun load(cameraId: String): PersistedMediaCache? = runCatching {
        val raw = readConfigText(cacheFileName(cameraId)) ?: return@runCatching null
        json.decodeFromString<PersistedMediaCache>(raw)
    }.getOrNull()

    fun save(cameraId: String, cache: PersistedMediaCache) {
        runCatching {
            writeConfigText(cacheFileName(cameraId), json.encodeToString(cache))
        }
    }
}

fun CachedMediaEntry.toMediaItem(
    cameraKey: String,
    thumbnails: ThumbnailCache? = null
): MediaItem = MediaItem(
    objectId = objectId,
    title = title,
    dateTime = dateTime,
    slot = SdSlot.entries.firstOrNull { it.name == slotName } ?: SdSlot.SLOT_1,
    kind = MediaKind.entries.firstOrNull { it.name == kindName } ?: MediaKind.JPEG,
    rating = rating,
    isProtected = isProtected,
    jpegSizeBytes = jpegSizeBytes,
    rawSizeBytes = rawSizeBytes,
    videoSizeBytes = videoSizeBytes,
    durationSec = durationSec,
    resolution = resolution,
    thumbUrl = thumbnailUrl,
    largeThumbUrl = previewUrl,
    jpegUrl = jpegUrl,
    rawUrl = rawUrl,
    videoUrl = videoUrl,
    videoStreamUrl = videoStreamUrl,
    iso = iso,
    aperture = aperture,
    shutterSpeed = shutterSpeed,
    cameraKey = cameraKey,
    thumbnails = thumbnails
)

fun MediaItem.toCachedEntry(): CachedMediaEntry = CachedMediaEntry(
    objectId = objectId,
    title = title,
    dateTime = dateTime,
    slotName = slot.name,
    kindName = kind.name,
    jpegSizeBytes = jpegSizeBytes,
    rawSizeBytes = rawSizeBytes,
    videoSizeBytes = videoSizeBytes,
    durationSec = durationSec,
    rating = rating,
    isProtected = isProtected,
    thumbnailUrl = thumbUrl,
    previewUrl = largeThumbUrl,
    jpegUrl = jpegUrl,
    rawUrl = rawUrl,
    videoUrl = videoUrl,
    videoStreamUrl = videoStreamUrl,
    resolution = resolution,
    iso = iso,
    aperture = aperture,
    shutterSpeed = shutterSpeed
)
