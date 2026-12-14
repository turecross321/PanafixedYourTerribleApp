package com.panafixed.gh5.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.CameraStatus
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.protocol.ExposureSettings
import com.panafixed.gh5.protocol.LiveViewFrame
import com.panafixed.gh5.ui.components.MattePill
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import com.panafixed.gh5.ui.theme.LocalStrings
import com.panafixed.gh5.ui.theme.localizedLabel
import com.panafixed.gh5.ui.theme.motionTween
import com.panafixed.gh5.ui.theme.panelEnter
import com.panafixed.gh5.ui.theme.panelExit
import com.panafixed.gh5.ui.theme.rememberStatusPulse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap

@OptIn(ExperimentalLayoutApi::class, ExperimentalResourceApi::class)
@Composable
fun LiveViewScreen(
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    exposure: ExposureSettings,
    frame: LiveViewFrame?,
    onStartStream: () -> Unit,
    onStopStream: () -> Unit,
    onTouchAf: (Int, Int) -> Unit,
    onStepMf: (String) -> Unit,
    onUpdateExposure: ((ExposureSettings) -> ExposureSettings) -> Unit,
    onTriggerShutter: () -> Unit,
    onToggleBulb: () -> Unit,
    onToggleVideoRec: () -> Unit,
    onOpenConnect: () -> Unit
) {
    val s = LocalStrings.current
    val semantic = LocalSemanticColors.current
    val haptics = LocalHapticFeedback.current
    var showHudOverlays by remember { mutableStateOf(true) }
    var showBoxes by remember { mutableStateOf(true) }
    var showHistogram by remember { mutableStateOf(true) }
    var showAudio by remember { mutableStateOf(true) }
    var showMfPanel by remember { mutableStateOf(false) }

    DisposableEffect(connectionState.isConnected, cameraStatus.canLiveView) {
        val streamRequested = connectionState.isConnected && cameraStatus.canLiveView
        if (streamRequested) onStartStream()
        onDispose { if (streamRequested) onStopStream() }
    }

    if (connectionState.isBusy) {
        com.panafixed.gh5.ui.components.ConnectingScreen(connectionState.phase, s.home.waitingLive)
        return
    }

    if (!connectionState.isConnected) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = s.noCameraConnected,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedButton(
                    onClick = onOpenConnect,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(s.connect)
                }
            }
        }
        return
    }

    if (connectionState.isConnected && !cameraStatus.canLiveView) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(40.dp)
                )
                Text(
                    text = s.liveViewUnavailableTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = s.liveViewPowerOffDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Minimal Top Viewfinder HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cameraStatus.cameraMode,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (cameraStatus.isRecording) {
                    val mins = cameraStatus.recordingElapsedSec / 60
                    val secs = cameraStatus.recordingElapsedSec % 60
                    val pulse by rememberStatusPulse()
                    Box(
                        Modifier
                            .size(7.dp)
                            .graphicsLayer { alpha = pulse }
                            .background(semantic.recording, CircleShape)
                    )
                    Text(
                        text = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}",
                        color = semantic.recording,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Text(
                        text = frame?.let { "LIVE" } ?: s.connectingShort,
                        color = semantic.ready,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showBoxes = !showBoxes
                    },
                    color = if (showBoxes) Color.White.copy(alpha = 0.16f) else Color(0xFF141518),
                    contentColor = if (showBoxes) Color.White else Color.White.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        0.75.dp,
                        if (showBoxes) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f)
                    )
                ) {
                    Text(
                        text = "AF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showHudOverlays = !showHudOverlays
                    },
                    color = if (showHudOverlays) Color.White.copy(alpha = 0.16f) else Color(0xFF141518),
                    contentColor = if (showHudOverlays) Color.White else Color.White.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        0.75.dp,
                        if (showHudOverlays) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f)
                    )
                ) {
                    Text(
                        text = "HUD",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "${cameraStatus.activeSlot.localizedLabel(s)} · ${cameraStatus.batteryBars}/${cameraStatus.batteryMax}",
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        val latestBytes by rememberUpdatedState(frame?.jpegBytes)
        val hasFrame by rememberUpdatedState(frame != null)
        var decodedFrame by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(Unit) {
            snapshotFlow { latestBytes }
                .conflate()
                .collect { bytes ->
                    if (bytes == null) {
                        if (!hasFrame) decodedFrame = null
                    } else if (bytes.isNotEmpty()) {
                        val decoded = withContext(Dispatchers.Default) {
                            runCatching { bytes.decodeToImageBitmap() }.getOrNull()
                        }
                        if (decoded != null) {
                            decodedFrame = decoded
                        }
                    }
                }
        }

        // Dynamic-aspect Viewfinder Canvas (handles 4:3, 16:9, and 90°/270° portrait camera rotation cleanly)
        val orientationDeg = ((frame?.orientationDegrees ?: 0) % 360 + 360) % 360
        val isQuarterTurn = orientationDeg == 90 || orientationDeg == 270
        val rawAspect = decodedFrame?.let { bmp ->
            if (bmp.width > 0 && bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else null
        } ?: (4f / 3f)
        val displayAspect = (if (isQuarterTurn) 1f / rawAspect else rawAspect).coerceIn(0.45f, 2.2f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
        Box(
            modifier = Modifier
                .aspectRatio(displayAspect, matchHeightConstraintsFirst = displayAspect < 1f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0A0B0E))
                .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                .pointerInput(orientationDeg) {
                    detectTapGestures { offset ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val nx = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val ny = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val (sx, sy) = when (orientationDeg) {
                            90 -> ny to (1f - nx)
                            180 -> (1f - nx) to (1f - ny)
                            270 -> (1f - ny) to nx
                            else -> nx to ny
                        }
                        onTouchAf((sx * 1000f).toInt().coerceIn(0, 1000), (sy * 1000f).toInt().coerceIn(0, 1000))
                    }
                }
        ) {
            if (decodedFrame == null && !connectionState.isSimulator) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 2.5.dp,
                        color = Color.White
                    )
                    Text(
                        text = s.startingLiveView,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            } else if (frame == null) {
                Text(
                    text = s.startingLiveView,
                    color = Color.White.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                decodedFrame?.let { bitmap ->
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Live View",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .layout { measurable, constraints ->
                                val w = constraints.maxWidth
                                val h = constraints.maxHeight
                                val placeable = measurable.measure(
                                    if (isQuarterTurn) Constraints.fixed(h, w) else constraints
                                )
                                layout(w, h) {
                                    placeable.placeWithLayer((w - placeable.width) / 2, (h - placeable.height) / 2) {
                                        rotationZ = orientationDeg.toFloat()
                                    }
                                }
                            }
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val thirdW = size.width / 3f
                    val thirdH = size.height / 3f
                    val gridColor = Color.White.copy(alpha = 0.10f)
                    drawLine(gridColor, Offset(thirdW, 0f), Offset(thirdW, size.height), 1f)
                    drawLine(gridColor, Offset(thirdW * 2, 0f), Offset(thirdW * 2, size.height), 1f)
                    drawLine(gridColor, Offset(0f, thirdH), Offset(size.width, thirdH), 1f)
                    drawLine(gridColor, Offset(0f, thirdH * 2), Offset(size.width, thirdH * 2), 1f)

                    if (showBoxes && frame.afBoxes.isNotEmpty()) {
                        val strokeW = 2.dp.toPx()
                        frame.afBoxes.forEach { box ->
                            val left = (box.xPerMille / 1000f) * size.width
                            val top = (box.yPerMille / 1000f) * size.height
                            val w = (box.widthPerMille / 1000f) * size.width
                            val h = (box.heightPerMille / 1000f) * size.height
                            val right = left + w
                            val bottom = top + h
                            val cornerLen = minOf(w, h) * 0.25f
                            val boxColor = if (box.isFocused) Color(0xFF34C759) else Color.White.copy(alpha = 0.85f)
                            // Top-left bracket
                            drawLine(boxColor, Offset(left, top), Offset(left + cornerLen, top), strokeW, cap = StrokeCap.Square)
                            drawLine(boxColor, Offset(left, top), Offset(left, top + cornerLen), strokeW, cap = StrokeCap.Square)
                            // Top-right bracket
                            drawLine(boxColor, Offset(right - cornerLen, top), Offset(right, top), strokeW, cap = StrokeCap.Square)
                            drawLine(boxColor, Offset(right, top), Offset(right, top + cornerLen), strokeW, cap = StrokeCap.Square)
                            // Bottom-left bracket
                            drawLine(boxColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeW, cap = StrokeCap.Square)
                            drawLine(boxColor, Offset(left, bottom - cornerLen), Offset(left, bottom), strokeW, cap = StrokeCap.Square)
                            // Bottom-right bracket
                            drawLine(boxColor, Offset(right - cornerLen, bottom), Offset(right, bottom), strokeW, cap = StrokeCap.Square)
                            drawLine(boxColor, Offset(right, bottom - cornerLen), Offset(right, bottom), strokeW, cap = StrokeCap.Square)
                        }
                    }
                }

                Text(
                    text = if (connectionState.isSimulator) s.demoTapToFocusHint else s.tapToFocusHint,
                    color = Color.White.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                )
            }

            // Live Exposure Histogram
            if (showHudOverlays && showHistogram && frame != null && frame.histogramBins.isNotEmpty()) {
                val bins = frame.histogramBins
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .size(width = 72.dp, height = 34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    val maxVal = (bins.maxOrNull() ?: 1).coerceAtLeast(1).toFloat()
                    val stepX = if (bins.size > 1) size.width / (bins.size - 1).toFloat() else size.width
                    val path = Path().apply {
                        moveTo(0f, size.height)
                        bins.forEachIndexed { idx, value ->
                            val x = if (bins.size > 1) idx * stepX else size.width / 2f
                            val y = size.height - (value.toFloat() / maxVal).coerceIn(0f, 1f) * size.height
                            lineTo(x, y)
                        }
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(path = path, color = Color.White.copy(alpha = 0.78f))
                }
            }

            // Live L/R Stereo Audio Meters
            if (showHudOverlays && showAudio && frame != null) {
                val leftLevel = ((frame.audioLeftDb + 48f) / 48f).coerceIn(0f, 1f)
                val rightLevel = ((frame.audioRightDb + 48f) / 48f).coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(width = 16.dp, height = 64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 3.dp, vertical = 4.dp)
                ) {
                    val gap = 2.dp.toPx()
                    val barW = ((size.width - gap) / 2f).coerceAtLeast(1f)
                    val trackColor = Color.White.copy(alpha = 0.14f)
                    val greenColor = Color(0xFF34C759)
                    val amberColor = Color(0xFFFFB020)
                    val redColor = Color(0xFFFF3B30)

                    listOf(0f to leftLevel, (barW + gap) to rightLevel).forEach { (x, level) ->
                        drawRect(color = trackColor, topLeft = Offset(x, 0f), size = Size(barW, size.height))
                        val greenEnd = level.coerceAtMost(0.7f)
                        if (greenEnd > 0f) {
                            val h = size.height * greenEnd
                            drawRect(
                                color = greenColor,
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h)
                            )
                        }
                        if (level > 0.7f) {
                            val amberEnd = level.coerceAtMost(0.9f)
                            val yTop = size.height * (1f - amberEnd)
                            val yBottom = size.height * (1f - 0.7f)
                            drawRect(
                                color = amberColor,
                                topLeft = Offset(x, yTop),
                                size = Size(barW, yBottom - yTop)
                            )
                        }
                        if (level > 0.9f) {
                            val yTop = size.height * (1f - level)
                            val yBottom = size.height * (1f - 0.9f)
                            drawRect(
                                color = redColor,
                                topLeft = Offset(x, yTop),
                                size = Size(barW, yBottom - yTop)
                            )
                        }
                    }
                }
            }
        }
        }

        // Matte Dark Controls Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                FlowRow(
                    maxItemsInEachRow = if (maxWidth < 640.dp) 3 else 6,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExposurePill(Modifier.weight(1f), "F", exposure.aperture) {
                        val next = if (exposure.aperture == "F2.8") "F4.0" else if (exposure.aperture == "F4.0") "F5.6" else "F2.8"
                        onUpdateExposure { it.copy(aperture = next) }
                    }
                    ExposurePill(Modifier.weight(1f), "SS", exposure.shutterSpeed) {
                        val next = if (exposure.shutterSpeed == "1/125") "1/250" else if (exposure.shutterSpeed == "1/250") "180d" else "1/125"
                        onUpdateExposure { it.copy(shutterSpeed = next) }
                    }
                    ExposurePill(Modifier.weight(1f), "ISO", exposure.iso) {
                        val next = when (exposure.iso) {
                            "200" -> "400"
                            "400" -> "800"
                            "800" -> "1600"
                            else -> "200"
                        }
                        onUpdateExposure { it.copy(iso = next) }
                    }
                    ExposurePill(Modifier.weight(1f), "EV", exposure.ev) {
                        val next = if (exposure.ev == "0.0") "+0.3" else if (exposure.ev == "+0.3") "-0.3" else "0.0"
                        onUpdateExposure { it.copy(ev = next) }
                    }
                    ExposurePill(Modifier.weight(1f), s.styleLabel, exposure.photoStyle) {
                        val next = when (exposure.photoStyle) {
                            "V-Log L" -> "HLG"
                            "HLG" -> "Natural"
                            "Natural" -> "CineLike D"
                            else -> "V-Log L"
                        }
                        onUpdateExposure { it.copy(photoStyle = next) }
                    }
                    val peakingDisplay = when (exposure.peaking) {
                        "Off" -> s.peakingOff
                        "High" -> s.peakingHigh
                        else -> s.peakingLow
                    }
                    ExposurePill(Modifier.weight(1f), s.peakingLabel, peakingDisplay) {
                        val next = when (exposure.peaking) {
                            "Off" -> "Low"
                            "Low" -> "High"
                            else -> "Off"
                        }
                        onUpdateExposure { it.copy(peaking = next) }
                    }
                }
            }

            // Borderless Matte Overlay Toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                MattePill("AF", showBoxes) { showBoxes = !showBoxes }
                MattePill("Histogram", showHistogram) { showHistogram = !showHistogram }
                MattePill(s.audio, showAudio) { showAudio = !showAudio }
                MattePill("MF", showMfPanel) { showMfPanel = !showMfPanel }
            }

            AnimatedVisibility(visible = showMfPanel, enter = panelEnter, exit = panelExit) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("« ${s.focusNear}" to "wide-fast", "‹ ${s.focusNear}" to "wide-normal", "${s.focusFar} ›" to "tele-normal", "${s.focusFar} »" to "tele-fast")
                        .forEach { (label, step) ->
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onStepMf(step)
                                },
                                color = Color(0xFF16181C),
                                contentColor = Color.White,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                        }
                }
            }

            // Shutter / Bulb / Video Record Dock
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleBulb()
                        },
                        color = if (cameraStatus.isBulbActive) MaterialTheme.colorScheme.primary else Color(0xFF16181C),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (cameraStatus.isBulbActive) s.releaseBulb else s.bulb,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }

                // Minimalist White Shutter Release
                Box(
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape)
                        .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .semantics { contentDescription = "Capture photo" }
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTriggerShutter()
                        }
                )

                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val recording = cameraStatus.isRecording
                    val diameter by animateDpAsState(if (recording) 22.dp else 34.dp, motionTween(), label = "Record size")
                    val corner by animateDpAsState(if (recording) 5.dp else 17.dp, motionTween(), label = "Record shape")
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .border(2.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                            .semantics { contentDescription = if (recording) "Stop recording" else "Record video" }
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleVideoRec()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.size(diameter).background(semantic.recording, RoundedCornerShape(corner)))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExposurePill(modifier: Modifier, label: String, value: String, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var previousValue by remember { mutableStateOf(value) }
    var highlighting by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (value != previousValue) {
            previousValue = value
            highlighting = true
            delay(180)
            highlighting = false
        }
    }
    val container by animateColorAsState(
        targetValue = if (highlighting) Color(0xFF20324A) else Color(0xFF141518),
        animationSpec = motionTween(),
        label = "Exposure highlight"
    )
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        modifier = modifier,
        color = container,
        contentColor = Color.White,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8E929B)
            )
            Text(
                text = value,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
        }
    }
}
