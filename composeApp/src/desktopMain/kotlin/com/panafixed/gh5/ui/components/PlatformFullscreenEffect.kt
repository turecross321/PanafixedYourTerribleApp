package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

@Composable
actual fun PlatformFullscreenEffect(enabled: Boolean) {
    // No-op on desktop
}

internal actual fun fullscreenDialogProperties() = DialogProperties(usePlatformDefaultWidth = false)
