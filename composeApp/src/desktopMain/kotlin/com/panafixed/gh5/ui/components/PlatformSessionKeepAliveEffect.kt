package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Composable
actual fun PlatformSessionKeepAliveEffect(
    active: Boolean,
    title: String,
    subtitle: String,
    progressPercent: Int?,
    keepCpuAwake: Boolean,
    disconnectLabel: String,
    powerOffLabel: String,
    onNotificationDisconnect: (powerOff: Boolean) -> Unit
) {
    // No-op on Desktop
}

internal actual fun notifyBackgroundTransferComplete(title: String, message: String) {
    // No-op on Desktop
}

internal actual fun notifyStillConnectedIfBackground(
    title: String,
    message: String,
    disconnectLabel: String,
    powerOffLabel: String
) {
    // No-op on Desktop
}

internal actual fun cancelStillConnectedReminder() {
    // No-op on Desktop
}

internal actual fun notifyConnectionResultIfBackground(title: String, message: String) {
    // No-op on Desktop
}

internal actual fun cancelConnectionResultNotification() {
    // No-op on Desktop
}

internal actual fun platformIsInForegroundFlow(): StateFlow<Boolean> =
    MutableStateFlow(true).asStateFlow()
