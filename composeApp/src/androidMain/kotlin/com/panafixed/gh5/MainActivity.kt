package com.panafixed.gh5

import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import com.panafixed.gh5.platform.AndroidCameraNetworkManager
import com.panafixed.gh5.protocol.RealLumixCameraClient
import com.panafixed.gh5.protocol.SavedCameraProfile
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private lateinit var realClient: RealLumixCameraClient
    private lateinit var networkManager: AndroidCameraNetworkManager
    private var pendingPermissionCallback: ((Boolean) -> Unit)? = null
    private val blePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        pendingPermissionCallback?.invoke(granted)
        pendingPermissionCallback = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.panafixed.gh5.protocol.androidFilesDir = filesDir
        enableEdgeToEdge()
        window.decorView.post { requestHighRefreshRate() }
        networkManager = AndroidCameraNetworkManager(applicationContext)
        val missingPerms = networkManager.missingStartupPermissions()
        if (missingPerms.isNotEmpty()) {
            blePermissionLauncher.launch(missingPerms)
        }

        realClient = RealLumixCameraClient()
        setContent {
            val isBleConnected by networkManager.isBleConnected.collectAsState()
            val isBlePrewarming by networkManager.isBlePrewarming.collectAsState()
            PanaFixedApp(
                realClient = realClient,
                isBleConnected = isBleConnected,
                isBlePrewarming = isBlePrewarming,
                onConnectSoftApPlatform = { ssid, password ->
                    val label = "LUMIX ($ssid)"
                    networkManager.connectSmartToCamera(ssid, password) { phase ->
                        realClient.reportConnectionPhase(phase = phase, cameraLabel = label)
                    }
                },
                hasBlePermissions = { networkManager.hasBlePermissions() },
                onRequestBlePermissions = { onResult ->
                    if (networkManager.hasBlePermissions()) {
                        onResult(true)
                    } else {
                        pendingPermissionCallback = onResult
                        blePermissionLauncher.launch(networkManager.requiredBlePermissions())
                    }
                },
                onScanBleCameras = { onUpdate ->
                    networkManager.scanLumixBleCameras(onUpdate)
                },
                onConnectBlePlatform = { bleCam ->
                    networkManager.connectViaBleOutcome(
                        SavedCameraProfile(
                            id = bleCam.bleMac,
                            nickname = bleCam.name,
                            modelName = bleCam.name,
                            bleMac = bleCam.bleMac
                        )
                    ) { phase ->
                        realClient.reportConnectionPhase(phase = phase, cameraLabel = bleCam.name)
                    }
                },
                onBleRemoteShutterPlatform = { cam ->
                    networkManager.triggerBleRemoteShutter(cam)
                },
                onEnsureBleConnectedPlatform = { cam ->
                    networkManager.ensureBleConnected(cam)
                },
                onSyncBleTimeGpsPlatform = { cam ->
                    networkManager.syncTimeAndGpsBle(cam)
                },
                onDisconnectPlatform = {
                    networkManager.stopForegroundPrewarm(closePrewarmedGatt = true)
                    networkManager.disconnectSoftAp(closeBle = true)
                },
                onForegroundPrewarmPlatform = { cam ->
                    networkManager.startForegroundPrewarm(cam)
                },
                onStopForegroundPrewarmPlatform = { closeGatt ->
                    networkManager.stopForegroundPrewarm(closePrewarmedGatt = closeGatt)
                },
                onSystemBarAppearance = { lightBackground ->
                    val bars = WindowCompat.getInsetsController(window, window.decorView)
                    bars.isAppearanceLightStatusBars = lightBackground
                    bars.isAppearanceLightNavigationBars = lightBackground
                }
            )
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestHighRefreshRate()
    }

    override fun onResume() {
        super.onResume()
        isInForeground = true
        isInForegroundFlow.value = true
        requestHighRefreshRate()
    }

    override fun onPause() {
        isInForeground = false
        isInForegroundFlow.value = false
        super.onPause()
    }

    override fun onStop() {
        isInForeground = false
        isInForegroundFlow.value = false
        networkManager.stopForegroundPrewarm(closePrewarmedGatt = true)
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            requestHighRefreshRate()
        }
    }

    private fun requestHighRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else null
        val activeMode = currentDisplay?.mode
        val bestMode = currentDisplay?.supportedModes
            ?.filter {
                activeMode == null ||
                    (it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight)
            }
            ?.maxByOrNull { it.refreshRate }

        if (bestMode != null && bestMode.refreshRate > 60f) {
            val params = window.attributes
            if (params.preferredDisplayModeId != bestMode.modeId || params.preferredRefreshRate != bestMode.refreshRate) {
                params.preferredDisplayModeId = bestMode.modeId
                params.preferredRefreshRate = bestMode.refreshRate
                window.attributes = params
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.decorView.requestedFrameRate = View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        networkManager.stopForegroundPrewarm(closePrewarmedGatt = true)
        realClient.close()
        networkManager.disconnectSoftAp(closeBle = true)
    }

    companion object {
        @Volatile
        var isInForeground: Boolean = false
        val isInForegroundFlow = MutableStateFlow(false)
    }
}
