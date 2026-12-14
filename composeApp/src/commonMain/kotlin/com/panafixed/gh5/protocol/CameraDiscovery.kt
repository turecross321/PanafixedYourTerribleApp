package com.panafixed.gh5.protocol

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.Url
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.*
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json

internal fun savedProfile(ssid: String? = null): SavedCameraProfile? = runCatching {
    val state = Json { ignoreUnknownKeys = true }.decodeFromString<SavedCamerasState>(
        readConfigText("saved_cameras.json") ?: return null
    )
    state.cameras.firstOrNull { if (ssid == null) it.id == state.activeCameraId else it.ssid == ssid }
}.getOrNull()

internal const val SSDP_QUERY = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
    "MAN: \"ssdp:discover\"\r\nMX: 1\r\nST: urn:schemas-upnp-org:device:MediaServer:1\r\n\r\n"

internal fun sameSubnet(local: ByteArray, prefix: Int, candidate: String): Boolean {
    val parts = candidate.split('.').mapNotNull { it.toIntOrNull()?.takeIf { n -> n in 0..255 } }
    if (local.size != 4 || parts.size != 4 || prefix !in 1..32 || candidate.count { it == '.' } != 3) return false
    return parts.indices.all { i ->
        val bits = (prefix - i * 8).coerceIn(0, 8)
        ((local[i].toInt() and 255) ushr (8 - bits)) == parts[i] ushr (8 - bits)
    }
}

internal fun isCameraDescription(xml: String): Boolean {
    val vendor = LumixXmlParsers.extractTagValue(xml, "manufacturer") ?: return false
    return (vendor.contains("Panasonic", true) || vendor.contains("Leica", true)) &&
        (xml.contains("ContentDirectory:1", true) || xml.contains("MediaServer:1", true))
}

/** The platform binds multicast to Wi-Fi. HTTP uses the network bound for camera traffic. */
internal suspend fun raceDiscovery(
    direct: Collection<String>, timeoutMs: Long,
    ssdp: suspend ((ip: String, reply: String) -> Unit) -> Unit
): String? = coroutineScope {
    val winner = CompletableDeferred<String>()
    val http = HttpClient(CIO) {
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = 800
            requestTimeoutMillis = 1200
            socketTimeoutMillis = 800
        }
    }
    suspend fun probe(ip: String, url: String, validate: (String) -> Boolean) {
        try {
            http.prepareGet(url).execute {
                val text = it.bodyAsChannel().readRemaining(64 * 1024L).readByteArray().decodeToString()
                if (validate(text)) winner.complete(ip)
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        }
    }
    val workers = launch {
        direct.distinct().forEach { ip ->
            launch { probe(ip, "http://$ip/cam.cgi?mode=getstate") { it.contains("<camrply", true) } }
        }
        try {
            val seen = mutableSetOf<String>()
            ssdp { ip, reply ->
                val location = reply.lineSequence().firstOrNull { it.startsWith("location:", true) }
                    ?.substringAfter(':')?.trim() ?: return@ssdp
                val url = runCatching { Url(location) }.getOrNull() ?: return@ssdp
                if (url.protocol.name == "http" && url.host == ip && seen.size < 24 && seen.add(location)) {
                    launch { probe(ip, location, ::isCameraDescription) }
                }
            }
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
        }
    }
    try {
        withTimeoutOrNull(timeoutMs) { winner.await() }
    } finally {
        workers.cancel()
        http.close()
    }
}
internal fun storageKey(value: String) = io.ktor.util.hex(io.ktor.util.sha1(value.encodeToByteArray()))

internal val installationUuid: String by lazy {
    val name = "camera_client_uuid.txt"
    readConfigText(name)?.trim()?.takeIf { it.matches(Regex("4D454930-0100-1000-8001-[0-9A-F]{12}")) }
        ?: ("4D454930-0100-1000-8001-" + io.ktor.util.hex(io.ktor.util.generateNonce(6)).uppercase())
            .also { writeConfigText(name, it) }
}

internal expect suspend fun discoverPlatformCamera(): String?
