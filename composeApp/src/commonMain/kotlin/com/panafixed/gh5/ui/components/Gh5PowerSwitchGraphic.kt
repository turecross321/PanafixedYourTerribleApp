package com.panafixed.gh5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Side-by-side studio-lit comparison of the Lumix GH5 power switch:
 * left = OFF (directly above "Disconnect & power off"),
 * right = ON (directly above "Disconnect only").
 */
@Composable
fun Gh5PowerSwitchGraphic(
    modifier: Modifier = Modifier,
    offAction: (@Composable () -> Unit)? = null,
    onAction: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Gh5PowerSwitchCard(
            isSwitchOn = false,
            action = offAction,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        Gh5PowerSwitchCard(
            isSwitchOn = true,
            action = onAction,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun Gh5PowerSwitchCard(
    isSwitchOn: Boolean,
    action: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val offHighlight = MaterialTheme.colorScheme.primary
    val onHighlight = Color(0xFF42D674)
    val outerBorderColor = if (isSwitchOn) {
        MaterialTheme.colorScheme.outlineVariant
    } else {
        offHighlight.copy(alpha = 0.55f)
    }
    val graphicBorderColor = if (isSwitchOn) {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    } else {
        offHighlight.copy(alpha = 0.5f)
    }
    val textMeasurer = rememberTextMeasurer(cacheSize = 24)
    val outerShape = RoundedCornerShape(14.dp)
    val graphicShape = RoundedCornerShape(10.dp)

    Surface(
        modifier = modifier,
        shape = outerShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.25.dp, outerBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isSwitchOn) "ON" else "OFF",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(260f / 148f)
                    .clip(graphicShape)
                    .border(1.dp, graphicBorderColor, graphicShape),
                contentAlignment = Alignment.Center
            ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val u = w / 260f

            // 1. Matte magnesium-alloy top deck background
            drawRect(
                brush = Brush.linearGradient(
                    colors = if (isLight) {
                        listOf(Color(0xFF282B31), Color(0xFF1D2025), Color(0xFF17191E))
                    } else {
                        listOf(Color(0xFF22252B), Color(0xFF17191E), Color(0xFF111317))
                    },
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            )

            // Subtle top-left studio key-light sheen across the deck
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(w * 0.28f, h * 0.18f),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.28f, h * 0.18f)
            )

            fun point(x: Float, y: Float) = Offset(x * u, y * u)

            // Engraved markings scale with the hardware. Use the same density for
            // conversion and measurement, independent of system text preferences.
            val engravingDensity = Density(density, fontScale = 1f)
            fun label(text: String, center: Offset, height: Float, color: Color = Color(0xFFDCE0E7)) {
                val layout = textMeasurer.measure(
                    text = text,
                    style = TextStyle(
                        color = color,
                        fontSize = with(engravingDensity) { (height * u).toSp() },
                        fontWeight = FontWeight.Bold
                    ),
                    density = engravingDensity,
                    softWrap = false
                )
                drawText(layout, topLeft = center - Offset(layout.size.width / 2f, layout.size.height / 2f))
            }

            val edge = Path().apply {
                moveTo(0f, 138f * u)
                lineTo(160f * u, 138f * u)
                quadraticTo(246f * u, 148f * u, w, 108f * u)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(edge, Color(0xFF0D0F13))
            drawPath(edge, Color.White.copy(alpha = 0.14f), style = Stroke(u))

            val dialCenter = point(76f, 66f)
            val dialOuterR = 51f * u
            val dialTopR = 46f * u
            fun radial(degrees: Float, distance: Float): Offset {
                val angle = degrees * PI.toFloat() / 180f
                return dialCenter + point(cos(angle), sin(angle)) * distance
            }

            // Drop shadow under mode dial
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(dialCenter.x + 2f * u, dialCenter.y + 4f * u),
                    radius = dialOuterR * 1.22f
                ),
                radius = dialOuterR * 1.22f,
                center = Offset(dialCenter.x + 2f * u, dialCenter.y + 4f * u)
            )

            // The tab extends from under the dial. Its stripe aligns with either OFF or ON.
            val offAngle = 35f
            val onAngle = 15f
            val leverAngle = if (isSwitchOn) onAngle else offAngle
            val off = radial(offAngle, 87f)
            val on = radial(onAngle, 82f)
            val collarRadius = 60f * u
            drawArc(
                Color(0xFF0B0D11), 12f, 24f, false,
                dialCenter - Offset(collarRadius, collarRadius),
                Size(collarRadius * 2, collarRadius * 2),
                style = Stroke(10f * u, cap = StrokeCap.Round)
            )
            rotate(leverAngle, dialCenter) {
                val tab = point(121f, 56f)
                val tabSize = Size(24f * u, 20f * u)
                val corner = CornerRadius(5f * u)
                drawRoundRect(Color.Black.copy(alpha = 0.6f), tab + point(2f, 2f), tabSize, corner)
                drawRoundRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF565E6D), Color(0xFF292E37), Color(0xFF15181E)),
                        tab.y, tab.y + tabSize.height
                    ), tab, tabSize, corner
                )
                drawRoundRect(Color(0xFF818999), tab, tabSize, corner, style = Stroke(0.8f * u))
                drawLine(Color.White, point(132f, 66f), point(141f, 66f), 3.6f * u, StrokeCap.Round)
            }

            // Knurled outer ring
            drawCircle(
                color = Color(0xFF14161A),
                radius = dialOuterR,
                center = dialCenter
            )
            val teethCount = 44
            for (i in 0 until teethCount) {
                val angle = (i.toFloat() / teethCount) * (2f * PI.toFloat())
                val x1 = dialCenter.x + cos(angle) * (dialTopR - 0.5f * u)
                val y1 = dialCenter.y + sin(angle) * (dialTopR - 0.5f * u)
                val x2 = dialCenter.x + cos(angle) * (dialOuterR - 0.5f * u)
                val y2 = dialCenter.y + sin(angle) * (dialOuterR - 0.5f * u)
                val shade = if (sin(angle - 0.8f) < 0f) 0.24f else 0.08f
                drawLine(
                    color = Color.White.copy(alpha = shade),
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = 1.3f * u,
                    cap = StrokeCap.Round
                )
            }

            // Anodized dial top face
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF2B2E35), Color(0xFF181A1F), Color(0xFF101216)),
                    start = Offset(dialCenter.x - dialTopR, dialCenter.y - dialTopR),
                    end = Offset(dialCenter.x + dialTopR, dialCenter.y + dialTopR)
                ),
                radius = dialTopR,
                center = dialCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.14f),
                radius = dialTopR,
                center = dialCenter,
                style = Stroke(width = 0.9f * u)
            )

            // White mode index mark to the left of dial
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(dialCenter.x - dialOuterR - 11f * u, dialCenter.y - 2.2f * u),
                size = Size(6.5f * u, 4.4f * u),
                cornerRadius = CornerRadius(2f * u, 2f * u)
            )

            // The selected mode reads upright beside the fixed index at nine o'clock.
            val modes = listOf("C1", "C2", "C3", "filter", "iA", "P", "A", "S", "M", "M")
            modes.forEachIndexed { index, mode ->
                val angle = 180f + index * (360f / modes.size)
                val center = radial(angle, 34f)
                rotate(angle - 180f, center) {
                    if (mode == "filter") {
                        // Creative control palette
                        drawCircle(Color(0xFFDCE0E7), 4.5f * u, center)
                        val ink = Color(0xFF20232A)
                        drawCircle(ink, 2.2f * u, center + point(3f, 2f))
                        for (i in 0..2) {
                            drawCircle(ink, 0.85f * u, center + point(-2f + i * 2f, if (i == 1) -2.5f else -1f))
                        }
                    } else if (index == modes.lastIndex) {
                        // Creative video mode
                        drawRoundRect(Color.White, center - point(8f, 2.5f), Size(5f * u, 5f * u), CornerRadius(u))
                        val lens = Path().apply {
                            moveTo(center.x - 3f * u, center.y)
                            lineTo(center.x - u, center.y - 2f * u)
                            lineTo(center.x - u, center.y + 2f * u)
                            close()
                        }
                        drawPath(lens, Color.White)
                        label(mode, center + point(4f, 0f), 7f)
                    } else {
                        label(mode, center, 9.5f)
                    }
                }
            }

            // Center lock button on Mode Dial
            drawCircle(
                color = Color(0xFF0E1013),
                radius = 16.5f * u,
                center = dialCenter
            )
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF3A3E47), Color(0xFF1A1C21)),
                    start = Offset(dialCenter.x - 12f * u, dialCenter.y - 12f * u),
                    end = Offset(dialCenter.x + 12f * u, dialCenter.y + 12f * u)
                ),
                radius = 12.5f * u,
                center = dialCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = 12.5f * u,
                center = dialCenter,
                style = Stroke(width = 0.8f * u)
            )

            if (!isSwitchOn) {
                val badge = off - point(16f, 9f)
                val badgeSize = Size(32f * u, 18f * u)
                val badgeCorner = CornerRadius(9f * u)
                drawRoundRect(offHighlight.copy(alpha = 0.22f), badge, badgeSize, badgeCorner)
                drawRoundRect(offHighlight, badge, badgeSize, badgeCorner, style = Stroke(1.3f * u))
                label("OFF", off, 10f, Color.White)
                label("ON", on, 8f, Color(0xFF9EA6B4))
            } else {
                val badge = on - point(14f, 8.5f)
                val badgeSize = Size(28f * u, 17f * u)
                val badgeCorner = CornerRadius(8.5f * u)
                drawRoundRect(onHighlight.copy(alpha = 0.24f), badge, badgeSize, badgeCorner)
                drawRoundRect(onHighlight, badge, badgeSize, badgeCorner, style = Stroke(1.3f * u))
                label("OFF", off, 8.5f, Color(0xFF9EA6B4))
                label("ON", on, 9.5f, Color.White)
            }

            fun led(center: Offset, light: Color, core: Color) {
                drawCircle(Color(0xFF0A0C10), 4f * u, center)
                drawCircle(
                    Brush.radialGradient(listOf(light.copy(alpha = 0.58f), Color.Transparent), center, 10f * u),
                    10f * u, center
                )
                drawCircle(light, 2.8f * u, center)
                drawCircle(core, 1.8f * u, center)
            }
            led(point(178f, 91f), Color(0xFF72E943), Color(0xFFDCFFBC))

            // 5. Right-side GH5 buttons (WB, ISO, Fn1, Red REC, blue WIRELESS LED) for instant context
            fun drawRoundButton(cx: Float, cy: Float, r: Float, marking: String? = null, redDot: Boolean = false) {
                val center = Offset(cx * u, cy * u)
                drawCircle(color = Color(0xFF0C0E11), radius = (r + 1.4f) * u, center = center)
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF333740), Color(0xFF1A1D22)),
                        start = Offset((cx - r) * u, (cy - r) * u),
                        end = Offset((cx + r) * u, (cy + r) * u)
                    ),
                    radius = r * u,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = r * u,
                    center = center,
                    style = Stroke(width = 0.7f * u)
                )
                if (marking != null) label(marking, center, 7.5f)
                if (redDot) {
                    drawCircle(Color(0xFFD9382E), r * 0.34f * u, center)
                    drawCircle(Color(0xFFFF827A), 1.2f * u, center - point(1.2f, 1.2f))
                }
            }

            drawRoundButton(166f, 28f, 12f, "WB")
            drawRoundButton(201f, 28f, 12f, "ISO")
            drawRoundButton(236f, 28f, 12f, "±")
            drawRoundButton(177f, 61f, 12f, "Fn1")
            drawRoundButton(218f, 66f, 16f, redDot = true)

            label("WIRELESS", point(207f, 104f), 7f, Color(0xFFB4BBC7))
            led(point(207f, 116f), Color(0xFF398BFF), Color(0xFFC6ECFF))
        }
            }

            if (action != null) {
                Spacer(Modifier.weight(1f))
                action()
            }
        }
    }
}
