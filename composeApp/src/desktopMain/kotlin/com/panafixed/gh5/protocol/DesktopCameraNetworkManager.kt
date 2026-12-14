package com.panafixed.gh5.protocol

import kotlinx.coroutines.*
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException

/** Explicit discovery for the desktop direct-IP dialog's "auto" entry. */
internal actual suspend fun discoverPlatformCamera(): String? = withContext(Dispatchers.IO) {
    val last = savedProfile()?.lastIp
    val interfaces = NetworkInterface.getNetworkInterfaces().toList().filter {
        it.isUp && !it.isLoopback && !it.isVirtual &&
            !it.name.startsWithAny("docker", "veth", "br-", "virbr", "tailscale", "wg", "tun", "utun")
    }
    val result = CompletableDeferred<String>()
    val workers = interfaces.flatMap { iface ->
        iface.interfaceAddresses.filter { it.address is Inet4Address }.map { link ->
            launch {
                fun onLink(ip: String) = sameSubnet(link.address.address, link.networkPrefixLength.toInt(), ip)
                val ips = listOfNotNull("192.168.54.1".takeIf(::onLink), last?.takeIf(::onLink))
                raceDiscovery(ips, 2500) { reply ->
                    MulticastSocket(InetSocketAddress(link.address, 0)).use { socket ->
                        socket.networkInterface = iface
                        socket.soTimeout = 60
                        val bytes = SSDP_QUERY.toByteArray()
                        val search = DatagramPacket(bytes, bytes.size, InetAddress.getByName("239.255.255.250"), 1900)
                        val start = System.nanoTime()
                        val buffer = ByteArray(4096)
                        var bursts = 0
                        while (currentCoroutineContext().isActive) {
                            if (bursts < 2 && System.nanoTime() - start >= bursts * 300_000_000L) {
                                socket.send(search)
                                bursts++
                            }
                            val packet = DatagramPacket(buffer, buffer.size)
                            try {
                                socket.receive(packet)
                                val ip = packet.address.hostAddress
                                if (onLink(ip)) reply(ip, String(buffer, 0, packet.length))
                            } catch (_: SocketTimeoutException) {
                                // Check for cancellation or the second search burst.
                            }
                        }
                    }
                }?.let { result.complete(it) }
            }
        }
    }
    try {
        if (workers.isEmpty()) null else withTimeoutOrNull(2600) { result.await() }
    } finally {
        workers.forEach { it.cancel() }
    }
}

private fun String.startsWithAny(vararg prefixes: String) = prefixes.any { startsWith(it) }
