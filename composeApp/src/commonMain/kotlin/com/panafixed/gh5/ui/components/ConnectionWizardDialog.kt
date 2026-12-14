package com.panafixed.gh5.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.BleDiscoveredCamera
import com.panafixed.gh5.protocol.ConnectionPhase
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.ui.theme.LocalStrings

@Composable
fun ConnectionWizardDialog(
    connectionState: ConnectionPipelineState = ConnectionPipelineState(),
    estimatedProgress: Float = 0f,
    stepProgress: Float = 0f,
    detectedCameraName: String = "",
    onFinishWithName: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onCancelConnection: () -> Unit = {},
    onConnectSoftAp: (ssid: String, password: String) -> Unit,
    onConnectDirectIp: (ip: String) -> Unit,
    hasBlePermissions: () -> Boolean = { false },
    onRequestBlePermissions: ((Boolean) -> Unit) -> Unit = { it(false) },
    onScanBleCameras: (suspend ((List<BleDiscoveredCamera>) -> Unit) -> Unit)? = null,
    onConnectBle: (BleDiscoveredCamera) -> Unit = {}
) {
    val s = LocalStrings.current
    var step by remember { mutableIntStateOf(1) }
    var useBluetooth by remember { mutableStateOf(true) }
    var ssid by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var blePermissionGranted by remember { mutableStateOf(hasBlePermissions()) }
    var discoveredCameras by remember { mutableStateOf<List<BleDiscoveredCamera>>(emptyList()) }
    var isConnecting by remember { mutableStateOf(false) }
    var isConnectedFinishStep by remember { mutableStateOf(false) }
    var cameraNickname by remember { mutableStateOf("") }
    var nicknameInitialized by remember { mutableStateOf(false) }
    val cameraSteps = if (useBluetooth) s.wizardBluetoothSteps else s.wizardWifiSteps
    val totalSteps = 1 + cameraSteps.size + 1

    LaunchedEffect(connectionState.phase, isConnecting, detectedCameraName) {
        if (isConnecting && connectionState.phase == ConnectionPhase.READY) {
            if (!nicknameInitialized) {
                cameraNickname = detectedCameraName.ifBlank { connectionState.cameraName.ifBlank { s.defaultCameraTitle } }
                nicknameInitialized = true
            }
            isConnectedFinishStep = true
        }
    }

    LaunchedEffect(step, useBluetooth, blePermissionGranted, isConnecting) {
        if (!isConnecting && step == totalSteps && useBluetooth && blePermissionGranted && onScanBleCameras != null) {
            onScanBleCameras { list ->
                discoveredCameras = list
            }
        }
    }

    TeslaDialog(
        title = s.wizardTitle,
        onDismiss = onDismiss,
        headerAction = {
            if (!isConnecting) {
                Text(
                    text = s.wizardStepOf(step, totalSteps),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        },
        footer = {
            if (isConnectedFinishStep) {
                Button(
                    onClick = { onFinishWithName(cameraNickname.trim()) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(s.done)
                }
            } else if (isConnecting) {
                if (connectionState.phase == ConnectionPhase.ERROR) {
                    OutlinedButton(
                        onClick = { isConnecting = false },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.back)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onCancelConnection()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.cancel)
                    }
                }
            } else {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.back)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onCancelConnection()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.cancel)
                    }
                }
                if (step < totalSteps) {
                    Button(
                        onClick = { step += 1 },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(s.next)
                    }
                } else if (!useBluetooth) {
                    Button(
                        onClick = {
                            isConnecting = true
                            if (ssid.isNotBlank()) {
                                onConnectSoftAp(ssid.trim(), password)
                            } else {
                                onConnectDirectIp("192.168.54.1")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(s.wizardDone)
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isConnectedFinishStep) {
                Text(
                    text = s.wizardConnectedTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = cameraNickname,
                    onValueChange = { cameraNickname = it },
                    label = { Text(s.wizardNameCameraLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (useBluetooth) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = s.wizardRemoteWakeupTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = s.wizardRemoteWakeupDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (isConnecting) {
                val phaseLabel = when (connectionState.phase) {
                    ConnectionPhase.IDLE -> s.phaseBleHandover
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
                Text(
                    text = connectionState.cameraName.ifBlank { s.defaultCameraTitle },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (connectionState.phase == ConnectionPhase.ERROR) {
                    Text(
                        text = connectionState.errorReason?.let { com.panafixed.gh5.ui.theme.localizeErrorMessage(it, s) } ?: s.tapToRetry,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    val overallProgress by animateFloatAsState(
                        targetValue = estimatedProgress.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
                        label = "Wizard overall progress"
                    )
                    val currentStepProgress by animateFloatAsState(
                        targetValue = stepProgress.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
                        label = "Wizard step progress"
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { overallProgress },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )
                        LinearProgressIndicator(
                            progress = { currentStepProgress },
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                            strokeCap = StrokeCap.Round
                        )
                    }
                    val timing = LocalConnectionProgress.current
                    if (connectionState.isBusy) {
                        val phaseHint = connectionState.phase.hint(s, timing.seconds)
                        Text(
                            text = phaseHint,
                            minLines = 2,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else when {
                step == 1 -> {
                    Text(s.wizardChooseTitle, style = MaterialTheme.typography.titleSmall)
                    WizardMethodCard(
                        icon = Icons.Outlined.Bluetooth,
                        title = s.wizardBluetoothOption,
                        description = s.wizardBluetoothDesc,
                        selected = useBluetooth,
                        onClick = { useBluetooth = true }
                    )
                    WizardMethodCard(
                        icon = Icons.Outlined.Wifi,
                        title = s.wizardWifiOption,
                        description = s.wizardWifiDesc,
                        selected = !useBluetooth,
                        onClick = { useBluetooth = false }
                    )
                }

                step in 2 until totalSteps -> {
                    val cameraStepIndex = step - 2
                    Text(s.wizardCameraStepsTitle, style = MaterialTheme.typography.titleSmall)
                    LumixMenuGuideCard(
                        useBluetooth = useBluetooth,
                        subStep = cameraStepIndex,
                        stepLabel = cameraSteps[cameraStepIndex],
                        onAdvance = { if (step < totalSteps) step += 1 }
                    )
                }

                else -> {
                    if (useBluetooth) {
                        Text(s.wizardBlePairTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = s.wizardReassurance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (onScanBleCameras == null) {
                            Text(
                                text = s.wizardBleDesktopHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (!blePermissionGranted) {
                            Text(
                                text = s.wizardBlePermissionNeeded,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = {
                                    onRequestBlePermissions { granted ->
                                        blePermissionGranted = granted
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(s.wizardBleGrantPermission)
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = if (discoveredCameras.isEmpty()) s.wizardBleScanning else s.wizardBleTapToPair,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            discoveredCameras.forEach { cam ->
                                key(cam.bleMac) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (cam.isPairingMode) 1.5.dp else 1.dp,
                                        color = if (cam.isPairingMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            isConnecting = true
                                            onConnectBle(cam)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Bluetooth,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = cam.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (cam.isPairingMode) {
                                                Text(
                                                    text = s.wizardBlePairingBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                                }
                            }
                        }
                        TextButton(
                            onClick = {
                                useBluetooth = false
                                step = 1 + s.wizardWifiSteps.size + 1
                            },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text(s.wizardBleSwitchToWifi)
                        }
                    } else {
                        Text(s.wizardConnectTitle, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = s.wizardReassurance,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = ssid,
                            onValueChange = { ssid = it },
                            label = { Text(s.wifiSsidLabel) },
                            placeholder = { Text(s.wifiSsidPlaceholder) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(s.wifiPasswordOptionalLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardMethodCard(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
