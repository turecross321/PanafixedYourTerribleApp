package com.panafixed.gh5.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.ui.theme.LocalStrings
import kotlin.math.abs
import kotlin.math.sin

private val TrimTrackBg = Color(0xFF14161A)
private val TrimBarUnselected = Color(0xFF282C34)
private val TrimBarSelected = Color(0xFF39404D)
private val TrimBarSelectedAccent = Color(0xFF4B6B5C)
private val TrimScrim = Color.Black.copy(alpha = 0.65f)
private val TrimAccentRed = Color(0xFFEF4747)
private val TrimAccentRedActive = Color(0xFFFF5C5C)
private val TrimPillBg = Color(0xFF181B20)

private enum class ActiveDrag { START, END, PLAYHEAD }

fun formatTrimTime(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    val secStr = if (seconds < 10L) "0$seconds" else "$seconds"
    return "$minutes:$secStr"
}

@Composable
fun VideoTrimRangeSlider(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    onRangeChange: (startMs: Long, endMs: Long) -> Unit,
    modifier: Modifier = Modifier,
    playheadMs: Long? = null,
    onSeek: ((Long) -> Unit)? = null,
    onTrimStartCommit: ((Long) -> Unit)? = null,
    onTrimEndCommit: ((Long) -> Unit)? = null,
    onScrubStart: (() -> Unit)? = null,
    onScrubEnd: (() -> Unit)? = null,
    compact: Boolean = false
) {
    val ready = durationMs > 0L

    val s = LocalStrings.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    val safeDurationMs = durationMs.coerceAtLeast(1L)
    val clampedStartMs = startMs.coerceIn(0L, safeDurationMs)
    val clampedEndMs = if (ready && endMs > 0L) endMs.coerceIn(clampedStartMs, safeDurationMs) else safeDurationMs
    val selectedDurationMs = (clampedEndMs - clampedStartMs).coerceAtLeast(0L)
    val isTrimmed = ready && (clampedStartMs > 0L || clampedEndMs < safeDurationMs)

    val currentStartMs by rememberUpdatedState(clampedStartMs)
    val currentEndMs by rememberUpdatedState(clampedEndMs)
    val currentOnRangeChange by rememberUpdatedState(onRangeChange)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnTrimStartCommit by rememberUpdatedState(onTrimStartCommit)
    val currentOnTrimEndCommit by rememberUpdatedState(onTrimEndCommit)
    val currentOnScrubStart by rememberUpdatedState(onScrubStart)
    val currentOnScrubEnd by rememberUpdatedState(onScrubEnd)

    var activeDrag by remember { mutableStateOf<ActiveDrag?>(null) }
    var scrubbingPlayheadMs by remember { mutableStateOf<Long?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!compact) {
            // Header row: range pill on left, selected duration + reset chip on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = TrimPillBg,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (ready) s.trimRangeLabel(formatTrimTime(clampedStartMs), formatTrimTime(clampedEndMs))
                            else s.trimRangeLabel("--:--", "--:--"),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = s.trimSelectedDuration(if (ready) formatTrimTime(selectedDurationMs) else "--:--"),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )

                    if (isTrimmed) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRangeChange(0L, safeDurationMs)
                                onTrimStartCommit?.invoke(0L)
                            },
                            color = TrimAccentRed.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = s.trimReset,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TrimAccentRed,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Interactive trim track & handles
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 52.dp else 64.dp)
                .alpha(if (ready) 1f else 0.4f)
                .pointerInput(durationMs) {
                    if (!ready) return@pointerInput
                    val handleWidthPx = with(density) { 22.dp.toPx() }
                    val minSpanMs = minOf(1_000L, safeDurationMs)

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val widthPx = size.width.toFloat()
                        val trackLeft = handleWidthPx
                        val trackRight = (widthPx - handleWidthPx).coerceAtLeast(trackLeft + 1f)
                        val timelineWidth = (trackRight - trackLeft).coerceAtLeast(1f)
                        val canSeek = currentOnSeek != null
                        val hitRadiusPx = with(density) { (if (canSeek) 30.dp else 44.dp).toPx() }

                        val curStart = currentStartMs.coerceIn(0L, safeDurationMs)
                        val curEnd = currentEndMs.coerceIn(curStart, safeDurationMs)
                        val startEdgeX = trackLeft + (curStart.toFloat() / safeDurationMs) * timelineWidth
                        val endEdgeX = trackLeft + (curEnd.toFloat() / safeDurationMs) * timelineWidth

                        val startHandleCenterX = startEdgeX - handleWidthPx / 2f
                        val endHandleCenterX = endEdgeX + handleWidthPx / 2f

                        val distStart = abs(down.position.x - startHandleCenterX)
                        val distEnd = abs(down.position.x - endHandleCenterX)

                        val grabbed: ActiveDrag? = when {
                            distStart <= hitRadiusPx && distEnd <= hitRadiusPx -> {
                                if (distStart <= distEnd) ActiveDrag.START else ActiveDrag.END
                            }
                            distStart <= hitRadiusPx -> ActiveDrag.START
                            distEnd <= hitRadiusPx -> ActiveDrag.END
                            canSeek && down.position.x in trackLeft..trackRight -> ActiveDrag.PLAYHEAD
                            else -> null
                        }

                        if (grabbed == null) return@awaitEachGesture

                        down.consume()
                        activeDrag = grabbed
                        currentOnScrubStart?.invoke()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        val grabOffsetPx = when (grabbed) {
                            ActiveDrag.START -> down.position.x - startEdgeX
                            ActiveDrag.END -> down.position.x - endEdgeX
                            ActiveDrag.PLAYHEAD -> 0f
                        }

                        var committedStartMs = curStart
                        var committedEndMs = curEnd
                        var latestPlayheadMs = if (grabbed == ActiveDrag.PLAYHEAD) {
                            val initFraction = ((down.position.x - trackLeft) / timelineWidth).coerceIn(0f, 1f)
                            (initFraction * safeDurationMs).toLong().coerceIn(curStart, curEnd).also {
                                scrubbingPlayheadMs = it
                            }
                        } else {
                            0L
                        }

                        var lastSec = when (grabbed) {
                            ActiveDrag.START -> curStart / 1000L
                            ActiveDrag.END -> curEnd / 1000L
                            ActiveDrag.PLAYHEAD -> latestPlayheadMs / 1000L
                        }
                        var wasAtBoundary = false
                        var released = false

                        try {
                            var pointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    released = true
                                    break
                                }
                                pointerId = change.id
                                change.consume()

                                val latestStart = currentStartMs.coerceIn(0L, safeDurationMs)
                                val latestEnd = currentEndMs.coerceIn(latestStart, safeDurationMs)

                                if (grabbed == ActiveDrag.PLAYHEAD) {
                                    val fraction = ((change.position.x - trackLeft) / timelineWidth).coerceIn(0f, 1f)
                                    val clamped = (fraction * safeDurationMs).toLong().coerceIn(latestStart, latestEnd)
                                    latestPlayheadMs = clamped
                                    scrubbingPlayheadMs = clamped
                                    val curSec = clamped / 1000L
                                    if (curSec != lastSec) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        lastSec = curSec
                                    }
                                } else {
                                    val targetX = change.position.x - grabOffsetPx
                                    val fraction = ((targetX - trackLeft) / timelineWidth).coerceIn(0f, 1f)
                                    val rawMs = (fraction * safeDurationMs).toLong()

                                    val (newStart, newEnd, hitBoundary) = when (grabbed) {
                                        ActiveDrag.START -> {
                                            val maxStart = (latestEnd - minSpanMs).coerceAtLeast(0L)
                                            val clamped = rawMs.coerceIn(0L, maxStart)
                                            Triple(clamped, latestEnd, clamped == 0L || clamped == maxStart)
                                        }
                                        ActiveDrag.END -> {
                                            val minEnd = (latestStart + minSpanMs).coerceAtMost(safeDurationMs)
                                            val clamped = rawMs.coerceIn(minEnd, safeDurationMs)
                                            Triple(latestStart, clamped, clamped == minEnd || clamped == safeDurationMs)
                                        }
                                        ActiveDrag.PLAYHEAD -> Triple(latestStart, latestEnd, false)
                                    }

                                    if (grabbed == ActiveDrag.START) {
                                        committedStartMs = newStart
                                    } else if (grabbed == ActiveDrag.END) {
                                        committedEndMs = newEnd
                                    }

                                    val activeMs = if (grabbed == ActiveDrag.START) newStart else newEnd
                                    val curSec = activeMs / 1000L
                                    if (curSec != lastSec || (hitBoundary && !wasAtBoundary)) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        lastSec = curSec
                                    }
                                    wasAtBoundary = hitBoundary

                                    if (newStart != latestStart || newEnd != latestEnd) {
                                        currentOnRangeChange(newStart, newEnd)
                                    }
                                }
                            }
                        } finally {
                            if (released) {
                                when (grabbed) {
                                    ActiveDrag.PLAYHEAD -> currentOnSeek?.invoke(latestPlayheadMs)
                                    ActiveDrag.START -> currentOnTrimStartCommit?.invoke(committedStartMs)
                                    ActiveDrag.END -> currentOnTrimEndCommit?.invoke(committedEndMs)
                                }
                            }
                            activeDrag = null
                            scrubbingPlayheadMs = null
                            currentOnScrubEnd?.invoke()
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val handleWidthPx = 22.dp.toPx()
                val handleHeightPx = (if (compact) 46.dp else 56.dp).toPx().coerceAtMost(size.height)
                val handleCornerPx = 6.dp.toPx()
                val trackHeightPx = (if (compact) 38.dp else 48.dp).toPx().coerceAtMost(handleHeightPx)
                val trackCornerPx = 10.dp.toPx()
                val bracketThicknessPx = 3.dp.toPx()

                val trackTop = (size.height - trackHeightPx) / 2f
                val trackBottom = trackTop + trackHeightPx
                val handleTop = (size.height - handleHeightPx) / 2f

                val trackLeft = handleWidthPx
                val trackRight = (size.width - handleWidthPx).coerceAtLeast(trackLeft + 1f)
                val timelineWidth = (trackRight - trackLeft).coerceAtLeast(1f)

                val startFraction = (clampedStartMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
                val endFraction = (clampedEndMs.toFloat() / safeDurationMs.toFloat()).coerceIn(startFraction, 1f)

                val startX = trackLeft + startFraction * timelineWidth
                val endX = trackLeft + endFraction * timelineWidth

                val trackPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = Rect(0f, trackTop, size.width, trackBottom),
                            cornerRadius = CornerRadius(trackCornerPx, trackCornerPx)
                        )
                    )
                }

                // 1. Dark rounded timeline track + waveform/filmstrip bars + dimmed scrim
                clipPath(trackPath) {
                    drawRect(
                        color = TrimTrackBg,
                        topLeft = Offset(0f, trackTop),
                        size = Size(size.width, trackHeightPx)
                    )

                    // Subtle evenly spaced vertical filmstrip/waveform bars
                    val barWidthPx = 2.5.dp.toPx()
                    val barSpacingPx = 6.dp.toPx()
                    val stepPx = barWidthPx + barSpacingPx
                    val maxBarHeightPx = trackHeightPx * 0.62f
                    val minBarHeightPx = trackHeightPx * 0.18f
                    val centerY = trackTop + trackHeightPx / 2f

                    var x = barSpacingPx
                    var idx = 0
                    while (x < size.width - barSpacingPx) {
                        // Deterministic organic bar heights
                        val wave = abs(sin(idx * 0.72 + 0.4) * 0.65 + sin(idx * 1.9) * 0.35).toFloat()
                        val barHeight = minBarHeightPx + (maxBarHeightPx - minBarHeightPx) * wave.coerceIn(0f, 1f)
                        val barCenterX = x + barWidthPx / 2f
                        val inSelection = barCenterX in startX..endX
                        val barColor = when {
                            !inSelection -> TrimBarUnselected
                            wave > 0.72f -> TrimBarSelectedAccent
                            else -> TrimBarSelected
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, centerY - barHeight / 2f),
                            size = Size(barWidthPx, barHeight),
                            cornerRadius = CornerRadius(barWidthPx / 2f, barWidthPx / 2f)
                        )
                        x += stepPx
                        idx++
                    }

                    // Dimmed scrim over excluded left and right regions
                    val leftScrimWidth = (startX - handleWidthPx).coerceAtLeast(0f)
                    if (leftScrimWidth > 0f) {
                        drawRect(
                            color = TrimScrim,
                            topLeft = Offset(0f, trackTop),
                            size = Size(leftScrimWidth, trackHeightPx)
                        )
                    }
                    val rightScrimStart = (endX + handleWidthPx).coerceAtMost(size.width)
                    val rightScrimWidth = (size.width - rightScrimStart).coerceAtLeast(0f)
                    if (rightScrimWidth > 0f) {
                        drawRect(
                            color = TrimScrim,
                            topLeft = Offset(rightScrimStart, trackTop),
                            size = Size(rightScrimWidth, trackHeightPx)
                        )
                    }
                }

                // 2. Cinema Red accent bracket frame (top and bottom horizontal bars)
                val bracketColor = if (activeDrag == ActiveDrag.START || activeDrag == ActiveDrag.END) {
                    TrimAccentRedActive
                } else {
                    TrimAccentRed
                }
                val bracketLeft = (startX - handleWidthPx / 2f).coerceAtLeast(0f)
                val bracketRight = (endX + handleWidthPx / 2f).coerceAtMost(size.width)
                val bracketWidth = (bracketRight - bracketLeft).coerceAtLeast(0f)
                if (bracketWidth > 0f) {
                    drawRect(
                        color = bracketColor,
                        topLeft = Offset(bracketLeft, trackTop),
                        size = Size(bracketWidth, bracketThicknessPx)
                    )
                    drawRect(
                        color = bracketColor,
                        topLeft = Offset(bracketLeft, trackBottom - bracketThicknessPx),
                        size = Size(bracketWidth, bracketThicknessPx)
                    )
                }

                // 3. Live playhead (when provided or scrubbing)
                val effectivePlayheadMs = scrubbingPlayheadMs ?: playheadMs
                if (ready && effectivePlayheadMs != null) {
                    val playheadFraction = (effectivePlayheadMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
                    val playheadX = trackLeft + playheadFraction * timelineWidth
                    val knobRadiusPx = (if (activeDrag == ActiveDrag.PLAYHEAD) 6.dp else 4.5.dp).toPx()
                    val lineStrokePx = 2.dp.toPx()
                    val knobCenterY = trackTop - 1.5.dp.toPx()

                    drawLine(
                        color = Color.White,
                        start = Offset(playheadX, knobCenterY),
                        end = Offset(playheadX, trackBottom + 2.dp.toPx()),
                        strokeWidth = lineStrokePx,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.35f),
                        radius = knobRadiusPx + 1.dp.toPx(),
                        center = Offset(playheadX, knobCenterY)
                    )
                    drawCircle(
                        color = Color.White,
                        radius = knobRadiusPx,
                        center = Offset(playheadX, knobCenterY)
                    )
                }

                // 4. Left & Right Drag Handles
                drawTrimHandle(
                    left = startX - handleWidthPx,
                    top = handleTop,
                    width = handleWidthPx,
                    height = handleHeightPx,
                    cornerRadius = handleCornerPx,
                    color = if (activeDrag == ActiveDrag.START) TrimAccentRedActive else TrimAccentRed
                )
                drawTrimHandle(
                    left = endX,
                    top = handleTop,
                    width = handleWidthPx,
                    height = handleHeightPx,
                    cornerRadius = handleCornerPx,
                    color = if (activeDrag == ActiveDrag.END) TrimAccentRedActive else TrimAccentRed
                )
            }
        }
    }
}

private fun DrawScope.drawTrimHandle(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cornerRadius: Float,
    color: Color
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(cornerRadius, cornerRadius)
    )

    val centerX = left + width / 2f
    val centerY = top + height / 2f

    // Subtle vertical white ticks above and below the chevrons
    val tickHeight = 5.dp.toPx()
    val tickStroke = 1.4.dp.toPx()
    val tickOffset = 13.dp.toPx()
    val tickColor = Color.White.copy(alpha = 0.55f)

    drawLine(
        color = tickColor,
        start = Offset(centerX, centerY - tickOffset - tickHeight),
        end = Offset(centerX, centerY - tickOffset),
        strokeWidth = tickStroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = tickColor,
        start = Offset(centerX, centerY + tickOffset),
        end = Offset(centerX, centerY + tickOffset + tickHeight),
        strokeWidth = tickStroke,
        cap = StrokeCap.Round
    )

    // Crisp white <> double chevron icon
    val chevronHalfH = 4.5.dp.toPx()
    val chevronW = 3.2.dp.toPx()
    val chevronGap = 1.6.dp.toPx()
    val chevronStroke = Stroke(
        width = 1.8.dp.toPx(),
        cap = StrokeCap.Round,
        join = StrokeJoin.Round
    )

    val leftChevron = Path().apply {
        moveTo(centerX - chevronGap, centerY - chevronHalfH)
        lineTo(centerX - chevronGap - chevronW, centerY)
        lineTo(centerX - chevronGap, centerY + chevronHalfH)
    }
    val rightChevron = Path().apply {
        moveTo(centerX + chevronGap, centerY - chevronHalfH)
        lineTo(centerX + chevronGap + chevronW, centerY)
        lineTo(centerX + chevronGap, centerY + chevronHalfH)
    }

    drawPath(path = leftChevron, color = Color.White, style = chevronStroke)
    drawPath(path = rightChevron, color = Color.White, style = chevronStroke)
}
