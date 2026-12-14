package com.panafixed.gh5.ui.screens

import com.panafixed.gh5.protocol.currentEpochMillis

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.CameraStatus
import com.panafixed.gh5.protocol.ConnectionPhase
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.protocol.BleDiscoveredCamera
import com.panafixed.gh5.protocol.SavedCameraProfile
import com.panafixed.gh5.protocol.TransferStatus
import com.panafixed.gh5.protocol.TransferTask
import com.panafixed.gh5.ui.components.CameraPickerDialog
import com.panafixed.gh5.ui.components.ConnectionProgressState
import com.panafixed.gh5.ui.components.ConnectionWizardDialog
import com.panafixed.gh5.ui.components.LocalConnectionProgress
import com.panafixed.gh5.ui.components.hint
import com.panafixed.gh5.ui.components.initialEtaSeconds
import com.panafixed.gh5.ui.components.CrispIconButton
import com.panafixed.gh5.ui.components.Gh5HeroGraphic
import com.panafixed.gh5.ui.components.Gh5PowerSwitchGraphic
import com.panafixed.gh5.ui.components.TeslaDialog
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import com.panafixed.gh5.ui.theme.LocalStrings
import com.panafixed.gh5.ui.theme.OverlayStandardEasing
import com.panafixed.gh5.ui.theme.SwedishStrings
import com.panafixed.gh5.ui.theme.motionTween
import com.panafixed.gh5.ui.theme.panelEnter
import com.panafixed.gh5.ui.theme.panelExit

@Composable
fun TeslaHomeScreen(
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    transferQueue: List<TransferTask>,
    savedCameras: List<SavedCameraProfile> = emptyList(),
    activeCamera: SavedCameraProfile? = null,
    isBleConnected: Boolean = false,
    isBlePrewarming: Boolean = false,
    isConnectingBleOnly: Boolean = false,
    isSimulatorEnabled: Boolean,
    disconnectCooldownSec: Int = 0,
    disconnectCooldownIsPowerOff: Boolean = false,
    onSelectSavedCamera: (SavedCameraProfile) -> Unit = {},
    onRenameSavedCamera: (String, String) -> Unit = { _, _ -> },
    onDeleteSavedCamera: (String) -> Unit = {},
    onToggleSimulator: (Boolean) -> Unit,
    onConnectDirectIp: (String) -> Unit,
    onConnectSoftAp: (ssid: String, password: String) -> Unit,
    hasBlePermissions: () -> Boolean = { false },
    onRequestBlePermissions: ((Boolean) -> Unit) -> Unit = { it(false) },
    onScanBleCameras: (suspend ((List<BleDiscoveredCamera>) -> Unit) -> Unit)? = null,
    onConnectBle: (BleDiscoveredCamera) -> Unit = {},
    showRemoteShutter: Boolean = false,
    onConnectBleOnly: () -> Unit = {},
    onDisconnect: () -> Unit,
    onPowerOffCamera: () -> Unit = {},
    onOpenGallery: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLiveView: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onExportLogReport: () -> Unit = {},
    onOpenCameraInfo: () -> Unit = {},
    onQuickShutter: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val s = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    var wasConnectedForHaptic by remember { mutableStateOf(connectionState.isConnected) }
    LaunchedEffect(connectionState.isConnected) {
        if (!wasConnectedForHaptic && connectionState.isConnected) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        wasConnectedForHaptic = connectionState.isConnected
    }
    val isDisconnectCooldown = disconnectCooldownSec > 0 && !connectionState.isConnected && !connectionState.isBusy
    var showWifiSetupDialog by remember { mutableStateOf(false) }
    var showShutterDialog by remember { mutableStateOf(false) }
    var showLiveViewUnavailableDialog by remember { mutableStateOf(false) }
    var pendingShutterAfterBle by remember { mutableStateOf(false) }
    var showFullErrorDialog by remember { mutableStateOf(false) }
    var showWizardDialog by remember { mutableStateOf(false) }
    var showDisconnectDialog by remember { mutableStateOf(false) }
    LaunchedEffect(connectionState.isConnected) {
        if (!connectionState.isConnected) showDisconnectDialog = false
    }

    LaunchedEffect(showRemoteShutter) {
        if (!showRemoteShutter) {
            pendingShutterAfterBle = false
            showShutterDialog = false
        }
    }
    LaunchedEffect(isBleConnected) {
        if (isBleConnected && pendingShutterAfterBle) {
            pendingShutterAfterBle = false
            showShutterDialog = true
        }
    }
    var wasConnectingBleOnly by remember { mutableStateOf(false) }
    LaunchedEffect(isConnectingBleOnly) {
        if (isConnectingBleOnly) {
            wasConnectingBleOnly = true
        } else if (wasConnectingBleOnly) {
            wasConnectingBleOnly = false
            delay(500)
            if (!isBleConnected) {
                pendingShutterAfterBle = false
            }
        }
    }
    var showCameraPicker by remember { mutableStateOf(false) }

    val activeDownload = transferQueue.firstOrNull {
        it.status == TransferStatus.DOWNLOADING || it.processing
    }
    val completedCount = transferQueue.count { it.status == TransferStatus.COMPLETED }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist Tesla Header: Device Name + compact battery/status on left, clean icons on right
            Row(
                modifier = Modifier.fillMaxWidth().animateContentSize(tween(240)),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val isFirstRunBlank = activeCamera == null &&
                        !connectionState.isConnected &&
                        !connectionState.isSimulator &&
                        !connectionState.isBusy &&
                        connectionState.phase != ConnectionPhase.ERROR
                    val headerTitle = when {
                        isFirstRunBlank -> s.appName
                        activeCamera != null -> activeCamera.displayName
                        connectionState.isConnected && cameraStatus.modelName.isNotBlank() -> cameraStatus.modelName
                        connectionState.isSimulator -> "DC-GH5 (Demo)"
                        else -> s.defaultCameraTitle
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isFirstRunBlank) { showCameraPicker = true }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!isFirstRunBlank) {
                            Icon(
                                imageVector = Icons.Outlined.ExpandMore,
                                contentDescription = s.savedCamerasTitle,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (connectionState.isSimulator) {
                            Surface(
                                color = semantic.demoContainer,
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "DEMO",
                                    color = semantic.onDemoContainer,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Compact battery / status line directly below title
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val dotColorState = animateColorAsState(
                            targetValue = when {
                                cameraStatus.isRecording -> semantic.recording
                                connectionState.isConnected -> semantic.ready
                                connectionState.isBusy -> MaterialTheme.colorScheme.primary
                                connectionState.phase == ConnectionPhase.ERROR -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outline
                            },
                            animationSpec = motionTween(),
                            label = "Camera status"
                        )

                        if (connectionState.isConnected) {
                            val batteryTint = when {
                                cameraStatus.isRecording -> semantic.recording
                                cameraStatus.batteryBars <= 1 -> MaterialTheme.colorScheme.error
                                else -> semantic.ready
                            }
                            val maxBars = cameraStatus.batteryMax.coerceIn(1, 5)
                            val filledBars = cameraStatus.batteryBars.coerceIn(0, maxBars)
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .border(1.dp, batteryTint.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
                                        .padding(2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(1.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(maxBars) { idx ->
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(0.5.dp))
                                                .background(
                                                    if (idx < filledBars) batteryTint
                                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                                )
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(topEnd = 1.dp, bottomEnd = 1.dp))
                                        .background(batteryTint.copy(alpha = 0.85f))
                                )
                            }
                            val wifiMode = when {
                                connectionState.isSimulator -> s.demoMode
                                connectionState.cameraIp == "192.168.54.1" -> s.statusViaCameraWifi
                                else -> s.statusViaSameWifi
                            }
                            val transport = if (isBleConnected && !connectionState.isSimulator) {
                                "${s.statusViaBluetooth} · $wifiMode"
                            } else {
                                wifiMode
                            }
                            val statusText = if (connectionState.isSimulator) {
                                transport
                            } else {
                                s.connectedTo(transport)
                            }
                            val connectedLabel = if (cameraStatus.isRecording) {
                                "REC ${cameraStatus.recordingElapsedSec}s · $statusText"
                            } else {
                                statusText
                            }
                            Text(
                                text = connectedLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            val showBlePrewarmIndicator = !isDisconnectCooldown &&
                                connectionState.phase == ConnectionPhase.IDLE &&
                                !isBleConnected &&
                                isBlePrewarming
                            val bleDotColor = MaterialTheme.colorScheme.primary
                            if (showBlePrewarmIndicator) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(11.dp),
                                    strokeWidth = 1.5.dp,
                                    color = bleDotColor
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .drawBehind {
                                            drawCircle(if (isBleConnected) bleDotColor else dotColorState.value)
                                        }
                                )
                            }
                            val lastSeen = activeCamera?.lastConnectedEpochMs?.takeIf { it > 0L }?.let { ts ->
                                val diffMin = ((currentEpochMillis() - ts).coerceAtLeast(0L)) / 60_000L
                                when {
                                    diffMin < 1L -> s.justNow
                                    diffMin < 60L -> s.minsAgo(diffMin)
                                    diffMin < 1_440L -> s.hoursAgo(diffMin / 60L)
                                    else -> s.daysAgo(diffMin / 1_440L)
                                }
                            }
                            val phaseText = if (isDisconnectCooldown) {
                                if (disconnectCooldownIsPowerOff) {
                                    s.cameraPoweringDown(disconnectCooldownSec)
                                } else {
                                    s.cameraDisconnecting(disconnectCooldownSec)
                                }
                            } else {
                                when (connectionState.phase) {
                                    ConnectionPhase.IDLE -> when {
                                        isBleConnected -> s.connectedTo(s.statusViaBluetooth)
                                        isBlePrewarming -> s.connectingBluetoothOnly
                                        lastSeen != null -> s.lastConnected(lastSeen)
                                        else -> s.offline
                                    }
                                    ConnectionPhase.BLE_SCANNING -> s.phaseBleScanning
                                    ConnectionPhase.BLE_CONNECTING -> s.phaseBleConnecting
                                    ConnectionPhase.BLE_WAKING -> s.phaseBleWaking
                                    ConnectionPhase.BLE_DISCOVERING -> s.phaseBleDiscovering
                                    ConnectionPhase.BLE_AUTHENTICATING -> s.home.phaseBleAuthenticating
                                    ConnectionPhase.BLE_HANDOVER -> s.phaseBleHandover
                                    ConnectionPhase.WIFI_WAITING_BEACON -> s.home.phaseWifiWaitingBeacon
                                    ConnectionPhase.WIFI_FALLBACK -> s.phaseWifiFallback
                                    ConnectionPhase.WIFI_CONNECTING -> s.phaseWifiConnecting
                                    ConnectionPhase.WIFI_WAITING_IP -> s.phaseWifiWaitingIp
                                    ConnectionPhase.SSDP_DISCOVERING -> s.phaseSsdpDiscovering
                                    ConnectionPhase.SESSION_AUTH -> s.phaseSessionAuth
                                    ConnectionPhase.SYNCING_STATE -> s.phaseSyncingState
                                    ConnectionPhase.READY -> s.ready
                                    ConnectionPhase.ERROR -> s.connectionError
                                }
                            }
                            Text(
                                text = if (connectionState.isBusy) {
                                    "${connectionState.phase.stepIndex}/${connectionState.phase.totalSteps} · $phaseText"
                                } else phaseText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (!isDisconnectCooldown && connectionState.phase == ConnectionPhase.ERROR) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val signalBars = cameraStatus.signalBars
                    if (connectionState.isConnected && signalBars != null) {
                        SignalQualityBadge(
                            bars = signalBars,
                            rssiDbm = cameraStatus.wifiRssiDbm,
                            pingMs = cameraStatus.pingMs
                        )
                    }

                    val remainPhotos = cameraStatus.slot1RemainShots
                    val remainVideoSec = cameraStatus.remainVideoSec ?: 0
                    val slotModeLabel = when (cameraStatus.slotFunction?.lowercase()) {
                        "relay1_2", "relay2_1" -> s.slotModeRelay
                        "simul" -> s.slotModeBackup
                        "allot" -> s.slotModeSplit
                        else -> null
                    }
                    val lensLabel = cameraStatus.lensInfo?.trim()?.takeIf { it.isNotEmpty() }
                    val isSwedish = s === SwedishStrings
                    val infoParts = buildList {
                        if (remainPhotos > 0) add(s.sdRemainingPhotos(remainPhotos))
                        if (remainVideoSec > 0) {
                            add(s.sdRemainingVideo(formatRemainVideo(remainVideoSec, isSwedish)))
                        }
                        if (slotModeLabel != null) add(slotModeLabel)
                        if (lensLabel != null) add(lensLabel)
                    }
                    if (connectionState.isConnected && infoParts.isNotEmpty()) {
                        val hasSdInfo = remainPhotos > 0 || remainVideoSec > 0 || slotModeLabel != null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (hasSdInfo) Icons.Outlined.SdCard else Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = infoParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (connectionState.isConnected) {
                        val activeWarnings = buildList {
                            if (cameraStatus.isTemperatureHigh) add(s.cameraOverheatingWarning to true)
                            if (cameraStatus.slot1Full) add(s.sdCardFullWarning(1) to true)
                            if (cameraStatus.slot2Full) add(s.sdCardFullWarning(2) to true)
                            if (cameraStatus.slot1WriteLocked) add(s.sdCardLockedWarning(1) to false)
                            if (cameraStatus.slot2WriteLocked) add(s.sdCardLockedWarning(2) to false)
                        }
                        if (activeWarnings.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                activeWarnings.forEach { (warningText, isCritical) ->
                                    val accentColor = if (isCritical) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        Color(0xFFFFB020)
                                    }
                                    val containerColor = if (isCritical) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                                    } else {
                                        accentColor.copy(alpha = 0.16f)
                                    }
                                    val contentColor = if (isCritical) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        accentColor
                                    }
                                    Surface(
                                        color = containerColor,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.45f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.WarningAmber,
                                                contentDescription = null,
                                                tint = contentColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = warningText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = contentColor,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CrispIconButton(onClick = onOpenDiagnostics) {
                        Icon(
                            imageVector = Icons.Outlined.Terminal,
                            contentDescription = s.diagnostics,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    CrispIconButton(onClick = onOpenTools) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = s.settingsTitle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            val canConnect = !connectionState.isConnected && !connectionState.isBusy &&
                !isDisconnectCooldown && !isConnectingBleOnly
            val connectCamera: () -> Unit = {
                when {
                    activeCamera == null -> showWizardDialog = true
                    activeCamera.ssid.isNotBlank() -> onConnectSoftAp(activeCamera.ssid, activeCamera.password)
                    activeCamera.lastIp.isNotBlank() -> onConnectDirectIp(activeCamera.lastIp)
                    else -> showWifiSetupDialog = true
                }
            }
            val isFirstRunBlank = activeCamera == null &&
                !connectionState.isConnected &&
                !connectionState.isSimulator

            if (isFirstRunBlank) {
                Spacer(Modifier.weight(1f))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = s.home.connect,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp)
                            .clickable(enabled = canConnect, role = Role.Button, onClick = connectCamera)
                            .padding(4.dp)
                    )
                    Text(
                        text = s.addFirstCameraTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = s.addFirstCameraDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
                // Studio-lit Hero Centerpiece
                Gh5HeroGraphic(
                    connectionState = connectionState,
                    isRecording = cameraStatus.isRecording,
                    modifier = Modifier.widthIn(max = 242.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .semantics {
                            contentDescription = if (connectionState.isConnected) s.cameraInfoTitle else s.home.connect
                        }
                        .clickable(
                            enabled = connectionState.isConnected || canConnect,
                            role = Role.Button,
                            onClick = if (connectionState.isConnected) onOpenCameraInfo else connectCamera
                        )
                )
            }
            Spacer(Modifier.height(16.dp))
            // Keep the progress reveal and lower content synchronized via pure GraphicsLayer
            // translation so 90Hz/120Hz Connect/Cancel transitions do zero per-frame recomposition,
            // zero per-frame relayout, and zero accessibility bounds thrashing.
            val isBusy = connectionState.isBusy
            var finishingReady by remember { mutableStateOf(false) }
            var wasBusyForDrawer by remember { mutableStateOf(isBusy) }
            LaunchedEffect(connectionState.phase) {
                if (wasBusyForDrawer && connectionState.phase == ConnectionPhase.READY) {
                    finishingReady = true
                    delay(320L)
                    finishingReady = false
                } else if (!isBusy) {
                    finishingReady = false
                }
                wasBusyForDrawer = isBusy
            }
            val showProgressDrawer = isBusy || finishingReady
            val expandAnim = remember { Animatable(if (showProgressDrawer) 1f else 0f) }
            LaunchedEffect(showProgressDrawer) {
                val target = if (showProgressDrawer) 1f else 0f
                if (expandAnim.value != target) {
                    expandAnim.animateTo(
                        targetValue = target,
                        animationSpec = tween(260, easing = OverlayStandardEasing)
                    )
                }
            }
            val expandProgressState = remember(expandAnim) { expandAnim.asState() }

            LaunchedEffect(connectionState.phase) {
                if (showWizardDialog && connectionState.phase == ConnectionPhase.READY) {
                    delay(550)
                    showWizardDialog = false
                }
            }

            ConnectionRevealLayout(
                isExpanded = showProgressDrawer,
                expandProgress = expandProgressState,
                progressContent = {
                    ConnectionProgressPanel(
                        phase = connectionState.phase,
                        isBusy = showProgressDrawer,
                        onDisconnect = onDisconnect
                    )
                },
                lowerContent = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = !connectionState.isConnected,
                            enter = panelEnter,
                            exit = panelExit
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ConnectCancelButton(
                                    isBusy = isBusy,
                                    enabled = isBusy || canConnect,
                                    busyProgress = expandProgressState,
                                    connectLabel = s.home.connect,
                                    cancelLabel = s.cancel,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (isBusy) onDisconnect() else connectCamera()
                                    }
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                        }

                        val showErrorBanner = connectionState.phase == ConnectionPhase.ERROR && !isDisconnectCooldown
                        var lastErrorText by remember { mutableStateOf("") }
                        val currentErrorText = if (showErrorBanner) {
                            connectionState.errorReason?.let {
                                com.panafixed.gh5.ui.theme.localizeErrorMessage(it, s)
                            } ?: s.tapToRetry
                        } else null
                        if (currentErrorText != null) SideEffect { lastErrorText = currentErrorText }
                        AnimatedVisibility(
                            visible = showErrorBanner,
                            enter = panelEnter,
                            exit = panelExit
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = { showFullErrorDialog = true },
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = currentErrorText ?: lastErrorText,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        val showDisconnectAction = connectionState.isConnected || (isBleConnected && !connectionState.isBusy)
                        var lastDisconnectLabel by remember { mutableStateOf(s.disconnect) }
                        val currentDisconnectLabel = if (showDisconnectAction) {
                            if (connectionState.isConnected) s.disconnect else "${s.disconnect} Bluetooth"
                        } else null
                        if (currentDisconnectLabel != null) SideEffect { lastDisconnectLabel = currentDisconnectLabel }
                        AnimatedVisibility(
                            visible = showDisconnectAction,
                            enter = panelEnter,
                            exit = panelExit
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        if (connectionState.isConnected && !connectionState.isSimulator) {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showDisconnectDialog = true
                                        } else {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onDisconnect()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Outlined.PowerSettingsNew, null)
                                    Spacer(Modifier.width(10.dp))
                                    Text(currentDisconnectLabel ?: lastDisconnectLabel)
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }

                        val showShutterAction = showRemoteShutter && !isFirstRunBlank && !connectionState.isBusy &&
                            (connectionState.isConnected || isBleConnected || activeCamera?.bleMac?.isNotBlank() == true)
                        AnimatedVisibility(
                            visible = showShutterAction,
                            enter = panelEnter,
                            exit = panelExit
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = {
                                        if (connectionState.isConnected || isBleConnected) showShutterDialog = true
                                        else {
                                            pendingShutterAfterBle = true
                                            onConnectBleOnly()
                                        }
                                    },
                                    enabled = !isConnectingBleOnly && !isDisconnectCooldown,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Outlined.RadioButtonChecked, null)
                                    Spacer(Modifier.width(10.dp))
                                    Text(when {
                                        isConnectingBleOnly -> s.connectingBluetoothOnly
                                        connectionState.isConnected -> s.shutter
                                        else -> s.home.shutterBluetooth
                                    })
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                        }

                        AnimatedVisibility(visible = activeDownload != null, enter = panelEnter, exit = panelExit) {
                            var lastBanner by remember { mutableStateOf<TransferBannerData?>(null) }
                            val banner = activeDownload?.let { TransferBannerData(it, completedCount + 1, transferQueue.size) }
                            if (banner != null) SideEffect { lastBanner = banner }
                            (banner ?: lastBanner)?.let { data ->
                                TransferBanner(data, onOpenQueue)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        TeslaMenuRow(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = s.home.photos,
                            onClick = onOpenGallery
                        )
                        val pendingTransfers = transferQueue.count {
                            it.status == TransferStatus.QUEUED || it.status == TransferStatus.DOWNLOADING || it.processing
                        }
                        val transfersRowTitle = when {
                            activeDownload?.status == TransferStatus.COMPRESSING ->
                                "${s.transfersTitle} · ${s.compressingWithPreset(activeDownload.exportPreset.shortLabel)}"
                            activeDownload?.status == TransferStatus.SAVING ->
                                "${s.transfersTitle} · ${s.home.saving}"
                            pendingTransfers > 0 ->
                                "${s.transfersTitle} · ${s.home.downloadingCount} ($pendingTransfers)"
                            completedCount > 0 && completedCount == transferQueue.size ->
                                "${s.transfersTitle} · ${s.savedOfTotal(completedCount, transferQueue.size)}"
                            else -> s.transfersTitle
                        }
                        TeslaMenuRow(
                            icon = Icons.Outlined.Download,
                            title = transfersRowTitle,
                            trailingBadge = pendingTransfers.takeIf { it > 0 }?.toString(),
                            onClick = onOpenQueue
                        )
                        if (!isFirstRunBlank) {
                            TeslaMenuRow(
                                icon = Icons.Outlined.CameraAlt,
                                title = s.liveView,
                                onClick = {
                                    if (connectionState.isBusy || (connectionState.isConnected && cameraStatus.canLiveView)) onOpenLiveView()
                                    else showLiveViewUnavailableDialog = true
                                }
                            )
                            TeslaMenuRow(
                                icon = Icons.Outlined.Info,
                                title = s.cameraInfoTitle,
                                onClick = onOpenCameraInfo
                            )
                            TeslaMenuRow(
                                icon = Icons.Outlined.Add,
                                title = s.addCamera,
                                onClick = { showWizardDialog = true }
                            )
                        }
                        com.panafixed.gh5.ui.components.ExportFolders { openFolders ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            TextButton(
                                onClick = openFolders,
                                modifier = Modifier.align(Alignment.Start).heightIn(min = 48.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp)
                            ) {
                                val tint = MaterialTheme.colorScheme.onSurfaceVariant
                                Icon(Icons.Outlined.FolderOpen, null, Modifier.size(18.dp), tint = tint)
                                Spacer(Modifier.width(10.dp))
                                Text(s.home.folders, style = MaterialTheme.typography.labelLarge, color = tint)
                            }
                        }
                    }
                }
            )
            if (isFirstRunBlank) Spacer(Modifier.weight(1.2f))
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showDisconnectDialog && connectionState.isConnected && !connectionState.isSimulator) {
        TeslaDialog(
            title = s.home.disconnectDialogTitle,
            onDismiss = { showDisconnectDialog = false }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = s.home.disconnectDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Gh5PowerSwitchGraphic(
                    offAction = {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showDisconnectDialog = false
                                onPowerOffCamera()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.home.disconnectAndPowerOff, textAlign = TextAlign.Center)
                        }
                    },
                    onAction = {
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                showDisconnectDialog = false
                                onDisconnect()
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(s.home.disconnectOnly, textAlign = TextAlign.Center)
                        }
                    }
                )
            }
        }
    }

    if (showShutterDialog && showRemoteShutter) {
        TeslaDialog(
            title = s.shutter,
            onDismiss = { showShutterDialog = false }
        ) {
            val shutterTransport = if (connectionState.isConnected) {
                s.statusViaCameraWifi
            } else {
                s.statusViaBluetooth
            }
            Text(
                text = shutterTransport.replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onQuickShutter()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = s.shot,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showFullErrorDialog && connectionState.phase == ConnectionPhase.ERROR) {
        val fullError = connectionState.errorReason?.let { com.panafixed.gh5.ui.theme.localizeErrorMessage(it, s) }
            ?: s.tapToRetry
        TeslaDialog(
            title = s.connectionError,
            onDismiss = { showFullErrorDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showFullErrorDialog = false },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.dismiss)
                }
                if (activeCamera != null) {
                    Button(
                        onClick = {
                            showFullErrorDialog = false
                            when {
                                activeCamera.ssid.isNotBlank() ->
                                    onConnectSoftAp(activeCamera.ssid, activeCamera.password)
                                activeCamera.lastIp.isNotBlank() ->
                                    onConnectDirectIp(activeCamera.lastIp)
                                else -> showWizardDialog = true
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.connect)
                    }
                }
            }
        ) {
            Text(
                text = fullError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExportLogReport()
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(s.home.exportLogReport)
            }
        }
    }

    if (showLiveViewUnavailableDialog) {
        TeslaDialog(
            title = s.liveViewUnavailableTitle,
            onDismiss = { showLiveViewUnavailableDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showLiveViewUnavailableDialog = false },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.dismiss, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (!connectionState.isConnected) {
                    Button(
                        onClick = {
                            showLiveViewUnavailableDialog = false
                            when {
                                activeCamera != null && activeCamera.ssid.isNotBlank() ->
                                    onConnectSoftAp(activeCamera.ssid, activeCamera.password)
                                activeCamera != null && activeCamera.lastIp.isNotBlank() ->
                                    onConnectDirectIp(activeCamera.lastIp)
                                else -> showWifiSetupDialog = true
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.connectWifi, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        ) {
            Text(
                text = if (!connectionState.isConnected) s.liveViewNotConnectedDesc else s.liveViewPowerOffDesc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showCameraPicker) {
        CameraPickerDialog(
            cameras = savedCameras,
            activeCameraId = activeCamera?.id,
            onSelectCamera = onSelectSavedCamera,
            onRenameCamera = onRenameSavedCamera,
            onDeleteCamera = onDeleteSavedCamera,
            onAddCamera = {
                showCameraPicker = false
                showWizardDialog = true
            },
            onDismiss = { showCameraPicker = false }
        )
    }

    if (showWizardDialog) {
        val timing = LocalConnectionProgress.current
        ConnectionWizardDialog(
            connectionState = connectionState,
            estimatedProgress = timing.overall,
            stepProgress = timing.step,
            detectedCameraName = activeCamera?.modelName?.ifBlank { connectionState.cameraName }
                ?: connectionState.cameraName,
            onFinishWithName = { chosenName ->
                val targetCam = activeCamera
                if (targetCam != null && chosenName.isNotBlank()) {
                    onRenameSavedCamera(targetCam.id, chosenName)
                }
                showWizardDialog = false
            },
            onDismiss = { showWizardDialog = false },
            onCancelConnection = onDisconnect,
            onConnectSoftAp = { ssid, pass ->
                onConnectSoftAp(ssid, pass)
            },
            onConnectDirectIp = { ip ->
                onConnectDirectIp(ip)
            },
            hasBlePermissions = hasBlePermissions,
            onRequestBlePermissions = onRequestBlePermissions,
            onScanBleCameras = onScanBleCameras,
            onConnectBle = { cam ->
                onConnectBle(cam)
            }
        )
    }

    if (showWifiSetupDialog) {
        WifiConnectDialog(
            onDismiss = { showWifiSetupDialog = false },
            onOpenWizard = {
                showWifiSetupDialog = false
                showWizardDialog = true
            },
            onConnectSoftAp = { ssid, pass ->
                showWifiSetupDialog = false
                onConnectSoftAp(ssid, pass)
            },
            onConnectDirectIp = { ip ->
                showWifiSetupDialog = false
                onConnectDirectIp(ip)
            }
        )
    }
}

private data class TransferBannerData(val task: TransferTask, val position: Int, val total: Int)

private class FrozenProgressSnapshot {
    var phase: ConnectionPhase = ConnectionPhase.BLE_SCANNING
    var hint: String = ""
    var etaSeconds: Long? = null
    var step: Float = 0f
    var overall: Float = 0f
}

/**
 * Slides the connection progress block out from under the hero graphic while translating
 * the action buttons and menu below in lockstep via GraphicsLayer — zero per-frame layout,
 * zero recomposition, zero empty gap above the sliding button, and zero accessibility churn.
 */
@Composable
private fun ConnectionRevealLayout(
    isExpanded: Boolean,
    expandProgress: State<Float>,
    progressContent: @Composable () -> Unit,
    lowerContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasExpandedProgress by remember(expandProgress) {
        derivedStateOf { expandProgress.value > 0.001f }
    }
    val showSlot = isExpanded || hasExpandedProgress
    Layout(
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (!isExpanded) Modifier.clearAndSetSemantics {} else Modifier)
            ) {
                progressContent()
            }
            Box(modifier = Modifier.fillMaxWidth()) {
                lowerContent()
            }
        },
        modifier = modifier.fillMaxWidth().clipToBounds()
    ) { measurables, constraints ->
        val childConstraints = constraints.copy(minHeight = 0)
        val progressPlaceable = measurables[0].measure(childConstraints)
        val lowerPlaceable = measurables[1].measure(childConstraints)
        val width = maxOf(progressPlaceable.width, lowerPlaceable.width)
        if (!showSlot) {
            layout(width, maxOf(constraints.minHeight, lowerPlaceable.height)) {
                lowerPlaceable.placeWithLayer(0, 0) {
                    translationY = 0f
                }
            }
        } else {
            val h = progressPlaceable.height
            layout(width, maxOf(constraints.minHeight, h + lowerPlaceable.height)) {
                progressPlaceable.placeWithLayer(0, 0) {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    translationY = -(1f - p) * h
                    alpha = (p * 1.6f).coerceIn(0f, 1f)
                }
                lowerPlaceable.placeWithLayer(0, h) {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    translationY = -(1f - p) * h
                }
            }
        }
    }
}

@Composable
private fun ConnectionProgressPanel(
    phase: ConnectionPhase,
    isBusy: Boolean,
    onDisconnect: () -> Unit
) {
    val progress = LocalConnectionProgress.current
    val frozen = remember { FrozenProgressSnapshot() }
    if (isBusy) {
        frozen.phase = phase
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ConnectionPhaseHintRow(
            phase = if (isBusy) phase else frozen.phase,
            isBusy = isBusy,
            progress = progress,
            frozen = frozen
        )
        LinearProgressIndicator(
            progress = {
                if (isBusy) {
                    progress.step.also { frozen.step = it }
                } else {
                    frozen.step
                }
            },
            modifier = Modifier.fillMaxWidth().height(3.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        LinearProgressIndicator(
            progress = {
                if (isBusy) {
                    progress.overall.also { frozen.overall = it }
                } else {
                    frozen.overall
                }
            },
            modifier = Modifier.fillMaxWidth().height(4.dp),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        if (isBusy && phase != ConnectionPhase.READY) {
            Text(
                text = LocalStrings.current.home.connectingBgHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                maxLines = 2
            )
        }
        ConnectionSlowWarningBanner(
            isBusy = isBusy,
            progress = progress,
            onDisconnect = onDisconnect
        )
    }
}

@Composable
private fun ConnectionPhaseHintRow(
    phase: ConnectionPhase,
    isBusy: Boolean,
    progress: ConnectionProgressState,
    frozen: FrozenProgressSnapshot
) {
    val s = LocalStrings.current
    val seconds = if (isBusy) progress.seconds else 0L
    val phaseHint = if (isBusy) {
        phase.hint(s, seconds).also { frozen.hint = it }
    } else {
        frozen.hint.ifEmpty { phase.hint(s, 0L) }
    }
    val etaSeconds = if (isBusy) {
        (progress.etaSeconds ?: if (!progress.isSlowWarning) phase.initialEtaSeconds() else null)
            .also { frozen.etaSeconds = it }
    } else {
        frozen.etaSeconds
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = phaseHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        etaSeconds?.let { eta ->
            Text(
                text = "~${eta} s",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ConnectionSlowWarningBanner(
    isBusy: Boolean,
    progress: ConnectionProgressState,
    onDisconnect: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val s = LocalStrings.current
    AnimatedVisibility(
        visible = isBusy && progress.isSlowWarning,
        enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
        exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing)) + fadeOut(tween(150))
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = s.home.connectionSlowWarning,
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.warning,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onDisconnect,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = s.home.stopTrying,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/**
 * Primary Connect / Cancel button that interpolates its background color in Draw phase
 * and crossfades pre-laid-out Connect/Cancel labels in GraphicsLayer phase — zero per-frame
 * recomposition, zero layout resizing, and zero label clipping.
 */
@Composable
private fun ConnectCancelButton(
    isBusy: Boolean,
    enabled: Boolean,
    busyProgress: State<Float>,
    connectLabel: String,
    cancelLabel: String,
    onClick: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val errorColor = MaterialTheme.colorScheme.error
    val onErrorColor = MaterialTheme.colorScheme.onError
    val disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                val p = busyProgress.value.coerceIn(0f, 1f)
                val bg = if (!enabled) disabledContainerColor else lerp(primaryColor, errorColor, p)
                drawRect(bg)
            }
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(ButtonDefaults.ContentPadding),
        contentAlignment = Alignment.Center
    ) {
        val idleContentColor = if (enabled) onPrimaryColor else disabledContentColor
        CompositionLocalProvider(LocalContentColor provides idleContentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .then(if (isBusy) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        val p = busyProgress.value.coerceIn(0f, 1f)
                        alpha = (1f - p * 2f).coerceIn(0f, 1f)
                    }
            ) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = connectLabel,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
        CompositionLocalProvider(LocalContentColor provides onErrorColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .then(if (!isBusy) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        val p = busyProgress.value.coerceIn(0f, 1f)
                        alpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                    }
            ) {
                Icon(Icons.Outlined.PowerSettingsNew, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = cancelLabel,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun formatRemainVideo(sec: Int, isSwedish: Boolean): String {
    val totalMin = (sec / 60).coerceAtLeast(1)
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) {
        val hUnit = if (isSwedish) "t" else "h"
        if (m > 0) "${h}${hUnit} ${m}m" else "${h}${hUnit}"
    } else {
        "${m}m"
    }
}

@Composable
private fun SignalQualityBadge(
    bars: Int,
    rssiDbm: Int?,
    pingMs: Long?
) {
    val semantic = LocalSemanticColors.current
    val s = LocalStrings.current
    val filledBars = bars.coerceIn(0, 4)
    var animatedTargetBars by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(filledBars) {
        animatedTargetBars = filledBars.toFloat()
    }
    val animatedFill by animateFloatAsState(
        targetValue = animatedTargetBars,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "Signal quality bar fill"
    )
    val targetColor = when {
        filledBars >= 4 -> Color(0xFF34C759)
        filledBars == 3 -> semantic.ready
        filledBars == 2 -> Color(0xFFFFB020)
        else -> semantic.recording
    }
    val activeColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 360),
        label = "Signal quality color"
    )
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val label = when {
        filledBars >= 4 -> s.signalExcellent
        filledBars == 3 -> s.signalGood
        filledBars == 2 -> s.signalFair
        else -> s.signalWeak
    }
    val metricSuffix = buildList {
        if (rssiDbm != null) add("$rssiDbm dBm")
        if (pingMs != null) add("$pingMs ms")
    }.joinToString(" · ")
    val barHeights = listOf(4.dp, 6.5.dp, 9.dp, 11.5.dp)
    val barShape = RoundedCornerShape(1.5.dp)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                barHeights.forEachIndexed { index, barHeight ->
                    val fill = (animatedFill - index).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(barHeight)
                            .clip(barShape)
                            .background(inactiveColor),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (fill > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeight * fill)
                                    .clip(barShape)
                                    .background(activeColor)
                            )
                        }
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = activeColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
            if (metricSuffix.isNotEmpty()) {
                Text(
                    text = "· $metricSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TransferBanner(data: TransferBannerData, onOpenQueue: () -> Unit) {
    val (task, position, total) = data
    Surface(
        onClick = onOpenQueue,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$position/$total · ${task.mediaItem.title}",
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (task.status) {
                        TransferStatus.COMPRESSING -> LocalStrings.current.compressingWithPreset(task.exportPreset.shortLabel)
                        TransferStatus.SAVING -> LocalStrings.current.home.saving
                        else -> "${formatBytes(task.speedBytesPerSec)}/s"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val progress by key(task.id) {
                animateFloatAsState(task.progress, motionTween(150), label = "Active download")
            }
            if (task.processing) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp))
            else LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun TeslaMenuRow(
    icon: ImageVector,
    title: String,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!trailingBadge.isNullOrBlank()) {
            Text(
                text = trailingBadge,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun WifiConnectDialog(
    onDismiss: () -> Unit,
    onOpenWizard: () -> Unit,
    onConnectSoftAp: (String, String) -> Unit,
    onConnectDirectIp: (String) -> Unit
) {
    var ssid by remember { mutableStateOf("GH5-") }
    var password by remember { mutableStateOf("") }
    var directIp by remember { mutableStateOf("192.168.54.1") }
    var showAdvanced by remember { mutableStateOf(false) }

    val s = LocalStrings.current
    TeslaDialog(
        title = s.wifiSetup,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = s.wifiAutoExplainer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = ssid,
                onValueChange = { ssid = it },
                label = { Text(s.wifiSsidLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(s.wifiPasswordLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onConnectSoftAp(ssid.trim(), password) },
                enabled = ssid.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text(s.joinCameraWifi)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onOpenWizard) {
                    Text(s.firstTimeSetup)
                }
                TextButton(onClick = { showAdvanced = !showAdvanced }) {
                    Text(s.advanced)
                }
            }

            if (showAdvanced) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                OutlinedTextField(
                    value = directIp,
                    onValueChange = { directIp = it },
                    label = { Text(s.directIpLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onConnectDirectIp(directIp.trim()) },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(s.connect)
                }
            }
        }
    }
}
