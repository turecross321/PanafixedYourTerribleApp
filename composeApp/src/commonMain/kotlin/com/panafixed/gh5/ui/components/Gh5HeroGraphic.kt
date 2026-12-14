package com.panafixed.gh5.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import com.panafixed.gh5.ui.theme.motionTween
import com.panafixed.gh5.ui.theme.rememberStatusPulse

/**
 * Studio-lit, Tesla-style hero centerpiece rendering the Lumix DC-GH5
 * with sculpted magnesium-alloy shading, metallic rim highlights, and
 * multi-coated optical lens glass floating seamlessly on the dark canvas.
 */
@Composable
fun Gh5HeroGraphic(
    connectionState: ConnectionPipelineState,
    isRecording: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val studioAccentState = animateColorAsState(
        targetValue = when {
            isRecording -> semantic.recording
            connectionState.isConnected -> semantic.ready
            connectionState.isBusy -> Color(0xFF3E8BFF)
            else -> if (isLight) Color(0xFF94A3B8) else Color(0xFF7A8599)
        },
        animationSpec = motionTween(320),
        label = "Studio accent"
    )
    val recordLedState = animateColorAsState(
        targetValue = if (isRecording) semantic.recording else Color(0xFFC82D25),
        animationSpec = motionTween(),
        label = "Record accent"
    )
    val pulse = if (isRecording) rememberStatusPulse() else null
    val cameraAlphaState = animateFloatAsState(
        targetValue = if (connectionState.isConnected) 1f else 0.42f,
        animationSpec = motionTween(320),
        label = "Camera brightness"
    )
    val isConnected = connectionState.isConnected

    Box(
        modifier = modifier
            .widthIn(max = 312.dp)
            .fillMaxWidth()
            .aspectRatio(300f / 192f),
        contentAlignment = Alignment.Center
    ) {
        // 1. Lightweight studio halo in its own Canvas so the 25+ gradient static camera body
        // below stays cached in a single GPU Offscreen layer even while accent/alpha animate.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val studioAccent = studioAccentState.value
            val intensity = pulse?.value ?: 1f
            val haloAlpha = when {
                pulse != null -> if (isLight) 0.18f * intensity else 0.28f * intensity
                isConnected -> if (isLight) 0.10f else 0.16f
                else -> if (isLight) 0.03f else 0.04f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        studioAccent.copy(alpha = haloAlpha),
                        studioAccent.copy(alpha = haloAlpha * 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.51f, size.height * 0.46f),
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = Offset(w * 0.51f, size.height * 0.46f)
            )
        }

        // 2. Purely static magnesium camera body cached via drawWithCache + Offscreen GPU layer.
        // Never reads studioAccent, recordLed, or pulse, so Connect/Cancel/Record transitions
        // never re-record or re-rasterize the 25+ gradients.
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = cameraAlphaState.value
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val u = w / 300f

                    val keyLightBrush = if (!isLight) {
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.06f), Color.Transparent),
                            center = Offset(w * 0.50f, h * 0.24f),
                            radius = w * 0.36f
                        )
                    } else null

                    val floorShadowBrush = Brush.radialGradient(
                        colors = if (isLight) {
                            listOf(
                                Color(0xFF1A202C).copy(alpha = 0.18f),
                                Color(0xFF1A202C).copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color.Black.copy(alpha = 0.75f),
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        },
                        center = Offset(w * 0.50f, h * 0.89f),
                        radius = w * 0.42f
                    )

                    val bodyLeft = w * 0.12f
                    val bodyTop = h * 0.27f
                    val bodyW = w * 0.76f
                    val bodyH = h * 0.58f
                    val bodyRadius = 17f * u

                    val rightDialBrush = Brush.horizontalGradient(
                        colors = if (isLight) {
                            listOf(Color(0xFF2E333D), Color(0xFF4D5463), Color(0xFF323742))
                        } else {
                            listOf(Color(0xFF1D2026), Color(0xFF3A3F4A), Color(0xFF20232A))
                        },
                        startX = w * 0.67f,
                        endX = w * 0.81f
                    )
                    val rightDialRimBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isLight) 0.42f else 0.32f),
                            Color.Transparent
                        ),
                        startX = w * 0.675f,
                        endX = w * 0.80f
                    )
                    val modeDialBrush = Brush.horizontalGradient(
                        colors = if (isLight) {
                            listOf(Color(0xFF2E333D), Color(0xFF525A6A), Color(0xFF343A46))
                        } else {
                            listOf(Color(0xFF1D2026), Color(0xFF3E4450), Color(0xFF22262E))
                        },
                        startX = w * 0.23f,
                        endX = w * 0.35f
                    )
                    val modeDialRimBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isLight) 0.38f else 0.28f),
                            Color.Transparent
                        ),
                        startX = w * 0.24f,
                        endX = w * 0.345f
                    )
                    val shutterBrush = Brush.verticalGradient(
                        colors = if (isLight) {
                            listOf(Color(0xFF727B8B), Color(0xFF3C424F))
                        } else {
                            listOf(Color(0xFF5A616E), Color(0xFF2A2E37))
                        }
                    )

                    val evfPath = Path().apply {
                        moveTo(w * 0.36f, bodyTop + 4f * u)
                        lineTo(w * 0.405f, h * 0.125f)
                        quadraticTo(w * 0.42f, h * 0.10f, w * 0.455f, h * 0.10f)
                        lineTo(w * 0.565f, h * 0.10f)
                        quadraticTo(w * 0.60f, h * 0.10f, w * 0.615f, h * 0.125f)
                        lineTo(w * 0.66f, bodyTop + 4f * u)
                        close()
                    }
                    val evfBrush = Brush.verticalGradient(
                        colors = if (isLight) {
                            listOf(Color(0xFF474E5C), Color(0xFF2E333E), Color(0xFF242831))
                        } else {
                            listOf(Color(0xFF343943), Color(0xFF1D2027), Color(0xFF13151A))
                        },
                        startY = h * 0.10f,
                        endY = bodyTop + 6f * u
                    )
                    val hotShoeBrush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF454B57), Color(0xFF7C8494), Color(0xFF454B57)),
                        startX = w * 0.455f,
                        endX = w * 0.565f
                    )
                    val evfHighlightBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isLight) 0.40f else 0.28f),
                            Color.Transparent
                        ),
                        startX = w * 0.42f,
                        endX = w * 0.60f
                    )

                    val bodyShellBrush = Brush.verticalGradient(
                        colors = if (isLight) {
                            listOf(
                                Color(0xFF3E4451),
                                Color(0xFF303540),
                                Color(0xFF262A32),
                                Color(0xFF1F232A)
                            )
                        } else {
                            listOf(
                                Color(0xFF2B2F38),
                                Color(0xFF1B1E24),
                                Color(0xFF111317),
                                Color(0xFF0A0C0F)
                            )
                        },
                        startY = bodyTop,
                        endY = bodyTop + bodyH
                    )
                    val bodyRimBrush = Brush.verticalGradient(
                        colors = if (isLight) {
                            listOf(
                                Color.White.copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.10f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.06f),
                                Color.Transparent
                            )
                        },
                        startY = bodyTop,
                        endY = bodyTop + bodyH
                    )
                    val gripBrush = Brush.horizontalGradient(
                        colors = if (isLight) {
                            listOf(
                                Color(0xFF2A2E37),
                                Color(0xFF3A404D),
                                Color(0xFF22262E)
                            )
                        } else {
                            listOf(
                                Color(0xFF191C22),
                                Color(0xFF262A33),
                                Color(0xFF101216)
                            )
                        },
                        startX = bodyLeft + 2f * u,
                        endX = bodyLeft + w * 0.185f
                    )
                    val gripHighlightBrush = Brush.verticalGradient(
                        colors = if (isLight) {
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.05f),
                                Color.Transparent
                            )
                        },
                        startY = bodyTop + 16f * u,
                        endY = bodyTop + bodyH - 16f * u
                    )

                    val lensCenter = Offset(w * 0.525f, h * 0.565f)
                    val mountOuterR = h * 0.355f
                    val barrelR = h * 0.312f
                    val innerBezelR = h * 0.252f
                    val glassR = h * 0.205f

                    val lensShadowBrush = Brush.radialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (isLight) 0.42f else 0.78f),
                            Color.Transparent
                        ),
                        center = Offset(lensCenter.x + 2f * u, lensCenter.y + 6f * u),
                        radius = mountOuterR * 1.18f
                    )
                    val mountFlangeBrush = Brush.linearGradient(
                        colors = if (isLight) {
                            listOf(
                                Color(0xFF727C8E),
                                Color(0xFF343A46),
                                Color(0xFF242831),
                                Color(0xFF545C6C)
                            )
                        } else {
                            listOf(
                                Color(0xFF5A6272),
                                Color(0xFF22262E),
                                Color(0xFF14161B),
                                Color(0xFF3E4450)
                            )
                        },
                        start = Offset(lensCenter.x - mountOuterR, lensCenter.y - mountOuterR),
                        end = Offset(lensCenter.x + mountOuterR, lensCenter.y + mountOuterR)
                    )
                    val barrelBrush = Brush.radialGradient(
                        colors = if (isLight) {
                            listOf(Color(0xFF303540), Color(0xFF1E222A))
                        } else {
                            listOf(Color(0xFF1E2128), Color(0xFF0E1014))
                        },
                        center = Offset(lensCenter.x - 6f * u, lensCenter.y - 8f * u),
                        radius = barrelR
                    )
                    val focusRingBrush = Brush.linearGradient(
                        colors = if (isLight) {
                            listOf(
                                Color.White.copy(alpha = 0.48f),
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.24f)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.38f),
                                Color.White.copy(alpha = 0.05f),
                                Color.Transparent,
                                Color.White.copy(alpha = 0.16f)
                            )
                        },
                        start = Offset(lensCenter.x - barrelR, lensCenter.y - barrelR),
                        end = Offset(lensCenter.x + barrelR, lensCenter.y + barrelR)
                    )
                    val trimRingBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF6B7485),
                            Color(0xFF2D323C),
                            Color(0xFF535B6B)
                        ),
                        start = Offset(lensCenter.x - innerBezelR, lensCenter.y - innerBezelR),
                        end = Offset(lensCenter.x + innerBezelR, lensCenter.y + innerBezelR)
                    )
                    val primaryGlassBrush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF182A3E),
                            Color(0xFF0D1520),
                            Color(0xFF040608)
                        ),
                        center = Offset(lensCenter.x - glassR * 0.24f, lensCenter.y - glassR * 0.24f),
                        radius = glassR * 1.15f
                    )
                    val secondaryCoatingBrush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF8B6BFF).copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(lensCenter.x + glassR * 0.36f, lensCenter.y + glassR * 0.34f),
                        radius = glassR * 0.38f
                    )

                    onDrawBehind {
                        // Subtle white overhead key-light reflection pool
                        if (keyLightBrush != null) {
                            drawOval(
                                brush = keyLightBrush,
                                topLeft = Offset(w * 0.14f, h * 0.02f),
                                size = Size(w * 0.72f, h * 0.44f)
                            )
                        }

                        // Grounded floor contact shadow
                        drawOval(
                            brush = floorShadowBrush,
                            topLeft = Offset(w * 0.10f, h * 0.82f),
                            size = Size(w * 0.80f, h * 0.14f)
                        )

                        // Top dials
                        drawRoundRect(
                            brush = rightDialBrush,
                            topLeft = Offset(w * 0.67f, h * 0.195f),
                            size = Size(w * 0.135f, h * 0.085f),
                            cornerRadius = CornerRadius(4f * u, 4f * u)
                        )
                        drawLine(
                            brush = rightDialRimBrush,
                            start = Offset(w * 0.68f, h * 0.20f),
                            end = Offset(w * 0.80f, h * 0.20f),
                            strokeWidth = 1.1f * u,
                            cap = StrokeCap.Round
                        )
                        drawRoundRect(
                            brush = modeDialBrush,
                            topLeft = Offset(w * 0.235f, h * 0.20f),
                            size = Size(w * 0.115f, h * 0.08f),
                            cornerRadius = CornerRadius(4f * u, 4f * u)
                        )
                        drawLine(
                            brush = modeDialRimBrush,
                            start = Offset(w * 0.24f, h * 0.205f),
                            end = Offset(w * 0.345f, h * 0.205f),
                            strokeWidth = 1.0f * u,
                            cap = StrokeCap.Round
                        )
                        drawRoundRect(
                            brush = shutterBrush,
                            topLeft = Offset(w * 0.165f, h * 0.222f),
                            size = Size(w * 0.056f, h * 0.055f),
                            cornerRadius = CornerRadius(5f * u, 5f * u)
                        )

                        // Sculpted EVF / Pentaprism housing
                        drawPath(path = evfPath, brush = evfBrush)
                        if (isLight) {
                            drawPath(
                                path = evfPath,
                                color = Color.Black.copy(alpha = 0.10f),
                                style = Stroke(width = 0.9f * u)
                            )
                        }
                        drawRoundRect(
                            brush = hotShoeBrush,
                            topLeft = Offset(w * 0.455f, h * 0.088f),
                            size = Size(w * 0.11f, h * 0.018f),
                            cornerRadius = CornerRadius(2f * u, 2f * u)
                        )
                        drawLine(
                            brush = evfHighlightBrush,
                            start = Offset(w * 0.425f, h * 0.108f),
                            end = Offset(w * 0.595f, h * 0.108f),
                            strokeWidth = 1.2f * u,
                            cap = StrokeCap.Round
                        )

                        // Main magnesium-alloy camera body shell
                        drawRoundRect(
                            brush = bodyShellBrush,
                            topLeft = Offset(bodyLeft, bodyTop),
                            size = Size(bodyW, bodyH),
                            cornerRadius = CornerRadius(bodyRadius, bodyRadius)
                        )
                        drawRoundRect(
                            brush = bodyRimBrush,
                            topLeft = Offset(bodyLeft + 0.5f * u, bodyTop + 0.5f * u),
                            size = Size(bodyW - 1f * u, bodyH - 1f * u),
                            cornerRadius = CornerRadius(bodyRadius, bodyRadius),
                            style = Stroke(width = 1.0f * u)
                        )
                        if (isLight) {
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.12f),
                                topLeft = Offset(bodyLeft, bodyTop),
                                size = Size(bodyW, bodyH),
                                cornerRadius = CornerRadius(bodyRadius, bodyRadius),
                                style = Stroke(width = 1.0f * u)
                            )
                        }

                        // Ergonomic leatherette grip
                        drawRoundRect(
                            brush = gripBrush,
                            topLeft = Offset(bodyLeft + 3f * u, bodyTop + 10f * u),
                            size = Size(w * 0.165f, bodyH - 18f * u),
                            cornerRadius = CornerRadius(14f * u, 14f * u)
                        )
                        drawLine(
                            brush = gripHighlightBrush,
                            start = Offset(bodyLeft + w * 0.092f, bodyTop + 16f * u),
                            end = Offset(bodyLeft + w * 0.092f, bodyTop + bodyH - 16f * u),
                            strokeWidth = 2.2f * u,
                            cap = StrokeCap.Round
                        )

                        // AF-assist bezel (dynamic inner LED drawn in foreground Canvas)
                        drawCircle(
                            color = Color(0xFF3E4452),
                            radius = 3.2f * u,
                            center = Offset(w * 0.34f, bodyTop + 16f * u)
                        )

                        // Lens-release button
                        drawCircle(
                            color = if (isLight) Color(0xFF363C47) else Color(0xFF272B33),
                            radius = 4.2f * u,
                            center = Offset(w * 0.765f, bodyTop + bodyH * 0.62f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = if (isLight) 0.22f else 0.14f),
                            radius = 4.2f * u,
                            center = Offset(w * 0.765f, bodyTop + bodyH * 0.62f),
                            style = Stroke(width = 0.8f * u)
                        )

                        // Precision MFT Lens Barrel & Multi-Coated Optical Glass
                        drawCircle(
                            brush = lensShadowBrush,
                            radius = mountOuterR * 1.18f,
                            center = Offset(lensCenter.x + 2f * u, lensCenter.y + 6f * u)
                        )
                        drawCircle(
                            brush = mountFlangeBrush,
                            radius = mountOuterR,
                            center = lensCenter
                        )
                        drawCircle(
                            brush = barrelBrush,
                            radius = barrelR,
                            center = lensCenter
                        )
                        drawCircle(
                            brush = focusRingBrush,
                            radius = barrelR,
                            center = lensCenter,
                            style = Stroke(width = 1.4f * u)
                        )
                        drawCircle(
                            brush = trimRingBrush,
                            radius = innerBezelR,
                            center = lensCenter,
                            style = Stroke(width = 1.1f * u)
                        )
                        drawCircle(
                            color = Color(0xFF050608),
                            radius = innerBezelR - 1.5f * u,
                            center = lensCenter
                        )
                        drawCircle(
                            brush = primaryGlassBrush,
                            radius = glassR,
                            center = lensCenter
                        )
                        drawCircle(
                            color = Color(0xFF030406),
                            radius = glassR * 0.44f,
                            center = lensCenter
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.12f),
                            radius = glassR * 0.44f,
                            center = lensCenter,
                            style = Stroke(width = 0.8f * u)
                        )
                        drawCircle(
                            brush = secondaryCoatingBrush,
                            radius = glassR * 0.38f,
                            center = Offset(lensCenter.x + glassR * 0.36f, lensCenter.y + glassR * 0.34f)
                        )
                        // Tiny red lens-mount alignment index dot at 12 o'clock on mount ring
                        drawCircle(
                            color = Color(0xFFD9382E),
                            radius = 1.6f * u,
                            center = Offset(lensCenter.x, lensCenter.y - mountOuterR + 3.2f * u)
                        )
                    }
                }
        )

        // 3. Lightweight foreground dynamic accents (record LED, AF-assist LED, lens sheen + glints).
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = cameraAlphaState.value }
        ) {
            val w = size.width
            val h = size.height
            val u = w / 300f
            val bodyTop = h * 0.27f
            val lensCenter = Offset(w * 0.525f, h * 0.565f)
            val glassR = h * 0.205f
            val studioAccent = studioAccentState.value
            val recordLed = recordLedState.value
            val pulseScale = if (isRecording) (pulse?.value ?: 1f) else 1f

            // Iconic GH5 red video record dot on top deck
            drawCircle(
                color = recordLed,
                radius = 3.6f * u,
                center = Offset(w * 0.292f, h * 0.185f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = 1.2f * u,
                center = Offset(w * 0.288f, h * 0.180f)
            )

            // AF-assist inner LED
            drawCircle(
                color = if (isConnected) studioAccent.copy(alpha = 0.75f * pulseScale) else Color(0xFF20242C),
                radius = 1.6f * u,
                center = Offset(w * 0.34f, bodyTop + 16f * u)
            )

            // Anti-reflective multi-coating emerald/cyan/accent sheen (top-left)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        studioAccent.copy(alpha = 0.36f * pulseScale),
                        Color(0xFF4CA8FF).copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(lensCenter.x - glassR * 0.34f, lensCenter.y - glassR * 0.34f),
                    radius = glassR * 0.56f
                ),
                radius = glassR * 0.56f,
                center = Offset(lensCenter.x - glassR * 0.34f, lensCenter.y - glassR * 0.34f)
            )

            // Razor-sharp curved studio softbox specular crescent on front glass
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.08f)
                    ),
                    start = Offset(lensCenter.x - glassR * 0.72f, lensCenter.y - glassR * 0.72f),
                    end = Offset(lensCenter.x, lensCenter.y)
                ),
                startAngle = 205f,
                sweepAngle = 56f,
                useCenter = false,
                topLeft = Offset(lensCenter.x - glassR * 0.80f, lensCenter.y - glassR * 0.80f),
                size = Size(glassR * 1.60f, glassR * 1.60f),
                style = Stroke(width = 2.0f * u, cap = StrokeCap.Round)
            )

            // Tiny pinpoint glass glint
            drawCircle(
                color = Color.White.copy(alpha = 0.72f),
                radius = 2.0f * u,
                center = Offset(lensCenter.x - glassR * 0.44f, lensCenter.y - glassR * 0.48f)
            )
        }
    }
}
