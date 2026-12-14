@file:kotlin.jvm.JvmName("StreamVideoPlayerCommonKt")

package com.panafixed.gh5.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
expect fun StreamVideoPlayer(
    url: String,
    title: String,
    durationSec: Int,
    isSimulator: Boolean,
    modifier: Modifier = Modifier
)

internal fun formatDurationMmSs(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
}
