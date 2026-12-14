package com.panafixed.gh5.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.viewinterop.AndroidView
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
    var isBuffering by remember(url) { mutableStateOf(true) }
    var bufferSec by remember(url) { mutableIntStateOf(0) }
    var isPlaying by remember(url) { mutableStateOf(true) }
    var totalDurationSec by remember(url) { mutableIntStateOf(durationSec.coerceAtLeast(1)) }
    var positionSec by remember(url) { mutableFloatStateOf(0f) }
    var isSeeking by remember(url) { mutableStateOf(false) }
    var errorMsg by remember(url) { mutableStateOf<String?>(null) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(url, isBuffering) {
        if (isBuffering) {
            bufferSec = 0
            while (isBuffering) {
                delay(1000L)
                bufferSec += 1
            }
        }
    }

    LaunchedEffect(url, isPlaying, isBuffering, isSeeking) {
        while (isPlaying && !isBuffering && !isSeeking) {
            delay(250L)
            if (isSimulator) {
                positionSec = (positionSec + 0.25f).let { if (it >= totalDurationSec) 0f else it }
            } else {
                videoViewRef?.let { vv ->
                    runCatching {
                        if (vv.isPlaying) {
                            positionSec = (vv.currentPosition / 1000f).coerceIn(0f, totalDurationSec.toFloat())
                        }
                    }
                }
            }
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
                .height(180.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF101318)),
            contentAlignment = Alignment.Center
        ) {
            if (!isSimulator && errorMsg == null) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            videoViewRef = this
                            tag = url
                            setVideoURI(Uri.parse(url))
                            setOnPreparedListener { mp ->
                                isBuffering = false
                                if (mp.duration > 0) {
                                    totalDurationSec = (mp.duration / 1000).coerceAtLeast(1)
                                }
                                mp.isLooping = true
                                if (isPlaying) {
                                    start()
                                }
                            }
                            setOnInfoListener { _, what, _ ->
                                when (what) {
                                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                        isBuffering = true
                                        true
                                    }
                                    MediaPlayer.MEDIA_INFO_BUFFERING_END,
                                    MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                        isBuffering = false
                                        true
                                    }
                                    else -> false
                                }
                            }
                            setOnErrorListener { _, _, _ ->
                                isBuffering = false
                                errorMsg = "Cannot stream this codec directly (10-bit 4:2:2 MOV). Use Download & Compress instead."
                                true
                            }
                        }
                    },
                    update = { vv ->
                        videoViewRef = vv
                        if (vv.tag != url) {
                            vv.tag = url
                            isBuffering = true
                            vv.stopPlayback()
                            vv.setVideoURI(Uri.parse(url))
                        }
                    },
                    onRelease = { vv ->
                        vv.stopPlayback()
                        if (videoViewRef === vv) {
                            videoViewRef = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
            } else if (isSimulator && errorMsg == null) {
                LaunchedEffect(url) {
                    delay(800L)
                    isBuffering = false
                }
                if (!isBuffering) {
                    Text(
                        "Streaming $title (Demo Preview)",
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (isBuffering && errorMsg == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                        .padding(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    Text(
                        "Buffering from GH5… ${bufferSec}s",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                    if (bufferSec >= 4) {
                        Text(
                            "Slow Wi-Fi or high-bitrate 4K MOV — still waiting (${bufferSec}s). Download & Compress works too.",
                            color = semantic.warning,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            errorMsg?.let { err ->
                Text(
                    err,
                    color = semantic.warning,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = {
                    isPlaying = !isPlaying
                    if (!isSimulator) {
                        videoViewRef?.let { vv ->
                            if (isPlaying) vv.start() else vv.pause()
                        }
                    }
                },
                enabled = !isBuffering && errorMsg == null
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White
                )
            }
            Slider(
                value = positionSec,
                onValueChange = { newSec ->
                    isSeeking = true
                    positionSec = newSec
                },
                onValueChangeFinished = {
                    isSeeking = false
                    if (!isSimulator) {
                        videoViewRef?.seekTo((positionSec * 1000).toInt())
                    }
                },
                valueRange = 0f..totalDurationSec.toFloat(),
                enabled = !isBuffering && errorMsg == null,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${formatDurationMmSs(positionSec.toInt())} / ${formatDurationMmSs(totalDurationSec)}",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
