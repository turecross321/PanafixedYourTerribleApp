package com.panafixed.gh5.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val LumixLcdBg = Color(0xFF1A1B1E)
private val LumixYellow = Color(0xFFF2B800)
private val LumixBlueAccent = Color(0xFF3A82F6)
private val LumixRowText = Color(0xFFF2F2F4)
private val LumixMutedText = Color(0xFF7B7F87)

private data class LumixMenuRow(
    val label: String,
    val trailing: String = "",
    val highlighted: Boolean = false,
    val enabled: Boolean = true
)

private sealed interface LumixScreenMock {
    data object MenuSetButton : LumixScreenMock
    data class MenuList(
        val title: String? = null,
        val page: String? = null,
        val showSidebar: Boolean = true,
        val rows: List<LumixMenuRow>,
        val submenu: List<LumixMenuRow>? = null
    ) : LumixScreenMock
    data class ReadyScreen(
        val isBluetooth: Boolean,
        val message: String,
        val deviceLabel: String = "LUMIX-XXXXXX"
    ) : LumixScreenMock
}

/**
 * Interactive miniature Lumix camera LCD preview that mirrors the real GH5 menu
 * hierarchy so first-time users can tap through each screen before connecting.
 */
@Composable
fun LumixMenuGuideCard(
    useBluetooth: Boolean,
    subStep: Int,
    stepLabel: String,
    onAdvance: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mock = if (useBluetooth) bluetoothMockFor(subStep) else wifiMockFor(subStep)

    val pulseTransition = rememberInfiniteTransition(label = "lumixTapPulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Camera LCD frame
        Surface(
            color = LumixLcdBg,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, Color(0xFF34373E)),
            modifier = Modifier.fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = mock,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "lumixLcdTransition"
            ) { screen ->
                when (screen) {
                    LumixScreenMock.MenuSetButton -> MenuSetDialMock(
                        pulseAlpha = pulseAlpha,
                        onTapTarget = onAdvance
                    )

                    is LumixScreenMock.MenuList -> LumixMenuListMock(
                        screen = screen,
                        pulseAlpha = pulseAlpha,
                        onTapHighlighted = onAdvance
                    )

                    is LumixScreenMock.ReadyScreen -> LumixReadyMock(screen = screen)
                }
            }
        }

        Text(
            text = stepLabel,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MenuSetDialMock(
    pulseAlpha: Float,
    onTapTarget: () -> Unit
) {
    val pressTransition = rememberInfiniteTransition(label = "menuSetPress")
    val pressScale by pressTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1600
                1f at 0
                1f at 500
                0.86f at 760 using FastOutSlowInEasing
                1f at 1050 using FastOutSlowInEasing
                1f at 1600
            }
        ),
        label = "menuSetScale"
    )
    val rippleScale by pressTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1600
                0.85f at 0
                0.85f at 680
                1.45f at 1350 using FastOutSlowInEasing
                1.45f at 1600
            }
        ),
        label = "menuSetRippleScale"
    )
    val rippleAlpha by pressTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1600
                0f at 0
                0f at 680
                0.7f at 780
                0f at 1350
                0f at 1600
            }
        ),
        label = "menuSetRippleAlpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        // Stylized camera LCD preview on left
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF101215))
                .border(1.dp, Color(0xFF2D3038), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(2.dp)
                    .background(Color(0xFF39D353))
            )
        }
        Spacer(Modifier.width(14.dp))
        // Stylized GH5 rear control wheel with animated MENU/SET press
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(Color(0xFF24262B))
                .border(2.dp, Color(0xFF3C4049), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = rippleScale
                        scaleY = rippleScale
                        alpha = rippleAlpha
                    }
                    .border(2.dp, LumixYellow, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .clip(CircleShape)
                    .background(LumixYellow.copy(alpha = 0.22f + pulseAlpha * 0.18f))
                    .border(2.dp, LumixYellow.copy(alpha = pulseAlpha), CircleShape)
                    .clickable(onClick = onTapTarget),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MENU\n/SET",
                    color = LumixRowText,
                    fontSize = 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun LumixMenuListMock(
    screen: LumixScreenMock.MenuList,
    pulseAlpha: Float,
    onTapHighlighted: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        if (screen.showSidebar) {
            Column(
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxHeight()
                    .padding(end = 4.dp),
                verticalArrangement = Arrangement.SpaceEvenly,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.CameraAlt, null, tint = LumixMutedText, modifier = Modifier.size(15.dp))
                Icon(Icons.Outlined.Videocam, null, tint = LumixMutedText, modifier = Modifier.size(15.dp))
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(LumixBlueAccent.copy(alpha = 0.22f))
                        .border(1.dp, LumixBlueAccent, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Build, null, tint = LumixBlueAccent, modifier = Modifier.size(14.dp))
                }
                Icon(Icons.Outlined.Person, null, tint = LumixMutedText, modifier = Modifier.size(15.dp))
                Icon(Icons.Outlined.PlayArrow, null, tint = LumixMutedText, modifier = Modifier.size(15.dp))
            }
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .fillMaxHeight()
                    .background(LumixBlueAccent)
            )
            Spacer(Modifier.width(6.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (screen.title != null || screen.page != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 1.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = screen.title.orEmpty(),
                        color = LumixBlueAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = screen.page.orEmpty(),
                        color = LumixMutedText,
                        fontSize = 10.sp
                    )
                }
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    screen.rows.forEach { row ->
                        LumixRowItem(
                            row = row,
                            pulseAlpha = pulseAlpha,
                            onTapHighlighted = onTapHighlighted
                        )
                    }
                }
                if (screen.submenu != null) {
                    var showSubmenu by remember(screen) { mutableStateOf(false) }
                    LaunchedEffect(screen) {
                        delay(260)
                        showSubmenu = true
                    }
                    val submenuProgress by animateFloatAsState(
                        targetValue = if (showSubmenu) 1f else 0f,
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        label = "submenuReveal"
                    )
                    Spacer(Modifier.width(6.dp))
                    Column(
                        modifier = Modifier
                            .width(68.dp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                alpha = submenuProgress
                                translationX = (1f - submenuProgress) * 20f
                            }
                            .background(Color(0xFF23252A), RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFF3A3D45), RoundedCornerShape(6.dp))
                            .padding(3.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        screen.submenu.forEach { sub ->
                            LumixRowItem(
                                row = sub,
                                pulseAlpha = pulseAlpha,
                                onTapHighlighted = onTapHighlighted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LumixRowItem(
    row: LumixMenuRow,
    pulseAlpha: Float,
    onTapHighlighted: () -> Unit
) {
    val bg = if (row.highlighted) LumixYellow else Color.Transparent
    val fg = when {
        row.highlighted -> Color(0xFF111317)
        !row.enabled -> LumixMutedText
        else -> LumixRowText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .then(
                if (row.highlighted) {
                    Modifier
                        .border(1.5.dp, Color.White.copy(alpha = pulseAlpha), RoundedCornerShape(4.dp))
                        .clickable(onClick = onTapHighlighted)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = row.label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = if (row.highlighted) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (row.trailing.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = row.trailing,
                color = fg,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun LumixReadyMock(screen: LumixScreenMock.ReadyScreen) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF6B707B), RoundedCornerShape(6.dp))
                .background(Color(0xFF141518), RoundedCornerShape(6.dp))
                .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (screen.isBluetooth) Icons.Outlined.Bluetooth else Icons.Outlined.Wifi,
                    contentDescription = null,
                    tint = LumixBlueAccent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = screen.message,
                    color = LumixRowText,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = screen.deviceLabel,
                    color = LumixYellow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun bluetoothMockFor(step: Int): LumixScreenMock = when (step) {
    0 -> LumixScreenMock.MenuSetButton
    1 -> LumixScreenMock.MenuList(
        page = "1/5",
        rows = listOf(
            LumixMenuRow("Clock Set"),
            LumixMenuRow("World Time"),
            LumixMenuRow("Travel Date"),
            LumixMenuRow("Wi-Fi"),
            LumixMenuRow("Bluetooth", highlighted = true),
            LumixMenuRow("Power / Wireless Indicator", trailing = "ON")
        )
    )
    2 -> LumixScreenMock.MenuList(
        title = "Bluetooth",
        page = "1/2",
        showSidebar = false,
        rows = listOf(
            LumixMenuRow("Bluetooth", trailing = "ON"),
            LumixMenuRow("Remote Wakeup", trailing = "ON"),
            LumixMenuRow("Auto Transfer", trailing = "OFF"),
            LumixMenuRow("Location Logging", trailing = "ON"),
            LumixMenuRow("Auto Clock Set", trailing = "ON")
        ),
        submenu = listOf(
            LumixMenuRow("ON"),
            LumixMenuRow("OFF"),
            LumixMenuRow("SET", highlighted = true)
        )
    )
    3 -> LumixScreenMock.MenuList(
        title = "Bluetooth settings",
        showSidebar = false,
        rows = listOf(
            LumixMenuRow("Pairing", highlighted = true),
            LumixMenuRow("Delete")
        )
    )
    else -> LumixScreenMock.ReadyScreen(
        isBluetooth = true,
        message = "Waiting for Bluetooth pairing..."
    )
}

private fun wifiMockFor(step: Int): LumixScreenMock = when (step) {
    0 -> LumixScreenMock.MenuSetButton
    1 -> LumixScreenMock.MenuList(
        page = "1/5",
        rows = listOf(
            LumixMenuRow("Clock Set"),
            LumixMenuRow("World Time"),
            LumixMenuRow("Travel Date"),
            LumixMenuRow("Wi-Fi", highlighted = true),
            LumixMenuRow("Bluetooth"),
            LumixMenuRow("Power / Wireless Indicator", trailing = "ON")
        )
    )
    2 -> LumixScreenMock.MenuList(
        title = "Wi-Fi",
        showSidebar = false,
        rows = listOf(
            LumixMenuRow("Wi-Fi Function", highlighted = true),
            LumixMenuRow("Wi-Fi Setup")
        )
    )
    3 -> LumixScreenMock.MenuList(
        title = "Wi-Fi",
        showSidebar = false,
        rows = listOf(
            LumixMenuRow("New Connection", highlighted = true),
            LumixMenuRow("Select a destination from History"),
            LumixMenuRow("Select a destination from Favorite")
        )
    )
    4 -> LumixScreenMock.MenuList(
        title = "Select a function",
        showSidebar = false,
        rows = listOf(
            LumixMenuRow("Remote Shooting & View", highlighted = true),
            LumixMenuRow("Playback on TV"),
            LumixMenuRow("Send Images While Recording"),
            LumixMenuRow("Send Images Stored in the Camera")
        )
    )
    else -> LumixScreenMock.ReadyScreen(
        isBluetooth = false,
        message = "Please connect smartphone Wi-Fi to:"
    )
}
