package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.panafixed.gh5.MainActivity
import com.panafixed.gh5.platform.CameraSessionForegroundService
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

private class KeepAliveNotificationState {
    var hasDispatched: Boolean = false
    var active: Boolean = false
    var title: String = ""
    var subtitle: String = ""
    var progressPercent: Int? = null
    var keepCpuAwake: Boolean = false
    var disconnectLabel: String = ""
    var powerOffLabel: String = ""
}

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
    val context = LocalContext.current.applicationContext
    val lastSent = remember { KeepAliveNotificationState() }
    val latestHandler by androidx.compose.runtime.rememberUpdatedState(onNotificationDisconnect)

    DisposableEffect(Unit) {
        CameraSessionForegroundService.onNotificationDisconnect = { powerOff ->
            latestHandler(powerOff)
        }
        onDispose {
            CameraSessionForegroundService.onNotificationDisconnect = null
        }
    }

    LaunchedEffect(active, title, subtitle, progressPercent, keepCpuAwake) {
        if (!lastSent.hasDispatched && !active) {
            lastSent.hasDispatched = true
            lastSent.active = false
            return@LaunchedEffect
        }

        val statusChanged = !lastSent.hasDispatched ||
            lastSent.active != active ||
            lastSent.title != title ||
            lastSent.keepCpuAwake != keepCpuAwake ||
            lastSent.disconnectLabel != disconnectLabel ||
            lastSent.powerOffLabel != powerOffLabel ||
            (lastSent.progressPercent == null) != (progressPercent == null) ||
            (progressPercent == null && lastSent.subtitle != subtitle)

        val progressChangedEnough = if (progressPercent != null && lastSent.progressPercent != null) {
            abs(progressPercent - lastSent.progressPercent!!) >= 5 ||
                (progressPercent == 100 && lastSent.progressPercent != 100) ||
                (progressPercent == 0 && lastSent.progressPercent != 0)
        } else {
            false
        }

        if (statusChanged || progressChangedEnough) {
            CameraSessionForegroundService.update(
                context = context,
                active = active,
                title = title,
                subtitle = subtitle,
                progressPercent = progressPercent,
                keepCpuAwake = keepCpuAwake,
                disconnectLabel = disconnectLabel,
                powerOffLabel = powerOffLabel
            )
            lastSent.hasDispatched = true
            lastSent.active = active
            lastSent.title = title
            lastSent.subtitle = subtitle
            lastSent.progressPercent = progressPercent
            lastSent.keepCpuAwake = keepCpuAwake
            lastSent.disconnectLabel = disconnectLabel
            lastSent.powerOffLabel = powerOffLabel
        }
    }

    DisposableEffect(context) {
        onDispose {
            if (lastSent.active) {
                CameraSessionForegroundService.update(
                    context = context,
                    active = false,
                    title = "",
                    subtitle = "",
                    progressPercent = null,
                    keepCpuAwake = false
                )
            }
        }
    }
}

internal actual fun notifyBackgroundTransferComplete(title: String, message: String) {
    val ctx = com.panafixed.gh5.protocol.cameraContext?.applicationContext ?: return
    CameraSessionForegroundService.notifyTransferCompleteIfBackground(ctx, title, message)
}

internal actual fun notifyStillConnectedIfBackground(
    title: String,
    message: String,
    disconnectLabel: String,
    powerOffLabel: String
) {
    val ctx = com.panafixed.gh5.protocol.cameraContext?.applicationContext ?: return
    CameraSessionForegroundService.notifyStillConnectedIfBackground(
        context = ctx,
        title = title,
        message = message,
        disconnectLabel = disconnectLabel,
        powerOffLabel = powerOffLabel
    )
}

internal actual fun cancelStillConnectedReminder() {
    val ctx = com.panafixed.gh5.protocol.cameraContext?.applicationContext ?: return
    CameraSessionForegroundService.cancelStillConnectedReminder(ctx)
}

internal actual fun notifyConnectionResultIfBackground(title: String, message: String) {
    val ctx = com.panafixed.gh5.protocol.cameraContext?.applicationContext ?: return
    CameraSessionForegroundService.notifyConnectionResultIfBackground(ctx, title, message)
}

internal actual fun cancelConnectionResultNotification() {
    val ctx = com.panafixed.gh5.protocol.cameraContext?.applicationContext ?: return
    CameraSessionForegroundService.cancelConnectionResultNotification(ctx)
}

internal actual fun platformIsInForegroundFlow(): StateFlow<Boolean> =
    MainActivity.isInForegroundFlow.asStateFlow()
