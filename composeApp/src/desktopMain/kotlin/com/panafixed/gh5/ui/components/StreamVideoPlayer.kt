package com.panafixed.gh5.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import kotlinx.coroutines.delay

@Composable
actual fun StreamVideoPlayer(
    url: String,
    title: String,
    durationSec: Int,
    isSimulator: Boolean,
    modifier: Modifier
) {
    val semantic = LocalSemanticColors.current
    val totalSec = durationSec.coerceAtLeast(1)
    var isBuffering by remember(url) { mutableStateOf(true) }
    var bufferElapsedMs by remember(url) { mutableIntStateOf(0) }
    var isPlaying by remember(url) { mutableStateOf(true) }
    var positionSec by remember(url) { mutableFloatStateOf(0f) }
    var externalNote by remember(url) { mutableStateOf<String?>(null) }

    LaunchedEffect(url) {
        isBuffering = true
        bufferElapsedMs = 0
        val targetMs = if (isSimulator) 900 else 1400
        while (bufferElapsedMs < targetMs) {
            delay(150L)
            bufferElapsedMs += 150
        }
        isBuffering = false
    }

    LaunchedEffect(url, isPlaying, isBuffering) {
        while (isPlaying && !isBuffering) {
            delay(250L)
            positionSec = (positionSec + 0.25f).let { if (it >= totalSec) 0f else it }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF101318)),
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                    val secText = ((bufferElapsedMs / 100) / 10.0)
                    Text(
                        "Buffering stream from GH5… ${secText}s",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (bufferElapsedMs >= 4000) {
                        Text(
                            "High-bitrate 4K/6K MOV may stream slowly over Wi-Fi. You can also Download & Compress.",
                            color = semantic.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Outlined.Videocam,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        if (isSimulator) "Streaming $title (Demo Preview)" else "Ready to stream $title",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (!isSimulator) {
                        OutlinedButton(onClick = {
                            runCatching {
                                ProcessBuilder("ffplay", "-autoexit", url).start()
                            }.onFailure {
                                externalNote = "Install ffplay to open native desktop window, or stream directly on Android."
                            }
                        }) {
                            Text("Open in ffplay")
                        }
                    }
                    externalNote?.let {
                        Text(it, color = semantic.warning, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // Scrubbable progress bar + Play/Pause
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { isPlaying = !isPlaying },
                enabled = !isBuffering
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }
            Slider(
                value = positionSec,
                onValueChange = { positionSec = it },
                valueRange = 0f..totalSec.toFloat(),
                enabled = !isBuffering,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${formatDurationMmSs(positionSec.toInt())} / ${formatDurationMmSs(totalSec)}",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
