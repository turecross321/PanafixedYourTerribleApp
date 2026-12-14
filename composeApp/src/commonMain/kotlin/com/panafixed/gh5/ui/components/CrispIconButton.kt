package com.panafixed.gh5.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Icon button with Compose-driven press feedback instead of Android's platform RippleDrawable.
 *
 * Platform RippleDrawable spawns a ~450ms RenderThread-only RTAnimation that contends with
 * Compose's Choreographer frames during 90Hz/120Hz full-screen transitions.
 */
@Composable
fun CrispIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val highlightColor = MaterialTheme.colorScheme.onBackground
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.14f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 55 else 110),
        label = "Icon press"
    )
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .drawBehind {
                if (pressAlpha > 0.001f) {
                    drawCircle(highlightColor.copy(alpha = pressAlpha))
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
