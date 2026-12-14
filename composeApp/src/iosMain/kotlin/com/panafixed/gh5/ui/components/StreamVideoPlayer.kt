package com.panafixed.gh5.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
actual fun StreamVideoPlayer(
    url: String,
    title: String,
    durationSec: Int,
    isSimulator: Boolean,
    modifier: Modifier
) {
    Text("AVPlayer streaming for $title", modifier = modifier)
}
