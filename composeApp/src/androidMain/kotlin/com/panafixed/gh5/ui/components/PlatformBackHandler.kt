package com.panafixed.gh5.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlin.coroutines.cancellation.CancellationException

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onProgress: (progress: Float, edge: BackSwipeEdge) -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit
) {
    val currentOnProgress by rememberUpdatedState(onProgress)
    val currentOnCancel by rememberUpdatedState(onCancel)
    val currentOnBack by rememberUpdatedState(onBack)

    PredictiveBackHandler(enabled = enabled) { progressFlow ->
        var receivedProgress = false
        var completed = false
        try {
            progressFlow.collect { backEvent ->
                receivedProgress = true
                val edge = if (backEvent.swipeEdge == BackEventCompat.EDGE_RIGHT) {
                    BackSwipeEdge.RIGHT
                } else {
                    BackSwipeEdge.LEFT
                }
                currentOnProgress(backEvent.progress.coerceIn(0f, 1f), edge)
            }
            completed = true
        } catch (e: CancellationException) {
            if (receivedProgress && !completed) {
                currentOnCancel()
            }
            throw e
        }
        // Gesture committed (or 3-button back pressed). Do NOT reset progress here;
        // let onBack() animate smoothly out from the current progress.
        currentOnBack()
    }
}
