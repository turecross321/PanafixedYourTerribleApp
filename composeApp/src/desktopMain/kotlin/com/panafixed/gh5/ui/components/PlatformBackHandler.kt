package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onProgress: (progress: Float, edge: BackSwipeEdge) -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit
) = Unit
