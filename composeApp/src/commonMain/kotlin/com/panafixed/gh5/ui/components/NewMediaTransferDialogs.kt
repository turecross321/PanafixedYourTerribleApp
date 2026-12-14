package com.panafixed.gh5.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.panafixed.gh5.protocol.DownloadVariant
import com.panafixed.gh5.protocol.ExportPreset
import com.panafixed.gh5.protocol.MediaItem
import com.panafixed.gh5.protocol.MediaKind
import com.panafixed.gh5.ui.screens.formatBytes
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import com.panafixed.gh5.ui.theme.LocalStrings
import com.panafixed.gh5.ui.theme.motionTween
import com.panafixed.gh5.ui.theme.panelEnter
import com.panafixed.gh5.ui.theme.panelExit

fun MediaItem.transferKey(): String = "${slot.id}:$objectId:$title"

@Composable
internal fun animatedSelectionBorder(selected: Boolean): BorderStroke {
    val width by animateDpAsState(
        targetValue = if (selected) 2.dp else 0.5.dp,
        animationSpec = motionTween(),
        label = "Selection width"
    )
    val color by animateColorAsState(
        targetValue = if (selected) LocalSemanticColors.current.viewfinderTarget else Color.Transparent,
        animationSpec = motionTween(),
        label = "Selection color"
    )
    return BorderStroke(width, color)
}

@Composable
internal fun MattePill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = motionTween(),
        label = "Pill background"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motionTween(),
        label = "Pill content"
    )
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@Composable
internal fun PairOptions(selected: DownloadVariant, onSelect: (DownloadVariant) -> Unit) {
    val s = LocalStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            DownloadVariant.JPEG to "JPEG",
            DownloadVariant.BOTH_RAW_AND_JPEG to s.slotBoth,
            DownloadVariant.RAW to "RAW"
        ).forEach { (variant, label) ->
            MattePill(
                label = label,
                selected = selected == variant,
                onClick = { onSelect(variant) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExportOptions(
    selected: ExportPreset,
    options: List<ExportPreset> = ExportPreset.entries,
    onSelect: (ExportPreset?) -> Unit
) {
    val s = LocalStrings.current.home
    var custom by remember { mutableStateOf(selected.custom) }
    var input by remember { mutableStateOf(if (selected.custom) selected.shortLabel.substringBefore(" ") else "") }
    fun parse(value: String) = value.toIntOrNull()?.takeIf { it in 1..999999 }?.let { ExportPreset.custom(it) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { preset ->
            MattePill(
                label = preset.shortLabel,
                selected = !custom && selected == preset,
                onClick = { custom = false; onSelect(preset) }
            )
        }
        MattePill(label = s.customSize, selected = custom, onClick = {
            custom = true
            onSelect(parse(input))
        })
    }
    if (custom) {
        OutlinedTextField(
            value = input,
            onValueChange = { value ->
                if (value.length <= 6 && value.all { it in '0'..'9' }) {
                    input = value
                    onSelect(parse(value))
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(s.limit) },
            supportingText = { Text(s.range) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = input.isNotEmpty() && parse(input) == null
        )
    }
}

@Composable
internal fun OriginalFileOption(preset: ExportPreset, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val s = LocalStrings.current
    AnimatedVisibility(visible = preset != ExportPreset.ORIGINAL_ONLY, enter = panelEnter, exit = panelExit) {
        ExtraCopyOption(s.alsoDownloadOriginal, checked, onCheckedChange)
    }
}

@Composable
internal fun ExtraCopyOption(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                role = androidx.compose.ui.semantics.Role.Switch,
                onValueChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(it)
                }
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun NewMediaPromptDialog(
    newItems: List<MediaItem>,
    onDismiss: () -> Unit,
    onReviewAndTransfer: () -> Unit
) {
    val s = LocalStrings.current
    val totalBytes = remember(newItems) { newItems.sumOf { it.primarySizeBytes } }
    val photoCount = remember(newItems) { newItems.count { !it.isVideo } }
    val videoCount = remember(newItems) { newItems.count { it.isVideo } }

    val summary = buildList {
        if (photoCount > 0) add("$photoCount photo${if (photoCount == 1) "" else "s"}")
        if (videoCount > 0) add("$videoCount video${if (videoCount == 1) "" else "s"}")
    }.joinToString(", ")

    TeslaDialog(
        title = s.newMediaTitle,
        onDismiss = onDismiss,
        footer = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text(s.notNow)
            }
            Button(
                onClick = onReviewAndTransfer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(s.newMediaReview)
            }
        }
    ) {
        Text(
            text = "$summary · ${formatBytes(totalBytes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun NewMediaChecklistDialog(
    newItems: List<MediaItem>,
    isSimulator: Boolean,
    onDismiss: () -> Unit,
    onStartTransfer: (selectedItems: List<MediaItem>, variant: DownloadVariant, preset: ExportPreset, keepOriginal: Boolean) -> Unit
) {
    val s = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    var selectedKeys by remember(newItems) {
        mutableStateOf(newItems.map { it.transferKey() }.toSet())
    }
    var previewVideoItem by remember(newItems) { mutableStateOf<MediaItem?>(null) }
    val selectedItems = remember(newItems, selectedKeys) {
        newItems.filter { it.transferKey() in selectedKeys }
    }
    val hasPairs = remember(selectedItems) { selectedItems.any { it.kind == MediaKind.RAW_JPEG } }
    var chosenVariant by remember { mutableStateOf(DownloadVariant.JPEG) }
    var validSize by remember { mutableStateOf(true) }
    var exportPreset by remember { mutableStateOf(ExportPreset.ORIGINAL_ONLY) }
    var keepOriginal by remember { mutableStateOf(true) }

    val effectiveVariant = remember(selectedItems, chosenVariant) {
        when {
            selectedItems.any { it.kind == MediaKind.RAW_JPEG } -> chosenVariant
            selectedItems.all { it.isVideo } -> DownloadVariant.VIDEO
            selectedItems.all { it.kind == MediaKind.RAW } -> DownloadVariant.RAW
            else -> DownloadVariant.JPEG
        }
    }

    val totalBytes = selectedItems.sumOf { item ->
        when (effectiveVariant) {
            DownloadVariant.JPEG -> item.jpegSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
            DownloadVariant.RAW -> item.rawSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
            DownloadVariant.VIDEO -> item.videoSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
            DownloadVariant.BOTH_RAW_AND_JPEG -> item.primarySizeBytes
        }
    }

    TeslaDialog(
        title = s.newMediaChecklistTitle,
        onDismiss = onDismiss,
        headerAction = {
            TextButton(onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedKeys = if (selectedKeys.size == newItems.size) {
                    emptySet()
                } else {
                    newItems.map { it.transferKey() }.toSet()
                }
            }) {
                Text(if (selectedKeys.size == newItems.size) s.clear else s.selectAll)
            }
        },
        footer = {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.weight(1f)
            ) {
                Text(s.cancel)
            }
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onStartTransfer(selectedItems, effectiveVariant, exportPreset, keepOriginal)
                },
                enabled = selectedItems.isNotEmpty() && validSize,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text(s.downloadCount(selectedItems.size))
            }
        }
    ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                previewVideoItem?.let { video ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(video.title, style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = { previewVideoItem = null }) {
                            Text(s.back)
                        }
                    }
                    StreamVideoPlayer(
                        url = video.videoStreamUrl ?: video.videoUrl ?: "",
                        title = video.title,
                        durationSec = video.durationSec ?: 15,
                        isSimulator = isSimulator
                    )
                }

                if (previewVideoItem == null) {
                    AnimatedVisibility(visible = hasPairs, enter = panelEnter, exit = panelExit) {
                        PairOptions(chosenVariant) { chosenVariant = it }
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 320.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(newItems, key = { it.transferKey() }) { item ->
                            val key = item.transferKey()
                            val isChecked = key in selectedKeys
                            val bgBrush = remember(key) {
                                val c1 = if (item.isVideo) Color(0xFF19222C) else Color(0xFF1A1C21)
                                Brush.linearGradient(listOf(c1, Color(0xFF0E1014)))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgBrush)
                                    .border(animatedSelectionBorder(isChecked), RoundedCornerShape(10.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedKeys = if (isChecked) selectedKeys - key else selectedKeys + key
                                    }
                            ) {
                                Icon(
                                    imageVector = if (item.isVideo) Icons.Outlined.Videocam else Icons.Outlined.Image,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.48f),
                                    modifier = Modifier.size(34.dp).align(Alignment.Center)
                                )

                                Icon(
                                    imageVector = if (isChecked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = if (isChecked) "Selected" else "Unselected",
                                    tint = if (isChecked) LocalSemanticColors.current.viewfinderTarget else Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.padding(8.dp).size(22.dp).align(Alignment.TopStart)
                                )

                                if (item.isVideo && (item.videoStreamUrl != null || item.videoUrl != null)) {
                                    IconButton(
                                        onClick = { previewVideoItem = item },
                                        modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.PlayCircle,
                                            contentDescription = "Preview video",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = item.kind.name.replace('_', '+'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 8.dp)
                                    )
                                }

                                Surface(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                                ) {
                                    Text(
                                        text = "${if (item.isVideo) "${item.kind.name} · " else ""}${formatBytes(item.primarySizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "${selectedItems.size}/${newItems.size} · ${formatBytes(totalBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = s.exportPreset,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExportOptions(exportPreset) { validSize = it != null; if (it != null) exportPreset = it }
                if (exportPreset != ExportPreset.ORIGINAL_ONLY && selectedItems.any { it.isVideo }) {
                    Text(
                        text = s.home.videoCompressFullDownloadNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OriginalFileOption(exportPreset, keepOriginal) { keepOriginal = it }
            }
    }
}
