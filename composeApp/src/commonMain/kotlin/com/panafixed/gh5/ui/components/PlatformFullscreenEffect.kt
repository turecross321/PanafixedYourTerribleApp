package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties

@Composable
expect fun PlatformFullscreenEffect(enabled: Boolean)

internal expect fun fullscreenDialogProperties(): DialogProperties
