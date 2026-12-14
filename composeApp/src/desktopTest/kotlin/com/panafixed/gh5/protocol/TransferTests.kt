package com.panafixed.gh5.protocol

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.*
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.*

class TransferTests {
    private val item = MediaItem("17", "P101", "2026", SdSlot.SLOT_1, MediaKind.JPEG,
        thumbUrl = "http://camera/thumb", cameraKey = "cameraA")
    private val jpeg = byteArrayOf(-1, -40, 0, -1, -39)

    private fun inTempDir(test: suspend CoroutineScope.(File) -> Unit) {
        val dir = Files.createTempDirectory("pana-transfer").toFile()
        try {
            runBlocking { withTimeout(12_000) { test(dir) } }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun diskReopenMemoryLruAndIsolation() = inTempDir { dir ->
        var calls = 0
        fun newCache() = ThumbnailCache(dir.path, jpeg.size) { calls++; jpeg }
        val cache = newCache()
        assertContentEquals(jpeg, cache.load(item))
        dir.listFiles()!!.single().delete()
        assertContentEquals(jpeg, cache.load(item))
        assertEquals(1, calls)
        cache.load(item.copy(slot = SdSlot.SLOT_2))
        cache.load(item)
        assertEquals(3, calls)
        assertContentEquals(jpeg, newCache().load(item))
        assertEquals(3, calls)
        newCache().load(item.copy(cameraKey = "cameraB"))
        assertEquals(4, calls)
        assertTrue(dir.listFiles()!!.none { it.extension == "part" })
    }

    @Test
    fun thumbnailConcurrencyAndOriginalExclusion() = inTempDir { dir ->
        val active = AtomicInteger()
        val maximum = AtomicInteger()
        val calls = AtomicInteger()
        val cache = ThumbnailCache(dir.path) {
            calls.incrementAndGet()
            maximum.accumulateAndGet(active.incrementAndGet(), ::maxOf)
            delay(35)
            active.decrementAndGet()
            jpeg
        }
        val tasks = mutableListOf<Deferred<ByteArray?>>()
        cache.duringOriginal {
            repeat(10) { n -> tasks += async { cache.load(item.copy(objectId = (n % 5).toString())) } }
            delay(80)
            assertEquals(0, calls.get())
        }
        tasks.awaitAll().forEach { assertContentEquals(jpeg, it) }
        assertEquals(5, calls.get())
        assertTrue(maximum.get() in 1..3)
    }

    @Test
    fun rangeResumeIgnoredRangeAndInvalidRange() = inTempDir { root ->
        val data = ByteArray(850_000) { (it % 239).toByte() }
        val start = 333_333
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = mutableListOf<String?>()
        server.createContext("/") { exchange ->
            val route = exchange.requestURI.path
            requests += exchange.requestHeaders.getFirst("Range")
            val full = route == "/full"
            val offset = if (full) 0 else start
            if (!full) {
                val first = if (route == "/invalid") 123 else start
                exchange.responseHeaders.add("Content-Range", "bytes $first-" + data.lastIndex + "/" + data.size)
            }
            exchange.sendResponseHeaders(if (full) 200 else 206, (data.size - offset).toLong())
            exchange.responseBody.use { it.write(data, offset, data.size - offset) }
        }
        server.start()
        val http = cameraHttp(true)
        try {
            for (route in listOf("resume", "full", "invalid")) {
                val dir = File(root, route).apply { mkdirs() }
                val url = "http://127.0.0.1:" + server.address.port + "/" + route
                val media = item.copy(jpegUrl = url)
                val task = media.downloadTasks(DownloadVariant.JPEG, ExportPreset.ORIGINAL_ONLY, true).single()
                val part = File(dir, storageKey(media.cacheIdentity() + "\u0000" + url) + ".part")
                part.writeBytes(data.copyOfRange(0, start))
                if (route == "invalid") {
                    assertFailsWith<IllegalStateException> { streamDownload(http, task, dir.path) { _, _, _ -> } }
                    assertEquals(part, dir.listFiles()!!.single())
                    assertEquals(start.toLong(), part.length())
                } else {
                    val result = streamDownload(http, task, dir.path) { _, _, _ -> }
                    assertEquals(data.size.toLong(), result.size)
                    assertContentEquals(data, File(result.path).readBytes())
                    assertFalse(part.exists())
                }
                assertEquals("bytes=$start-", requests.last())
            }
        } finally {
            http.close()
            server.stop(0)
        }
    }

    @Test
    fun interruptedConversionRestartsWithoutOriginalRange() = inTempDir { dir ->
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = java.util.concurrent.CopyOnWriteArrayList<Pair<String?, String?>>()
        server.createContext("/") { exchange ->
            requests += exchange.requestHeaders.getFirst("X-CONVERT") to exchange.requestHeaders.getFirst("Range")
            exchange.responseHeaders.add("Content-Range", "bytes 0-8/9")
            val body = if (requests.size == 1) jpeg else ByteArray(9) { 42 }
            exchange.sendResponseHeaders(if (requests.size == 1) 206 else 200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val http = cameraHttp(true)
        try {
            val media = item.copy(jpegUrl = "http://127.0.0.1:" + server.address.port + "/")
            val task = media.downloadTasks(DownloadVariant.JPEG, ExportPreset.DISCORD_20MB, false).single()
            assertFailsWith<IllegalStateException> { streamDownload(http, task, dir.path) { _, _, _ -> } }
            val saved = streamDownload(http, task, dir.path) { _, _, _ -> }
            assertEquals(9L, saved.size)
            assertEquals(2, requests.size)
            assertTrue(requests.all { it.first == "MediumSize" && it.second == null })
        } finally {
            http.close()
            server.stop(0)
        }
    }

    @Test
    fun failedResponseNeverCommits() = inTempDir { dir ->
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { it.write(byteArrayOf(1, 2, 3)) }
        }
        server.start()
        val http = cameraHttp(true)
        try {
            val media = item.copy(jpegUrl = "http://127.0.0.1:" + server.address.port, jpegSizeBytes = 10)
            val task = media.downloadTasks(DownloadVariant.JPEG, ExportPreset.ORIGINAL_ONLY, true).single()
            assertFailsWith<IllegalStateException> { streamDownload(http, task, dir.path) { _, _, _ -> } }
            assertEquals("part", dir.listFiles()!!.single().extension)
        } finally {
            http.close()
            server.stop(0)
        }
    }

    @Test
    fun concurrentDuringOriginalAndSuppressionNeverDeadlock() = inTempDir { dir ->
        val calls = AtomicInteger()
        val cache = ThumbnailCache(dir.path) {
            calls.incrementAndGet()
            jpeg
        }
        val activeExclusive = AtomicInteger()
        val maxExclusive = AtomicInteger()
        val jobs = (1..4).map {
            async(Dispatchers.Default) {
                cache.duringOriginal {
                    maxExclusive.accumulateAndGet(activeExclusive.incrementAndGet(), ::maxOf)
                    delay(25)
                    activeExclusive.decrementAndGet()
                }
            }
        }
        jobs.awaitAll()
        assertEquals(1, maxExclusive.get())

        cache.setNetworkSuppressed(true)
        val suppressedLoad = async { cache.load(item.copy(objectId = "suppressed")) }
        delay(60)
        assertEquals(0, calls.get())
        cache.setNetworkSuppressed(false)
        assertContentEquals(jpeg, suppressedLoad.await())
        assertEquals(1, calls.get())
    }

    @Test
    fun cgiDispatcherCooldownAfterMidFlightCancel() = runBlocking {
        val dispatcher = PriorityCgiDispatcher()
        val started = CompletableDeferred<Unit>()
        val first = launch {
            dispatcher.submit(PriorityCgiDispatcher.Lane.HIGH) {
                started.complete(Unit)
                delay(5_000)
            }
        }
        started.await()
        val cancelAt = System.currentTimeMillis()
        first.cancel()
        var secondStartedAt = 0L
        dispatcher.submit(PriorityCgiDispatcher.Lane.HIGH) {
            secondStartedAt = System.currentTimeMillis()
        }
        assertTrue(secondStartedAt - cancelAt >= 200L, "Expected cooldown after mid-flight cancellation")
    }
}
