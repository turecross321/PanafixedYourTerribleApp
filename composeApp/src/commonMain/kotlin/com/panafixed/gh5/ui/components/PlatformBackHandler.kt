package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable

enum class BackSwipeEdge {
    LEFT,
    RIGHT
}

@Composable
expect fun PlatformBackHandler(
    enabled: Boolean,
    onProgress: (progress: Float, edge: BackSwipeEdge) -> Unit = { _, _ -> },
    onCancel: () -> Unit = {},
    onBack: () -> Unit
)
