package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow

@Composable
expect fun PlatformSessionKeepAliveEffect(
    active: Boolean,
    title: String,
    subtitle: String,
    progressPercent: Int?,
    keepCpuAwake: Boolean,
    disconnectLabel: String = "Disconnect",
    powerOffLabel: String = "Disconnect & Turn Off",
    onNotificationDisconnect: (powerOff: Boolean) -> Unit = {}
)

internal expect fun notifyBackgroundTransferComplete(title: String, message: String)

internal expect fun notifyStillConnectedIfBackground(
    title: String,
    message: String,
    disconnectLabel: String,
    powerOffLabel: String
)

internal expect fun cancelStillConnectedReminder()

internal expect fun notifyConnectionResultIfBackground(title: String, message: String)

internal expect fun cancelConnectionResultNotification()

internal expect fun platformIsInForegroundFlow(): StateFlow<Boolean>
