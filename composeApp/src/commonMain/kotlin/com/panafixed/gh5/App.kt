package com.panafixed.gh5

import com.panafixed.gh5.protocol.currentEpochMillis
import kotlinx.coroutines.IO

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.CameraClient
import com.panafixed.gh5.protocol.CameraStatus
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.protocol.MediaItem
import com.panafixed.gh5.protocol.RealLumixCameraClient
import com.panafixed.gh5.protocol.BleConnectOutcome
import com.panafixed.gh5.protocol.BleDiscoveredCamera
import com.panafixed.gh5.protocol.ConnectionPhase
import com.panafixed.gh5.protocol.SavedCameraProfile
import com.panafixed.gh5.protocol.SavedCamerasState
import com.panafixed.gh5.protocol.SimulatedGh5CameraClient
import com.panafixed.gh5.protocol.TransferStatus
import com.panafixed.gh5.protocol.TransferTask
import androidx.compose.runtime.snapshotFlow
import com.panafixed.gh5.protocol.DownloadHistoryEntry
import com.panafixed.gh5.protocol.DownloadVariant
import com.panafixed.gh5.protocol.ExportCopy
import com.panafixed.gh5.protocol.MediaKind
import com.panafixed.gh5.protocol.copies
import com.panafixed.gh5.protocol.exportKey
import com.panafixed.gh5.protocol.fileExistsOnDevice
import com.panafixed.gh5.protocol.buildDiagnosticReport
import com.panafixed.gh5.protocol.deleteAllExportedFiles
import com.panafixed.gh5.protocol.exportDiagnosticReport
import com.panafixed.gh5.protocol.readConfigText
import com.panafixed.gh5.protocol.storageKey
import com.panafixed.gh5.protocol.writeConfigText
import com.panafixed.gh5.ui.components.BackSwipeEdge
import com.panafixed.gh5.ui.components.CameraInfoDialog
import com.panafixed.gh5.ui.components.CrispIconButton
import com.panafixed.gh5.ui.components.PlatformBackHandler
import com.panafixed.gh5.ui.components.PlatformSessionKeepAliveEffect
import com.panafixed.gh5.ui.components.cancelConnectionResultNotification
import com.panafixed.gh5.ui.components.cancelStillConnectedReminder
import com.panafixed.gh5.ui.components.notifyBackgroundTransferComplete
import com.panafixed.gh5.ui.components.notifyConnectionResultIfBackground
import com.panafixed.gh5.ui.components.notifyStillConnectedIfBackground
import com.panafixed.gh5.ui.components.platformIsInForegroundFlow
import com.panafixed.gh5.ui.components.transferKey
import com.panafixed.gh5.ui.screens.DiagnosticsDialog
import com.panafixed.gh5.ui.screens.GalleryScreen
import com.panafixed.gh5.ui.screens.LiveViewScreen
import com.panafixed.gh5.ui.screens.TeslaHomeScreen
import com.panafixed.gh5.ui.screens.ToolsScreen
import com.panafixed.gh5.ui.theme.AppLanguage
import com.panafixed.gh5.ui.theme.LocalStrings
import com.panafixed.gh5.ui.components.LocalConnectionProgress
import com.panafixed.gh5.ui.components.rememberConnectionProgress
import com.panafixed.gh5.ui.theme.OverlayEnterDurationMs
import com.panafixed.gh5.ui.theme.OverlayExitDurationMs
import com.panafixed.gh5.ui.theme.OverlayStandardEasing
import com.panafixed.gh5.ui.theme.PanaFixedTheme
import com.panafixed.gh5.ui.theme.PredictiveBackCancelDurationMs
import com.panafixed.gh5.ui.theme.PredictiveBackCardCornerRadius
import com.panafixed.gh5.ui.theme.PredictiveBackCardShape
import com.panafixed.gh5.ui.theme.PredictiveBackCommitDurationMs
import com.panafixed.gh5.ui.theme.ProvideAppStrings
import com.panafixed.gh5.ui.theme.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@kotlinx.serialization.Serializable
private data class SavedVideoTrimDraft(
    val startMs: Long,
    val endMs: Long,
    val totalDurationMs: Long
)

private class ConnectionSessionRef {
    var connectJob: Job? = null
    var disconnectJob: Job? = null
    var isDisconnecting: Boolean = false
    var pendingSsid: String = ""
    var pendingPassword: String = ""
    var pendingBleMac: String = ""
    var pendingNormalizedCameraId: String = ""
    var pendingSoftApOpen: Boolean? = null
}

enum class AppRoute(val title: String) {
    HOME("LUMIX"),
    GALLERY("Media"),
    LIVE_VIEW("Live View"),
    TOOLS("Settings")
}

private enum class OverlayTransitionMode {
    SLIDE,
    PREDICTIVE_PEEK,
    PREDICTIVE_COMMIT
}

/**
 * Single-driver overlay transition controller.
 *
 * All animation & predictive-back gesture values are read strictly in Draw / GraphicsLayer
 * scopes so neither Home nor the active sub-screen recomposes during gestures or transitions.
 */
@Stable
private class OverlayNavigationState(
    private val scope: CoroutineScope
) {
    var displayedRoute by mutableStateOf<AppRoute?>(null)
        private set

    var isDismissing by mutableStateOf(false)
        private set

    val canHandleBack: Boolean
        get() = displayedRoute != null && !isDismissing

    // 0f = fully visible/settled, 1f = fully dismissed/off-screen.
    // Rests at 1f while hidden so opening a route starts off-screen with zero 1-frame flash.
    private val enterExitAnim = Animatable(1f)
    private var gestureProgress by mutableFloatStateOf(0f)
    private var isGesturing by mutableStateOf(false)
    private var isAnimating by mutableStateOf(false)
    private var swipeEdge by mutableStateOf(BackSwipeEdge.LEFT)
    private var transitionMode by mutableStateOf(OverlayTransitionMode.SLIDE)
    private var commitStartProgress by mutableFloatStateOf(0f)
    private var animationJob: Job? = null

    private val effectiveProgress: Float
        get() = if (isGesturing) gestureProgress else enterExitAnim.value

    val isTransitioning: Boolean
        get() = isGesturing || isAnimating || (displayedRoute != null && effectiveProgress > 0.001f)

    var isToolsPrewarmed: Boolean = false

    fun openRoute(target: AppRoute) {
        if (target == AppRoute.HOME) {
            dismissToHome()
            return
        }
        val alreadyReady = displayedRoute == target || (target == AppRoute.TOOLS && isToolsPrewarmed)
        val wasAlreadyShowingTarget = displayedRoute == target
        animationJob?.cancel()
        isDismissing = false
        isGesturing = false
        gestureProgress = 0f
        commitStartProgress = 0f
        transitionMode = OverlayTransitionMode.SLIDE
        displayedRoute = target
        isAnimating = true
        val startMode = if (alreadyReady) CoroutineStart.UNDISPATCHED else CoroutineStart.DEFAULT
        animationJob = scope.launch(start = startMode) {
            val myJob = coroutineContext[Job]
            try {
                if (!wasAlreadyShowingTarget) {
                    enterExitAnim.snapTo(1f)
                }
                if (!alreadyReady) {
                    // Allow Frame 0 to finish fresh composition/layout off-screen at p=1f
                    // before starting the enter clock so there is zero initial jump.
                    withFrameNanos {}
                }
                enterExitAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(OverlayEnterDurationMs, easing = OverlayStandardEasing)
                )
            } finally {
                if (animationJob == myJob) {
                    isAnimating = false
                }
            }
        }
    }

    fun onPredictiveProgress(progress: Float, edge: BackSwipeEdge) {
        if (displayedRoute == null || isDismissing) return
        if (!isGesturing) {
            animationJob?.cancel()
            isAnimating = false
            isGesturing = true
            transitionMode = OverlayTransitionMode.PREDICTIVE_PEEK
        }
        swipeEdge = edge
        gestureProgress = progress.coerceIn(0f, 1f)
    }

    fun onPredictiveCancel() {
        if (!isGesturing) return
        val start = gestureProgress
        animationJob?.cancel()
        transitionMode = OverlayTransitionMode.PREDICTIVE_PEEK
        isAnimating = true
        animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val myJob = coroutineContext[Job]
            try {
                enterExitAnim.snapTo(start)
                isGesturing = false
                gestureProgress = 0f
                enterExitAnim.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(PredictiveBackCancelDurationMs, easing = OverlayStandardEasing)
                )
                transitionMode = OverlayTransitionMode.SLIDE
            } finally {
                if (animationJob == myJob) {
                    isAnimating = false
                }
            }
        }
    }

    fun dismissToHome() {
        if (displayedRoute == null || isDismissing) return
        val wasPredictive = isGesturing || gestureProgress > 0.005f
        val start = if (wasPredictive) gestureProgress.coerceIn(0f, 1f) else enterExitAnim.value.coerceIn(0f, 1f)

        animationJob?.cancel()
        isDismissing = true
        isAnimating = true
        if (wasPredictive) {
            commitStartProgress = start
            transitionMode = OverlayTransitionMode.PREDICTIVE_COMMIT
            animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                val myJob = coroutineContext[Job]
                try {
                    enterExitAnim.snapTo(start)
                    isGesturing = false
                    enterExitAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(PredictiveBackCommitDurationMs, easing = OverlayStandardEasing)
                    )
                    withFrameNanos {}
                    displayedRoute = null
                    gestureProgress = 0f
                    commitStartProgress = 0f
                    transitionMode = OverlayTransitionMode.SLIDE
                } finally {
                    if (animationJob == myJob) {
                        isDismissing = false
                        isAnimating = false
                    }
                }
            }
        } else {
            commitStartProgress = 0f
            transitionMode = OverlayTransitionMode.SLIDE
            animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                val myJob = coroutineContext[Job]
                try {
                    enterExitAnim.snapTo(start)
                    isGesturing = false
                    gestureProgress = 0f
                    enterExitAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(OverlayExitDurationMs, easing = OverlayStandardEasing)
                    )
                    withFrameNanos {}
                    displayedRoute = null
                } finally {
                    if (animationJob == myJob) {
                        isDismissing = false
                        isAnimating = false
                    }
                }
            }
        }
    }

    fun applyToGraphicsLayer(layer: GraphicsLayerScope) {
        if (displayedRoute == null) {
            // Parked off-screen with alpha=0 so Skia skips drawing and releases any offscreen
            // GPU texture while keeping the warmed Settings layout tree intact.
            layer.compositingStrategy = CompositingStrategy.Auto
            layer.alpha = 0f
            layer.translationX = layer.size.width
            layer.scaleX = 1f
            layer.scaleY = 1f
            layer.transformOrigin = TransformOrigin.Center
            layer.clip = false
            return
        }
        val p = effectiveProgress.coerceIn(0f, 1f)
        // Rasterize the overlay once into an offscreen GPU texture during active motion so
        // 90Hz/120Hz translation, scaling, and alpha fades blit a single quad per frame.
        layer.compositingStrategy = if (isTransitioning) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
        when (transitionMode) {
            OverlayTransitionMode.SLIDE -> {
                layer.scaleX = 1f
                layer.scaleY = 1f
                layer.transformOrigin = TransformOrigin.Center
                layer.translationX = p * layer.size.width
                layer.alpha = 1f
                layer.clip = false
            }

            OverlayTransitionMode.PREDICTIVE_PEEK -> {
                val isRightEdge = swipeEdge == BackSwipeEdge.RIGHT
                val direction = if (isRightEdge) -1f else 1f
                val scale = 1f - (p * 0.16f)
                layer.scaleX = scale
                layer.scaleY = scale
                layer.transformOrigin = if (isRightEdge) {
                    TransformOrigin(0.15f, 0.5f)
                } else {
                    TransformOrigin(0.85f, 0.5f)
                }
                layer.translationX = direction * p * with(layer) { 24.dp.toPx() }
                layer.alpha = 1f
                layer.shape = PredictiveBackCardShape
                layer.clip = p > 0.001f
            }

            OverlayTransitionMode.PREDICTIVE_COMMIT -> {
                val isRightEdge = swipeEdge == BackSwipeEdge.RIGHT
                val direction = if (isRightEdge) -1f else 1f
                val t = p.coerceIn(commitStartProgress, 1f)
                val releaseFraction = if (commitStartProgress < 0.999f) {
                    ((t - commitStartProgress) / (1f - commitStartProgress)).coerceIn(0f, 1f)
                } else {
                    1f
                }
                val scale = (1f - t * 0.16f) - (releaseFraction * 0.06f)
                layer.scaleX = scale
                layer.scaleY = scale
                layer.transformOrigin = if (isRightEdge) {
                    TransformOrigin(0.15f, 0.5f)
                } else {
                    TransformOrigin(0.85f, 0.5f)
                }
                val peekShiftPx = t * with(layer) { 24.dp.toPx() }
                val commitShiftPx = releaseFraction * with(layer) { 56.dp.toPx() }
                layer.translationX = direction * (peekShiftPx + commitShiftPx)
                layer.alpha = (1f - releaseFraction * 1.15f).coerceIn(0f, 1f)
                layer.shape = PredictiveBackCardShape
                layer.clip = true
            }
        }
    }

    fun scrimAlpha(maxAlpha: Float): Float {
        val p = effectiveProgress.coerceIn(0f, 1f)
        if (p <= 0.001f) return 0f
        return when (transitionMode) {
            OverlayTransitionMode.SLIDE -> (1f - p) * maxAlpha
            OverlayTransitionMode.PREDICTIVE_PEEK -> (1f - p) * maxAlpha
            OverlayTransitionMode.PREDICTIVE_COMMIT -> {
                val t = p.coerceIn(commitStartProgress, 1f)
                val releaseFraction = if (commitStartProgress < 0.999f) {
                    ((t - commitStartProgress) / (1f - commitStartProgress)).coerceIn(0f, 1f)
                } else {
                    1f
                }
                (1f - t) * maxAlpha * (1f - releaseFraction)
            }
        }
    }

    fun cardRimAlpha(): Float {
        val mode = transitionMode
        // Check mode before reading effectiveProgress so slide transitions never subscribe
        // the predictive-back rim layer to per-frame progress updates.
        if (mode == OverlayTransitionMode.SLIDE) return 0f
        val p = effectiveProgress.coerceIn(0f, 1f)
        return when (mode) {
            OverlayTransitionMode.SLIDE -> 0f
            OverlayTransitionMode.PREDICTIVE_PEEK -> (p * 5f).coerceIn(0f, 1f)
            OverlayTransitionMode.PREDICTIVE_COMMIT -> {
                val t = p.coerceIn(commitStartProgress, 1f)
                val releaseFraction = if (commitStartProgress < 0.999f) {
                    ((t - commitStartProgress) / (1f - commitStartProgress)).coerceIn(0f, 1f)
                } else {
                    1f
                }
                (t * 5f).coerceIn(0f, 1f) * (1f - releaseFraction)
            }
        }
    }
}

@Composable
fun PanaFixedApp(
    realClient: CameraClient = remember { RealLumixCameraClient() },
    simulatorClient: CameraClient = remember { SimulatedGh5CameraClient() },
    isBleConnected: Boolean = false,
    isBlePrewarming: Boolean = false,
    onConnectSoftApPlatform: (suspend (ssid: String, password: String) -> Result<String>)? = null,
    hasBlePermissions: () -> Boolean = { false },
    onRequestBlePermissions: ((Boolean) -> Unit) -> Unit = { it(false) },
    onScanBleCameras: (suspend ((List<BleDiscoveredCamera>) -> Unit) -> Unit)? = null,
    onConnectBlePlatform: (suspend (BleDiscoveredCamera) -> Result<BleConnectOutcome>)? = null,
    onBleRemoteShutterPlatform: (suspend (SavedCameraProfile) -> Result<Unit>)? = null,
    onEnsureBleConnectedPlatform: (suspend (SavedCameraProfile) -> Result<Unit>)? = null,
    onSyncBleTimeGpsPlatform: (suspend (SavedCameraProfile) -> Result<Unit>)? = null,
    onDisconnectPlatform: (() -> Unit)? = null,
    onForegroundPrewarmPlatform: ((SavedCameraProfile) -> Unit)? = null,
    onStopForegroundPrewarmPlatform: ((closeGatt: Boolean) -> Unit)? = null,
    onSystemBarAppearance: (lightBackground: Boolean) -> Unit = {}
) {
    var themeMode by remember { mutableStateOf(ThemeMode.DARK) }
    var appLanguage by remember { mutableStateOf(AppLanguage.SYSTEM) }
    var useSimulator by remember { mutableStateOf(false) }
    var queueFromHome by remember { mutableStateOf(false) }
    var showQueuePane by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showCameraInfo by remember { mutableStateOf(false) }
    var gpsClockSyncEnabled by remember { mutableStateOf(true) }
    var showRemoteShutter by remember { mutableStateOf(readConfigText("remote_shutter") == "true") }
    var autoSelectNewMedia by remember { mutableStateOf(false) }
    var disconnectAfterBgTransfer by remember { mutableStateOf(false) }
    var powerOffOnBgDisconnect by remember { mutableStateOf(readConfigText("power_off_bg_disconnect") == "true") }
    var autoDisconnectIdleBg by remember { mutableStateOf(false) }
    var lastSyncEpochMs by remember { mutableStateOf<Long?>(null) }
    var lastSyncAttemptEpochMs by remember { mutableStateOf<Long?>(null) }
    var uiError by remember { mutableStateOf<String?>(null) }
    var cameraActivityKey by remember { mutableStateOf<String?>(null) }
    val sessionRef = remember { ConnectionSessionRef() }
    var isConnectingBleOnly by remember { mutableStateOf(false) }
    var disconnectCooldownSec by remember { mutableIntStateOf(0) }
    var disconnectCooldownIsPowerOff by remember { mutableStateOf(false) }

    LaunchedEffect(disconnectCooldownSec) {
        if (disconnectCooldownSec > 0) {
            delay(1_000L)
            disconnectCooldownSec = (disconnectCooldownSec - 1).coerceAtLeast(0)
        }
    }

    val activeClient = if (useSimulator) simulatorClient else realClient
    val connectionState by activeClient.connectionState.collectAsState()
    val cameraStatus by activeClient.cameraStatus.collectAsState()
    val mediaItems by activeClient.mediaItems.collectAsState()
    val transferQueue by activeClient.transferQueue.collectAsState()
    val clientLastError by activeClient.lastError.collectAsState()

    var transferredKeys by remember { mutableStateOf(setOf<String>()) }
    var downloadedPaths by remember { mutableStateOf(mapOf<String, List<ExportCopy>>()) }
    var downloadHistory by remember { mutableStateOf(listOf<DownloadHistoryEntry>()) }

    val json = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    var savedCamerasState by remember {
        mutableStateOf(
            readConfigText("saved_cameras.json")
                ?.let { runCatching { json.decodeFromString<SavedCamerasState>(it) }.getOrNull() }
                ?: SavedCamerasState()
        )
    }

    fun persistCameras(next: SavedCamerasState) {
        val diskById = readConfigText("saved_cameras.json")
            ?.let { runCatching { json.decodeFromString<SavedCamerasState>(it) }.getOrNull() }
            ?.cameras
            ?.associateBy { it.id }
            .orEmpty()
        val merged = next.copy(
            cameras = next.cameras.map { cam ->
                val disk = diskById[cam.id]
                if (disk == null) cam
                else cam.copy(
                    normalizedCameraId = cam.normalizedCameraId.ifBlank { disk.normalizedCameraId },
                    softApOpen = if (cam.password.isNotBlank()) false else (cam.softApOpen || disk.softApOpen)
                )
            }
        )
        savedCamerasState = merged
        writeConfigText("saved_cameras.json", json.encodeToString(merged))
    }

    val activeCamera = remember(savedCamerasState) {
        savedCamerasState.cameras.firstOrNull { it.id == savedCamerasState.activeCameraId }
            ?: savedCamerasState.cameras.firstOrNull()
    }

    val seenMediaCacheKey = remember(activeCamera?.id, activeCamera?.ssid, useSimulator) {
        when {
            useSimulator -> "simulator"
            activeCamera != null -> activeCamera.ssid.ifBlank { activeCamera.id }
            else -> null
        }
    }
    var seenMediaKeys by remember { mutableStateOf(setOf<String>()) }
    var persistedSeenMediaKeys by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(activeCamera?.id, seenMediaCacheKey) {
        val cacheKey = seenMediaCacheKey
        val loaded = if (cacheKey == null) {
            emptySet()
        } else {
            withContext(Dispatchers.Default) {
                readConfigText("seen_media_" + storageKey(cacheKey) + ".json")
                    ?.let { runCatching { json.decodeFromString<Set<String>>(it) }.getOrNull() }
                    ?: emptySet()
            }
        }
        seenMediaKeys = loaded
        persistedSeenMediaKeys = loaded
    }

    LaunchedEffect(activeCamera?.id, useSimulator) {
        val cam = activeCamera
        if (!useSimulator && cam != null) {
            realClient.loadCachedMediaForCamera(cam.ssid.ifBlank { cam.id })
        }
    }

    suspend fun performTimeAndGpsSync(reportFailure: Boolean = true) {
        if (cameraActivityKey != null) return
        val cam = activeCamera
        lastSyncAttemptEpochMs = currentEpochMillis()
        cameraActivityKey = "sync"
        try {
            if (connectionState.isConnected) {
                activeClient.syncTimeAndGps()
                lastSyncEpochMs = currentEpochMillis()
            } else if (cam != null && cam.bleMac.isNotBlank() && onSyncBleTimeGpsPlatform != null && !useSimulator) {
                val res = try {
                    withTimeout(4_500L) { onSyncBleTimeGpsPlatform.invoke(cam) }
                } catch (e: TimeoutCancellationException) {
                    Result.failure(Exception("Time & GPS sync timed out", e))
                }
                res.onSuccess {
                    lastSyncEpochMs = currentEpochMillis()
                }.onFailure { err ->
                    if (reportFailure) uiError = err.message ?: "Time & GPS sync failed"
                }
            }
        } finally {
            if (cameraActivityKey == "sync") cameraActivityKey = null
        }
    }

    LaunchedEffect(isBleConnected, connectionState.isConnected, connectionState.isBusy, gpsClockSyncEnabled, activeCamera?.id) {
        val now = currentEpochMillis()
        val recentlySynced = lastSyncEpochMs?.let { now - it < 60_000L } == true
        val recentlyAttempted = lastSyncAttemptEpochMs?.let { now - it < 60_000L } == true
        if (gpsClockSyncEnabled && !connectionState.isBusy && cameraActivityKey == null && !recentlySynced && !recentlyAttempted && (isBleConnected || connectionState.isConnected)) {
            if (connectionState.isConnected) {
                // Defer auto clock sync slightly so initial hydration / media browse isn't contended.
                delay(1_500L)
            }
            if (cameraActivityKey == null) {
                performTimeAndGpsSync(reportFailure = false)
            }
        }
    }

    LaunchedEffect(connectionState.isConnected, connectionState.isSimulator, cameraStatus.modelName) {
        if (connectionState.isConnected && !connectionState.isSimulator) {
            val ip = connectionState.cameraIp ?: "192.168.54.1"
            val model = cameraStatus.modelName.ifBlank { connectionState.cameraName.ifBlank { "LUMIX Camera" } }
            val pendingSsid = sessionRef.pendingSsid
            val pendingPassword = sessionRef.pendingPassword
            val pendingBleMac = sessionRef.pendingBleMac
            val pendingNormalizedCameraId = sessionRef.pendingNormalizedCameraId
            val pendingSoftApOpen = sessionRef.pendingSoftApOpen
            val existing = savedCamerasState.cameras.firstOrNull {
                (pendingBleMac.isNotBlank() && it.bleMac.equals(pendingBleMac, ignoreCase = true)) ||
                    (pendingSsid.isNotBlank() && it.ssid.equals(pendingSsid, ignoreCase = true)) ||
                    (it.lastIp.equals(ip, ignoreCase = true) && it.modelName.equals(model, ignoreCase = true)) ||
                    (ip == "192.168.54.1" && it.lastIp == ip && (pendingSsid.isBlank() || it.ssid.isBlank() || it.ssid.equals(pendingSsid, ignoreCase = true)))
            }
            if (existing == null) {
                val newCam = SavedCameraProfile(
                    id = "$model-${currentEpochMillis()}",
                    nickname = model,
                    modelName = model,
                    ssid = pendingSsid,
                    password = pendingPassword,
                    bleMac = pendingBleMac,
                    normalizedCameraId = pendingNormalizedCameraId,
                    softApOpen = if (pendingPassword.isNotBlank()) false else (pendingSoftApOpen == true),
                    lastIp = ip,
                    hasDualSlots = cameraStatus.hasDualSlots,
                    lastConnectedEpochMs = currentEpochMillis()
                )
                persistCameras(
                    savedCamerasState.copy(
                        cameras = savedCamerasState.cameras + newCam,
                        activeCameraId = newCam.id
                    )
                )
            } else {
                val resolvedPassword = pendingPassword.ifBlank { existing.password }
                val updated = existing.copy(
                    modelName = model,
                    ssid = pendingSsid.ifBlank { existing.ssid },
                    password = resolvedPassword,
                    bleMac = pendingBleMac.ifBlank { existing.bleMac },
                    normalizedCameraId = pendingNormalizedCameraId.ifBlank { existing.normalizedCameraId },
                    softApOpen = if (resolvedPassword.isNotBlank()) false else (pendingSoftApOpen ?: existing.softApOpen),
                    lastIp = ip,
                    hasDualSlots = cameraStatus.hasDualSlots,
                    lastConnectedEpochMs = currentEpochMillis()
                )
                persistCameras(
                    savedCamerasState.copy(
                        cameras = savedCamerasState.cameras.map { if (it.id == existing.id) updated else it },
                        activeCameraId = existing.id
                    )
                )
            }
        }
    }

    val latestQueue by androidx.compose.runtime.rememberUpdatedState(transferQueue)
    LaunchedEffect(Unit) {
        val historyFile = "export_history.json"
        val downloadHistoryFile = "download_history.json"
        val (loadedPaths, loadedHistory) = withContext(Dispatchers.Default) {
            val paths = readConfigText(historyFile)?.let {
                runCatching { json.decodeFromString<Map<String, List<ExportCopy>>>(it) }.getOrNull()
            }.orEmpty()
            val storedHistory = readConfigText(downloadHistoryFile)?.let {
                runCatching { json.decodeFromString<List<DownloadHistoryEntry>>(it) }.getOrNull()
            }
            val seededHistory = if (storedHistory == null && paths.isNotEmpty()) {
                paths.entries.mapNotNull { (key, copies) ->
                    if (copies.isEmpty()) return@mapNotNull null
                    val first = copies.first()
                    val fileName = first.path.substringAfterLast('/').substringBeforeLast('.')
                    val datePart = key.split('\u0000').getOrNull(1).orEmpty()
                    DownloadHistoryEntry(
                        id = key,
                        key = key,
                        title = fileName,
                        dateTime = datePart,
                        kindName = when (first.variant) {
                            DownloadVariant.VIDEO -> MediaKind.MP4.name
                            DownloadVariant.RAW -> MediaKind.RAW.name
                            else -> MediaKind.JPEG.name
                        },
                        variant = first.variant,
                        copies = copies,
                        downloadedAtEpochMs = 0L
                    )
                }
            } else {
                storedHistory.orEmpty()
            }
            paths to seededHistory
        }
        downloadedPaths = loadedPaths
        downloadHistory = loadedHistory
        snapshotFlow { latestQueue.filter { it.status == TransferStatus.COMPLETED || it.status == TransferStatus.FAILED } }.collect { tasks ->
            val next = downloadedPaths.toMutableMap()
            val nextHistory = downloadHistory.toMutableList()
            var historyChanged = false
            tasks.forEach { task ->
                val copies = task.copies()
                if (copies.isNotEmpty()) {
                    val key = task.mediaItem.exportKey()
                    val mergedCopies = (next[key].orEmpty() + copies).distinctBy { it.path }
                    next[key] = mergedCopies
                    transferredKeys = transferredKeys + task.mediaItem.transferKey()
                    val existingIdx = nextHistory.indexOfFirst { it.entryId == task.id }
                    val existingEntry = if (existingIdx >= 0) nextHistory[existingIdx] else null
                    if (existingEntry == null || existingEntry.copies != copies) {
                        val updatedEntry = DownloadHistoryEntry(
                            id = task.id,
                            key = key,
                            title = task.mediaItem.title,
                            dateTime = task.mediaItem.dateTime,
                            kindName = task.mediaItem.kind.name,
                            variant = task.variant,
                            copies = copies,
                            downloadedAtEpochMs = currentEpochMillis()
                        )
                        if (existingIdx >= 0) nextHistory.removeAt(existingIdx)
                        nextHistory.add(0, updatedEntry)
                        historyChanged = true
                    }
                }
            }
            if (next != downloadedPaths) {
                downloadedPaths = next
                withContext(Dispatchers.Default) { writeConfigText(historyFile, json.encodeToString(next)) }
            }
            if (historyChanged) {
                downloadHistory = nextHistory
                withContext(Dispatchers.Default) { writeConfigText(downloadHistoryFile, json.encodeToString(nextHistory)) }
            }
        }
    }

    val scope = rememberCoroutineScope()
    val overlayNav = remember(scope) { OverlayNavigationState(scope) }
    var videoTrimDrafts by remember { mutableStateOf<Map<String, SavedVideoTrimDraft>>(emptyMap()) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.Default) {
            readConfigText("video_trim_drafts.json")
                ?.let { runCatching { json.decodeFromString<Map<String, SavedVideoTrimDraft>>(it) }.getOrNull() }
                ?: emptyMap()
        }
        if (loaded.isNotEmpty() && videoTrimDrafts.isEmpty()) {
            videoTrimDrafts = loaded
        }
    }

    fun persistVideoTrimDrafts(next: Map<String, SavedVideoTrimDraft>) {
        videoTrimDrafts = next
        scope.launch(Dispatchers.Default) {
            runCatching {
                writeConfigText("video_trim_drafts.json", json.encodeToString(next))
            }
        }
    }

    var wasConnected by remember { mutableStateOf(connectionState.isConnected) }
    LaunchedEffect(connectionState.isConnected) {
        if (wasConnected && !connectionState.isConnected) {
            if ((overlayNav.displayedRoute == AppRoute.GALLERY && !showQueuePane) || overlayNav.displayedRoute == AppRoute.LIVE_VIEW) {
                showQueuePane = false
                overlayNav.dismissToHome()
            }
        }
        wasConnected = connectionState.isConnected
    }

    // Foreground-only BLE pre-warming on Home (torn down in MainActivity.onStop(), never wakes sleeping cameras).
    // Suppressed after an explicit Disconnect so the app doesn't immediately reconnect Bluetooth on Home.
    val isInForeground by platformIsInForegroundFlow().collectAsState(initial = true)
    var suppressForegroundPrewarm by remember { mutableStateOf(false) }
    LaunchedEffect(isInForeground, connectionState.isBusy, connectionState.isConnected, activeCamera?.id) {
        if (!isInForeground || connectionState.isBusy || connectionState.isConnected) {
            suppressForegroundPrewarm = false
        }
    }
    LaunchedEffect(activeCamera?.id) {
        suppressForegroundPrewarm = false
    }
    LaunchedEffect(
        isInForeground,
        overlayNav.displayedRoute,
        connectionState.isConnected,
        connectionState.isBusy,
        useSimulator,
        activeCamera?.id,
        disconnectCooldownSec,
        suppressForegroundPrewarm
    ) {
        val cam = activeCamera
        val shouldPrewarm = isInForeground &&
            !suppressForegroundPrewarm &&
            overlayNav.displayedRoute == null &&
            !connectionState.isConnected &&
            !connectionState.isBusy &&
            !useSimulator &&
            disconnectCooldownSec == 0 &&
            cam != null &&
            (cam.bleMac.isNotBlank() || cam.ssid.isNotBlank())
        if (shouldPrewarm && cam != null) {
            delay(350L)
            onForegroundPrewarmPlatform?.invoke(cam)
        } else if (!isInForeground) {
            onStopForegroundPrewarmPlatform?.invoke(true)
        }
    }
    val isShowingCachedMediaRoot by activeClient.isShowingCachedMedia.collectAsState()

    // Immediately persist seen media keys to disk whenever live media is viewed in the Media tab,
    // without hiding the "NEW" badges during the current visit. That way closing the app, restarting,
    // or disconnecting without leaving Media will never cause already-seen items to reappear as "NEW".
    LaunchedEffect(mediaItems, isShowingCachedMediaRoot, connectionState.isConnected, overlayNav.displayedRoute, showQueuePane, seenMediaCacheKey) {
        val cacheKey = seenMediaCacheKey ?: return@LaunchedEffect
        if (showQueuePane || overlayNav.displayedRoute != AppRoute.GALLERY || !connectionState.isConnected || isShowingCachedMediaRoot || mediaItems.isEmpty()) {
            return@LaunchedEffect
        }
        val merged = persistedSeenMediaKeys + seenMediaKeys + mediaItems.map { it.transferKey() }
        if (merged.size > persistedSeenMediaKeys.size) {
            persistedSeenMediaKeys = merged
            withContext(Dispatchers.Default) {
                runCatching {
                    writeConfigText(
                        "seen_media_" + storageKey(cacheKey) + ".json",
                        json.encodeToString(merged)
                    )
                }
            }
        }
    }

    // Sync any persisted seen keys into memory when disconnected so reconnecting in the same session
    // never re-marks previously viewed items as "NEW".
    LaunchedEffect(connectionState.isConnected) {
        if (!connectionState.isConnected && persistedSeenMediaKeys.size > seenMediaKeys.size) {
            seenMediaKeys = seenMediaKeys + persistedSeenMediaKeys
        }
    }

    // Stamp lastConnectedEpochMs when disconnecting (Wi-Fi or Bluetooth) so "Last connected" reflects
    // when the session ended rather than when it originally started.
    var wasAnyCameraLinkActive by remember { mutableStateOf(false) }
    LaunchedEffect(connectionState.isConnected, isBleConnected, activeCamera?.id) {
        val anyActive = connectionState.isConnected || isBleConnected
        if (wasAnyCameraLinkActive && !anyActive) {
            val cam = activeCamera
            if (cam != null && !useSimulator) {
                val now = currentEpochMillis()
                persistCameras(
                    savedCamerasState.copy(
                        cameras = savedCamerasState.cameras.map {
                            if (it.id == cam.id) it.copy(lastConnectedEpochMs = now) else it
                        }
                    )
                )
            }
        }
        wasAnyCameraLinkActive = anyActive
    }

    val connectionProgress = rememberConnectionProgress(connectionState.phase)
    PanaFixedTheme(themeMode = themeMode) {
        ProvideAppStrings(language = appLanguage) {
            androidx.compose.runtime.CompositionLocalProvider(LocalConnectionProgress provides connectionProgress) {
                val strings = LocalStrings.current
                val lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f
                LaunchedEffect(lightBackground) { onSystemBarAppearance(lightBackground) }

                val activeTransfers = remember(transferQueue) {
                    transferQueue.filter {
                        it.status == TransferStatus.DOWNLOADING ||
                            it.status == TransferStatus.QUEUED ||
                            it.processing
                    }
                }
                val hasActiveTransfers = activeTransfers.isNotEmpty()
                val processingTask = activeTransfers.firstOrNull { it.processing }
                val sessionProgressPercent = remember(activeTransfers) {
                    if (activeTransfers.isEmpty() || processingTask != null) null else {
                        val total = activeTransfers.sumOf { it.totalBytes.coerceAtLeast(1L) }
                        val done = activeTransfers.sumOf { it.bytesTransferred.coerceIn(0L, it.totalBytes.coerceAtLeast(0L)) }
                        (done.toDouble() / total * 100).toInt().coerceIn(0, 99)
                    }
                }
                val sessionCameraName = activeCamera?.nickname?.ifBlank { null }
                    ?: cameraStatus.modelName.ifBlank { null }
                    ?: connectionState.cameraName.ifBlank { null }
                val sessionTitle = when {
                    connectionState.isBusy -> sessionCameraName?.let { "${strings.connectingShort} · $it" }
                        ?: strings.connectingShort
                    connectionState.isConnected && sessionCameraName != null -> sessionCameraName
                    else -> strings.appName
                }
                val connectingPhaseLabel = when (connectionState.phase) {
                    ConnectionPhase.BLE_SCANNING -> strings.phaseBleScanning
                    ConnectionPhase.BLE_CONNECTING -> strings.phaseBleConnecting
                    ConnectionPhase.BLE_WAKING -> strings.phaseBleWaking
                    ConnectionPhase.BLE_DISCOVERING -> strings.phaseBleDiscovering
                    ConnectionPhase.BLE_AUTHENTICATING -> strings.home.phaseBleAuthenticating
                    ConnectionPhase.BLE_HANDOVER -> strings.phaseBleHandover
                    ConnectionPhase.WIFI_WAITING_BEACON -> strings.home.phaseWifiWaitingBeacon
                    ConnectionPhase.WIFI_FALLBACK -> strings.phaseWifiFallback
                    ConnectionPhase.WIFI_CONNECTING -> strings.phaseWifiConnecting
                    ConnectionPhase.WIFI_WAITING_IP -> strings.phaseWifiWaitingIp
                    ConnectionPhase.SSDP_DISCOVERING -> strings.phaseSsdpDiscovering
                    ConnectionPhase.SESSION_AUTH -> strings.phaseSessionAuth
                    ConnectionPhase.SYNCING_STATE -> strings.phaseSyncingState
                    else -> strings.connectingShort
                }
                val sessionSubtitle = if (connectionState.isBusy) {
                    "${connectionState.phase.stepIndex}/${connectionState.phase.totalSteps} · $connectingPhaseLabel"
                } else if (processingTask != null) {
                    if (processingTask.status == TransferStatus.SAVING) strings.home.saving
                    else strings.compressingWithPreset(processingTask.exportPreset.shortLabel)
                } else if (hasActiveTransfers) {
                    strings.activeTransfersNotification(activeTransfers.size, sessionProgressPercent ?: 0)
                } else {
                    strings.connectedTo(strings.statusViaCameraWifi)
                }
                val effectiveProgressPercent = if (connectionState.isBusy) {
                    (connectionProgress.overall * 100f).toInt().coerceIn(0, 99)
                } else {
                    sessionProgressPercent
                }
                lateinit var triggerDisconnectFromNotification: (Boolean) -> Unit
                PlatformSessionKeepAliveEffect(
                    active = connectionState.isConnected || connectionState.isBusy || hasActiveTransfers,
                    title = sessionTitle,
                    subtitle = sessionSubtitle,
                    progressPercent = effectiveProgressPercent,
                    keepCpuAwake = hasActiveTransfers || connectionState.isBusy,
                    disconnectLabel = if (connectionState.isBusy) strings.cancel else strings.disconnect,
                    powerOffLabel = if (connectionState.isBusy) "" else strings.home.powerOffShort,
                    onNotificationDisconnect = { powerOff -> triggerDisconnectFromNotification(powerOff) }
                )

                val isAppInForeground by remember { platformIsInForegroundFlow() }.collectAsState()

                LaunchedEffect(isAppInForeground) {
                    if (isAppInForeground) {
                        cancelConnectionResultNotification()
                    } else {
                        val playback = activeClient.videoPlaybackState.value
                        if (playback.objectId != null && (playback.isPlaying || playback.isLoading)) {
                            activeClient.pauseVideoPlayback()
                        }
                    }
                }

                var wasBusyForBgNotif by remember { mutableStateOf(false) }
                LaunchedEffect(connectionState.phase) {
                    if (connectionState.isBusy) {
                        wasBusyForBgNotif = true
                    } else if (wasBusyForBgNotif) {
                        wasBusyForBgNotif = false
                        if (!isAppInForeground) {
                            when (connectionState.phase) {
                                ConnectionPhase.READY -> {
                                    val title = sessionCameraName?.let { "$it · ${strings.home.bgConnectedTitle}" }
                                        ?: strings.home.bgConnectedTitle
                                    notifyConnectionResultIfBackground(title, strings.home.bgConnectedBody)
                                }
                                ConnectionPhase.ERROR -> {
                                    val errText = connectionState.errorReason?.let {
                                        com.panafixed.gh5.ui.theme.localizeErrorMessage(it, strings)
                                    } ?: strings.tapToRetry
                                    notifyConnectionResultIfBackground(strings.connectionError, errText)
                                }
                                else -> {}
                            }
                        }
                    }
                }

                var wasInForegroundForReminder by remember { mutableStateOf(isAppInForeground) }
                LaunchedEffect(isAppInForeground, connectionState.isConnected, useSimulator, hasActiveTransfers) {
                    val justBackgrounded = wasInForegroundForReminder && !isAppInForeground
                    wasInForegroundForReminder = isAppInForeground
                    if (justBackgrounded && connectionState.isConnected && !useSimulator && !hasActiveTransfers) {
                        val title = sessionCameraName?.let { "$it · ${strings.home.stillConnectedTitle}" }
                            ?: strings.home.stillConnectedTitle
                        notifyStillConnectedIfBackground(
                            title = title,
                            message = strings.home.stillConnectedBody,
                            disconnectLabel = strings.disconnect,
                            powerOffLabel = strings.home.powerOffShort
                        )
                    } else if (isAppInForeground || !connectionState.isConnected) {
                        cancelStillConnectedReminder()
                    }
                }

                suspend fun disconnectCleanly(fullPowerOff: Boolean = false) {
                    val wasConnected = activeClient.connectionState.value.isConnected
                    val shouldCooldown = wasConnected && !useSimulator
                    suppressForegroundPrewarm = true
                    sessionRef.connectJob?.cancel()
                    sessionRef.connectJob = null
                    sessionRef.isDisconnecting = true
                    if (!wasConnected) {
                        // Immediately leave busy state on Cancel so the Home progress drawer
                        // starts collapsing on Frame 0 without flashing the disconnect pill.
                        activeClient.reportConnectionPhase(ConnectionPhase.IDLE)
                    } else {
                        cameraActivityKey = "disconnect"
                    }
                    try {
                        if (fullPowerOff) activeClient.powerOffCamera() else activeClient.disconnect()
                        if (onDisconnectPlatform != null) {
                            withContext(Dispatchers.IO) { onDisconnectPlatform.invoke() }
                        }
                        useSimulator = false
                    } finally {
                        if (shouldCooldown) {
                            disconnectCooldownIsPowerOff = fullPowerOff
                            disconnectCooldownSec = if (fullPowerOff) 8 else 2
                        }
                        sessionRef.isDisconnecting = false
                        if (cameraActivityKey == "disconnect") cameraActivityKey = null
                    }
                }
                triggerDisconnectFromNotification = { powerOff ->
                    sessionRef.disconnectJob = scope.launch { disconnectCleanly(fullPowerOff = powerOff) }
                }

                var hadActiveTransfers by remember { mutableStateOf(false) }
                var completedAtBatchStart by remember { mutableStateOf(0) }
                LaunchedEffect(hasActiveTransfers, transferQueue) {
                    if (!hadActiveTransfers && hasActiveTransfers) {
                        completedAtBatchStart = transferQueue.count { it.status == TransferStatus.COMPLETED }
                        hadActiveTransfers = true
                    } else if (hadActiveTransfers && !hasActiveTransfers) {
                        val newlyCompleted = (transferQueue.count { it.status == TransferStatus.COMPLETED } - completedAtBatchStart)
                            .coerceAtLeast(0)
                        hadActiveTransfers = false
                        if (newlyCompleted > 0) {
                            notifyBackgroundTransferComplete(
                                strings.transferCompleteTitle,
                                if (disconnectAfterBgTransfer) {
                                    strings.transferCompleteBody(newlyCompleted)
                                } else {
                                    strings.transferCompleteSavedOnlyBody(newlyCompleted)
                                }
                            )
                            if (disconnectAfterBgTransfer && !isAppInForeground && connectionState.isConnected) {
                                scope.launch {
                                    delay(1_500L)
                                    val stillActive = activeClient.transferQueue.value.any {
                                        it.status == TransferStatus.DOWNLOADING ||
                                            it.status == TransferStatus.QUEUED ||
                                            it.processing
                                    }
                                    if (disconnectAfterBgTransfer && activeClient.connectionState.value.isConnected && !stillActive) {
                                        disconnectCleanly(fullPowerOff = powerOffOnBgDisconnect)
                                    }
                                }
                            }
                        }
                    }
                }

                LaunchedEffect(connectionState.isConnected, isAppInForeground, hasActiveTransfers, autoDisconnectIdleBg) {
                    if (autoDisconnectIdleBg && connectionState.isConnected && !isAppInForeground && !hasActiveTransfers) {
                        delay(5L * 60L * 1_000L)
                        if (autoDisconnectIdleBg) {
                            scope.launch {
                                disconnectCleanly(fullPowerOff = powerOffOnBgDisconnect)
                                notifyBackgroundTransferComplete(
                                    strings.idleDisconnectTitle,
                                    strings.idleDisconnectBody
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    // Single persistent Home instance — never reads overlayNav state, so it never
                    // recomposes or restarts animations during predictive back or screen transitions.
                    // Semantics are suppressed while covered by an overlay or mid-transition so
                    // accessibility services do not run 12ms region-occlusion diffs every 100ms.
                    SemanticsVisibilityGate(
                        key = overlayNav,
                        hideSemantics = { overlayNav.displayedRoute != null || overlayNav.isTransitioning },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        TeslaHomeScreen(
                        connectionState = connectionState,
                        cameraStatus = cameraStatus,
                        transferQueue = transferQueue,
                        savedCameras = savedCamerasState.cameras,
                        activeCamera = activeCamera,
                        isBleConnected = isBleConnected,
                        isBlePrewarming = isBlePrewarming,
                        isConnectingBleOnly = isConnectingBleOnly,
                        showRemoteShutter = showRemoteShutter,
                        isSimulatorEnabled = useSimulator,
                        disconnectCooldownSec = disconnectCooldownSec,
                        disconnectCooldownIsPowerOff = disconnectCooldownIsPowerOff,
                        onSelectSavedCamera = { cam ->
                            persistCameras(savedCamerasState.copy(activeCameraId = cam.id))
                        },
                        onRenameSavedCamera = { camId, newNickname ->
                            persistCameras(
                                savedCamerasState.copy(
                                    cameras = savedCamerasState.cameras.map {
                                        if (it.id == camId) it.copy(nickname = newNickname) else it
                                    }
                                )
                            )
                        },
                        onDeleteSavedCamera = { camId ->
                            val remaining = savedCamerasState.cameras.filterNot { it.id == camId }
                            val nextActive = if (savedCamerasState.activeCameraId == camId) remaining.firstOrNull()?.id else savedCamerasState.activeCameraId
                            persistCameras(SavedCamerasState(remaining, nextActive))
                        },
                        onToggleSimulator = { enable ->
                            if (cameraActivityKey == null) {
                                scope.launch {
                                    cameraActivityKey = "sim"
                                    try {
                                        if (enable) {
                                            realClient.disconnect()
                                            useSimulator = true
                                            simulatorClient.connectSimulator()
                                        } else {
                                            simulatorClient.disconnect()
                                            useSimulator = false
                                        }
                                    } finally {
                                        if (cameraActivityKey == "sim") cameraActivityKey = null
                                    }
                                }
                            }
                        },
                        onConnectDirectIp = { ip ->
                            val prev = sessionRef.connectJob
                            val prevDisconnect = sessionRef.disconnectJob
                            sessionRef.connectJob = scope.launch {
                                prev?.cancelAndJoin()
                                prevDisconnect?.join()
                                if (useSimulator) {
                                    simulatorClient.disconnect()
                                    useSimulator = false
                                }
                                realClient.connectDirectIp(ip)
                            }
                        },
                        onConnectSoftAp = { ssid, pass ->
                            sessionRef.pendingSsid = ssid
                            sessionRef.pendingPassword = pass
                            sessionRef.pendingNormalizedCameraId = ""
                            sessionRef.pendingSoftApOpen = null
                            val prev = sessionRef.connectJob
                            val prevDisconnect = sessionRef.disconnectJob
                            sessionRef.connectJob = scope.launch {
                                prev?.cancelAndJoin()
                                prevDisconnect?.join()
                                if (useSimulator) {
                                    simulatorClient.disconnect()
                                    useSimulator = false
                                }
                                realClient.reportConnectionPhase(
                                    phase = if (activeCamera?.ssid == ssid && activeCamera.bleMac.isNotBlank()) {
                                        ConnectionPhase.BLE_SCANNING
                                    } else ConnectionPhase.WIFI_CONNECTING,
                                    cameraLabel = "LUMIX ($ssid)"
                                )
                                val ipResult = if (onConnectSoftApPlatform != null) {
                                    onConnectSoftApPlatform.invoke(ssid, pass)
                                } else {
                                    Result.success("192.168.54.1")
                                }
                                ipResult.onSuccess { discoveredIp ->
                                    realClient.connectDirectIp(discoveredIp, "LUMIX ($ssid)")
                                }.onFailure { err ->
                                    realClient.reportConnectionPhase(
                                        phase = ConnectionPhase.ERROR,
                                        errorReason = err.message ?: "Could not join camera Wi-Fi ($ssid)",
                                        cameraLabel = "LUMIX ($ssid)"
                                    )
                                }
                            }
                        },
                        hasBlePermissions = hasBlePermissions,
                        onRequestBlePermissions = onRequestBlePermissions,
                        onScanBleCameras = onScanBleCameras,
                        onConnectBle = { bleCam ->
                            sessionRef.pendingBleMac = bleCam.bleMac
                            sessionRef.pendingNormalizedCameraId = ""
                            sessionRef.pendingSoftApOpen = null
                            val prev = sessionRef.connectJob
                            val prevDisconnect = sessionRef.disconnectJob
                            sessionRef.connectJob = scope.launch {
                                prev?.cancelAndJoin()
                                prevDisconnect?.join()
                                if (useSimulator) {
                                    simulatorClient.disconnect()
                                    useSimulator = false
                                }
                                realClient.reportConnectionPhase(
                                    phase = ConnectionPhase.BLE_SCANNING,
                                    cameraLabel = bleCam.name
                                )
                                val outcomeResult = onConnectBlePlatform?.invoke(bleCam)
                                    ?: Result.failure(UnsupportedOperationException("Bluetooth pairing is not available on this platform"))
                                outcomeResult.onSuccess { outcome ->
                                    sessionRef.pendingSsid = outcome.ssid
                                    sessionRef.pendingPassword = outcome.password
                                    sessionRef.pendingBleMac = outcome.bleMac
                                    sessionRef.pendingNormalizedCameraId = outcome.normalizedCameraId
                                    sessionRef.pendingSoftApOpen = outcome.softApOpen
                                    realClient.connectDirectIp(outcome.ip, outcome.displayName)
                                }.onFailure { err ->
                                    realClient.reportConnectionPhase(
                                        phase = ConnectionPhase.ERROR,
                                        errorReason = err.message ?: "Bluetooth pairing failed for ${bleCam.name}",
                                        cameraLabel = bleCam.name
                                    )
                                }
                            }
                        },
                        onConnectBleOnly = {
                            val cam = activeCamera
                            if (cam != null && cam.bleMac.isNotBlank() && !isConnectingBleOnly) {
                                scope.launch {
                                    isConnectingBleOnly = true
                                    try {
                                        val res = onEnsureBleConnectedPlatform?.invoke(cam)
                                            ?: Result.failure(UnsupportedOperationException("Bluetooth is only supported on Android"))
                                        res.onFailure { err ->
                                            uiError = err.message ?: "Could not connect over Bluetooth"
                                        }
                                    } finally {
                                        isConnectingBleOnly = false
                                    }
                                }
                            }
                        },
                        onDisconnect = {
                            if (!sessionRef.isDisconnecting) {
                                sessionRef.disconnectJob = scope.launch {
                                    disconnectCleanly()
                                }
                            }
                        },
                        onPowerOffCamera = {
                            if (!sessionRef.isDisconnecting) {
                                sessionRef.disconnectJob = scope.launch {
                                    disconnectCleanly(fullPowerOff = true)
                                }
                            }
                        },
                        onOpenGallery = {
                            queueFromHome = false
                            showQueuePane = false
                            overlayNav.openRoute(AppRoute.GALLERY)
                        },
                        onOpenQueue = {
                            queueFromHome = true
                            showQueuePane = true
                            overlayNav.openRoute(AppRoute.GALLERY)
                        },
                        onOpenLiveView = { overlayNav.openRoute(AppRoute.LIVE_VIEW) },
                        onOpenTools = { overlayNav.openRoute(AppRoute.TOOLS) },
                        onOpenDiagnostics = { showDiagnostics = true },
                        onExportLogReport = {
                            scope.launch {
                                val report = buildDiagnosticReport(
                                    connectionState = connectionState,
                                    cameraStatus = cameraStatus,
                                    activeCamera = activeCamera,
                                    logs = activeClient.logs.value
                                )
                                withContext(Dispatchers.IO) {
                                    exportDiagnosticReport(report)
                                }
                            }
                        },
                        onOpenCameraInfo = { showCameraInfo = true },
                        onQuickShutter = {
                            if (cameraActivityKey == null) {
                                scope.launch {
                                    cameraActivityKey = "shutter"
                                    try {
                                        if (connectionState.isConnected) {
                                            activeClient.triggerShutterCapture()
                                        } else if (activeCamera != null) {
                                            val res = onBleRemoteShutterPlatform?.invoke(activeCamera)
                                                ?: Result.failure(UnsupportedOperationException("Bluetooth shutter is only supported on Android"))
                                            res.onFailure { err ->
                                                uiError = err.message ?: "Bluetooth shutter failed"
                                            }
                                        }
                                    } finally {
                                        if (cameraActivityKey == "shutter") cameraActivityKey = null
                                    }
                                }
                            }
                        }
                    )
                    }

                    OverlayScreenHost(
                        overlayNav = overlayNav,
                        lightBackground = lightBackground,
                        activeClient = activeClient,
                        connectionState = connectionState,
                        cameraStatus = cameraStatus,
                        mediaItems = mediaItems,
                        transferQueue = transferQueue,
                        transferredKeys = transferredKeys,
                        seenMediaKeys = seenMediaKeys,
                        onMarkMediaSeen = { keys ->
                            if (keys.isNotEmpty()) {
                                val merged = seenMediaKeys + keys
                                if (merged.size != seenMediaKeys.size) {
                                    seenMediaKeys = merged
                                    val cacheKey = seenMediaCacheKey
                                    if (cacheKey != null) {
                                        scope.launch(Dispatchers.Default) {
                                            runCatching {
                                                writeConfigText(
                                                    "seen_media_" + storageKey(cacheKey) + ".json",
                                                    json.encodeToString(merged)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        downloadedPaths = downloadedPaths,
                        downloadHistory = downloadHistory,
                        onDeleteDownloadHistoryEntry = { entryId ->
                            val nextHistory = downloadHistory.filterNot { it.entryId == entryId }
                            downloadHistory = nextHistory
                            scope.launch(Dispatchers.Default) {
                                runCatching { writeConfigText("download_history.json", json.encodeToString(nextHistory)) }
                            }
                        },
                        onClearDownloadHistory = {
                            downloadHistory = emptyList()
                            scope.launch(Dispatchers.Default) {
                                runCatching { writeConfigText("download_history.json", json.encodeToString(emptyList<DownloadHistoryEntry>())) }
                            }
                        },
                        onSaveVideoTrimDraft = { key, startMs, endMs, totalDurationMs ->
                            val isTrimmed = totalDurationMs > 0L && (startMs > 0L || endMs < totalDurationMs)
                            val next = if (isTrimmed) {
                                videoTrimDrafts + (key to SavedVideoTrimDraft(startMs, endMs, totalDurationMs))
                            } else {
                                videoTrimDrafts - key
                            }
                            if (next != videoTrimDrafts) {
                                persistVideoTrimDrafts(next)
                            }
                        },
                        onConsumeVideoTrimDraft = { key ->
                            val draft = videoTrimDrafts[key]
                            if (draft != null) {
                                persistVideoTrimDrafts(videoTrimDrafts - key)
                                draft.startMs to draft.endMs
                            } else {
                                null
                            }
                        },
                        onClearVideoTrimDraft = { key ->
                            if (key in videoTrimDrafts) {
                                persistVideoTrimDrafts(videoTrimDrafts - key)
                            }
                        },
                        showQueuePane = showQueuePane,
                        onToggleQueuePane = { show ->
                            if (!show && queueFromHome) overlayNav.dismissToHome()
                            else showQueuePane = show
                        },
                        themeMode = themeMode,
                        onChangeThemeMode = { themeMode = it },
                        appLanguage = appLanguage,
                        onChangeLanguage = { appLanguage = it },
                        isSimulatorEnabled = useSimulator,
                        isBleConnected = isBleConnected,
                        gpsClockSyncEnabled = gpsClockSyncEnabled,
                        onToggleGpsClockSync = { gpsClockSyncEnabled = it },
                        autoSelectNewMedia = autoSelectNewMedia,
                        onToggleAutoSelectNewMedia = { autoSelectNewMedia = it },
                        showRemoteShutter = showRemoteShutter,
                        onToggleRemoteShutter = {
                            showRemoteShutter = it
                            writeConfigText("remote_shutter", it.toString())
                        },
                        disconnectAfterBgTransfer = disconnectAfterBgTransfer,
                        onToggleDisconnectAfterBgTransfer = { disconnectAfterBgTransfer = it },
                        powerOffOnBgDisconnect = powerOffOnBgDisconnect,
                        onTogglePowerOffOnBgDisconnect = { enabled ->
                            powerOffOnBgDisconnect = enabled
                            writeConfigText("power_off_bg_disconnect", enabled.toString())
                        },
                        autoDisconnectIdleBg = autoDisconnectIdleBg,
                        onToggleAutoDisconnectIdleBg = { autoDisconnectIdleBg = it },
                        lastSyncEpochMs = lastSyncEpochMs,
                        onSyncTimeAndGps = {
                            if (cameraActivityKey == null) {
                                scope.launch { performTimeAndGpsSync(reportFailure = true) }
                            }
                        },
                        onToggleSimulator = { enable ->
                            if (cameraActivityKey == null) {
                                scope.launch {
                                    cameraActivityKey = "sim"
                                    try {
                                        if (enable) {
                                            realClient.disconnect()
                                            useSimulator = true
                                            simulatorClient.connectSimulator()
                                        } else {
                                            simulatorClient.disconnect()
                                            useSimulator = false
                                        }
                                    } finally {
                                        if (cameraActivityKey == "sim") cameraActivityKey = null
                                    }
                                }
                            }
                        },
                        onOpenDiagnostics = { showDiagnostics = true },
                        onOpenCameraInfo = { showCameraInfo = true },
                        exportedFileCount = downloadedPaths.values.flatten().map { it.path }.distinct().size,
                        onDeleteAllExportedFiles = {
                            val allPaths = (downloadedPaths.values.flatten().map { it.path } +
                                downloadHistory.flatMap { it.copies.map { c -> c.path } }).distinct()
                            downloadedPaths = emptyMap()
                            downloadHistory = emptyList()
                            transferredKeys = emptySet()
                            scope.launch(Dispatchers.IO) {
                                runCatching { deleteAllExportedFiles(allPaths, compressedOnly = false) }
                                runCatching { writeConfigText("export_history.json", json.encodeToString(emptyMap<String, List<ExportCopy>>())) }
                                runCatching { writeConfigText("download_history.json", json.encodeToString(emptyList<DownloadHistoryEntry>())) }
                            }
                        },
                        onDeleteExportedFiles = { compressedOnly ->
                            val targetPaths = if (compressedOnly) {
                                (downloadedPaths.values.flatten().filter { it.compressed }.map { it.path } +
                                    downloadHistory.flatMap { it.copies.filter { c -> c.compressed }.map { c -> c.path } }).distinct()
                            } else {
                                (downloadedPaths.values.flatten().map { it.path } +
                                    downloadHistory.flatMap { it.copies.map { c -> c.path } }).distinct()
                            }
                            if (compressedOnly) {
                                val nextPaths = downloadedPaths.mapValues { (_, copies) ->
                                    copies.filter { !it.compressed }
                                }.filterValues { it.isNotEmpty() }
                                val nextHistory = downloadHistory.mapNotNull { entry ->
                                    val remaining = entry.copies.filter { !it.compressed }
                                    if (remaining.isEmpty()) null else entry.copy(copies = remaining)
                                }
                                downloadedPaths = nextPaths
                                downloadHistory = nextHistory
                                scope.launch(Dispatchers.IO) {
                                    runCatching { deleteAllExportedFiles(targetPaths, compressedOnly = true) }
                                    runCatching { writeConfigText("export_history.json", json.encodeToString(nextPaths)) }
                                    runCatching { writeConfigText("download_history.json", json.encodeToString(nextHistory)) }
                                }
                            } else {
                                downloadedPaths = emptyMap()
                                downloadHistory = emptyList()
                                transferredKeys = emptySet()
                                scope.launch(Dispatchers.IO) {
                                    runCatching { deleteAllExportedFiles(targetPaths, compressedOnly = false) }
                                    runCatching { writeConfigText("export_history.json", json.encodeToString(emptyMap<String, List<ExportCopy>>())) }
                                    runCatching { writeConfigText("download_history.json", json.encodeToString(emptyList<DownloadHistoryEntry>())) }
                                }
                            }
                        }
                    )
                }

                if (cameraActivityKey != null) {
                    val s = LocalStrings.current
                    val activityText = when (cameraActivityKey) {
                        "ble" -> s.talkingConnectingBle
                        "sync" -> s.talkingSyncing
                        "shutter" -> s.talkingShutter
                        "disconnect" -> s.talkingDisconnecting
                        else -> null
                    }
                    if (activityText != null) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Surface(
                                color = MaterialTheme.colorScheme.inverseSurface,
                                shadowElevation = 8.dp,
                                tonalElevation = 0.dp,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                                    .padding(bottom = 20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.inversePrimary
                                    )
                                    Text(
                                        text = activityText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.inverseOnSurface
                                    )
                                }
                            }
                        }
                    }
                }

                val activeErrorBanner = clientLastError ?: uiError
                if (activeErrorBanner != null) {
                    val s = LocalStrings.current
                    Box(modifier = Modifier.fillMaxSize()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .widthIn(max = 540.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = com.panafixed.gh5.ui.theme.localizeErrorMessage(activeErrorBanner, s),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        activeClient.clearError()
                                        uiError = null
                                    }
                                ) {
                                    Text(s.dismiss, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }
                        }
                    }
                }

                if (showDiagnostics) {
                    val logs by activeClient.logs.collectAsState()
                    DiagnosticsDialog(
                        logs = logs,
                        onClear = { activeClient.clearLogs() },
                        onDismiss = { showDiagnostics = false }
                    )
                }

                if (showCameraInfo) {
                    CameraInfoDialog(
                        connectionState = connectionState,
                        cameraStatus = cameraStatus,
                        activeCamera = activeCamera,
                        savedCameras = savedCamerasState.cameras,
                        isBleConnected = isBleConnected,
                        lastSyncEpochMs = lastSyncEpochMs,
                        onPowerOffCamera = {
                            scope.launch {
                                disconnectCleanly(fullPowerOff = true)
                            }
                        },
                        onDismiss = { showCameraInfo = false }
                    )
                }
            }
        }
    }
}

/**
 * Suppresses semantics on a subtree during active screen transitions or while covered so
 * Compose's 100ms accessibility bounds-update loop does not stall 90Hz/120Hz animations.
 * Isolated in its own scope so toggling semantics never recomposes [content].
 */
@Composable
private fun SemanticsVisibilityGate(
    key: Any,
    hideSemantics: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val hidden by remember(key) { derivedStateOf(hideSemantics) }
    Box(
        modifier = modifier.then(
            if (hidden) Modifier.clearAndSetSemantics {} else Modifier
        )
    ) {
        content()
    }
}

@Composable
private fun OverlayBackHandler(
    overlayNav: OverlayNavigationState,
    showQueuePane: Boolean,
    onToggleQueuePane: (Boolean) -> Unit
) {
    PlatformBackHandler(
        enabled = overlayNav.canHandleBack,
        onProgress = { progress, edge -> overlayNav.onPredictiveProgress(progress, edge) },
        onCancel = { overlayNav.onPredictiveCancel() },
        onBack = {
            if (overlayNav.displayedRoute == AppRoute.GALLERY && showQueuePane) {
                overlayNav.onPredictiveCancel()
                onToggleQueuePane(false)
            } else {
                overlayNav.dismissToHome()
            }
        }
    )
}

/**
 * Keeps a composable tree warm in composition while skipping measure, layout, draw,
 * hit-testing, and accessibility when another overlay route replaces it.
 */
private fun Modifier.parkedWhenHidden(hidden: Boolean): Modifier = this
    .then(if (hidden) Modifier.clearAndSetSemantics {} else Modifier)
    .layout { measurable, constraints ->
        if (hidden) {
            layout(0, 0) {}
        } else {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }
    }

@Composable
private fun OverlayScrim(
    overlayNav: OverlayNavigationState,
    maxScrimAlpha: Float
) {
    val visible by remember(overlayNav) { derivedStateOf { overlayNav.displayedRoute != null } }
    if (visible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val alpha = overlayNav.scrimAlpha(maxScrimAlpha)
                    if (alpha > 0.001f) {
                        drawRect(Color.Black.copy(alpha = alpha))
                    }
                }
        )
    }
}

@Composable
private fun OverlayTopBarHost(
    overlayNav: OverlayNavigationState,
    showQueuePane: Boolean,
    onToggleQueuePane: (Boolean) -> Unit
) {
    val strings = LocalStrings.current
    val title by remember(overlayNav, showQueuePane, strings) {
        derivedStateOf {
            when (overlayNav.displayedRoute) {
                AppRoute.GALLERY -> if (showQueuePane) strings.transfersTitle else strings.mediaTitle
                AppRoute.LIVE_VIEW -> strings.liveViewTitle
                AppRoute.TOOLS, AppRoute.HOME, null -> strings.settingsTitle
            }
        }
    }
    OverlayTopBar(
        title = title,
        openTransfers = if (overlayNav.displayedRoute == AppRoute.GALLERY && !showQueuePane) {
            { onToggleQueuePane(true) }
        } else null,
        onBack = {
            if (overlayNav.displayedRoute == AppRoute.GALLERY && showQueuePane) {
                onToggleQueuePane(false)
            } else {
                overlayNav.dismissToHome()
            }
        }
    )
}

@Composable
private fun OverlayToolsSlot(
    overlayNav: OverlayNavigationState,
    content: @Composable () -> Unit
) {
    val hidden by remember(overlayNav) {
        derivedStateOf {
            val route = overlayNav.displayedRoute
            route == AppRoute.GALLERY || route == AppRoute.LIVE_VIEW
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .parkedWhenHidden(hidden = hidden)
    ) {
        content()
    }
}

@Composable
private fun OverlayDynamicRouteSlot(
    overlayNav: OverlayNavigationState,
    activeClient: CameraClient,
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    mediaItems: List<MediaItem>,
    transferQueue: List<TransferTask>,
    transferredKeys: Set<String>,
    seenMediaKeys: Set<String> = emptySet(),
    onMarkMediaSeen: (Set<String>) -> Unit = {},
    autoSelectNewMedia: Boolean = false,
    downloadedPaths: Map<String, List<ExportCopy>>,
    downloadHistory: List<DownloadHistoryEntry> = emptyList(),
    onDeleteDownloadHistoryEntry: (String) -> Unit = {},
    onClearDownloadHistory: () -> Unit = {},
    onDeleteExportedFiles: (compressedOnly: Boolean) -> Unit = {},
    onSaveVideoTrimDraft: (String, Long, Long, Long) -> Unit = { _, _, _, _ -> },
    onConsumeVideoTrimDraft: (String) -> Pair<Long, Long>? = { null },
    onClearVideoTrimDraft: (String) -> Unit = {},
    showQueuePane: Boolean,
    onToggleQueuePane: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dynamicRoute by remember(overlayNav) {
        derivedStateOf {
            when (val route = overlayNav.displayedRoute) {
                AppRoute.GALLERY, AppRoute.LIVE_VIEW -> route
                else -> null
            }
        }
    }
    when (dynamicRoute) {
        AppRoute.GALLERY -> {
            val isLoadingMedia by activeClient.isLoadingMedia.collectAsState()
            val isShowingCachedMedia by activeClient.isShowingCachedMedia.collectAsState()
            val mediaCacheUpdatedEpochMs by activeClient.mediaCacheUpdatedEpochMs.collectAsState()
            val videoPlaybackState by activeClient.videoPlaybackState.collectAsState()
            var deviceCopies by remember { mutableStateOf(emptyMap<String, List<ExportCopy>>()) }
            val foreground by remember { platformIsInForegroundFlow() }.collectAsState()
            LaunchedEffect(downloadedPaths, mediaItems, foreground) {
                if (!foreground) return@LaunchedEffect
                deviceCopies = withContext(Dispatchers.Default) {
                    mediaItems.associate { item ->
                        item.transferKey() to downloadedPaths[item.exportKey()].orEmpty().filter { fileExistsOnDevice(it.path) }
                    }.filterValues { it.isNotEmpty() }
                }
            }
            GalleryScreen(
                connectionState = connectionState,
                cameraStatus = cameraStatus,
                mediaItems = mediaItems,
                transferQueue = transferQueue,
                onDeviceKeys = deviceCopies.keys,
                deviceCopies = deviceCopies,
                transferredKeys = transferredKeys,
                seenMediaKeys = seenMediaKeys,
                onMarkMediaSeen = onMarkMediaSeen,
                autoSelectNewMedia = autoSelectNewMedia,
                isLoadingMedia = isLoadingMedia,
                isShowingCachedMedia = isShowingCachedMedia,
                mediaCacheUpdatedEpochMs = mediaCacheUpdatedEpochMs,
                showQueuePane = showQueuePane,
                onToggleQueuePane = onToggleQueuePane,
                downloadHistory = downloadHistory,
                onDeleteDownloadHistoryEntry = onDeleteDownloadHistoryEntry,
                onClearDownloadHistory = onClearDownloadHistory,
                onDeleteExportedFiles = onDeleteExportedFiles,
                onSelectSlot = { slot -> scope.launch { activeClient.refreshMedia(slot, forceRefresh = false) } },
                onRefresh = { scope.launch { activeClient.refreshMedia(cameraStatus.activeSlot, forceRefresh = true) } },
                onEnqueueDownload = { items, variant, preset, keepOriginal, trimStartMs, trimEndMs, keepClip ->
                    activeClient.enqueueDownload(items, variant, preset, keepOriginal, trimStartMs, trimEndMs, keepClip)
                },
                onPauseTransfer = { activeClient.pauseTransfer(it) },
                onResumeTransfer = { activeClient.resumeTransfer(it) },
                onRetryTransfer = { activeClient.retryTransfer(it) },
                onClearCompleted = { activeClient.clearCompletedTransfers() },
                onSetRating = { item, rating -> scope.launch { activeClient.setRating(item, rating) } },
                onToggleProtect = { item -> scope.launch { activeClient.toggleProtect(item) } },
                onDeleteItems = { items -> scope.launch { activeClient.deleteItems(items) } },
                onOpenConnect = { overlayNav.dismissToHome() },
                videoPlaybackState = videoPlaybackState,
                onStartVideoPlayback = { item -> scope.launch { activeClient.startVideoPlayback(item) } },
                onPauseVideoPlayback = { scope.launch { activeClient.pauseVideoPlayback() } },
                onToggleVideoPlaybackPause = { scope.launch { activeClient.toggleVideoPlaybackPause() } },
                onSeekVideoPlayback = { posMs, pauseAfterSeek -> scope.launch { activeClient.seekVideoPlayback(posMs, pauseAfterSeek) } },
                onStopVideoPlayback = { scope.launch { activeClient.stopVideoPlayback() } },
                onSaveVideoTrimDraft = onSaveVideoTrimDraft,
                onConsumeVideoTrimDraft = onConsumeVideoTrimDraft,
                onClearVideoTrimDraft = onClearVideoTrimDraft
            )
        }

        AppRoute.LIVE_VIEW -> {
            val exposure by activeClient.exposureSettings.collectAsState()
            val liveViewFrame by activeClient.liveViewFrame.collectAsState()
            LiveViewScreen(
                connectionState = connectionState,
                cameraStatus = cameraStatus,
                exposure = exposure,
                frame = liveViewFrame,
                onStartStream = { scope.launch { activeClient.startLiveView() } },
                onStopStream = { scope.launch { activeClient.stopLiveView() } },
                onTouchAf = { x, y -> scope.launch { activeClient.touchAf(x, y) } },
                onStepMf = { dir -> scope.launch { activeClient.stepManualFocus(dir) } },
                onUpdateExposure = { transform -> scope.launch { activeClient.updateExposure(transform) } },
                onTriggerShutter = { scope.launch { activeClient.triggerShutterCapture() } },
                onToggleBulb = {
                    scope.launch {
                        if (cameraStatus.isBulbActive) activeClient.stopBulb() else activeClient.startBulb()
                    }
                },
                onToggleVideoRec = { scope.launch { activeClient.toggleVideoRecording() } },
                onOpenConnect = { overlayNav.dismissToHome() }
            )
        }

        else -> Unit
    }
}

@Composable
private fun OverlayScreenHost(
    overlayNav: OverlayNavigationState,
    lightBackground: Boolean,
    activeClient: CameraClient,
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    mediaItems: List<MediaItem>,
    transferQueue: List<TransferTask>,
    transferredKeys: Set<String>,
    seenMediaKeys: Set<String> = emptySet(),
    onMarkMediaSeen: (Set<String>) -> Unit = {},
    downloadedPaths: Map<String, List<ExportCopy>>,
    downloadHistory: List<DownloadHistoryEntry> = emptyList(),
    onDeleteDownloadHistoryEntry: (String) -> Unit = {},
    onClearDownloadHistory: () -> Unit = {},
    onDeleteExportedFiles: (compressedOnly: Boolean) -> Unit = {},
    onSaveVideoTrimDraft: (String, Long, Long, Long) -> Unit = { _, _, _, _ -> },
    onConsumeVideoTrimDraft: (String) -> Pair<Long, Long>? = { null },
    onClearVideoTrimDraft: (String) -> Unit = {},
    showQueuePane: Boolean,
    onToggleQueuePane: (Boolean) -> Unit,
    themeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    appLanguage: AppLanguage,
    onChangeLanguage: (AppLanguage) -> Unit,
    isSimulatorEnabled: Boolean,
    isBleConnected: Boolean = false,
    gpsClockSyncEnabled: Boolean = true,
    onToggleGpsClockSync: (Boolean) -> Unit = {},
    autoSelectNewMedia: Boolean = false,
    onToggleAutoSelectNewMedia: (Boolean) -> Unit = {},
    showRemoteShutter: Boolean = false,
    onToggleRemoteShutter: (Boolean) -> Unit = {},
    disconnectAfterBgTransfer: Boolean = true,
    onToggleDisconnectAfterBgTransfer: (Boolean) -> Unit = {},
    powerOffOnBgDisconnect: Boolean = false,
    onTogglePowerOffOnBgDisconnect: (Boolean) -> Unit = {},
    autoDisconnectIdleBg: Boolean = true,
    onToggleAutoDisconnectIdleBg: (Boolean) -> Unit = {},
    lastSyncEpochMs: Long? = null,
    onSyncTimeAndGps: () -> Unit = {},
    onToggleSimulator: (Boolean) -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenCameraInfo: () -> Unit = {},
    exportedFileCount: Int = 0,
    onDeleteAllExportedFiles: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()

    OverlayBackHandler(
        overlayNav = overlayNav,
        showQueuePane = showQueuePane,
        onToggleQueuePane = onToggleQueuePane
    )

    // Pre-warm the lightweight overlay header + Settings tree once startup settles so
    // entering and exiting Settings does zero composition/layout/disposal on transition frames.
    var overlayWarmed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(250)
        overlayWarmed = true
        overlayNav.isToolsPrewarmed = true
    }

    val shouldMountHost by remember(overlayNav) {
        derivedStateOf { overlayWarmed || overlayNav.displayedRoute != null }
    }
    if (!shouldMountHost) return

    val maxScrimAlpha = if (lightBackground) 0.28f else 0.36f
    val cardRimColor = if (lightBackground) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.16f)
    val cardLiftColor = if (lightBackground) Color.Transparent else Color.White.copy(alpha = 0.035f)

    // Dimming scrim behind the overlay card; fades out smoothly during transitions.
    OverlayScrim(overlayNav = overlayNav, maxScrimAlpha = maxScrimAlpha)

    SemanticsVisibilityGate(
        key = overlayNav,
        hideSemantics = { overlayNav.displayedRoute == null || overlayNav.isTransitioning },
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { overlayNav.applyToGraphicsLayer(this) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(
                    enabled = overlayNav.displayedRoute != null,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            OverlayTopBarHost(
                overlayNav = overlayNav,
                showQueuePane = showQueuePane,
                onToggleQueuePane = onToggleQueuePane
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                    )
            ) {
                // Keep Settings composed AND laid out off-screen when on Home so Home <-> Settings
                // transitions do zero composition, zero relayout, and zero GC disposal.
                // Freeze live camera/connection updates while Tools is off-screen so Home Connect/Cancel
                // transitions never spend UI-thread time recomposing the hidden 700-line Settings tree.
                val onToolsShutter = remember(activeClient, scope) {
                    { scope.launch { activeClient.triggerShutterCapture() }; Unit }
                }
                val onToolsVideoRec = remember(activeClient, scope) {
                    { scope.launch { activeClient.toggleVideoRecording() }; Unit }
                }
                OverlayToolsSlot(overlayNav = overlayNav) {
                    val isToolsVisible by remember(overlayNav) {
                        derivedStateOf { overlayNav.displayedRoute == AppRoute.TOOLS }
                    }
                    val frozenToolsState = remember { arrayOf<Any>(connectionState, cameraStatus) }
                    if (isToolsVisible) {
                        frozenToolsState[0] = connectionState
                        frozenToolsState[1] = cameraStatus
                    }
                    ToolsScreen(
                        connectionState = frozenToolsState[0] as ConnectionPipelineState,
                        cameraStatus = frozenToolsState[1] as CameraStatus,
                        themeMode = themeMode,
                        onChangeThemeMode = onChangeThemeMode,
                        appLanguage = appLanguage,
                        onChangeLanguage = onChangeLanguage,
                        isSimulatorEnabled = isSimulatorEnabled,
                        onToggleSimulator = onToggleSimulator,
                        isBleConnected = isBleConnected,
                        gpsClockSyncEnabled = gpsClockSyncEnabled,
                        onToggleGpsClockSync = onToggleGpsClockSync,
                        autoSelectNewMedia = autoSelectNewMedia,
                        onToggleAutoSelectNewMedia = onToggleAutoSelectNewMedia,
                        showRemoteShutter = showRemoteShutter,
                        onToggleRemoteShutter = onToggleRemoteShutter,
                        disconnectAfterBgTransfer = disconnectAfterBgTransfer,
                        onToggleDisconnectAfterBgTransfer = onToggleDisconnectAfterBgTransfer,
                        powerOffOnBgDisconnect = powerOffOnBgDisconnect,
                        onTogglePowerOffOnBgDisconnect = onTogglePowerOffOnBgDisconnect,
                        autoDisconnectIdleBg = autoDisconnectIdleBg,
                        onToggleAutoDisconnectIdleBg = onToggleAutoDisconnectIdleBg,
                        lastSyncEpochMs = lastSyncEpochMs,
                        onTriggerShutter = onToolsShutter,
                        onToggleVideoRec = onToolsVideoRec,
                        onSyncTimeAndGps = onSyncTimeAndGps,
                        onOpenDiagnostics = onOpenDiagnostics,
                        onOpenCameraInfo = onOpenCameraInfo,
                        exportedFileCount = exportedFileCount,
                        onDeleteAllExportedFiles = onDeleteAllExportedFiles
                    )
                }

                OverlayDynamicRouteSlot(
                    overlayNav = overlayNav,
                    activeClient = activeClient,
                    connectionState = connectionState,
                    cameraStatus = cameraStatus,
                    mediaItems = mediaItems,
                    transferQueue = transferQueue,
                    transferredKeys = transferredKeys,
                    seenMediaKeys = seenMediaKeys,
                    onMarkMediaSeen = onMarkMediaSeen,
                    autoSelectNewMedia = autoSelectNewMedia,
                    downloadedPaths = downloadedPaths,
                    downloadHistory = downloadHistory,
                    onDeleteDownloadHistoryEntry = onDeleteDownloadHistoryEntry,
                    onClearDownloadHistory = onClearDownloadHistory,
                    onDeleteExportedFiles = onDeleteExportedFiles,
                    onSaveVideoTrimDraft = onSaveVideoTrimDraft,
                    onConsumeVideoTrimDraft = onConsumeVideoTrimDraft,
                    onClearVideoTrimDraft = onClearVideoTrimDraft,
                    showQueuePane = showQueuePane,
                    onToggleQueuePane = onToggleQueuePane
                )
            }
        }

        // Predictive-back subtle card lift + rim isolated in its own sibling draw node so
        // slide transitions never invalidate the overlay content draw list.
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val rimAlpha = overlayNav.cardRimAlpha()
                    if (rimAlpha > 0.001f) {
                        if (cardLiftColor.alpha > 0f) {
                            drawRect(cardLiftColor.copy(alpha = cardLiftColor.alpha * rimAlpha))
                        }
                        val strokePx = 1.dp.toPx()
                        val halfStroke = strokePx / 2f
                        val cornerPx = PredictiveBackCardCornerRadius.toPx()
                        drawRoundRect(
                            color = cardRimColor.copy(alpha = cardRimColor.alpha * rimAlpha),
                            topLeft = Offset(halfStroke, halfStroke),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                            style = Stroke(width = strokePx)
                        )
                    }
                }
        )
    }
}

@Composable
private fun OverlayTopBar(
    title: String,
    openTransfers: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CrispIconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (openTransfers != null) {
            TextButton(onClick = openTransfers) {
                Icon(Icons.Outlined.Download, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(LocalStrings.current.transfersTitle)
            }
        }
    }
}
