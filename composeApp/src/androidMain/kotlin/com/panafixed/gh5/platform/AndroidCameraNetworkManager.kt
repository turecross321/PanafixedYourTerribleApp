package com.panafixed.gh5.platform

import com.panafixed.gh5.MainActivity
import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.*
import android.net.wifi.ScanResult as WifiScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.panafixed.gh5.protocol.*
import com.panafixed.gh5.protocol.LumixBleProtocol as Ble
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.net.URL
import java.util.UUID

class AndroidCameraNetworkManager(private val context: Context) {
    private val connectivityManager = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
    private val wifiManager = checkNotNull(context.applicationContext.getSystemService(WifiManager::class.java))

    init {
        cameraContext = context.applicationContext
    }

    @Volatile private var activeCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var boundNetwork: Network? = null
    @Volatile private var link: LinkProperties? = null
    @Volatile private var lastDisconnectElapsedMs: Long = 0L
    private class BleSession(
        val gatt: BluetoothGatt,
        val queue: GattQueue,
        val cameraKey: String,
        val deviceAddress: String,
        val normalizedCameraId: String,
        @Volatile var cachedCredentials: Credentials? = null,
        @Volatile var isPrewarmed: Boolean = false
    )

    private data class CachedBleMatch(
        val cameraKey: String,
        val match: MatchedBleCamera,
        val seenAtElapsedMs: Long
    )

    private data class MatchedBleCamera(
        val device: BluetoothDevice,
        val state: Ble.CameraBleState,
        val normalizedCameraId: String,
        val rssi: Int,
        val advName: String
    )

    private val bleSessionLock = Any()
    @Volatile private var activeBleSession: BleSession? = null
    @Volatile private var cachedBleMatch: CachedBleMatch? = null
    @Volatile private var prewarmJob: Job? = null
    private val prewarmScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _isBleConnected = MutableStateFlow(false)
    val isBleConnected: StateFlow<Boolean> = _isBleConnected.asStateFlow()
    private val _isBlePrewarming = MutableStateFlow(false)
    val isBlePrewarming: StateFlow<Boolean> = _isBlePrewarming.asStateFlow()
    private val scannedDevices = java.util.concurrent.ConcurrentHashMap<String, BluetoothDevice>()
    private val cameraNormalizedIds = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val savedCamerasJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val savedCamerasFileLock = Any()

    private fun cameraSessionKey(camera: SavedCameraProfile): String =
        camera.ssid.ifBlank { camera.displayName }.ifBlank { camera.bleMac }.uppercase()

    private fun expectedNormalizedCameraId(camera: SavedCameraProfile): String {
        val key = cameraSessionKey(camera)
        return cameraNormalizedIds[key]?.takeIf { it.isNotBlank() }
            ?: camera.ssid.takeIf { it.isNotBlank() }?.let { cameraNormalizedIds[it.uppercase()] }?.takeIf { it.isNotBlank() }
            ?: camera.normalizedCameraId.trim().takeIf { it.isNotBlank() }
            ?: ""
    }

    private fun persistLearnedCameraMetadata(
        camera: SavedCameraProfile,
        ssid: String? = null,
        normalizedCameraId: String? = null,
        softApOpen: Boolean? = null
    ) {
        val normId = normalizedCameraId?.trim().orEmpty()
        val learnedSsid = ssid?.trim().orEmpty()
        if (normId.isNotBlank()) {
            val key = cameraSessionKey(camera)
            if (key.isNotBlank()) cameraNormalizedIds[key] = normId
            if (learnedSsid.isNotBlank()) cameraNormalizedIds[learnedSsid.uppercase()] = normId
        }
        if (normId.isBlank() && softApOpen == null) return
        // Move saved_cameras.json disk I/O off the connect critical path; in-memory IDs are already updated above.
        prewarmScope.launch {
            synchronized(savedCamerasFileLock) {
                runCatching {
                    val raw = readConfigText("saved_cameras.json") ?: return@launch
                    val state = savedCamerasJson.decodeFromString<SavedCamerasState>(raw)
                    var changed = false
                    val updatedCameras = state.cameras.map { existing ->
                        val matches = (camera.id.isNotBlank() && existing.id == camera.id) ||
                            (camera.ssid.isNotBlank() && existing.ssid.equals(camera.ssid, ignoreCase = true)) ||
                            (learnedSsid.isNotBlank() && existing.ssid.equals(learnedSsid, ignoreCase = true)) ||
                            (camera.bleMac.isNotBlank() && existing.bleMac.equals(camera.bleMac, ignoreCase = true))
                        if (!matches) return@map existing
                        val nextNormId = normId.ifBlank { existing.normalizedCameraId }
                        val nextSoftApOpen = when {
                            softApOpen != null -> softApOpen
                            existing.password.isNotBlank() -> false
                            else -> existing.softApOpen
                        }
                        if (nextNormId != existing.normalizedCameraId || nextSoftApOpen != existing.softApOpen) {
                            changed = true
                            existing.copy(
                                normalizedCameraId = nextNormId,
                                softApOpen = nextSoftApOpen
                            )
                        } else {
                            existing
                        }
                    }
                    if (changed) {
                        writeConfigText(
                            "saved_cameras.json",
                            savedCamerasJson.encodeToString(SavedCamerasState.serializer(), state.copy(cameras = updatedCameras))
                        )
                    }
                }
            }
        }
    }

    private fun canReuseSession(session: BleSession, camera: SavedCameraProfile): Boolean {
        if (!_isBleConnected.value || !session.queue.isConnected) return false
        val key = cameraSessionKey(camera)
        if (key.isNotBlank() && session.cameraKey == key) return true
        val expectedNormId = expectedNormalizedCameraId(camera)
        if (expectedNormId.isNotBlank() && session.normalizedCameraId == expectedNormId) return true
        if (camera.bleMac.isNotBlank() && session.deviceAddress.equals(camera.bleMac, ignoreCase = true)) return true
        return false
    }

    @SuppressLint("MissingPermission")
    private fun clearBleSession(expectedGatt: BluetoothGatt? = null, closeGatt: Boolean = false) {
        val toClose: BluetoothGatt? = synchronized(bleSessionLock) {
            val current = activeBleSession
            if (current != null && (expectedGatt == null || current.gatt === expectedGatt)) {
                activeBleSession = null
                _isBleConnected.value = false
                if (closeGatt) current.gatt else null
            } else {
                if (closeGatt) expectedGatt else null
            }
        }
        if (toClose != null) {
            runCatching { toClose.disconnect() }
            runCatching { toClose.close() }
        }
    }
    private val staUnsupportedCache: MutableSet<String> by lazy {
        val set = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        readConfigText("sta_unsupported.txt")
            ?.lineSequence()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.forEach { set.add(it) }
        set
    }
    private var profile: SavedCameraProfile? = null

    private fun staCameraIdentity(session: BleSession, camera: SavedCameraProfile): String =
        session.normalizedCameraId.takeIf { it.isNotBlank() }
            ?: expectedNormalizedCameraId(camera).takeIf { it.isNotBlank() }
            ?: cameraSessionKey(camera).takeIf { it.isNotBlank() }
            ?: camera.bleMac.ifBlank { session.deviceAddress }.uppercase()

    private fun staCacheKey(cameraIdentity: String, phoneSsid: String): String =
        "${cameraIdentity.uppercase()}|$phoneSsid"

    private fun isStaUnsupported(cameraIdentity: String, phoneSsid: String, legacyBleMac: String = ""): Boolean {
        if (phoneSsid.isBlank()) return false
        if (cameraIdentity.isNotBlank() && staUnsupportedCache.contains(staCacheKey(cameraIdentity, phoneSsid))) {
            return true
        }
        if (legacyBleMac.isNotBlank() && staUnsupportedCache.contains(staCacheKey(legacyBleMac, phoneSsid))) {
            return true
        }
        return false
    }

    private fun markStaUnsupported(cameraIdentity: String, phoneSsid: String) {
        if (cameraIdentity.isBlank() || phoneSsid.isBlank()) return
        if (staUnsupportedCache.add(staCacheKey(cameraIdentity, phoneSsid))) {
            runCatching { writeConfigText("sta_unsupported.txt", staUnsupportedCache.joinToString("\n")) }
        }
    }

    private fun isOpenWifiCapabilities(capabilities: String?): Boolean {
        if (capabilities.isNullOrBlank()) return false
        val upper = capabilities.uppercase()
        return listOf("WPA", "WEP", "PSK", "EAP", "SAE", "RSN", "OWE").none { it in upper }
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun findLiveSoftApScanResult(
        ssid: String,
        maxAgeMs: Long = 15_000L,
        minResultElapsedMs: Long = 0L
    ): WifiScanResult? {
        if (ssid.isBlank()) return null
        val results = runCatching { wifiManager.scanResults }.getOrNull() ?: return null
        val nowUs = SystemClock.elapsedRealtimeNanos() / 1_000L
        val minResultUs = minResultElapsedMs * 1_000L
        return results.firstOrNull { result ->
            if (minResultUs > 0L && result.timestamp <= minResultUs) return@firstOrNull false
            val ageMs = (nowUs - result.timestamp) / 1_000L
            if (ageMs < 0L || ageMs > maxAgeMs) return@firstOrNull false
            val candidate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.wifiSsid?.toString()?.trim('"')
            } else {
                result.SSID?.trim('"')
            }
            candidate.equals(ssid, ignoreCase = true)
        }
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun findLiveSoftApBssid(
        ssid: String,
        maxAgeMs: Long = 15_000L,
        minResultElapsedMs: Long = 0L
    ): String? = findLiveSoftApScanResult(ssid, maxAgeMs, minResultElapsedMs)
        ?.BSSID
        ?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun isSoftApSsidVisible(
        ssid: String,
        maxAgeMs: Long = 15_000L,
        minResultElapsedMs: Long = 0L
    ): Boolean = findLiveSoftApScanResult(ssid, maxAgeMs, minResultElapsedMs) != null

    @Suppress("MissingPermission", "DEPRECATION")
    private suspend fun waitForSoftApBeacon(
        ssid: String,
        maxWaitMs: Long = 2_200L,
        minResultElapsedMs: Long = 0L
    ): Boolean {
        if (ssid.isBlank()) return false
        if (isSoftApSsidVisible(ssid, maxAgeMs = 15_000L, minResultElapsedMs = minResultElapsedMs)) {
            return true
        }
        val startMs = SystemClock.elapsedRealtime()
        val found = CompletableDeferred<Boolean>()
        val callback = object : WifiManager.ScanResultsCallback() {
            override fun onScanResultsAvailable() {
                if (isSoftApSsidVisible(ssid, maxAgeMs = 15_000L, minResultElapsedMs = minResultElapsedMs)) {
                    found.complete(true)
                }
            }
        }
        val registered = runCatching {
            wifiManager.registerScanResultsCallback(Dispatchers.IO.asExecutor(), callback)
            true
        }.getOrDefault(false)
        if (!registered) {
            val fallbackDelayMs = maxWaitMs.coerceAtMost(2_000L)
            Log.d("PanaFixedBLE", "ScanResultsCallback unavailable; waiting ${fallbackDelayMs}ms for SoftAP '$ssid' beacon")
            delay(fallbackDelayMs)
            return isSoftApSsidVisible(ssid, maxAgeMs = 15_000L, minResultElapsedMs = minResultElapsedMs)
        }
        try {
            val scanStarted = runCatching { wifiManager.startScan() }.getOrDefault(false)
            Log.d("PanaFixedBLE", "Waiting up to ${maxWaitMs}ms for SoftAP '$ssid' beacon (startScan=$scanStarted)")
            val hit = withTimeoutOrNull(maxWaitMs) { found.await() } == true
            val waitedMs = SystemClock.elapsedRealtime() - startMs
            Log.d("PanaFixedBLE", "SoftAP '$ssid' beacon wait finished: hit=$hit waitedMs=$waitedMs")
            return hit || isSoftApSsidVisible(ssid, maxAgeMs = 15_000L, minResultElapsedMs = minResultElapsedMs)
        } finally {
            runCatching { wifiManager.unregisterScanResultsCallback(callback) }
        }
    }

    val gatewayIp: String? get() = link?.let { properties ->
        properties.dhcpServerAddress?.hostAddress ?: properties.routes
            .firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
    }

    suspend fun connectSmartToCamera(
        ssid: String,
        password: String,
        timeoutMs: Long = 90_000L,
        onPhase: (ConnectionPhase) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        val totalStart = SystemClock.elapsedRealtime()
        val saved = savedProfile(ssid)

        // 0. Fast-path 300ms probe when already on GH5 SoftAP (192.168.54.x or bound SoftAP network).
        val softApCandidate = findActiveSoftApCandidate(saved)
        if (softApCandidate != null && probeCameraHttp(softApCandidate.ip, timeoutMs = 300L, network = softApCandidate.network)) {
            if (boundNetwork == null && softApCandidate.network != null && softApCandidate.network != connectivityManager.activeNetwork) {
                if (connectivityManager.bindProcessToNetwork(softApCandidate.network)) {
                    boundNetwork = softApCandidate.network
                    link = softApCandidate.linkProperties
                }
            }
            val totalMs = SystemClock.elapsedRealtime() - totalStart
            Log.d("PanaFixedBLE", "Fast SoftAP probe hit camera at ${softApCandidate.ip} (totalMs=$totalMs)")
            return@withContext Result.success(softApCandidate.ip)
        }

        // 1. Fast 400ms LAN probe when on a normal Wi-Fi network and saved.lastIp is on the same subnet.
        val lastIp = saved?.lastIp?.trim()
        if (!lastIp.isNullOrBlank() && lastIp != "192.168.54.1") {
            val wifiLink = currentNormalWifiLink()
            val localIpv4 = wifiLink?.second?.linkAddresses?.firstOrNull { it.address is Inet4Address }
            if (localIpv4 != null && sameSubnet(localIpv4.address.address, localIpv4.prefixLength, lastIp)) {
                if (probeCameraHttp(lastIp, timeoutMs = 400L)) {
                    val totalMs = SystemClock.elapsedRealtime() - totalStart
                    Log.d("PanaFixedBLE", "Fast LAN probe hit camera at $lastIp (totalMs=$totalMs)")
                    return@withContext Result.success(lastIp)
                }
            }
        }

        // 1.5 Shortcut BLE wake when SoftAP is already broadcasting (fresh scan result, outside 15s wifioff window)
        // and we have usable credentials (either a saved/provided password or a known/detected open SoftAP).
        val disconnectElapsedMs = lastDisconnectElapsedMs
        val sinceDisconnectMs = if (disconnectElapsedMs > 0L) {
            SystemClock.elapsedRealtime() - disconnectElapsedMs
        } else {
            Long.MAX_VALUE
        }
        val effectivePassword = password.ifBlank { saved?.password.orEmpty() }
        val liveSoftApScan = if (sinceDisconnectMs >= 15_000L) {
            findLiveSoftApScanResult(ssid, maxAgeMs = 15_000L, minResultElapsedMs = disconnectElapsedMs)
        } else {
            null
        }
        val softApIsOpen = liveSoftApScan != null && isOpenWifiCapabilities(liveSoftApScan.capabilities)
        val hasUsableCredentials = effectivePassword.isNotBlank() || saved?.softApOpen == true || softApIsOpen
        val bleSkippedForVisibleSoftAp = saved != null && saved.bleMac.isNotBlank() &&
            liveSoftApScan != null && hasUsableCredentials

        // 2. BLE wake (tries home-router STA negotiation first if on normal Wi-Fi, else falls back to SoftAP).
        var bleWakeError: String? = null
        val outcome = if (bleSkippedForVisibleSoftAp) {
            Log.d(
                "PanaFixedBLE",
                "SoftAP '$ssid' is already broadcasting (open=$softApIsOpen savedOpen=${saved?.softApOpen} passLen=${effectivePassword.length}); skipping BLE wake"
            )
            null
        } else if (saved != null && saved.bleMac.isNotBlank()) {
            try {
                wakeCamera(saved, preferScan = true, onPhase = onPhase)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                bleWakeError = e.message
                Log.w("PanaFixedBLE", "BLE wake attempt failed during reconnect: ${e.message}")
                null
            }
        } else null

        if (outcome is WakeOutcome.Sta) {
            val ip = outcome.cameraIp ?: run {
                onPhase(ConnectionPhase.SSDP_DISCOVERING)
                discoverCameraIpSsdp(timeoutMs = 15_000L)
            }
            return@withContext if (ip != null) {
                val totalMs = SystemClock.elapsedRealtime() - totalStart
                Log.d("PanaFixedBLE", "Connected via home Wi-Fi STA mode, camera IP=$ip (totalMs=$totalMs)")
                Result.success(ip)
            } else {
                Result.failure(IllegalStateException("Camera joined home Wi-Fi but could not be discovered"))
            }
        }

        // If BLE wake failed on a BLE-paired camera, only proceed to SoftAP Wi-Fi if the camera's SSID is actually visible.
        // Never pop up Android's WifiNetworkSpecifier dialog when the camera hasn't started SoftAP yet.
        if (!bleSkippedForVisibleSoftAp && outcome == null && saved?.bleMac?.isNotBlank() == true) {
            val softApVisible = isSoftApSsidVisible(ssid, minResultElapsedMs = disconnectElapsedMs)
            if (!softApVisible) {
                val detail = bleWakeError?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                Log.w("PanaFixedBLE", "Skipping SoftAP join: BLE wake failed$detail and '$ssid' is not broadcasting")
                return@withContext Result.failure(
                    IllegalStateException(
                        "Could not reach camera over Bluetooth$detail. Make sure Bluetooth / Remote Wakeup is enabled on the camera, or turn the camera's Wi-Fi on manually."
                    )
                )
            }
            Log.d("PanaFixedBLE", "BLE wake failed, but '$ssid' is already broadcasting; joining SoftAP directly")
        }

        // 3. SoftAP join — skip SSDP discovery and use gatewayIp ?: "192.168.54.1" directly.
        val wifiJoinStart = SystemClock.elapsedRealtime()
        val joinCredentials = outcome?.credentials ?: Credentials(ssid, effectivePassword)
        val joinResult = join(
            credentials = joinCredentials,
            saved = saved,
            timeoutMs = timeoutMs,
            onPhase = onPhase,
            waitForSoftApBeacon = outcome is WakeOutcome.SoftAp
        )
        val wifiJoinMs = SystemClock.elapsedRealtime() - wifiJoinStart
        if (joinResult.isFailure) {
            if (!bleSkippedForVisibleSoftAp && outcome == null && saved?.bleMac?.isNotBlank() == true) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Camera Wi-Fi ($ssid) not found and Bluetooth wake did not respond. Turn the camera on or enable Remote Wakeup in Bluetooth settings."
                    )
                )
            }
            return@withContext Result.failure(
                joinResult.exceptionOrNull() ?: IllegalStateException("Wi-Fi join failed or cancelled")
            )
        }
        if (saved != null && joinCredentials.password.isEmpty() && (softApIsOpen || outcome is WakeOutcome.SoftAp)) {
            persistLearnedCameraMetadata(saved, ssid = joinCredentials.ssid, softApOpen = true)
        }
        val ip = gatewayIp ?: "192.168.54.1"
        val totalMs = SystemClock.elapsedRealtime() - totalStart
        Log.d("PanaFixedBLE", "SoftAP joined, using gateway IP=$ip (skipped SSDP, wifiJoinMs=$wifiJoinMs totalMs=$totalMs)")
        Result.success(ip)
    }

    suspend fun connectToSoftAp(
        ssid: String,
        password: String,
        timeoutMs: Long = 90_000L,
        onPhase: (ConnectionPhase) -> Unit = {}
    ): Result<Network> =
        withContext(Dispatchers.IO) {
            val saved = savedProfile(ssid)
            val outcome = if (saved != null && saved.bleMac.isNotBlank()) {
                try {
                    wakeCamera(saved, preferScan = true, onPhase = onPhase)
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    Log.w("PanaFixedBLE", "BLE wake attempt failed during reconnect: ${e.message}")
                    null
                }
            } else null
            if (outcome is WakeOutcome.Sta) {
                val active = connectivityManager.activeNetwork
                if (active != null) return@withContext Result.success(active)
            }
            val joinResult = join(
                credentials = outcome?.credentials ?: Credentials(ssid, password),
                saved = saved,
                timeoutMs = timeoutMs,
                onPhase = onPhase,
                waitForSoftApBeacon = outcome is WakeOutcome.SoftAp
            )
            if (joinResult.isFailure && outcome == null && saved?.bleMac?.isNotBlank() == true) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Camera Wi-Fi ($ssid) not found and Bluetooth wake did not respond. Turn the camera on or enable Remote Wakeup in Bluetooth settings."
                    )
                )
            }
            joinResult
        }

    private suspend fun join(
        credentials: Credentials,
        saved: SavedCameraProfile?,
        timeoutMs: Long,
        onPhase: (ConnectionPhase) -> Unit = {},
        waitForSoftApBeacon: Boolean = false
    ): Result<Network> {
        val disconnectElapsedMs = lastDisconnectElapsedMs
        if (waitForSoftApBeacon && !isSoftApSsidVisible(credentials.ssid, minResultElapsedMs = disconnectElapsedMs)) {
            onPhase(ConnectionPhase.WIFI_WAITING_BEACON)
            val hit = waitForSoftApBeacon(credentials.ssid, maxWaitMs = 2_200L, minResultElapsedMs = disconnectElapsedMs)
            // The GH5 starts beaconing slightly before its SoftAP/DHCP is ready to keep a client
            // associated (especially right after waking from SLEEP_POW_OFF_FAST); let it settle.
            if (hit) delay(350L)
        }
        // An exact AP request lets Android reuse approval for this camera. Prefer
        // a fresh scan if the camera has changed address since the last join.
        val key = "bssid_" + storageKey(credentials.ssid)
        val address = findLiveSoftApBssid(credentials.ssid, minResultElapsedMs = disconnectElapsedMs) ?: readConfigText(key)?.trim()
        val pinned = address?.let { runCatching { MacAddress.fromString(it) }.getOrNull() }
            ?.takeIf { it.addressType == MacAddress.TYPE_UNICAST &&
                it.toString() !in setOf("02:00:00:00:00:00", "00:00:00:00:00:00") }
        val attempt1StartMs = SystemClock.elapsedRealtime()
        var result = joinOnce(credentials, saved, timeoutMs, pinned, onPhase)
        val attempt1ElapsedMs = SystemClock.elapsedRealtime() - attempt1StartMs
        // When BSSID is pinned (pre-approved by Android, no system dialog shown), a fast
        // onUnavailable() right after BLE wake means the GH5 SoftAP dropped the initial
        // association while finishing boot. Retry once after a short settle delay.
        if (result.isFailure && pinned != null && waitForSoftApBeacon && attempt1ElapsedMs < 8_000L) {
            Log.w(
                "PanaFixedBLE",
                "SoftAP join to '${credentials.ssid}' failed fast (${attempt1ElapsedMs}ms) after wake; retrying once after 900ms..."
            )
            delay(900L)
            result = joinOnce(credentials, saved, timeoutMs, pinned, onPhase)
        }
        // Do not immediately re-prompt on cancellation. Allow a fresh request next time.
        if (result.isFailure && pinned != null && readConfigText(key)?.trim().equals(address, true)) {
            writeConfigText(key, "")
        }
        return result
    }

    private suspend fun joinOnce(
        credentials: Credentials,
        saved: SavedCameraProfile?,
        timeoutMs: Long,
        pinnedBssid: MacAddress?,
        onPhase: (ConnectionPhase) -> Unit = {}
    ): Result<Network> {
        disconnectSoftAp(closeBle = false)
        profile = saved
        onPhase(ConnectionPhase.WIFI_CONNECTING)
        val ready = CompletableDeferred<Network>()
        val bssidKey = "bssid_" + storageKey(credentials.ssid)
        val callback = createWifiNetworkCallback(
            onAvailableCb = { _, cb ->
                if (activeCallback === cb) onPhase(ConnectionPhase.WIFI_WAITING_IP)
            },
            onCapabilitiesChangedCb = { _, capabilities, cb ->
                if (activeCallback !== cb) return@createWifiNetworkCallback
                val wifiInfo = capabilities.transportInfo as? WifiInfo
                val bssid = wifiInfo?.bssid?.trim()
                if (!bssid.isNullOrBlank() && bssid != "02:00:00:00:00:00") {
                    writeConfigText(bssidKey, bssid)
                }
            },
            onLinkPropertiesChangedCb = { network, properties, cb ->
                synchronized(this) {
                    if (activeCallback !== cb || properties.linkAddresses.none {
                            it.address is Inet4Address && !it.address.isLinkLocalAddress && !it.address.isAnyLocalAddress
                        }) return@synchronized
                    if (boundNetwork == network) {
                        link = properties
                    } else if (connectivityManager.bindProcessToNetwork(network)) {
                        boundNetwork = network
                        link = properties
                        ready.complete(network)
                    } else ready.completeExceptionally(IllegalStateException("Cannot bind to camera Wi-Fi"))
                }
            },
            onUnavailableCb = {
                ready.completeExceptionally(IllegalStateException("Camera Wi-Fi unavailable or cancelled"))
            },
            onLostCb = { network, cb ->
                synchronized(this) {
                    if (activeCallback === cb && boundNetwork == network) disconnectSoftAp()
                }
                ready.completeExceptionally(IllegalStateException("Camera Wi-Fi lost"))
            }
        )
        var joined = false
        try {
            val specifier = WifiNetworkSpecifier.Builder().setSsid(credentials.ssid).apply {
                if (credentials.password.isNotEmpty()) setWpa2Passphrase(credentials.password)
                if (pinnedBssid != null) setBssid(pinnedBssid)
            }.build()
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(specifier).build()
            synchronized(this) {
                check(activeCallback == null) { "Another Wi-Fi request is in progress" }
                activeCallback = callback
                connectivityManager.requestNetwork(request, callback)
            }
            val network = withTimeoutOrNull(timeoutMs) { ready.await() } ?: error("Camera Wi-Fi timed out")
            synchronized(this) {
                check(activeCallback === callback && boundNetwork == network) { "Camera Wi-Fi lost during setup" }
                joined = true
            }
            return Result.success(network)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            return Result.failure(e)
        } finally {
            synchronized(this) {
                if (!joined && activeCallback === callback) disconnectSoftAp(closeBle = false)
            }
        }
    }

    private fun createWifiNetworkCallback(
        onAvailableCb: (Network, ConnectivityManager.NetworkCallback) -> Unit,
        onCapabilitiesChangedCb: (Network, NetworkCapabilities, ConnectivityManager.NetworkCallback) -> Unit,
        onLinkPropertiesChangedCb: (Network, LinkProperties, ConnectivityManager.NetworkCallback) -> Unit,
        onUnavailableCb: () -> Unit,
        onLostCb: (Network, ConnectivityManager.NetworkCallback) -> Unit
    ): ConnectivityManager.NetworkCallback {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) = onAvailableCb(network, this)
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                    onCapabilitiesChangedCb(network, networkCapabilities, this)
                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
                    onLinkPropertiesChangedCb(network, linkProperties, this)
                override fun onUnavailable() = onUnavailableCb()
                override fun onLost(network: Network) = onLostCb(network, this)
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onAvailableCb(network, this)
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                    onCapabilitiesChangedCb(network, networkCapabilities, this)
                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) =
                    onLinkPropertiesChangedCb(network, linkProperties, this)
                override fun onUnavailable() = onUnavailableCb()
                override fun onLost(network: Network) = onLostCb(network, this)
            }
        }
    }

    private fun currentNormalWifiLink(): Pair<Network, LinkProperties>? {
        val active = connectivityManager.activeNetwork ?: return null
        val caps = connectivityManager.getNetworkCapabilities(active) ?: return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return null
        val props = connectivityManager.getLinkProperties(active) ?: return null
        val gw = props.dhcpServerAddress?.hostAddress
            ?: props.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
        if (gw == "192.168.54.1") return null
        val localIpv4 = props.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
        if (sameSubnet(localIpv4.address.address, localIpv4.prefixLength, "192.168.54.1")) return null
        return active to props
    }

    @Suppress("DEPRECATION")
    private fun currentNormalWifiSsid(): String? {
        val (active, _) = currentNormalWifiLink() ?: return null
        val rawFromCaps = (connectivityManager.getNetworkCapabilities(active)?.transportInfo as? WifiInfo)?.ssid
        val rawFromMgr = runCatching { wifiManager.connectionInfo?.ssid }.getOrNull()
        return listOfNotNull(rawFromCaps, rawFromMgr)
            .map { it.trim().removeSurrounding("\"") }
            .firstOrNull { it.isNotBlank() && !it.equals("<unknown ssid>", ignoreCase = true) }
    }

    private data class SoftApCandidate(val ip: String, val network: Network?, val linkProperties: LinkProperties?)

    @Suppress("DEPRECATION")
    private fun findActiveSoftApCandidate(saved: SavedCameraProfile?): SoftApCandidate? {
        fun extractSoftApIp(props: LinkProperties?): String? {
            if (props == null) return null
            val gw = props.dhcpServerAddress?.hostAddress
                ?: props.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
            if (gw != null && gw.startsWith("192.168.54.")) return gw
            val localIpv4 = props.linkAddresses.firstOrNull { it.address is Inet4Address }?.address?.hostAddress
            if (localIpv4 != null && localIpv4.startsWith("192.168.54.")) {
                return gw ?: "192.168.54.1"
            }
            return null
        }

        boundNetwork?.let { net ->
            val props = link ?: connectivityManager.getLinkProperties(net)
            val ip = extractSoftApIp(props) ?: gatewayIp ?: saved?.lastIp?.takeIf { it.isNotBlank() } ?: "192.168.54.1"
            return SoftApCandidate(ip, net, props)
        }

        val active = connectivityManager.activeNetwork
        if (active != null && connectivityManager.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            val props = connectivityManager.getLinkProperties(active)
            extractSoftApIp(props)?.let { return SoftApCandidate(it, active, props) }
        }

        for (net in connectivityManager.allNetworks) {
            if (net == active) continue
            val caps = connectivityManager.getNetworkCapabilities(net) ?: continue
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue
            val props = connectivityManager.getLinkProperties(net)
            extractSoftApIp(props)?.let { return SoftApCandidate(it, net, props) }
        }
        return null
    }

    private fun probeCameraHttp(ip: String, timeoutMs: Long = 400L, network: Network? = null): Boolean {
        return runCatching {
            val url = URL("http://$ip/cam.cgi?mode=getstate")
            val conn = ((network?.openConnection(url) ?: url.openConnection()) as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs.toInt()
                readTimeout = timeoutMs.toInt()
                instanceFollowRedirects = false
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching false
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                body.contains("<camrply", ignoreCase = true)
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
    }

    private fun parseBleCameraIp(bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            if (b0 == 0 && b1 == 0 && b2 == 0 && b3 == 0) return null
            return "$b0.$b1.$b2.$b3"
        }
        val text = bytes.decodeToString().substringBefore('\u0000').trim()
        val parts = text.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() in 0..255 } && text != "0.0.0.0") {
            return text
        }
        return null
    }

    @Synchronized
    @SuppressLint("MissingPermission")
    fun disconnectSoftAp(closeBle: Boolean = false) {
        val callback = activeCallback
        activeCallback = null
        if (callback != null) runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        if (boundNetwork != null) connectivityManager.bindProcessToNetwork(null)
        boundNetwork = null
        link = null
        profile = null
        if (closeBle) {
            lastDisconnectElapsedMs = SystemClock.elapsedRealtime()
            clearBleSession(expectedGatt = null, closeGatt = true)
        }
    }

    suspend fun discoverCameraIpSsdp(timeoutMs: Long = 2500L): String? = withContext(Dispatchers.IO) {
        val network = boundNetwork ?: connectivityManager.activeNetwork ?: return@withContext null
        val properties = link ?: connectivityManager.getLinkProperties(network) ?: return@withContext null
        val local = properties.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return@withContext null
        fun onWifi(ip: String) = sameSubnet(local.address.address, local.prefixLength, ip)
        val lastIp = (profile ?: savedProfile())?.lastIp?.takeIf(::onWifi)
        val gateway = gatewayIp ?: properties.routes.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress
            ?: "192.168.54.1".takeIf(::onWifi)
        raceDiscovery(listOfNotNull(gateway?.takeIf(::onWifi), lastIp), timeoutMs) { reply ->
            val lock = wifiManager.createMulticastLock("panafixed:ssdp")
            try {
                lock.acquire()
                MulticastSocket().use { socket ->
                    network.bindSocket(socket)
                    socket.networkInterface = NetworkInterface.getByInetAddress(local.address)
                    socket.soTimeout = 60
                    val data = SSDP_QUERY.toByteArray()
                    val search = DatagramPacket(data, data.size, InetAddress.getByName("239.255.255.250"), 1900)
                    var nextBurstAt = SystemClock.elapsedRealtime()
                    val buffer = ByteArray(4096)
                    while (currentCoroutineContext().isActive) {
                        val now = SystemClock.elapsedRealtime()
                        if (now >= nextBurstAt) {
                            socket.send(search)
                            nextBurstAt = now + 600L
                        }
                        val packet = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(packet)
                            val ip = packet.address.hostAddress ?: continue
                            if (onWifi(ip)) reply(ip, String(buffer, 0, packet.length))
                        } catch (_: SocketTimeoutException) {
                            // Return to cancellation and periodic M-SEARCH burst checks.
                        }
                    }
                }
            } finally {
                if (lock.isHeld) lock.release()
            }
        }
    }

    private data class Credentials(val ssid: String, val password: String)
    private sealed class WakeOutcome {
        abstract val credentials: Credentials
        data class SoftAp(override val credentials: Credentials) : WakeOutcome()
        data class Sta(override val credentials: Credentials, val cameraIp: String?) : WakeOutcome()
    }
    private val handoverLock = Mutex()

    fun requiredBlePermissions(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }.toTypedArray()

    fun hasBlePermissions(): Boolean {
        val core = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return core.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun missingStartupPermissions(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }.filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
    }.toTypedArray()

    fun isBluetoothEnabled(): Boolean =
        context.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    @SuppressLint("MissingPermission")
    suspend fun scanLumixBleCameras(onUpdate: (List<BleDiscoveredCamera>) -> Unit) = withContext(Dispatchers.IO) {
        if (!hasBlePermissions()) return@withContext
        val scanner = context.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner
            ?: return@withContext
        val discovered = linkedMapOf<String, BleDiscoveredCamera>()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val data = result.scanRecord?.getManufacturerSpecificData(Ble.PANASONIC_COMPANY_ID)
                val ad = data?.let { Ble.parseManufacturerData(it, isStripped = true) }
                val mac = result.device.address ?: return
                scannedDevices[mac.uppercase()] = result.device
                val name = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                    ?: result.device.name?.takeIf { it.isNotBlank() }
                    ?: "LUMIX Camera"
                if (data == null && !name.contains("GH", ignoreCase = true) && !name.contains("LUMIX", ignoreCase = true) && !name.startsWith("DC-") && !name.startsWith("DMC-")) {
                    return
                }
                val isPairing = ad?.state == Ble.CameraBleState.PAIRING ||
                    (data != null && data.isNotEmpty() && (data[0].toInt() and 0xFF) == Ble.CameraBleState.PAIRING.code)
                discovered[mac] = BleDiscoveredCamera(
                    name = name,
                    bleMac = mac,
                    isPairingMode = isPairing,
                    rssi = result.rssi
                )
                onUpdate(
                    discovered.values.sortedWith(
                        compareByDescending<BleDiscoveredCamera> { it.isPairingMode }
                            .thenByDescending { it.rssi }
                    )
                )
            }
        }
        val filter = ScanFilter.Builder()
            .setManufacturerData(Ble.PANASONIC_COMPANY_ID, byteArrayOf())
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
            .build()
        try {
            scanner.startScan(listOf(filter), settings, callback)
            awaitCancellation()
        } finally {
            runCatching { scanner.stopScan(callback) }
        }
    }

    /** Explicit BLE handover, also used automatically on a saved BLE camera's Wi-Fi reconnect. */
    suspend fun connectViaBle(camera: SavedCameraProfile): Result<Network> = withContext(Dispatchers.IO) {
        try {
            val outcome = wakeCamera(camera) ?: error("No matching Lumix advertisement")
            when (outcome) {
                is WakeOutcome.Sta -> connectivityManager.activeNetwork?.let { Result.success(it) }
                    ?: Result.failure(IllegalStateException("No active Wi-Fi network for STA mode"))
                is WakeOutcome.SoftAp -> join(outcome.credentials, camera, 20_000L, waitForSoftApBeacon = true)
            }
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Result.failure(e)
        }
    }

    suspend fun connectViaBleOutcome(
        camera: SavedCameraProfile,
        onPhase: (ConnectionPhase) -> Unit = {}
    ): Result<BleConnectOutcome> = withContext(Dispatchers.IO) {
        val totalStart = SystemClock.elapsedRealtime()
        try {
            Log.d("PanaFixedBLE", "Starting BLE handover for ${camera.displayName} (${camera.bleMac})")
            val outcome = wakeCamera(camera, onPhase = onPhase) ?: error("Could not find or connect to camera over Bluetooth")
            val credentials = outcome.credentials
            val ip = when (outcome) {
                is WakeOutcome.Sta -> {
                    Log.d("PanaFixedBLE", "GATT STA handover succeeded (bleIp=${outcome.cameraIp})")
                    val staIp = outcome.cameraIp ?: run {
                        onPhase(ConnectionPhase.SSDP_DISCOVERING)
                        discoverCameraIpSsdp(timeoutMs = 8_000L)
                    } ?: error("Camera joined home Wi-Fi but could not be discovered")
                    val totalMs = SystemClock.elapsedRealtime() - totalStart
                    Log.d("PanaFixedBLE", "BLE STA connect complete ip=$staIp (totalMs=$totalMs)")
                    staIp
                }
                is WakeOutcome.SoftAp -> {
                    Log.d("PanaFixedBLE", "GATT handover succeeded, joining SoftAP SSID=${credentials.ssid} passLen=${credentials.password.length}")
                    val wifiJoinStart = SystemClock.elapsedRealtime()
                    val joined = join(credentials, camera, 45_000L, onPhase, waitForSoftApBeacon = true)
                    val wifiJoinMs = SystemClock.elapsedRealtime() - wifiJoinStart
                    if (joined.isFailure) {
                        val msg = joined.exceptionOrNull()?.message ?: "Wi-Fi join failed"
                        Log.e("PanaFixedBLE", "SoftAP join failed: $msg (wifiJoinMs=$wifiJoinMs)")
                        return@withContext Result.failure(IllegalStateException("Camera Wi-Fi join failed: $msg"))
                    }
                    val softApIp = gatewayIp ?: "192.168.54.1"
                    val totalMs = SystemClock.elapsedRealtime() - totalStart
                    Log.d("PanaFixedBLE", "SoftAP joined, using gateway IP=$softApIp (skipped SSDP, wifiJoinMs=$wifiJoinMs totalMs=$totalMs)")
                    softApIp
                }
            }
            val latestBleMac = activeBleSession?.deviceAddress?.takeIf { it.isNotBlank() } ?: camera.bleMac
            val latestNormId = activeBleSession?.normalizedCameraId?.takeIf { it.isNotBlank() }
                ?: expectedNormalizedCameraId(camera)
            Result.success(
                BleConnectOutcome(
                    ip = ip,
                    ssid = credentials.ssid,
                    password = credentials.password,
                    bleMac = latestBleMac,
                    displayName = camera.displayName,
                    normalizedCameraId = latestNormId,
                    softApOpen = credentials.password.isEmpty()
                )
            )
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            Log.e("PanaFixedBLE", "BLE handover failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun buildCameraScanSettings(): ScanSettings = ScanSettings.Builder()
        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
        .setMatchMode(ScanSettings.MATCH_MODE_AGGRESSIVE)
        .build()

    private fun ByteArray.toHexString(): String = joinToString("") { "%02X".format(it) }

    /**
     * Unfiltered foreground BLE scan with strict software identity matching (mirroring official
     * Panasonic ImageAppTotalService.java:2732). Avoids Android hardware ScanFilter drops when
     * the GH5 rotates random addresses or changes advertisement payloads during wakeup.
     */
    @SuppressLint("MissingPermission")
    private suspend fun scanForCamera(
        scanner: android.bluetooth.le.BluetoothLeScanner,
        camera: SavedCameraProfile,
        scanTimeoutMs: Long,
        knownAddresses: Set<String> = emptySet(),
        logTag: String = "initial"
    ): MatchedBleCamera? {
        val found = CompletableDeferred<MatchedBleCamera>()
        val cameraKey = cameraSessionKey(camera)
        val expectedNormId = expectedNormalizedCameraId(camera)
        val totalCallbacks = java.util.concurrent.atomic.AtomicInteger(0)
        val panaCallbacks = java.util.concurrent.atomic.AtomicInteger(0)
        val loggedUnmatchedPana = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                totalCallbacks.incrementAndGet()
                val connectable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) result.isConnectable else true
                val data = result.scanRecord?.getManufacturerSpecificData(Ble.PANASONIC_COMPANY_ID)
                if (data != null) panaCallbacks.incrementAndGet()
                val ad = data?.let { Ble.parseManufacturerData(it, isStripped = true) }
                val advName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                    ?: result.device.name?.takeIf { it.isNotBlank() }
                    ?: ""
                val addr = result.device.address?.uppercase().orEmpty()
                val normId = ad?.normalizedCameraId.orEmpty()

                val matchesName = camera.ssid.isNotBlank() && advName.equals(camera.ssid, ignoreCase = true)
                val matchesNormId = expectedNormId.isNotBlank() && normId.isNotBlank() && normId == expectedNormId
                val matchesAddr = addr.isNotBlank() && (
                    (camera.bleMac.isNotBlank() && addr.equals(camera.bleMac, ignoreCase = true)) ||
                        knownAddresses.any { it.equals(addr, ignoreCase = true) }
                    )

                // Reject advertisements from a different named device.
                if (camera.ssid.isNotBlank() && advName.isNotBlank() && !matchesName && !matchesNormId && !matchesAddr) {
                    if (data != null && loggedUnmatchedPana.add(addr)) {
                        Log.d("PanaFixedBLE", "Unmatched Panasonic beacon ($logTag) addr=$addr name='$advName' state=${ad?.state} normId=$normId rssi=${result.rssi} mfgHex=${data.toHexString()}")
                    }
                    return
                }
                // Require strict identity match: exact camera name, learned 5-byte Panasonic ID, or known attempt/saved address.
                if (!matchesName && !matchesNormId && !matchesAddr) {
                    if (data != null && loggedUnmatchedPana.add(addr)) {
                        Log.d("PanaFixedBLE", "Unmatched Panasonic beacon ($logTag) addr=$addr name='$advName' state=${ad?.state} normId=$normId rssi=${result.rssi} mfgHex=${data.toHexString()}")
                    }
                    return
                }
                if (!connectable) {
                    Log.d(
                        "PanaFixedBLE",
                        "Ignoring non-connectable match ($logTag) addr=$addr name='$advName' state=${ad?.state} rssi=${result.rssi}"
                    )
                    return
                }

                if (addr.isNotBlank()) {
                    scannedDevices[addr] = result.device
                }
                if (normId.isNotBlank() && cameraKey.isNotBlank()) {
                    cameraNormalizedIds[cameraKey] = normId
                }

                // Preserve UNKNOWN rather than silently coercing unparseable/missing data to NORMAL.
                val state = ad?.state ?: Ble.CameraBleState.UNKNOWN
                val matched = MatchedBleCamera(
                    device = result.device,
                    state = state,
                    normalizedCameraId = normId.ifBlank { expectedNormId },
                    rssi = result.rssi,
                    advName = advName
                )
                if (found.complete(matched)) {
                    val mfgHex = data?.toHexString().orEmpty()
                    Log.d(
                        "PanaFixedBLE",
                        "Matched camera BLE ($logTag) addr=$addr name='$advName' state=$state normId=$normId rssi=${result.rssi} connectable=$connectable mfgLen=${data?.size ?: -1} mfgHex=$mfgHex prevMac=${camera.bleMac.uppercase()} totalSeen=${totalCallbacks.get()}"
                    )
                }
            }

            override fun onScanFailed(errorCode: Int) {
                found.completeExceptionally(IllegalStateException("BLE scan failed ($errorCode)"))
            }
        }

        val settings = buildCameraScanSettings()
        val scanResult = try {
            scanner.startScan(null, settings, callback)
            withTimeoutOrNull(scanTimeoutMs) { found.await() }
        } finally {
            runCatching { scanner.stopScan(callback) }
        }
        if (scanResult == null) {
            Log.w(
                "PanaFixedBLE",
                "BLE scan ($logTag) timed out after ${scanTimeoutMs}ms: totalSeen=${totalCallbacks.get()} panaSeen=${panaCallbacks.get()} knownAddrs=$knownAddresses expectedNormId=$expectedNormId"
            )
        } else {
            delay(50)
        }
        return scanResult
    }

    private data class BleConnectResult(
        val session: BleSession,
        val everSawFastStandby: Boolean,
        val bleScanMs: Long,
        val bleConnectMs: Long
    )

    /**
     * Bounded BLE scan + connect + wake-recovery state machine shared by wakeCamera() and openBleGattLocked().
     * Handles HCI 0x3E (Android status 147 / 133 / 62) when a sleeping GH5 wakes up and drops the nascent ACL link:
     * immediately launches an unfiltered foreground recovery scan (no blind sleep gap) and retries with a fresh GATT + queue.
     */
    @SuppressLint("MissingPermission")
    private suspend fun establishBleSessionLocked(
        camera: SavedCameraProfile,
        preferScan: Boolean,
        forWifiHandover: Boolean,
        onPhase: (ConnectionPhase) -> Unit = {}
    ): BleConnectResult? {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: error("Bluetooth is unavailable")
        val scanner = adapter.bluetoothLeScanner ?: error("Bluetooth LE scanner unavailable")

        val cameraKey = cameraSessionKey(camera)
        val knownAddresses = linkedSetOf<String>()
        camera.bleMac.uppercase().takeIf { it.isNotBlank() }?.let { knownAddresses.add(it) }

        val bleScanStart = SystemClock.elapsedRealtime()
        val freshCachedMatch = cachedBleMatch?.takeIf {
            it.cameraKey == cameraKey &&
                (SystemClock.elapsedRealtime() - it.seenAtElapsedMs) in 0L..8_000L
        }
        val cachedDevice = if (!preferScan && camera.bleMac.isNotBlank()) scannedDevices[camera.bleMac.uppercase()] else null
        var currentMatch: MatchedBleCamera = if (freshCachedMatch != null) {
            cachedBleMatch = null
            Log.d(
                "PanaFixedBLE",
                "Reusing fresh pre-warm BLE scan for ${camera.ssid.ifBlank { camera.displayName }} at ${freshCachedMatch.match.device.address} (state=${freshCachedMatch.match.state})"
            )
            freshCachedMatch.match
        } else if (cachedDevice != null) {
            Log.d("PanaFixedBLE", "Connecting to cached scan device ${camera.bleMac.uppercase()}")
            MatchedBleCamera(
                device = cachedDevice,
                state = Ble.CameraBleState.UNKNOWN,
                normalizedCameraId = expectedNormalizedCameraId(camera),
                rssi = 0,
                advName = camera.ssid
            )
        } else {
            onPhase(ConnectionPhase.BLE_SCANNING)
            Log.d("PanaFixedBLE", "Unfiltered BLE scan for ${camera.ssid.ifBlank { camera.displayName }} (lastMac=${camera.bleMac})")
            val initialTimeoutMs = if (forWifiHandover) 5_000L else 6_000L
            scanForCamera(scanner, camera, initialTimeoutMs, knownAddresses, logTag = "initial")
                ?: return null
        }
        val bleScanMs = SystemClock.elapsedRealtime() - bleScanStart
        currentMatch.device.address?.uppercase()?.takeIf { it.isNotBlank() }?.let { knownAddresses.add(it) }
        if (currentMatch.normalizedCameraId.isNotBlank()) {
            persistLearnedCameraMetadata(camera, normalizedCameraId = currentMatch.normalizedCameraId)
        }

        var everSawFastStandby = currentMatch.state.isFastStandby
        if (currentMatch.state == Ble.CameraBleState.WAKEUP) delay(250)

        val bleConnectStart = SystemClock.elapsedRealtime()
        onPhase(ConnectionPhase.BLE_CONNECTING)

        val maxAttempts = 3
        for (attempt in 1..maxAttempts) {
            val attemptDevice = currentMatch.device
            val attemptAddr = attemptDevice.address?.uppercase().orEmpty()
            val attemptQueue = GattQueue()
            Log.d("PanaFixedBLE", "BLE connect attempt $attempt/$maxAttempts to $attemptAddr (state=${currentMatch.state}, fast=$everSawFastStandby)")
            val attemptGatt = attemptDevice.connectGatt(context, false, attemptQueue, BluetoothDevice.TRANSPORT_LE)
                ?: error("Android failed to open Bluetooth GATT connection")
            try {
                withTimeout(10_000L) { attemptQueue.connected.await() }
                val session = BleSession(
                    gatt = attemptGatt,
                    queue = attemptQueue,
                    cameraKey = cameraKey,
                    deviceAddress = attemptAddr,
                    normalizedCameraId = currentMatch.normalizedCameraId.ifBlank { expectedNormalizedCameraId(camera) }
                )
                synchronized(bleSessionLock) {
                    if (!attemptQueue.isConnected) {
                        throw GattFailure(attemptQueue.disconnectStatus ?: 133)
                    }
                    activeBleSession = session
                    _isBleConnected.value = true
                }
                val bleConnectMs = SystemClock.elapsedRealtime() - bleConnectStart
                return BleConnectResult(
                    session = session,
                    everSawFastStandby = everSawFastStandby,
                    bleScanMs = bleScanMs,
                    bleConnectMs = bleConnectMs
                )
            } catch (e: GattFailure) {
                clearBleSession(expectedGatt = attemptGatt, closeGatt = true)
                val isTransientEstablishment = e.status in setOf(147, 133, 62, 8, 19)
                if (isTransientEstablishment && attempt < maxAttempts) {
                    // A GH5 waking from SLEEP_POW_OFF_FAST takes >10s to finish booting before BLE resumes advertising.
                    // Give it a full 25s unfiltered recovery window on attempt 1 (matching Panasonic's 30s wake timer).
                    val recoveryTimeoutMs = if (attempt == 1) 25_000L else 10_000L
                    onPhase(ConnectionPhase.BLE_WAKING)
                    Log.w(
                        "PanaFixedBLE",
                        "Transient GATT establishment failure status=${e.status} on attempt $attempt/$maxAttempts (state=${currentMatch.state}, fast=$everSawFastStandby); starting immediate unfiltered ${recoveryTimeoutMs}ms recovery scan..."
                    )
                    val refreshed = scanForCamera(
                        scanner = scanner,
                        camera = camera,
                        scanTimeoutMs = recoveryTimeoutMs,
                        knownAddresses = knownAddresses,
                        logTag = "recovery-$attempt"
                    )
                    if (refreshed != null) {
                        currentMatch = refreshed
                        if (refreshed.state.isFastStandby) everSawFastStandby = true
                        refreshed.device.address?.uppercase()?.takeIf { it.isNotBlank() }?.let { knownAddresses.add(it) }
                        if (refreshed.normalizedCameraId.isNotBlank()) {
                            persistLearnedCameraMetadata(camera, normalizedCameraId = refreshed.normalizedCameraId)
                        }
                        if (refreshed.state == Ble.CameraBleState.WAKEUP) delay(250)
                        onPhase(ConnectionPhase.BLE_CONNECTING)
                        Log.d("PanaFixedBLE", "Recovery scan found camera at ${refreshed.device.address} (state=${refreshed.state}, rssi=${refreshed.rssi}); retrying connect...")
                        continue
                    }
                    throw IllegalStateException("Bluetooth connection dropped while waking camera (status ${e.status}). Tap Try Again now that the camera is awake.", e)
                }
                throw IllegalStateException(friendlyGattError(e.status), e)
            } catch (e: TimeoutCancellationException) {
                clearBleSession(expectedGatt = attemptGatt, closeGatt = true)
                if (attempt < maxAttempts) {
                    Log.w("PanaFixedBLE", "BLE connect attempt $attempt/$maxAttempts timed out; scanning for fresh advertisement...")
                    val refreshed = scanForCamera(scanner, camera, 15_000L, knownAddresses, logTag = "timeout-recovery-$attempt")
                    if (refreshed != null) {
                        currentMatch = refreshed
                        if (refreshed.state.isFastStandby) everSawFastStandby = true
                        refreshed.device.address?.uppercase()?.takeIf { it.isNotBlank() }?.let { knownAddresses.add(it) }
                        if (refreshed.normalizedCameraId.isNotBlank()) {
                            persistLearnedCameraMetadata(camera, normalizedCameraId = refreshed.normalizedCameraId)
                        }
                        continue
                    }
                }
                throw IllegalStateException(friendlyGattError(147), e)
            } catch (e: Exception) {
                clearBleSession(expectedGatt = attemptGatt, closeGatt = true)
                throw e
            }
        }
        error("Bluetooth connection timed out. Please try again.")
    }

    @SuppressLint("MissingPermission")
    private suspend fun openBleGattLocked(camera: SavedCameraProfile): Pair<BluetoothGatt, GattQueue> {
        val existing = activeBleSession
        if (existing != null && canReuseSession(existing, camera)) {
            return existing.gatt to existing.queue
        }
        clearBleSession(expectedGatt = null, closeGatt = true)

        val result = establishBleSessionLocked(
            camera = camera,
            preferScan = false,
            forWifiHandover = false
        ) ?: error("Camera not found over Bluetooth. Make sure it is awake and nearby.")

        val session = result.session
        val newGatt = session.gatt
        val connectQueue = session.queue
        try {
            runCatching { connectQueue.mtu(newGatt) }.onFailure { if (it is CancellationException) throw it }
            connectQueue.discover(newGatt)
            runCatching { newGatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
            val control = newGatt.getService(UUID.fromString(Ble.SERVICE_CONTROL))
                ?: error("Camera Bluetooth control service not found")
            control.getCharacteristic(UUID.fromString(Ble.CHAR_CLIENT_UUID))?.let {
                connectQueue.write(newGatt, it, io.ktor.util.hex(installationUuid.replace("-", "")))
            }
            control.getCharacteristic(UUID.fromString(Ble.CHAR_DEVICE_NAME))?.let {
                connectQueue.write(newGatt, it, "PanaFixed".toByteArray())
            }
            return newGatt to connectQueue
        } catch (e: Exception) {
            clearBleSession(expectedGatt = newGatt, closeGatt = true)
            throw e
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun ensureBleConnected(camera: SavedCameraProfile): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasBlePermissions()) return@withContext Result.failure(IllegalStateException("Bluetooth permission required"))
        handoverLock.withLock {
            try {
                openBleGattLocked(camera)
                Result.success(Unit)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.d("PanaFixedBLE", "Background BLE connect skipped/failed: ${e.message}")
                Result.failure(e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun syncTimeAndGpsBle(camera: SavedCameraProfile): Result<Unit> = withContext(Dispatchers.IO) {
        handoverLock.withLock {
            try {
                val (gatt, queue) = openBleGattLocked(camera)
                val cal = java.util.Calendar.getInstance()
                val tz = cal.timeZone
                val tzOffsetMinutes = tz.getOffset(cal.timeInMillis) / 60_000
                val isDst = tz.inDaylightTime(cal.time)
                val timeService = gatt.getService(UUID.fromString(Ble.SERVICE_TIME))
                val timeChar = timeService?.getCharacteristic(UUID.fromString(Ble.CHAR_TIME_WRITE))
                if (timeChar != null) {
                    val payload = Ble.encodeTimeSyncPayload(
                        year = cal.get(java.util.Calendar.YEAR),
                        month1To12 = cal.get(java.util.Calendar.MONTH) + 1,
                        day = cal.get(java.util.Calendar.DAY_OF_MONTH),
                        hour = cal.get(java.util.Calendar.HOUR_OF_DAY),
                        minute = cal.get(java.util.Calendar.MINUTE),
                        second = cal.get(java.util.Calendar.SECOND),
                        tzOffsetMinutes = tzOffsetMinutes,
                        isDst = isDst
                    )
                    queue.write(gatt, timeChar, payload)
                }
                val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (hasLoc) {
                    val lm = context.getSystemService(LocationManager::class.java)
                    val loc = lm?.getLastKnownLocation(LocationManager.FUSED_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    val gpsChar = gatt.getService(UUID.fromString(Ble.SERVICE_GPS))
                        ?.getCharacteristic(UUID.fromString(Ble.CHAR_GPS_WRITE))
                    if (loc != null && gpsChar != null) {
                        val gpsEpochSeconds = ((loc.time / 1000L) - 315964800L).coerceAtLeast(0L).toInt()
                        val gpsPayload = Ble.encodeGpsPayload(
                            gpsEpochSeconds = gpsEpochSeconds,
                            latitudeDeg = loc.latitude,
                            longitudeDeg = loc.longitude,
                            altitudeMeters = loc.altitude.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort(),
                            isValid = true
                        )
                        queue.write(gatt, gpsChar, gpsPayload)
                    }
                }
                Result.success(Unit)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.e("PanaFixedBLE", "BLE Time & GPS sync failed: ${e.message}", e)
                Result.failure(e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun triggerBleRemoteShutter(camera: SavedCameraProfile): Result<Unit> = withContext(Dispatchers.IO) {
        handoverLock.withLock {
            try {
                val (gatt, queue) = openBleGattLocked(camera)
                val remoteService = gatt.getService(UUID.fromString(Ble.SERVICE_REMOTE_SHUTTER))
                    ?: error("Bluetooth Remote Shutter service not available on this camera")
                val cmdChar = remoteService.getCharacteristic(UUID.fromString(Ble.CHAR_REMOTE_CMD))
                    ?: error("Bluetooth Remote Shutter characteristic not found")
                queue.write(gatt, cmdChar, byteArrayOf(4)) // Shutter On
                delay(150)
                queue.write(gatt, cmdChar, byteArrayOf(5)) // Shutter Off
                Result.success(Unit)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.e("PanaFixedBLE", "BLE remote shutter failed: ${e.message}", e)
                Result.failure(e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun performGattHandover(
        session: BleSession,
        camera: SavedCameraProfile,
        fast: Boolean,
        isReusedGatt: Boolean,
        onCredentials: (Credentials) -> Unit = {},
        onTriggerWifi: () -> Unit = {}
    ): WakeOutcome {
        val gatt = session.gatt
        val queue = session.queue
        val control = gatt.getService(UUID.fromString(Ble.SERVICE_CONTROL))
            ?: error("Camera Bluetooth control service not found")
        val wifi = gatt.getService(UUID.fromString(Ble.SERVICE_WIFI_HANDOVER))
            ?: error("Camera Bluetooth Wi-Fi handover service not found")
        fun characteristic(id: String) = control.getCharacteristic(UUID.fromString(id))
        suspend fun read(id: String) = queue.read(gatt, checkNotNull(characteristic(id)) { "Missing BLE characteristic $id" })

        if (!isReusedGatt) {
            queue.write(gatt, checkNotNull(characteristic(Ble.CHAR_CLIENT_UUID)), io.ktor.util.hex(installationUuid.replace("-", "")))
            queue.write(gatt, checkNotNull(characteristic(Ble.CHAR_DEVICE_NAME)), "PanaFixed".toByteArray())
        }

        // GH5 firmware requires reading SEED -> SSID -> PASS_ENC on a fresh GATT session before triggering SoftAP.
        val cached = session.cachedCredentials
        val credentials = if (!isReusedGatt || cached == null || cached.ssid.isBlank()) {
            val seed = characteristic(Ble.CHAR_SOFTAP_PASS_SEED)?.let { queue.read(gatt, it) } ?: byteArrayOf()
            val ssid = read(Ble.CHAR_SOFTAP_SSID).decodeToString().substringBefore('\u0000')
            check(ssid.isNotBlank() && (camera.ssid.isBlank() || camera.ssid == ssid)) { "Camera reported empty or mismatched SSID ($ssid)" }
            val encrypted = characteristic(Ble.CHAR_SOFTAP_PASS_ENC)
            val password = if (encrypted != null) {
                Ble.decodeSoftApPassword(seed, queue.read(gatt, encrypted))
            } else {
                Ble.decodeLegacyPassword(read(Ble.CHAR_SOFTAP_PASS_LEGACY))
            }
            Credentials(ssid, password.ifBlank { camera.password }).also {
                session.cachedCredentials = it
            }
        } else {
            cached
        }
        persistLearnedCameraMetadata(
            camera = camera,
            ssid = credentials.ssid,
            normalizedCameraId = session.normalizedCameraId,
            softApOpen = credentials.password.isEmpty()
        )
        onCredentials(credentials)

        val wifiModeChar = checkNotNull(wifi.getCharacteristic(UUID.fromString(Ble.CHAR_WIFI_MODE_CMD)))
        val actionModeChar = checkNotNull(characteristic(Ble.CHAR_ACTION_MODE))

        // Try home-router STA negotiation if phone is on a known normal Wi-Fi network and camera is not in fast-sleep.
        val phoneSsid = if (!fast) currentNormalWifiSsid() else null
        val legacyBleMac = camera.bleMac.ifBlank { gatt.device?.address.orEmpty() }
        val staIdentity = staCameraIdentity(session, camera)
        val staSsidChar = wifi.getCharacteristic(UUID.fromString(Ble.CHAR_PHONE_STA_SSID))
        val wifiNegNotifyChar = wifi.getCharacteristic(UUID.fromString(Ble.CHAR_WIFI_NEGOTIATION_NOTIFY))
        var staAccepted = false
        if (phoneSsid != null && isStaUnsupported(staIdentity, phoneSsid, legacyBleMac = legacyBleMac)) {
            Log.d("PanaFixedBLE", "Skipping BLE STA negotiation for '$phoneSsid' (cached unsupported)")
        } else if (phoneSsid != null && staSsidChar != null && wifiNegNotifyChar != null) {
            val notifyUuid = wifiNegNotifyChar.uuid
            val notifyDeferred = queue.prepareNotification(notifyUuid)
            try {
                Log.d("PanaFixedBLE", "Attempting BLE STA negotiation for home Wi-Fi '$phoneSsid'...")
                queue.enableNotifications(gatt, wifiNegNotifyChar)
                val ssidPayload = ByteArray(32)
                val rawSsid = phoneSsid.toByteArray(Charsets.UTF_8)
                rawSsid.copyInto(ssidPayload, endIndex = minOf(rawSsid.size, 32))
                queue.write(gatt, staSsidChar, ssidPayload)
                queue.write(gatt, wifiModeChar, byteArrayOf(3))
                val negResp = withTimeoutOrNull(1_200L) { notifyDeferred.await() }
                staAccepted = negResp != null && negResp.isNotEmpty() && negResp[0] == 0.toByte()
                Log.d("PanaFixedBLE", "BLE STA negotiation result: accepted=$staAccepted byte0=${negResp?.firstOrNull()?.toInt()}")
                if (!staAccepted) {
                    markStaUnsupported(staIdentity, phoneSsid)
                }
            } catch (e: GattFailure) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                markStaUnsupported(staIdentity, phoneSsid)
                Log.w("PanaFixedBLE", "BLE STA negotiation failed, falling back to SoftAP: ${e.message}")
            } finally {
                queue.clearNotification(notifyUuid)
            }
        }

        if (staAccepted) {
            onTriggerWifi()
            Log.d("PanaFixedBLE", "Camera knows home Wi-Fi '$phoneSsid', triggering STA mode...")
            queue.write(gatt, wifiModeChar, byteArrayOf(2))
            val actionResultChar = characteristic(Ble.CHAR_ACTION_RESULT_NOTIFY)
            var staReady = false
            var actionWritten = false
            if (actionResultChar != null) {
                val notifyUuid = actionResultChar.uuid
                val actionDeferred = queue.prepareNotification(notifyUuid)
                try {
                    val subscribed = try {
                        queue.enableNotifications(gatt, actionResultChar)
                        true
                    } catch (e: GattFailure) {
                        throw e
                    } catch (e: Exception) {
                        currentCoroutineContext().ensureActive()
                        Log.w("PanaFixedBLE", "Could not subscribe to CHAR_ACTION_RESULT_NOTIFY: ${e.message}")
                        false
                    }
                    queue.write(gatt, actionModeChar, byteArrayOf(3))
                    actionWritten = true
                    if (subscribed) {
                        val actionResp = withTimeoutOrNull(5_000L) { actionDeferred.await() }
                        staReady = actionResp != null && actionResp.isNotEmpty() && actionResp[0] == 0.toByte()
                        Log.d(
                            "PanaFixedBLE",
                            "BLE STA action result: ready=$staReady byte0=${actionResp?.firstOrNull()?.toInt()}"
                        )
                    }
                } catch (e: GattFailure) {
                    throw e
                } catch (e: Exception) {
                    currentCoroutineContext().ensureActive()
                    Log.w("PanaFixedBLE", "BLE STA action result wait failed, falling back to SSDP: ${e.message}")
                } finally {
                    queue.clearNotification(notifyUuid)
                }
            }
            if (!actionWritten) {
                queue.write(gatt, actionModeChar, byteArrayOf(3))
            }
            val cameraIp = if (staReady) {
                val ipChar = gatt.getService(UUID.fromString(Ble.SERVICE_TRANSFER))
                    ?.getCharacteristic(UUID.fromString(Ble.CHAR_CAMERA_IP))
                if (ipChar != null) {
                    parseBleCameraIp(runCatching { queue.read(gatt, ipChar) }.getOrNull())
                } else null
            } else {
                null
            }
            return WakeOutcome.Sta(credentials, cameraIp)
        }

        onTriggerWifi()
        Log.d("PanaFixedBLE", "Triggering SoftAP Wi-Fi mode for ${credentials.ssid}...")
        // SoftAP needs no CCCD subscriptions. The write callbacks confirm each command.
        queue.write(gatt, wifiModeChar, byteArrayOf(1))
        queue.write(gatt, actionModeChar, byteArrayOf(if (fast) 5 else 3))
        return WakeOutcome.SoftAp(credentials)
    }

    /**
     * Foreground-only BLE pre-warming while Home is visible.
     * - Scans for the saved camera; caches any fresh scan result for 8s (saves ~1.2s even for sleeping cameras).
     * - Only pre-connects GATT + discovers services + pre-reads SoftAP credentials when state == NORMAL
     *   (never wakes a sleeping camera).
     * - Immediately torn down in MainActivity.onStop() so 0% Bluetooth runs in the background.
     */
    @SuppressLint("MissingPermission")
    fun startForegroundPrewarm(camera: SavedCameraProfile) {
        if (!MainActivity.isInForeground) return
        if (!hasBlePermissions()) return
        if (boundNetwork != null || handoverLock.isLocked) return
        val existing = activeBleSession
        if (existing != null && canReuseSession(existing, camera)) return
        val key = cameraSessionKey(camera)
        if (key.isBlank()) return
        if (prewarmJob?.isActive == true) return
        _isBlePrewarming.value = true
        prewarmJob = prewarmScope.launch {
            try {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return@launch
                val scanner = adapter.bluetoothLeScanner ?: return@launch
                val knownAddresses = linkedSetOf<String>()
                camera.bleMac.uppercase().takeIf { it.isNotBlank() }?.let { knownAddresses.add(it) }
                val match = scanForCamera(scanner, camera, scanTimeoutMs = 5_000L, knownAddresses = knownAddresses, logTag = "prewarm")
                    ?: return@launch
                if (!MainActivity.isInForeground) return@launch
                cachedBleMatch = CachedBleMatch(key, match, SystemClock.elapsedRealtime())
                if (match.normalizedCameraId.isNotBlank()) {
                    persistLearnedCameraMetadata(camera, normalizedCameraId = match.normalizedCameraId)
                }
                // Never connect GATT to a sleeping camera during pre-warm; only pre-connect when awake (NORMAL).
                if (match.state != Ble.CameraBleState.NORMAL) {
                    Log.d("PanaFixedBLE", "Pre-warm cached ${match.state} camera at ${match.device.address} (not waking)")
                    return@launch
                }
                if (!handoverLock.tryLock()) return@launch
                try {
                    if (!MainActivity.isInForeground || boundNetwork != null) return@launch
                    val live = activeBleSession
                    if (live != null && canReuseSession(live, camera)) return@launch
                    clearBleSession(expectedGatt = null, closeGatt = true)
                    val addr = match.device.address?.uppercase().orEmpty()
                    val queue = GattQueue()
                    val gatt = match.device.connectGatt(context, false, queue, BluetoothDevice.TRANSPORT_LE)
                        ?: return@launch
                    val t0 = SystemClock.elapsedRealtime()
                    try {
                        withTimeout(8_000L) { queue.connected.await() }
                        val session = BleSession(
                            gatt = gatt,
                            queue = queue,
                            cameraKey = key,
                            deviceAddress = addr,
                            normalizedCameraId = match.normalizedCameraId.ifBlank { expectedNormalizedCameraId(camera) },
                            isPrewarmed = true
                        )
                        synchronized(bleSessionLock) {
                            if (!queue.isConnected) throw GattFailure(queue.disconnectStatus ?: 133)
                            activeBleSession = session
                            _isBleConnected.value = true
                        }
                        runCatching { queue.mtu(gatt) }.onFailure { if (it is CancellationException) throw it }
                        queue.discover(gatt)
                        runCatching { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
                        if (!MainActivity.isInForeground) {
                            clearBleSession(expectedGatt = gatt, closeGatt = true)
                            return@launch
                        }
                        val control = gatt.getService(UUID.fromString(Ble.SERVICE_CONTROL))
                        if (control != null) {
                            control.getCharacteristic(UUID.fromString(Ble.CHAR_CLIENT_UUID))?.let {
                                queue.write(gatt, it, io.ktor.util.hex(installationUuid.replace("-", "")))
                            }
                            control.getCharacteristic(UUID.fromString(Ble.CHAR_DEVICE_NAME))?.let {
                                queue.write(gatt, it, "PanaFixed".toByteArray())
                            }
                            val seed = control.getCharacteristic(UUID.fromString(Ble.CHAR_SOFTAP_PASS_SEED))
                                ?.let { queue.read(gatt, it) } ?: byteArrayOf()
                            val ssidChar = control.getCharacteristic(UUID.fromString(Ble.CHAR_SOFTAP_SSID))
                            if (ssidChar != null) {
                                val ssid = queue.read(gatt, ssidChar).decodeToString().substringBefore('\u0000')
                                if (ssid.isNotBlank() && (camera.ssid.isBlank() || camera.ssid == ssid)) {
                                    val encChar = control.getCharacteristic(UUID.fromString(Ble.CHAR_SOFTAP_PASS_ENC))
                                    val password = if (encChar != null) {
                                        Ble.decodeSoftApPassword(seed, queue.read(gatt, encChar))
                                    } else {
                                        control.getCharacteristic(UUID.fromString(Ble.CHAR_SOFTAP_PASS_LEGACY))
                                            ?.let { Ble.decodeLegacyPassword(queue.read(gatt, it)) }
                                            .orEmpty()
                                    }
                                    session.cachedCredentials = Credentials(ssid, password.ifBlank { camera.password })
                                    persistLearnedCameraMetadata(
                                        camera = camera,
                                        ssid = ssid,
                                        normalizedCameraId = session.normalizedCameraId,
                                        softApOpen = session.cachedCredentials?.password.isNullOrEmpty()
                                    )
                                }
                            }
                        }
                        Log.d(
                            "PanaFixedBLE",
                            "Foreground BLE pre-warm ready for ${camera.ssid.ifBlank { addr }} in ${SystemClock.elapsedRealtime() - t0}ms"
                        )
                    } catch (e: Exception) {
                        clearBleSession(expectedGatt = gatt, closeGatt = true)
                        if (e is CancellationException) throw e
                        Log.d("PanaFixedBLE", "Foreground BLE pre-warm ended: ${e.message}")
                    }
                } finally {
                    handoverLock.unlock()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("PanaFixedBLE", "Foreground BLE pre-warm skipped: ${e.message}")
            } finally {
                _isBlePrewarming.value = false
            }
        }
    }

    fun stopForegroundPrewarm(closePrewarmedGatt: Boolean = true) {
        val job = prewarmJob
        prewarmJob = null
        job?.cancel()
        _isBlePrewarming.value = false
        if (closePrewarmedGatt && boundNetwork == null) {
            val current = activeBleSession
            if (current != null && current.isPrewarmed) {
                Log.d("PanaFixedBLE", "Closing foreground pre-warmed BLE session on app background")
                clearBleSession(expectedGatt = current.gatt, closeGatt = true)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun wakeCamera(
        camera: SavedCameraProfile,
        preferScan: Boolean = false,
        onPhase: (ConnectionPhase) -> Unit = {}
    ): WakeOutcome? {
        // If pre-warm is only scanning (hasn't acquired handoverLock), cancel it so connect starts immediately.
        // If pre-warm is already inside handoverLock discovering services, let handoverLock.withLock wait and reuse it!
        if (prewarmJob?.isActive == true && !handoverLock.isLocked) {
            prewarmJob?.cancel()
            prewarmJob = null
        } else if (prewarmJob?.isActive == true && handoverLock.isLocked) {
            // Pre-warm is already mid-GATT discovery; report BLE_DISCOVERING so the progress bar
            // doesn't stay stuck in BLE_SCANNING while waiting for handoverLock.
            onPhase(ConnectionPhase.BLE_DISCOVERING)
        }
        return handoverLock.withLock {
        val existing = activeBleSession
        if (existing != null && canReuseSession(existing, camera)) {
            existing.isPrewarmed = false
            val bleHandoverStart = SystemClock.elapsedRealtime()
            try {
                Log.d("PanaFixedBLE", "Reusing live GATT session for ${existing.cameraKey} (${existing.deviceAddress})")
                onPhase(ConnectionPhase.BLE_HANDOVER)
                runCatching { existing.gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
                val outcome = performGattHandover(
                    session = existing,
                    camera = camera,
                    fast = false,
                    isReusedGatt = true
                )
                val bleHandoverMs = SystemClock.elapsedRealtime() - bleHandoverStart
                Log.d("PanaFixedBLE", "BLE wake timings (reuse): bleScanMs=0 bleConnectMs=0 bleDiscoverMs=0 bleHandoverMs=$bleHandoverMs")
                return@withLock outcome
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.w("PanaFixedBLE", "Live GATT reuse failed (${e.message}), falling back to cold scan+connect")
                clearBleSession(expectedGatt = existing.gatt, closeGatt = true)
            }
        }

        clearBleSession(expectedGatt = null, closeGatt = true)

        val connectResult = establishBleSessionLocked(
            camera = camera,
            preferScan = preferScan,
            forWifiHandover = true,
            onPhase = onPhase
        ) ?: return@withLock null

        val session = connectResult.session
        val activeConnectedGatt = session.gatt
        val queue = session.queue
        val fast = connectResult.everSawFastStandby
        var credentials = camera.ssid.takeIf { it.isNotBlank() }?.let { Credentials(it, camera.password) }
        var keepGattOpen = false
        try {
            onPhase(ConnectionPhase.BLE_DISCOVERING)
            Log.d("PanaFixedBLE", "GATT connected, discovering services...")
            val bleDiscoverStart = SystemClock.elapsedRealtime()
            runCatching { queue.mtu(activeConnectedGatt) }.onFailure { if (it is CancellationException) throw it }
            queue.discover(activeConnectedGatt)
            val bleDiscoverMs = SystemClock.elapsedRealtime() - bleDiscoverStart
            Log.d("PanaFixedBLE", "Services discovered (${activeConnectedGatt.services.size}, bleDiscoverMs=$bleDiscoverMs)")
            // Request high connection priority ONLY after discoverServices() completes to avoid Pixel 6 + GH5 stalls.
            runCatching { activeConnectedGatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
            onPhase(ConnectionPhase.BLE_AUTHENTICATING)
            val bleHandoverStart = SystemClock.elapsedRealtime()
            val outcome = performGattHandover(
                session = session,
                camera = camera,
                fast = fast,
                isReusedGatt = false,
                onCredentials = { credentials = it },
                onTriggerWifi = { onPhase(ConnectionPhase.BLE_HANDOVER) }
            )
            val bleHandoverMs = SystemClock.elapsedRealtime() - bleHandoverStart
            Log.d(
                "PanaFixedBLE",
                "BLE wake timings (cold): bleScanMs=${connectResult.bleScanMs} bleConnectMs=${connectResult.bleConnectMs} bleDiscoverMs=$bleDiscoverMs bleHandoverMs=$bleHandoverMs"
            )
            keepGattOpen = true
            return@withLock outcome
        } catch (e: TimeoutCancellationException) {
            if (credentials != null) {
                onPhase(ConnectionPhase.WIFI_FALLBACK)
                Log.w(
                    "PanaFixedBLE",
                    "GATT handover timed out after service discovery — camera SoftAP '${credentials!!.ssid}' is likely already active; falling back to SoftAP"
                )
                return@withLock WakeOutcome.SoftAp(credentials!!)
            }
            throw e
        } catch (e: GattFailure) {
            Log.e("PanaFixedBLE", "GattFailure status=${e.status} (fast=$fast)")
            if (!fast || (e.status != 133 && e.status != 62 && e.status != 147) || credentials == null) {
                throw IllegalStateException(friendlyGattError(e.status), e)
            }
            return@withLock WakeOutcome.SoftAp(credentials!!)
        } finally {
            if (!keepGattOpen) {
                clearBleSession(expectedGatt = activeConnectedGatt, closeGatt = true)
            }
        }
        }
    }

    private fun friendlyGattError(status: Int): String = when (status) {
        147 -> "Bluetooth connection timed out. Make sure the camera is awake and nearby, then try again."
        133 -> "Bluetooth connection failed (GATT 133). Try re-entering Pairing on the camera or toggling Bluetooth."
        8, 19, 22 -> "Camera closed the Bluetooth connection. Re-enter Pairing mode on the camera and try again."
        else -> "Bluetooth error (code $status). Please try again."
    }

    private class GattFailure(val status: Int) : Exception("GATT status $status")

    private class GattPending(val key: String, val result: CompletableDeferred<ByteArray> = CompletableDeferred())

    /** A single in-flight operation, matched by callback type and characteristic UUID. */
    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    private inner class GattQueue : BluetoothGattCallback() {
        val connected = CompletableDeferred<Unit>()
        private val serial = Mutex()
        private val terminated = java.util.concurrent.atomic.AtomicBoolean(false)
        @Volatile private var pending: GattPending? = null
        @Volatile private var disconnected: GattFailure? = null
        private val notifyWaiters = java.util.concurrent.ConcurrentHashMap<UUID, CompletableDeferred<ByteArray>>()

        val isConnected: Boolean
            get() = connected.isCompleted && !connected.isCancelled && disconnected == null

        val disconnectStatus: Int?
            get() = disconnected?.status

        fun prepareNotification(uuid: UUID): CompletableDeferred<ByteArray> {
            val deferred = CompletableDeferred<ByteArray>()
            notifyWaiters[uuid] = deferred
            return deferred
        }

        fun clearNotification(uuid: UUID) {
            notifyWaiters.remove(uuid)
        }

        private suspend fun operation(key: String, timeoutMs: Long = 6_000L, start: () -> Boolean): ByteArray = serial.withLock {
            val op = GattPending(key)
            pending = op
            try {
                disconnected?.let { throw it }
                check(start()) { "GATT operation refused ($key)" }
                withTimeout(timeoutMs) { op.result.await() }
            } finally {
                pending = null
            }
        }

        private fun finish(key: String, status: Int, value: ByteArray = byteArrayOf()) {
            val op = pending?.takeIf { it.key == key } ?: return
            if (status == BluetoothGatt.GATT_SUCCESS) op.result.complete(value)
            else op.result.completeExceptionally(GattFailure(status))
        }

        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.d("PanaFixedBLE", "onConnectionStateChange status=$status newState=$newState")
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                connected.complete(Unit)
            } else if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
                // Android 16 emits both GATT_CONN_TIMEOUT (147) and GATT_ERROR (133) for a single HCI 0x3E drop.
                // Make terminal disconnect handling strictly idempotent so the first real status is preserved.
                if (!terminated.compareAndSet(false, true)) return
                clearBleSession(expectedGatt = gatt, closeGatt = false)
                val error = GattFailure(status)
                disconnected = error
                connected.completeExceptionally(error)
                pending?.result?.completeExceptionally(error)
                notifyWaiters.values.forEach { it.completeExceptionally(error) }
                notifyWaiters.clear()
            }
        }

        suspend fun mtu(gatt: BluetoothGatt) {
            try {
                withTimeoutOrNull(1_200L) { operation("mtu", timeoutMs = 1_200L) { gatt.requestMtu(247) } }
            } catch (_: GattFailure) {
                disconnected?.let { throw it }
            } catch (_: IllegalStateException) {
                currentCoroutineContext().ensureActive() // Use default MTU on refusal.
            }
        }

        // GH5 is Bluetooth 4.2 (LMP 0x07 < 5.1) so Android skips GATT DB caching and enumerates all 11 services (~14.6s).
        suspend fun discover(gatt: BluetoothGatt) = operation("services", timeoutMs = 28_000L) { gatt.discoverServices() }
        suspend fun read(gatt: BluetoothGatt, c: BluetoothGattCharacteristic) =
            operation("read:" + c.uuid) { gatt.readCharacteristic(c) }

        suspend fun write(gatt: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) =
            operation("write:" + c.uuid) {
                val type = if (c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                }
                if (Build.VERSION.SDK_INT >= 33) {
                    gatt.writeCharacteristic(c, value, type) == BluetoothStatusCodes.SUCCESS
                } else {
                    c.writeType = type
                    c.value = value
                    gatt.writeCharacteristic(c)
                }
            }

        suspend fun enableNotifications(gatt: BluetoothGatt, c: BluetoothGattCharacteristic) {
            check(gatt.setCharacteristicNotification(c, true)) { "Failed to enable notifications for ${c.uuid}" }
            val cccd = c.getDescriptor(UUID.fromString(Ble.CCCD_UUID))
                ?: error("Missing CCCD descriptor for ${c.uuid}")
            operation("desc:" + c.uuid + ":" + cccd.uuid) {
                if (Build.VERSION.SDK_INT >= 33) {
                    gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
                } else {
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    gatt.writeDescriptor(cccd)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            Log.d("PanaFixedBLE", "onServicesDiscovered status=$status count=${gatt.services.size}")
            finish("services", status)
        }
        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            Log.d("PanaFixedBLE", "onMtuChanged mtu=$mtu status=$status")
            finish("mtu", status)
        }
        override fun onCharacteristicRead(gatt: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) =
            finish("read:" + c.uuid, status, c.value ?: byteArrayOf())
        override fun onCharacteristicRead(gatt: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) =
            finish("read:" + c.uuid, status, value)
        override fun onCharacteristicWrite(gatt: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) =
            finish("write:" + c.uuid, status)
        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) =
            finish("desc:" + descriptor.characteristic.uuid + ":" + descriptor.uuid, status)
        override fun onCharacteristicChanged(gatt: BluetoothGatt, c: BluetoothGattCharacteristic) {
            notifyWaiters.remove(c.uuid)?.complete(c.value?.copyOf() ?: byteArrayOf())
        }
        override fun onCharacteristicChanged(gatt: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            notifyWaiters.remove(c.uuid)?.complete(value.copyOf())
        }
    }
}
