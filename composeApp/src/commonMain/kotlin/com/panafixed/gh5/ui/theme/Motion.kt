package com.panafixed.gh5.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp

internal const val OverlayEnterDurationMs = 280
internal const val OverlayExitDurationMs = 240
internal const val PredictiveBackCommitDurationMs = 210
internal const val PredictiveBackCancelDurationMs = 200

// Material 3 standard decelerating curve: immediate response with lower peak per-frame
// pixel jump on >60Hz (90Hz/120Hz) sample-and-hold OLED displays.
internal val OverlayStandardEasing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

internal val PredictiveBackCardCornerRadius = 28.dp
internal val PredictiveBackCardShape = RoundedCornerShape(PredictiveBackCardCornerRadius)

internal fun <T> motionTween(durationMillis: Int = 180) =
    tween<T>(durationMillis, easing = FastOutSlowInEasing)

internal val panelEnter = fadeIn(motionTween()) +
    expandVertically(motionTween(220), expandFrom = Alignment.Top)
internal val panelExit = fadeOut(motionTween(150)) +
    shrinkVertically(motionTween(), shrinkTowards = Alignment.Top)

// Keep the repeating cue slower than taps and panel transitions.
@Composable
internal fun rememberStatusPulse(): State<Float> =
    rememberInfiniteTransition(label = "Status pulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(motionTween(850), RepeatMode.Reverse),
        label = "Status intensity"
    )
