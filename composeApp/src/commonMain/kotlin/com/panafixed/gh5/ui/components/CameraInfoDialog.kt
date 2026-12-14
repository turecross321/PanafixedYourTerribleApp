package com.panafixed.gh5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.CameraStatus
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.protocol.SavedCameraProfile
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import com.panafixed.gh5.ui.theme.LocalStrings
import com.panafixed.gh5.ui.theme.SwedishStrings
import com.panafixed.gh5.ui.theme.formatRelativeTime

@Composable
fun CameraInfoDialog(
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    activeCamera: SavedCameraProfile?,
    savedCameras: List<SavedCameraProfile> = emptyList(),
    isBleConnected: Boolean,
    lastSyncEpochMs: Long?,
    onPowerOffCamera: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val semantic = LocalSemanticColors.current
    val isSwedish = s === SwedishStrings

    var selectedCameraId by remember(activeCamera?.id, savedCameras) {
        mutableStateOf(activeCamera?.id ?: savedCameras.firstOrNull()?.id)
    }
    val selectedCamera = savedCameras.firstOrNull { it.id == selectedCameraId } ?: activeCamera
    val isInspectingConnectedCamera = connectionState.isConnected &&
        (selectedCamera == null || selectedCamera.id == activeCamera?.id)
    val isSelectedBleConnected = isBleConnected &&
        (selectedCamera == null || selectedCamera.id == activeCamera?.id)

    val modelText = if (isInspectingConnectedCamera) {
        cameraStatus.modelName.takeIf { it.isNotBlank() }
            ?: selectedCamera?.modelName?.takeIf { it.isNotBlank() }
            ?: connectionState.cameraName.takeIf { it.isNotBlank() }
            ?: "—"
    } else {
        selectedCamera?.modelName?.takeIf { it.isNotBlank() } ?: "—"
    }

    val ssidText = if (isInspectingConnectedCamera) {
        connectionState.ssid?.takeIf { it.isNotBlank() }
            ?: selectedCamera?.ssid?.takeIf { it.isNotBlank() }
            ?: "—"
    } else {
        selectedCamera?.ssid?.takeIf { it.isNotBlank() } ?: "—"
    }

    val ipText = if (isInspectingConnectedCamera) {
        connectionState.cameraIp?.takeIf { it.isNotBlank() }
            ?: selectedCamera?.lastIp?.takeIf { it.isNotBlank() }
            ?: "—"
    } else {
        selectedCamera?.lastIp?.takeIf { it.isNotBlank() } ?: "—"
    }

    val bleMac = selectedCamera?.bleMac?.takeIf { it.isNotBlank() }
    val bleText = when {
        isSelectedBleConnected && bleMac != null -> "${s.infoBluetoothConnected} ($bleMac)"
        isSelectedBleConnected -> s.infoBluetoothConnected
        bleMac != null -> bleMac
        else -> "—"
    }

    val signalText = if (isInspectingConnectedCamera) {
        val signalBars = cameraStatus.signalBars
        val signalQualityLabel = when {
            signalBars == null -> null
            signalBars >= 4 -> s.signalExcellent
            signalBars == 3 -> s.signalGood
            signalBars == 2 -> s.signalFair
            else -> s.signalWeak
        }
        val signalParts = buildList {
            if (signalQualityLabel != null) add(signalQualityLabel)
            cameraStatus.wifiRssiDbm?.let { add("$it dBm") }
            cameraStatus.pingMs?.let { add("$it ms") }
        }
        if (signalParts.isNotEmpty()) signalParts.joinToString(" · ") else "—"
    } else {
        "—"
    }

    val batteryText = if (isInspectingConnectedCamera) {
        "${cameraStatus.batteryBars}/${cameraStatus.batteryMax}"
    } else {
        "—"
    }
    val batteryColor = when {
        !isInspectingConnectedCamera -> MaterialTheme.colorScheme.onSurfaceVariant
        cameraStatus.batteryBars <= 1 -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    val temperatureText = when {
        !isInspectingConnectedCamera -> "—"
        cameraStatus.isTemperatureHigh -> s.cameraOverheatingWarning
        else -> s.infoTemperatureNormal
    }
    val temperatureColor = when {
        !isInspectingConnectedCamera -> MaterialTheme.colorScheme.onSurfaceVariant
        cameraStatus.isTemperatureHigh -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    val slotModeLabel = if (isInspectingConnectedCamera) {
        when (cameraStatus.slotFunction?.lowercase()) {
            "relay1_2", "relay2_1" -> s.slotModeRelay
            "simul" -> s.slotModeBackup
            "allot" -> s.slotModeSplit
            else -> cameraStatus.slotFunction?.takeIf { it.isNotBlank() }
        }
    } else {
        null
    }

    val hasDualSlots = if (isInspectingConnectedCamera) {
        cameraStatus.hasDualSlots || (selectedCamera?.hasDualSlots == true)
    } else {
        selectedCamera?.hasDualSlots == true
    }
    val showSlot2 = if (isInspectingConnectedCamera) {
        hasDualSlots || cameraStatus.slot2Present == true || cameraStatus.slot2Count != null
    } else {
        hasDualSlots
    }

    val activeWarnings = if (isInspectingConnectedCamera) {
        buildList {
            if (cameraStatus.isTemperatureHigh) add(s.cameraOverheatingWarning to true)
            if (cameraStatus.slot1Full) add(s.sdCardFullWarning(1) to true)
            if (cameraStatus.slot2Full) add(s.sdCardFullWarning(2) to true)
            if (cameraStatus.slot1WriteLocked) add(s.sdCardLockedWarning(1) to false)
            if (cameraStatus.slot2WriteLocked) add(s.sdCardLockedWarning(2) to false)
        }
    } else {
        emptyList()
    }

    val lensText = if (isInspectingConnectedCamera) {
        cameraStatus.lensInfo?.trim()?.takeIf { it.isNotEmpty() }
            ?: cameraStatus.lensName.trim().takeIf { it.isNotEmpty() }
            ?: "—"
    } else {
        "—"
    }

    val bleWakeupText = when {
        isSelectedBleConnected -> s.infoBluetoothConnected
        bleMac != null -> if (isSwedish) "Parkopplad" else "Paired"
        else -> if (isSwedish) "Ej parkopplad" else "Not paired"
    }

    val statusBannerText = if (isInspectingConnectedCamera) {
        s.infoLiveConnectedBadge
    } else {
        selectedCamera?.lastConnectedEpochMs
            ?.takeIf { it > 0L }
            ?.let { s.infoOfflineLastUpdated(formatRelativeTime(it, s)) }
            ?: s.infoOfflineNeverFetched
    }

    val remainPhotosText = when {
        isInspectingConnectedCamera && cameraStatus.slot1RemainShots > 0 ->
            s.sdRemainingPhotos(cameraStatus.slot1RemainShots)
        !isInspectingConnectedCamera -> "—"
        else -> null
    }

    val remainVideoSec = cameraStatus.remainVideoSec ?: 0
    val remainVideoText = when {
        isInspectingConnectedCamera && remainVideoSec > 0 ->
            formatInfoRemainVideo(remainVideoSec, isSwedish)
        !isInspectingConnectedCamera -> "—"
        else -> null
    }

    var confirmPowerOff by remember { mutableStateOf(false) }

    if (confirmPowerOff && onPowerOffCamera != null) {
        TeslaDialog(
            title = s.home.powerOffCamera,
            onDismiss = { confirmPowerOff = false },
            footer = {
                OutlinedButton(
                    onClick = { confirmPowerOff = false },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        confirmPowerOff = false
                        onDismiss()
                        onPowerOffCamera()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.home.powerOffCamera)
                }
            }
        ) {
            Text(
                text = s.home.powerOffConfirmMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    TeslaDialog(
        title = s.cameraInfoTitle,
        onDismiss = onDismiss,
        footer = {
            if (isInspectingConnectedCamera && onPowerOffCamera != null) {
                OutlinedButton(
                    onClick = { confirmPowerOff = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.home.powerOffCamera)
                }
            }
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                modifier = if (isInspectingConnectedCamera && onPowerOffCamera != null) Modifier.weight(1f) else Modifier.fillMaxWidth()
            ) {
                Text(s.close)
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (savedCameras.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.infoSelectCameraLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        savedCameras.forEach { cam ->
                            val isSelected = cam.id == selectedCamera?.id
                            val isLiveCam = connectionState.isConnected && cam.id == activeCamera?.id
                            Surface(
                                onClick = { selectedCameraId = cam.id },
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isLiveCam) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .background(semantic.ready, CircleShape)
                                        )
                                    }
                                    Text(
                                        text = cam.nickname.ifBlank { cam.modelName.ifBlank { s.defaultCameraTitle } },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live vs. Offline status pill
            val bannerAccent = if (isInspectingConnectedCamera) semantic.ready else semantic.warning
            Surface(
                color = bannerAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(0.75.dp, bannerAccent.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(bannerAccent, CircleShape)
                    )
                    Text(
                        text = statusBannerText,
                        style = MaterialTheme.typography.labelSmall,
                        color = bannerAccent,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 1. Identity & Connection
            InfoSectionCard(title = s.infoSectionIdentity) {
                InfoRow(label = s.infoModel, value = modelText)
                InfoRowDivider()
                InfoRow(label = s.infoWifiSsid, value = ssidText)
                InfoRowDivider()
                InfoRow(label = s.infoIpAddress, value = ipText)
                InfoRowDivider()
                InfoRow(
                    label = s.infoBluetoothMac,
                    value = bleText,
                    valueColor = if (isSelectedBleConnected) semantic.ready else MaterialTheme.colorScheme.onSurface
                )
                InfoRowDivider()
                InfoRow(label = s.infoSignal, value = signalText)
                if ((isInspectingConnectedCamera || isSelectedBleConnected) && lastSyncEpochMs != null) {
                    InfoRowDivider()
                    InfoRow(
                        label = if (isSwedish) "Senast synkad" else "Last synced",
                        value = formatRelativeTime(lastSyncEpochMs, s)
                    )
                }
            }

            // 2. Power & Storage
            InfoSectionCard(title = s.infoSectionPowerStorage) {
                InfoRow(
                    label = if (isSwedish) "Batteri" else "Battery",
                    value = batteryText,
                    valueColor = batteryColor
                )
                InfoRowDivider()
                InfoRow(
                    label = s.infoTemperature,
                    value = temperatureText,
                    valueColor = temperatureColor,
                    emphasizeValue = isInspectingConnectedCamera && cameraStatus.isTemperatureHigh
                )
                InfoRowDivider()
                InfoRow(
                    label = if (isSwedish) "Kameraläge" else "Camera mode",
                    value = if (isInspectingConnectedCamera) cameraStatus.cameraMode.ifBlank { "—" } else "—"
                )
                InfoRowDivider()
                InfoRow(
                    label = s.slot1,
                    value = if (isInspectingConnectedCamera) {
                        formatSlotSummary(
                            present = cameraStatus.slot1Present,
                            count = cameraStatus.slot1Count,
                            isFull = cameraStatus.slot1Full,
                            isLocked = cameraStatus.slot1WriteLocked,
                            isSwedish = isSwedish
                        )
                    } else {
                        "—"
                    },
                    valueColor = when {
                        !isInspectingConnectedCamera -> MaterialTheme.colorScheme.onSurfaceVariant
                        cameraStatus.slot1Full -> MaterialTheme.colorScheme.error
                        cameraStatus.slot1WriteLocked -> semantic.warning
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )
                if (showSlot2) {
                    InfoRowDivider()
                    InfoRow(
                        label = s.slot2,
                        value = if (isInspectingConnectedCamera) {
                            formatSlotSummary(
                                present = cameraStatus.slot2Present,
                                count = cameraStatus.slot2Count,
                                isFull = cameraStatus.slot2Full,
                                isLocked = cameraStatus.slot2WriteLocked,
                                isSwedish = isSwedish
                            )
                        } else {
                            "—"
                        },
                        valueColor = when {
                            !isInspectingConnectedCamera -> MaterialTheme.colorScheme.onSurfaceVariant
                            cameraStatus.slot2Full -> MaterialTheme.colorScheme.error
                            cameraStatus.slot2WriteLocked -> semantic.warning
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
                if (remainPhotosText != null) {
                    InfoRowDivider()
                    InfoRow(
                        label = if (isSwedish) "Återstående bilder" else "Remaining photos",
                        value = remainPhotosText,
                        valueColor = if (isInspectingConnectedCamera) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (remainVideoText != null) {
                    InfoRowDivider()
                    InfoRow(
                        label = if (isSwedish) "Återstående video" else "Remaining video",
                        value = remainVideoText,
                        valueColor = if (isInspectingConnectedCamera) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (slotModeLabel != null) {
                    InfoRowDivider()
                    InfoRow(label = s.infoSlotMode, value = slotModeLabel)
                }
                if (activeWarnings.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    ) {
                        activeWarnings.forEach { (warningText, isCritical) ->
                            val accentColor = if (isCritical) {
                                MaterialTheme.colorScheme.error
                            } else {
                                semantic.warning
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
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.75.dp, accentColor.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = warningText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Lens & Features
            InfoSectionCard(title = s.infoSectionOptics) {
                InfoRow(label = s.infoLens, value = lensText)
                InfoRowDivider()
                InfoRow(
                    label = s.infoDualSlots,
                    value = if (hasDualSlots) {
                        if (isSwedish) "Ja" else "Yes"
                    } else {
                        if (isSwedish) "Nej" else "No"
                    }
                )
                InfoRowDivider()
                InfoRow(
                    label = if (isSwedish) "Fjärrväckning / BLE" else "Remote Wakeup / BLE",
                    value = bleWakeupText,
                    valueColor = if (isSelectedBleConnected) semantic.ready else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun InfoSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            content()
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    emphasizeValue: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = valueColor,
            fontWeight = if (emphasizeValue) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
private fun InfoRowDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

private fun formatSlotSummary(
    present: Boolean?,
    count: Int?,
    isFull: Boolean,
    isLocked: Boolean,
    isSwedish: Boolean
): String {
    if (present == false) {
        return if (isSwedish) "Inget kort" else "No card"
    }
    val parts = buildList {
        if (count != null) {
            add(if (isSwedish) "$count filer" else "$count files")
        }
        if (isFull) {
            add(if (isSwedish) "Fullt" else "Full")
        }
        if (isLocked) {
            add(if (isSwedish) "Skrivskyddat" else "Write-locked")
        }
    }
    return when {
        parts.isNotEmpty() -> parts.joinToString(" · ")
        present == true -> if (isSwedish) "Insatt" else "Inserted"
        else -> "—"
    }
}

private fun formatInfoRemainVideo(sec: Int, isSwedish: Boolean): String {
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
