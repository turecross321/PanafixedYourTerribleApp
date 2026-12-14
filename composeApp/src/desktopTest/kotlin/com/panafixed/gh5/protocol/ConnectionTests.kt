package com.panafixed.gh5.protocol

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.*

class ConnectionTests {
    @Test
    fun wakeRefusalRetriesOnceAndFailedPlaymodeBlocksBrowse() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<String>()
        val replies = java.util.concurrent.ConcurrentLinkedQueue(listOf(
            "err_user_refused", "ok,DC-Test", "err_user_refused",
            "ok_under_research", "err_user_refused", "ok,unexpected"
        ))
        server.createContext("/cam.cgi") { exchange ->
            val query = exchange.requestURI.query
            requests += query
            val result = when {
                "req_acc" in query -> replies.remove()
                "playmode" in query -> "err_critical"
                else -> "<camrply><result>ok</result><cammode>play</cammode></camrply>"
            }.toByteArray()
            exchange.sendResponseHeaders(200, result.size.toLong())
            exchange.responseBody.use { it.write(result) }
        }
        server.start()
        val client = RealLumixCameraClient()
        val ip = "127.0.0.1:" + server.address.port
        try {
            withTimeout(12_000) {
                client.reportConnectionPhase(ConnectionPhase.BLE_WAKING)
                client.connectDirectIp(ip)
                assertEquals(ConnectionPhase.READY, client.connectionState.value.phase)
                client.refreshMedia(SdSlot.SLOT_1, true)
                assertTrue(requests.any { "playmode" in it })
                assertTrue(requests.none { "get_content_info" in it })
                assertFalse(client.isLoadingMedia.value)
                assertNotNull(client.lastError.value)
                client.connectDirectIp(ip)
                assertEquals(ConnectionPhase.ERROR, client.connectionState.value.phase)
                client.reportConnectionPhase(ConnectionPhase.BLE_WAKING)
                client.connectDirectIp(ip)
                assertEquals(ConnectionPhase.ERROR, client.connectionState.value.phase)
                assertEquals("ok,unexpected", replies.single())
            }
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun wakeRefusalUsesSteppedBackoffUpToTwoRetries() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val replies = java.util.concurrent.ConcurrentLinkedQueue(listOf(
            "err_user_refused", "err_user_refused", "ok,DC-GH5",
            "err_user_refused", "err_user_refused", "err_user_refused", "ok,unexpected"
        ))
        server.createContext("/cam.cgi") { exchange ->
            val query = exchange.requestURI.query
            val result = when {
                "req_acc" in query -> replies.remove()
                else -> "<camrply><result>ok</result><cammode>play</cammode></camrply>"
            }.toByteArray()
            exchange.sendResponseHeaders(200, result.size.toLong())
            exchange.responseBody.use { it.write(result) }
        }
        server.start()
        val client = RealLumixCameraClient()
        val ip = "127.0.0.1:" + server.address.port
        try {
            withTimeout(12_000) {
                client.reportConnectionPhase(ConnectionPhase.BLE_WAKING)
                client.connectDirectIp(ip)
                assertEquals(ConnectionPhase.READY, client.connectionState.value.phase)

                client.reportConnectionPhase(ConnectionPhase.BLE_WAKING)
                client.connectDirectIp(ip)
                assertEquals(ConnectionPhase.ERROR, client.connectionState.value.phase)
                assertEquals("ok,unexpected", replies.single())
            }
        } finally {
            client.close()
            server.stop(0)
        }
    }

    @Test
    fun readyBeforeHydrationAndNoSlotLeak() = runBlocking {
        val root = Files.createTempDirectory("pana-client").toFile()
        val home = System.setProperty("user.home", root.path)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val requests = CopyOnWriteArrayList<String>()
        val allowInfo = CountDownLatch(1)
        val client = RealLumixCameraClient()
        val ip = "127.0.0.1:" + server.address.port
        server.createContext("/cam.cgi") { exchange ->
            val query = exchange.requestURI.query
            requests += query
            val result = when {
                "req_acc" in query -> "ok,DC-Test"
                "getstate" in query -> "<camrply><result>ok</result><current_sd>sd1</current_sd></camrply>"
                "capability" in query -> {
                    allowInfo.await(3, TimeUnit.SECONDS)
                    "<camrply><result>ok</result><modelname>DC-Test</modelname><camspec>slotnum_2</camspec></camrply>"
                }
                else -> "<camrply><result>ok</result></camrply>"
            }.toByteArray()
            exchange.sendResponseHeaders(200, result.size.toLong())
            exchange.responseBody.use { it.write(result) }
        }
        server.start()
        try {
            withTimeout(10_000) {
                client.connectDirectIp(ip)
                assertEquals(ConnectionPhase.READY, client.connectionState.value.phase, client.connectionState.value.errorReason)
                assertTrue(requests.first().contains("req_acc"))
                assertEquals("mode=getstate", requests[1])
                assertFalse(client.cameraStatus.value.hasDualSlots)
                allowInfo.countDown()
                client.cameraStatus.first { it.hasDualSlots }
                client.disconnect()
                assertFalse(client.cameraStatus.value.hasDualSlots)
                client.connectDirectIp(ip)
                client.cameraStatus.first { it.hasDualSlots }
                assertEquals(1, requests.count { "capability" in it })
                assertTrue(requests.none { "deviceinfo" in it })
                assertTrue(requests.none { "allmenu" in it })
                assertTrue(requests.none { "playmode" in it })
                assertEquals(1, requests.filter { "req_acc" in it }.distinct().size)
            }
        } finally {
            allowInfo.countDown()
            client.disconnect()
            client.close()
            server.stop(0)
            System.setProperty("user.home", home)
            root.deleteRecursively()
        }
    }
}
