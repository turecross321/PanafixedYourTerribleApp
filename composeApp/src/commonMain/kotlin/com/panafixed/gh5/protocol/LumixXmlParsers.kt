package com.panafixed.gh5.protocol

import io.ktor.http.encodeURLParameter

internal const val PANASONIC_DUMMY_SIZE_BYTES = 5_000_000L

data class CameraCapabilities(
    val model: String, val dualSlots: Boolean, val rawSend: Boolean, val multiDelete: Boolean,
    val rating: Boolean, val recordingCommand: String
)

data class BrowsePage(
    val items: List<MediaItem>, val groups: List<String>, val returned: Int, val total: Int?
) {
    internal fun validateProgress(start: Int, children: MutableSet<String>) {
        val before = children.size
        children.addAll(groups)
        items.forEach { children.add(it.objectId) }
        check(returned >= 0 && returned <= Int.MAX_VALUE - start &&
            (total == null || total >= 0) &&
            (if (returned == 0) items.isEmpty() && groups.isEmpty() && (total == null || start >= total)
             else children.size > before)) { "Invalid or repeated camera media page at index $start" }
    }

    fun nextIndex(start: Int): Int? =
        (start + returned).takeIf { it > start && (total == null || it < total) }
}

object LumixXmlParsers {
    private val options = setOf(RegexOption.IGNORE_CASE)
    private val itemRegex = Regex("""<item\b([^>]*)>([\s\S]*?)</item>""", options)
    private val containerRegex = Regex("""<container\b([^>]*)>""", options)
    private val resRegex = Regex("""<res\b([^>]*)>([\s\S]*?)</res>""", options)
    private val attrRegex = Regex("""([\w:.-]+)\s*=\s*(["'])([\s\S]*?)\2""", options)
    private val dimensions = Regex("""(\d+)x(\d+)""", RegexOption.IGNORE_CASE)
    private val profileHeight = Regex("""_(2160|1080|720|360)(?:_|$)""")

    fun buildCamCgiUrl(ip: String, params: Map<String, String>): String {
        val query = params.entries.joinToString("&") { (k, v) ->
            val encodedValue = v.encodeURLParameter().let {
                if (k == "value") it.replace("%2F", "/").replace("%2B", "+") else it
            }
            k.encodeURLParameter() + "=" + encodedValue
        }
        return "http://$ip/cam.cgi?$query"
    }

    fun extractResultCode(xml: String): String? = extractTagValue(xml, "result")
        ?: xml.trim().takeUnless { it.startsWith('<') }?.substringBefore(',')?.trim()?.ifBlank { null }

    fun parseCapabilities(xml: String): CameraCapabilities {
        val model = extractTagValue(xml, "modelname").orEmpty()
        val commands = extractTagValue(xml, "camcmdlist").orEmpty()
        return CameraCapabilities(
            model, "slotnum_2" in xml, "raw_send_enable" in xml || model == "DC-GH5",
            "mult_del_enable" in xml, "rating_enable" in xml,
            if ("pictmode" in commands && "recmode" !in commands) "pictmode" else "recmode"
        )
    }

    fun parseGetState(xml: String, previous: CameraStatus = CameraStatus()): CameraStatus {
        fun tag(name: String) = extractTagValue(xml, name)
        fun inserted(name: String, fallback: Boolean?) = when (tag(name)) {
            "set" -> true
            "unset", "none", "not_set", "no", "unmount" -> false
            else -> fallback
        }
        val battery = tag("batt")
        val max = battery?.substringAfter('/', "")?.toIntOrNull()?.takeIf { it > 0 } ?: previous.batteryMax
        val slot = when (tag("current_sd")?.lowercase()) {
            "sd2", "slot2", "2" -> SdSlot.SLOT_2
            "sd", "sd1", "slot1", "1" -> SdSlot.SLOT_1
            else -> previous.activeSlot
        }
        val recording = tag("rec") in listOf("on", "1")
        val elapsed = tag("rectime")?.let {
            fun number(name: String) = extractTagValue(it, name)?.toIntOrNull() ?: 0
            number("hour") * 3600 + number("min") * 60 + number("sec")
        } ?: tag("rec_time")?.toIntOrNull()
        val remainVideo = tag("video_remaincapacity")?.toIntOrNull()?.takeIf { it >= 0 }
            ?: tag("recremaincapacity")?.let { block ->
                val hour = extractTagValue(block, "hour")?.toIntOrNull()
                val min = extractTagValue(block, "min")?.toIntOrNull()
                if (hour != null || min != null) {
                    (hour ?: 0).coerceAtLeast(0) * 3600 + (min ?: 0).coerceAtLeast(0) * 60
                } else {
                    null
                }
            }
        val canLiveView = tag("operate")?.substringBefore('/')?.trim()?.let {
            !it.equals("disable", ignoreCase = true)
        } ?: previous.canLiveView
        val slot1Full = tag("sd_full")?.lowercase()?.let { it in listOf("on", "1", "full", "true") } ?: previous.slot1Full
        val slot2Full = tag("sd2_full")?.lowercase()?.let { it in listOf("on", "1", "full", "true") } ?: previous.slot2Full
        val slot1WriteLocked = (tag("sd_cardstatus") ?: tag("sdcardstatus"))?.lowercase()?.let {
            "protect" in it || "lock" in it
        } ?: previous.slot1WriteLocked
        val slot2WriteLocked = tag("sd2_cardstatus")?.lowercase()?.let {
            "protect" in it || "lock" in it
        } ?: previous.slot2WriteLocked
        val slotFunction = tag("slotfunc")?.takeIf { it.isNotBlank() } ?: previous.slotFunction
        return previous.copy(
            batteryBars = battery?.substringBefore('/')?.toIntOrNull()?.coerceIn(0, max) ?: previous.batteryBars,
            batteryMax = max,
            isTemperatureHigh = tag("temperature").equals("high", true),
            // Single-slot bodies such as the GX80/GX85 also report sd2_* tags, with sd2_memory=unset.
            // Only a card in slot 2 proves a second slot here; an empty one comes from slotnum_2.
            hasDualSlots = previous.hasDualSlots || slot == SdSlot.SLOT_2 ||
                inserted("sd2_memory", null) == true || tag("multi_sd") == "on",
            slot1Present = inserted("sd_memory", previous.slot1Present),
            slot2Present = inserted("sd2_memory", previous.slot2Present),
            isRecording = recording,
            recordingElapsedSec = elapsed ?: if (recording) previous.recordingElapsedSec else 0,
            activeSlot = slot,
            slot1RemainShots = tag("remaincapacity")?.toIntOrNull() ?: previous.slot1RemainShots,
            cameraMode = tag("cammode") ?: previous.cameraMode,
            canLiveView = canLiveView,
            remainVideoSec = remainVideo ?: previous.remainVideoSec,
            slot1Full = slot1Full,
            slot2Full = slot2Full,
            slot1WriteLocked = slot1WriteLocked,
            slot2WriteLocked = slot2WriteLocked,
            slotFunction = slotFunction
        )
    }

    private fun unescape(text: String) = text.replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

    private fun attrs(text: String) = attrRegex.findAll(text).associate {
        it.groupValues[1].lowercase() to unescape(it.groupValues[3])
    }

    internal fun parseDurationSec(raw: String?): Int? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parts = text.substringBefore('.').split(':')
        if (parts.isEmpty() || parts.size > 3) return null
        var total = 0
        for (part in parts) {
            val value = part.trim().toIntOrNull() ?: return null
            if (value < 0) return null
            total = total * 60 + value
        }
        return total.takeIf { it > 0 }
    }

    private fun isBetterStreamCandidate(
        tier: Int, height: Int?, size: Long,
        bestTier: Int, bestHeight: Int?, bestSize: Long
    ): Boolean {
        if (tier != bestTier) return tier < bestTier
        if (height != null && bestHeight != null && height != bestHeight) return height < bestHeight
        if (size > 0L && bestSize > 0L && size != bestSize) return size < bestSize
        if (height != null && bestHeight == null) return height <= 720
        if (height == null && bestHeight != null) return bestHeight > 720
        return false
    }

    fun parseBrowsePage(xml: String, slot: SdSlot): BrowsePage {
        val didl = if (xml.contains("&lt;item") || xml.contains("&lt;DIDL") || xml.contains("&lt;container")) unescape(xml) else xml
        val groups = containerRegex.findAll(didl).mapNotNull { attrs(it.groupValues[1])["id"] }.toList()
        val items = itemRegex.findAll(didl).mapNotNull { match ->
            val id = attrs(match.groupValues[1])["id"] ?: return@mapNotNull null
            val body = match.groupValues[2]
            fun tag(name: String) = extractTagValue(body, name)?.let(::unescape)
            var thumb = tag("pana:X_ThumbURI").orEmpty()
            var large = ""
            var jpeg: String? = null
            var raw: String? = null
            var video: String? = null
            var streamVideo: String? = null
            var jpegSize = 0L
            var rawSize = 0L
            var videoSize = 0L
            var resolution = ""
            var videoKind: MediaKind? = null
            var bestRank = -1
            var bestStreamTier = Int.MAX_VALUE
            var bestStreamHeight: Int? = null
            var bestStreamSize = 0L
            var duration: Int? = null

            for (res in resRegex.findAll(body)) {
                val fields = attrs(res.groupValues[1])
                if (duration == null) {
                    duration = parseDurationSec(fields["duration"])
                }
                val url = unescape(res.groupValues[2].trim())
                if (url.isBlank()) continue
                val proto = fields["protocolinfo"].orEmpty().uppercase()
                val rawSizeAttr = fields["size"]?.toLongOrNull() ?: 0L
                val size = if (rawSizeAttr == PANASONIC_DUMMY_SIZE_BYTES) 0L else rawSizeAttr
                val dims = fields["resolution"].orEmpty()
                val ext = url.substringBefore('?').substringBefore('#').substringAfterLast('.').lowercase()
                val kind = when {
                    "CAM_AVC_TS" in proto || "MPEG-TTS" in proto || ext in listOf("mts", "m2ts") -> MediaKind.AVCHD
                    "CAM_AVC_MOV" in proto || "QUICKTIME" in proto || ext == "mov" -> MediaKind.MOV
                    "MP4" in proto || "IFRAME" in proto || ext == "mp4" -> MediaKind.MP4
                    else -> null
                }
                when {
                    "CAM_LRGTN" in proto -> large = url
                    "CAM_TN" in proto || "JPEG_TN" in proto -> thumb = url
                    ext == "rw2" || ext == "raw" || (("CAM_RAW" in proto || "CAM_HSP_RAW" in proto) && "RAW_JPG" !in proto) -> {
                        raw = url
                        rawSize = size
                    }
                    kind != null -> {
                        val height = dimensions.find(dims.ifBlank { proto })?.groupValues?.get(2)?.toIntOrNull()
                            ?: profileHeight.find(proto)?.groupValues?.get(1)?.toIntOrNull()
                        val isPlayableMp4 = kind == MediaKind.MP4 && "OCTET-STREAM" !in proto
                        val isExplicitProxy = "PROXY" in proto || "DLNA.ORG_CI=1" in proto || "_BL_" in proto
                        val isOriginal = "OCTET-STREAM" in proto || "CAM_ORG" in proto
                        val streamTier = when {
                            isPlayableMp4 && isExplicitProxy -> 0
                            isPlayableMp4 && !isOriginal -> 1
                            isPlayableMp4 -> 2
                            !isOriginal -> 3
                            else -> 4
                        }
                        if (streamVideo == null || isBetterStreamCandidate(
                                streamTier, height, size,
                                bestStreamTier, bestStreamHeight, bestStreamSize
                            )
                        ) {
                            streamVideo = url
                            bestStreamTier = streamTier
                            bestStreamHeight = height
                            bestStreamSize = size
                        }
                        // Low-resolution streams are often listed after the original.
                        val rank = when {
                            "PROXY" in proto || "DLNA.ORG_CI=1" in proto -> 0
                            isOriginal -> 10000 + (height ?: 0)
                            else -> height ?: 1080
                        }
                        if (rank < bestRank || (rank == bestRank && size <= videoSize)) continue
                        bestRank = rank
                        video = url
                        videoKind = kind
                        videoSize = size
                        resolution = dims
                    }
                    "CAM_ORG" in proto || "RAW_JPG" in proto || "CAM_HSP_JPG" in proto ||
                        "CAM_MPO_JPG" in proto || ext == "jpg" || ext == "jpeg" -> {
                        jpeg = url
                        jpegSize = size
                        if (video == null) resolution = dims
                    }
                }
            }
            MediaItem(
                objectId = id, title = tag("dc:title") ?: id, dateTime = tag("dc:date").orEmpty(), slot = slot,
                kind = videoKind ?: when {
                    raw != null && jpeg != null -> MediaKind.RAW_JPEG
                    raw != null -> MediaKind.RAW
                    else -> MediaKind.JPEG
                },
                rating = tag("pana:X_Rating")?.toIntOrNull() ?: 0,
                isProtected = tag("upnp:writeStatus").equals("PROTECTED", true) || tag("pana:X_Protect") == "1",
                jpegSizeBytes = jpegSize, rawSizeBytes = rawSize, videoSizeBytes = videoSize,
                durationSec = duration ?: parseDurationSec(tag("pana:X_Duration")), resolution = resolution,
                thumbUrl = thumb.ifEmpty { large }, largeThumbUrl = large.ifEmpty { thumb },
                jpegUrl = jpeg, rawUrl = raw, videoUrl = video, videoStreamUrl = streamVideo ?: video
            )
        }.toList()
        val returned = extractTagValue(xml, "NumberReturned")?.let { it.toInt() }
        check(returned == 0 || items.isNotEmpty() || groups.isNotEmpty() ||
            (returned == null && didl.contains("<DIDL-Lite", true) && didl.contains("</DIDL-Lite>", true))) {
            "Missing or malformed camera media list"
        }
        return BrowsePage(items, groups, returned ?: (items.size + groups.size),
            extractTagValue(xml, "TotalMatches")?.let { it.toInt() })
    }

    fun parseDidlLiteItems(soapOrDidlXml: String, slot: SdSlot) = parseBrowsePage(soapOrDidlXml, slot).items

    internal fun extractTagValue(xml: String, tag: String): String? =
        Regex("""<$tag\b[^>]*>([\s\S]*?)</$tag>""", options).find(xml)?.groupValues?.get(1)?.trim()

    private fun escape(id: String) = id.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun destroyObjectSoap(objectId: String): String = """
        <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
          <s:Body><u:DestroyObject xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1">
            <ObjectID>${escape(objectId)}</ObjectID>
          </u:DestroyObject></s:Body>
        </s:Envelope>
    """.trimIndent()

    fun buildContentDirectoryBrowseSoap(
        objectId: String = "0",
        startingIndex: Int = 0,
        requestedCount: Int = 50
    ): String =
        """<?xml version="1.0" encoding="utf-8"?>""" +
            """<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">""" +
            """<s:Body>""" +
            """<u:Browse xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1" xmlns:pana="urn:schemas-panasonic-com:pana">""" +
            """<ObjectID>${escape(objectId)}</ObjectID>""" +
            """<BrowseFlag>BrowseDirectChildren</BrowseFlag>""" +
            """<Filter>*</Filter>""" +
            """<StartingIndex>$startingIndex</StartingIndex>""" +
            """<RequestedCount>$requestedCount</RequestedCount>""" +
            """<SortCriteria></SortCriteria>""" +
            """<pana:X_FromCP>LumixLink2.0</pana:X_FromCP>""" +
            """<pana:X_Order>type=date,value=descend</pana:X_Order>""" +
            """</u:Browse>""" +
            """</s:Body>""" +
            """</s:Envelope>"""

}
