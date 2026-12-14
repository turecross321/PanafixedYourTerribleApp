package com.panafixed.gh5.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import kotlin.math.abs
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.panafixed.gh5.ui.components.fullscreenDialogProperties
import com.panafixed.gh5.protocol.CameraStatus
import com.panafixed.gh5.protocol.ConnectionPipelineState
import com.panafixed.gh5.protocol.DownloadHistoryEntry
import com.panafixed.gh5.protocol.DownloadVariant
import com.panafixed.gh5.protocol.ExportPreset
import com.panafixed.gh5.protocol.ExportCopy
import com.panafixed.gh5.protocol.availableExportStorageBytes
import com.panafixed.gh5.protocol.displayTitle
import com.panafixed.gh5.protocol.exportKey
import com.panafixed.gh5.protocol.fileExistsOnDevice
import com.panafixed.gh5.protocol.openExportCopy
import com.panafixed.gh5.protocol.shareExportCopy
import com.panafixed.gh5.protocol.exportThumbnail
import com.panafixed.gh5.protocol.copies
import com.panafixed.gh5.ui.theme.AppStrings
import com.panafixed.gh5.protocol.MediaCompressor
import com.panafixed.gh5.protocol.MediaItem
import com.panafixed.gh5.protocol.MediaKind
import com.panafixed.gh5.protocol.SdSlot
import com.panafixed.gh5.protocol.TransferStatus
import com.panafixed.gh5.protocol.TransferTask
import com.panafixed.gh5.protocol.UdpVideoPlaybackState
import com.panafixed.gh5.ui.components.MattePill
import com.panafixed.gh5.ui.components.ExportOptions
import com.panafixed.gh5.ui.components.ExtraCopyOption
import com.panafixed.gh5.ui.components.OriginalFileOption
import com.panafixed.gh5.ui.components.PairOptions
import com.panafixed.gh5.ui.components.PlatformBackHandler
import com.panafixed.gh5.ui.components.PlatformFullscreenEffect
import com.panafixed.gh5.ui.components.StreamVideoPlayer
import com.panafixed.gh5.ui.components.TeslaDialog
import com.panafixed.gh5.ui.components.VideoTrimRangeSlider
import com.panafixed.gh5.ui.components.animatedSelectionBorder
import com.panafixed.gh5.ui.components.transferKey
import com.panafixed.gh5.ui.theme.LocalSemanticColors
import com.panafixed.gh5.ui.theme.LocalStrings
import com.panafixed.gh5.ui.theme.formatRelativeTime
import com.panafixed.gh5.ui.theme.localizedLabel
import com.panafixed.gh5.ui.theme.motionTween
import com.panafixed.gh5.ui.theme.panelEnter
import com.panafixed.gh5.ui.theme.panelExit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch

enum class GalleryFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    RAW("RAW"),
    VIDEO("Video")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    connectionState: ConnectionPipelineState,
    cameraStatus: CameraStatus,
    mediaItems: List<MediaItem>,
    transferQueue: List<TransferTask>,
    onDeviceKeys: Set<String> = emptySet(),
    deviceCopies: Map<String, List<ExportCopy>> = emptyMap(),
    transferredKeys: Set<String> = emptySet(),
    seenMediaKeys: Set<String> = emptySet(),
    onMarkMediaSeen: (Set<String>) -> Unit = {},
    autoSelectNewMedia: Boolean = false,
    isLoadingMedia: Boolean = false,
    isShowingCachedMedia: Boolean = false,
    mediaCacheUpdatedEpochMs: Long? = null,
    showQueuePane: Boolean,
    onToggleQueuePane: (Boolean) -> Unit,
    downloadHistory: List<DownloadHistoryEntry> = emptyList(),
    onDeleteDownloadHistoryEntry: (String) -> Unit = {},
    onClearDownloadHistory: () -> Unit = {},
    onDeleteExportedFiles: (compressedOnly: Boolean) -> Unit = {},
    onSelectSlot: (SdSlot) -> Unit,
    onRefresh: () -> Unit,
    onEnqueueDownload: (List<MediaItem>, DownloadVariant, ExportPreset, Boolean, Long?, Long?, Boolean) -> Unit,
    onPauseTransfer: (String) -> Unit,
    onResumeTransfer: (String) -> Unit,
    onRetryTransfer: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onSetRating: (MediaItem, Int) -> Unit,
    onToggleProtect: (MediaItem) -> Unit,
    onDeleteItems: (List<MediaItem>) -> Unit,
    onOpenConnect: () -> Unit,
    videoPlaybackState: UdpVideoPlaybackState = UdpVideoPlaybackState(),
    onStartVideoPlayback: (MediaItem) -> Unit = {},
    onPauseVideoPlayback: () -> Unit = {},
    onToggleVideoPlaybackPause: () -> Unit = {},
    onSeekVideoPlayback: (Long, Boolean) -> Unit = { _, _ -> },
    onStopVideoPlayback: () -> Unit = {},
    onSaveVideoTrimDraft: (String, Long, Long, Long) -> Unit = { _, _, _, _ -> },
    onConsumeVideoTrimDraft: (String) -> Pair<Long, Long>? = { null },
    onClearVideoTrimDraft: (String) -> Unit = {}
) {
    val s = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    var activeFilter by remember { mutableStateOf(GalleryFilter.ALL) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var previewItem by remember { mutableStateOf<MediaItem?>(null) }
    var transferReviewItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var transferReviewTrimStartMs by remember { mutableStateOf<Long?>(null) }
    var transferReviewTrimEndMs by remember { mutableStateOf<Long?>(null) }
    var transferReviewVideoDurationMs by remember { mutableStateOf<Long?>(null) }
    var pendingDeleteItems by remember { mutableStateOf<List<MediaItem>?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    val refreshScope = rememberCoroutineScope()

    val filteredItems = remember(mediaItems, activeFilter) {
        when (activeFilter) {
            GalleryFilter.ALL -> mediaItems
            GalleryFilter.PHOTOS -> mediaItems.filter { !it.isVideo }
            GalleryFilter.RAW -> mediaItems.filter { it.hasRaw }
            GalleryFilter.VIDEO -> mediaItems.filter { it.isVideo }
        }
    }
    val newFilteredItems = remember(filteredItems, onDeviceKeys, transferredKeys, seenMediaKeys) {
        filteredItems.filter {
            val key = it.transferKey()
            key !in onDeviceKeys && key !in transferredKeys && key !in seenMediaKeys
        }
    }
    val newFilteredKeys = remember(newFilteredItems) {
        newFilteredItems.map { it.transferKey() }.toSet()
    }
    var lastAutoSelectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(
        showQueuePane,
        autoSelectNewMedia,
        connectionState.isConnected,
        isShowingCachedMedia,
        isLoadingMedia,
        newFilteredKeys
    ) {
        if (
            !showQueuePane && autoSelectNewMedia &&
            connectionState.isConnected &&
            !isShowingCachedMedia &&
            !isLoadingMedia &&
            newFilteredKeys.isNotEmpty() &&
            newFilteredKeys.any { it !in lastAutoSelectedKeys }
        ) {
            lastAutoSelectedKeys = lastAutoSelectedKeys + newFilteredKeys
            selectedIds = newFilteredKeys
        }
    }

    val currentMediaItems by rememberUpdatedState(mediaItems)
    val currentIsShowingCached by rememberUpdatedState(isShowingCachedMedia)
    val currentOnMarkMediaSeen by rememberUpdatedState(onMarkMediaSeen)
    DisposableEffect(showQueuePane) {
        onDispose {
            if (!showQueuePane && !currentIsShowingCached && currentMediaItems.isNotEmpty()) {
                currentOnMarkMediaSeen(currentMediaItems.map { it.transferKey() }.toSet())
            }
        }
    }

    val canViewCachedOffline = !connectionState.isConnected && mediaItems.isNotEmpty() && isShowingCachedMedia
    if (!showQueuePane && connectionState.isBusy && !canViewCachedOffline) {
        com.panafixed.gh5.ui.components.ConnectingScreen(connectionState.phase, s.home.waitingGallery)
        return
    }
    if (!showQueuePane && !connectionState.isConnected && !canViewCachedOffline) {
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
                    imageVector = Icons.Outlined.PhotoLibrary,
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
                    Text(s.goToHome)
                }
            }
        }
        return
    }

    LaunchedEffect(connectionState.isConnected, showQueuePane) {
        if (!showQueuePane && connectionState.isConnected && !isLoadingMedia) {
            if (mediaItems.isEmpty() && !connectionState.isSimulator) {
                onSelectSlot(SdSlot.BOTH)
            } else {
                // Respect in-memory live cache and active transfers; cached disk media
                // triggers background revalidation that yields to transfers.busy.
                onSelectSlot(cameraStatus.activeSlot)
            }
        }
    }

    PlatformBackHandler(
        enabled = selectedIds.isNotEmpty() && !showQueuePane,
        onBack = { selectedIds = emptySet() }
    )

    val gridState = rememberLazyGridState()
    var userScrolledDown by remember { mutableStateOf(false) }
    LaunchedEffect(gridState) {
        snapshotFlow {
            Triple(
                gridState.isScrollInProgress,
                gridState.firstVisibleItemIndex,
                gridState.firstVisibleItemScrollOffset
            )
        }.collect { (scrolling, index, offset) ->
            if (index == 0 && offset == 0) {
                userScrolledDown = false
            } else if (scrolling && (index > 0 || offset > 80)) {
                userScrolledDown = true
            }
        }
    }
    var previousFirstItemKey by remember { mutableStateOf<String?>(null) }
    val currentFirstItemKey = filteredItems.firstOrNull()?.transferKey()
    LaunchedEffect(currentFirstItemKey) {
        val prev = previousFirstItemKey
        previousFirstItemKey = currentFirstItemKey
        if (prev != null && currentFirstItemKey != null && currentFirstItemKey != prev && !userScrolledDown && !gridState.isScrollInProgress) {
            gridState.animateScrollToItem(0)
        }
    }
    var knownMediaKeys by remember { mutableStateOf<Set<String>?>(null) }
    var newlyFoundCount by remember { mutableStateOf(0) }
    var lastFoundCount by remember { mutableStateOf(0) }
    LaunchedEffect(filteredItems) {
        val currentKeys = filteredItems.map { it.transferKey() }.toSet()
        if (knownMediaKeys == null) {
            if (currentKeys.isNotEmpty()) {
                knownMediaKeys = currentKeys
            }
        } else {
            val added = (currentKeys - knownMediaKeys!!).size
            if (added > 0) {
                newlyFoundCount = added
                lastFoundCount = added
            }
            knownMediaKeys = knownMediaKeys!! + currentKeys
        }
    }
    LaunchedEffect(newlyFoundCount) {
        if (newlyFoundCount > 0) {
            delay(4_000L)
            newlyFoundCount = 0
        }
    }
    Crossfade(targetState = showQueuePane, animationSpec = motionTween(), label = "Gallery and queue") { queueVisible ->
        if (queueVisible) {
            TransferQueueView(
                queue = transferQueue,
                downloadHistory = downloadHistory,
                onBackToGrid = { onToggleQueuePane(false) },
                onPause = onPauseTransfer,
                onResume = onResumeTransfer,
                onRetry = onRetryTransfer,
                onClearCompleted = onClearCompleted,
                onDeleteHistoryEntry = onDeleteDownloadHistoryEntry,
                onClearHistory = onClearDownloadHistory,
                onDeleteExportedFiles = onDeleteExportedFiles
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                val compact = maxWidth < 600.dp
                Column(Modifier.fillMaxSize()) {
                    // Matte Slot Switcher (Both / Slot 1 / Slot 2)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 6.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (cameraStatus.hasDualSlots) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    SdSlot.entries.forEach { slot ->
                                        val selected = cameraStatus.activeSlot == slot
                                        val bg by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            } else {
                                                Color.Transparent
                                            },
                                            animationSpec = motionTween(),
                                            label = "Slot tab"
                                        )
                                        val tabText = when (slot) {
                                            SdSlot.BOTH -> {
                                                val c1 = cameraStatus.slot1Count
                                                val c2 = cameraStatus.slot2Count
                                                if (c1 != null && c2 != null) "${s.slotBoth} · ${c1 + c2}" else s.slotBoth
                                            }
                                            SdSlot.SLOT_1 -> cameraStatus.slot1Count?.let { "${s.slot1} · $it" } ?: s.slot1
                                            SdSlot.SLOT_2 -> cameraStatus.slot2Count?.let { "${s.slot2} · $it" } ?: s.slot2
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(bg)
                                                .clickable(enabled = connectionState.isConnected && !isLoadingMedia) {
                                                    if (!selected || isShowingCachedMedia) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedIds = emptySet()
                                                        onSelectSlot(slot)
                                                    }
                                                }
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = tabText,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!connectionState.isConnected && isShowingCachedMedia) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val cacheBannerText = if (connectionState.isBusy) s.home.cachedConnecting else mediaCacheUpdatedEpochMs?.let {
                                        s.cachedMediaOffline(formatRelativeTime(it, s))
                                    } ?: s.cachedMediaOfflineNoTime
                                    Text(
                                        text = cacheBannerText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = onOpenConnect,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text(
                                            text = s.connect,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        if (isLoadingMedia) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                            )
                        }

                        // Compact Actions + Filters
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GalleryFilter.entries.forEach { filter ->
                                    val filterLabel = when (filter) {
                                        GalleryFilter.ALL -> s.filterAll
                                        GalleryFilter.PHOTOS -> s.filterPhotos
                                        GalleryFilter.RAW -> s.filterRaw
                                        GalleryFilter.VIDEO -> s.filterVideo
                                    }
                                    MattePill(
                                        label = filterLabel,
                                        selected = activeFilter == filter,
                                        onClick = { activeFilter = filter }
                                    )
                                }
                            }

                            if (!compact) {
                                IconButton(
                                    onClick = {
                                        if (connectionState.isConnected) {
                                            if (!isLoadingMedia) onRefresh()
                                        } else {
                                            onOpenConnect()
                                        }
                                    },
                                    enabled = connectionState.isConnected && !isLoadingMedia,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Refresh,
                                        contentDescription = "Refresh",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = if (connectionState.isConnected) 1f else 0.38f
                                        ),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedIds = if (selectedIds.size == filteredItems.size && filteredItems.isNotEmpty()) {
                                            emptySet()
                                        } else {
                                            filteredItems.map { it.transferKey() }.toSet()
                                        }
                                    },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (selectedIds.size == filteredItems.size && filteredItems.isNotEmpty()) s.clear else s.selectAll,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                if (connectionState.isConnected && !isShowingCachedMedia && newFilteredKeys.isNotEmpty()) {
                                    val allNewSelected =
                                        newFilteredKeys.all { it in selectedIds } && selectedIds.size == newFilteredKeys.size
                                    Surface(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedIds = if (allNewSelected) emptySet() else newFilteredKeys
                                        },
                                        color = if (allNewSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                        contentColor = if (allNewSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = s.selectNewCount(newFilteredKeys.size),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                        }

                        if (filteredItems.isNotEmpty() && selectedIds.isEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = s.holdToSelectHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = newlyFoundCount > 0,
                        enter = panelEnter,
                        exit = panelExit
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                onClick = {
                                    newlyFoundCount = 0
                                    refreshScope.launch { gridState.animateScrollToItem(0) }
                                },
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (userScrolledDown) {
                                        Icon(
                                            imageVector = Icons.Outlined.ArrowUpward,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Text(
                                        text = s.foundNewFiles(if (newlyFoundCount > 0) newlyFoundCount else lastFoundCount),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Media Grid with Pull-to-Refresh
                    PullToRefreshBox(
                        isRefreshing = isRefreshing || (isLoadingMedia && filteredItems.isNotEmpty()),
                        onRefresh = {
                            if (connectionState.isConnected) {
                                if (!isLoadingMedia) {
                                    refreshScope.launch {
                                        isRefreshing = true
                                        onRefresh()
                                        delay(350L)
                                        isRefreshing = false
                                    }
                                }
                            } else {
                                onOpenConnect()
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        if (filteredItems.isEmpty() && isLoadingMedia) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(32.dp),
                                        strokeWidth = 3.dp
                                    )
                                    Text(
                                        text = s.loadingMedia,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = if (compact) GridCells.Fixed(2) else GridCells.Adaptive(180.dp),
                                state = gridState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(filteredItems, key = { it.transferKey() }) { item ->
                                    val itemKey = item.transferKey()
                                    val isOnDevice = itemKey in onDeviceKeys
                                    val isNew = !isOnDevice && itemKey !in transferredKeys && itemKey !in seenMediaKeys
                                    MediaGridCell(
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = motionTween(),
                                            placementSpec = motionTween(220),
                                            fadeOutSpec = motionTween(150)
                                        ),
                                        item = item,
                                        selected = itemKey in selectedIds,
                                        isOnDevice = isOnDevice,
                                        copyCount = deviceCopies[itemKey].orEmpty().size,
                                        isNew = isNew && connectionState.isConnected && !isShowingCachedMedia,
                                        onClick = {
                                            if (selectedIds.isNotEmpty()) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedIds = if (itemKey in selectedIds) {
                                                    selectedIds - itemKey
                                                } else {
                                                    selectedIds + itemKey
                                                }
                                            } else {
                                                previewItem = item
                                            }
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            selectedIds = if (itemKey in selectedIds) {
                                                selectedIds - itemKey
                                            } else {
                                                selectedIds + itemKey
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Selection Action Dock
                    AnimatedVisibility(visible = selectedIds.isNotEmpty(), enter = panelEnter, exit = panelExit) {
                        val selectedItems = remember(filteredItems, selectedIds) {
                            filteredItems.filter { it.transferKey() in selectedIds }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = s.selectedCount(selectedItems.size),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = formatBytes(selectedItems.sumOf { it.primarySizeBytes }),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { pendingDeleteItems = selectedItems },
                                        enabled = connectionState.isConnected && selectedItems.isNotEmpty()
                                    ) {
                                        Icon(
                                            Icons.Outlined.Delete,
                                            contentDescription = "Delete",
                                            tint = if (connectionState.isConnected && selectedItems.isNotEmpty()) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                            }
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            transferReviewTrimStartMs = null
                                            transferReviewTrimEndMs = null
                                            transferReviewVideoDurationMs = null
                                            transferReviewItems = selectedItems
                                        },
                                        enabled = connectionState.isConnected && selectedItems.isNotEmpty(),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(s.transfer)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Single Preview Dialog
    previewItem?.let { item ->
        val current = mediaItems.firstOrNull { it.transferKey() == item.transferKey() } ?: item
        val currentIdx = filteredItems.indexOfFirst { it.transferKey() == current.transferKey() }
        val hasPrevious = currentIdx > 0
        val hasNext = currentIdx >= 0 && currentIdx < filteredItems.lastIndex
        val indexLabel = if (currentIdx >= 0 && filteredItems.size > 1) "${currentIdx + 1} / ${filteredItems.size}" else null
        SinglePreviewDialog(
            item = current,
            isConnected = connectionState.isConnected,
            isSimulator = connectionState.isSimulator,
            copies = deviceCopies[current.transferKey()].orEmpty(),
            indexLabel = indexLabel,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPrevious = {
                if (hasPrevious) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    previewItem = filteredItems[currentIdx - 1]
                }
            },
            onNext = {
                if (hasNext) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    previewItem = filteredItems[currentIdx + 1]
                }
            },
            videoPlaybackState = videoPlaybackState,
            onStartVideoPlayback = onStartVideoPlayback,
            onPauseVideoPlayback = onPauseVideoPlayback,
            onToggleVideoPlaybackPause = onToggleVideoPlaybackPause,
            onSeekVideoPlayback = onSeekVideoPlayback,
            onStopVideoPlayback = onStopVideoPlayback,
            onSaveVideoTrimDraft = onSaveVideoTrimDraft,
            onConsumeVideoTrimDraft = onConsumeVideoTrimDraft,
            onDismiss = { previewItem = null },
            onTransfer = { trimStart, trimEnd, durationMs ->
                if (!connectionState.isConnected) return@SinglePreviewDialog
                // DisposableEffect.onDispose handles stopping video playback cleanly once previewItem clears.
                previewItem = null
                transferReviewTrimStartMs = trimStart
                transferReviewTrimEndMs = trimEnd
                transferReviewVideoDurationMs = durationMs
                transferReviewItems = listOf(current)
            },
            onSetRating = { rating -> if (connectionState.isConnected) onSetRating(current, rating) },
            onToggleProtect = { if (connectionState.isConnected) onToggleProtect(current) },
            onDelete = {
                if (!connectionState.isConnected) return@SinglePreviewDialog
                previewItem = null
                pendingDeleteItems = listOf(current)
            }
        )
    }

    // Transfer Review Dialog
    val reviewItems = transferReviewItems
    if (reviewItems != null && reviewItems.isNotEmpty() && connectionState.isConnected) {
        TransferReviewDialog(
            items = reviewItems,
            initialTrimStartMs = transferReviewTrimStartMs,
            initialTrimEndMs = transferReviewTrimEndMs,
            videoDurationMs = transferReviewVideoDurationMs,
            onTrimRangeChanged = { itemKey, startMs, endMs, totalMs ->
                onSaveVideoTrimDraft(itemKey, startMs, endMs, totalMs)
            },
            onDismiss = {
                transferReviewItems = null
                transferReviewTrimStartMs = null
                transferReviewTrimEndMs = null
                transferReviewVideoDurationMs = null
            },
            onConfirm = { variant, preset, keepOrig, trimStart, trimEnd, keepClip ->
                if (!connectionState.isConnected) return@TransferReviewDialog
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                reviewItems.forEach { if (it.isVideo) onClearVideoTrimDraft(it.transferKey()) }
                onEnqueueDownload(reviewItems, variant, preset, keepOrig, trimStart, trimEnd, keepClip)
                selectedIds = emptySet()
                transferReviewItems = null
                transferReviewTrimStartMs = null
                transferReviewTrimEndMs = null
                transferReviewVideoDurationMs = null
                onToggleQueuePane(true)
            }
        )
    }

    // Delete Confirmation Dialog
    pendingDeleteItems?.let { itemsToDelete ->
        val protectedCount = itemsToDelete.count { it.isProtected }
        val deletable = itemsToDelete.filterNot { it.isProtected }
        TeslaDialog(
            title = s.deleteTitle(cameraStatus.activeSlot.localizedLabel(s)),
            onDismiss = { pendingDeleteItems = null },
            footer = {
                OutlinedButton(
                    onClick = { pendingDeleteItems = null },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.cancel)
                }
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (connectionState.isConnected && deletable.isNotEmpty()) onDeleteItems(deletable)
                        selectedIds = emptySet()
                        pendingDeleteItems = null
                    },
                    enabled = connectionState.isConnected && deletable.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(s.deleteButton(deletable.size))
                }
            }
        ) {
            Text(
                text = s.deleteConfirmBody(deletable.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (protectedCount > 0) {
                Text(
                    text = s.protectedCountLabel(protectedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalSemanticColors.current.warning
                )
            }
        }
    }
}

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
private fun detectLetterboxBounds(bitmap: ImageBitmap): Pair<IntOffset, IntSize> {
    val w = bitmap.width
    val h = bitmap.height
    if (w < 16 || h < 16) return IntOffset.Zero to IntSize(w, h)
    val pixels = IntArray(w * h)
    runCatching { bitmap.readPixels(pixels) }.onFailure { return IntOffset.Zero to IntSize(w, h) }

    fun isBlackPixel(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return r <= 18 && g <= 18 && b <= 18
    }

    fun isBlackRow(y: Int): Boolean {
        val rowStart = y * w
        var nonBlack = 0
        val allowed = (w * 0.04f).toInt()
        for (x in 0 until w) {
            if (!isBlackPixel(pixels[rowStart + x])) {
                nonBlack++
                if (nonBlack > allowed) return false
            }
        }
        return true
    }

    fun isBlackCol(x: Int): Boolean {
        var nonBlack = 0
        val allowed = (h * 0.04f).toInt()
        for (y in 0 until h) {
            if (!isBlackPixel(pixels[y * w + x])) {
                nonBlack++
                if (nonBlack > allowed) return false
            }
        }
        return true
    }

    val maxBarY = (h * 0.25f).toInt()
    var top = 0
    while (top < maxBarY && isBlackRow(top)) top++
    var bottom = h - 1
    while (bottom > h - 1 - maxBarY && isBlackRow(bottom)) bottom--
    val bottomBar = (h - 1) - bottom

    val maxBarX = (w * 0.25f).toInt()
    var left = 0
    while (left < maxBarX && isBlackCol(left)) left++
    var right = w - 1
    while (right > w - 1 - maxBarX && isBlackCol(right)) right--
    val rightBar = (w - 1) - right

    val minBarY = (h * 0.04f).toInt().coerceAtLeast(2)
    val minBarX = (w * 0.04f).toInt().coerceAtLeast(2)
    val cropVertical = top >= minBarY && bottomBar >= minBarY && abs(top - bottomBar) <= (h * 0.06f).toInt().coerceAtLeast(4)
    val cropHorizontal = left >= minBarX && rightBar >= minBarX && abs(left - rightBar) <= (w * 0.06f).toInt().coerceAtLeast(4)

    val srcX = if (cropHorizontal) left else 0
    val srcY = if (cropVertical) top else 0
    val srcW = (if (cropHorizontal) (right - left + 1) else w).coerceAtLeast(1)
    val srcH = (if (cropVertical) (bottom - top + 1) else h).coerceAtLeast(1)
    return IntOffset(srcX, srcY) to IntSize(srcW, srcH)
}

private fun formatCompactDuration(seconds: Int): String {
    val total = seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$ss" else "$m:$ss"
}

private fun formatCompactCardDate(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.length < 10) return null
    val datePart = trimmed.substring(0, 10)
    val parts = datePart.split('-', '/', ':')
    if (parts.size != 3) return null
    val month = parts[1].toIntOrNull() ?: return null
    val day = parts[2].toIntOrNull() ?: return null
    val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    val mLabel = monthNames.getOrNull(month - 1) ?: return null
    return "$mLabel $day"
}

@Composable
private fun rememberCroppedThumbnailPainter(bitmap: ImageBitmap): Painter = remember(bitmap) {
    val (srcOffset, srcSize) = detectLetterboxBounds(bitmap)
    BitmapPainter(bitmap, srcOffset = srcOffset, srcSize = srcSize)
}

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
private fun rememberThumbnail(item: MediaItem, exportPath: String? = null): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(null, item.thumbnails, item.slot, item.thumbUrl, item.objectId, exportPath) {
        value = null
        val bytes = exportPath?.let { withContext(Dispatchers.Default) { exportThumbnail(it) } }
            ?: item.thumbnails?.load(item) ?: return@produceState
        value = withContext(Dispatchers.Default) { runCatching { bytes.decodeToImageBitmap() }.getOrNull() }
    }
    return bitmap
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridCell(
    item: MediaItem,
    selected: Boolean,
    isOnDevice: Boolean,
    copyCount: Int,
    isNew: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBrush = remember(item.objectId) {
        val c1 = if (item.isVideo) Color(0xFF19222C) else Color(0xFF1A1C21)
        val c2 = Color(0xFF0E1014)
        Brush.linearGradient(listOf(c1, c2))
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(bgBrush)
            .border(animatedSelectionBorder(selected), RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        val thumbnail = rememberThumbnail(item)
        if (thumbnail != null) {
            Image(
                painter = rememberCroppedThumbnailPainter(thumbnail),
                contentDescription = item.title,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
        } else Icon(
            imageVector = if (item.isVideo) Icons.Outlined.Videocam else Icons.Outlined.Image,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(44.dp).align(Alignment.Center)
        )

        Box(modifier = Modifier.matchParentSize().padding(8.dp)) {

        if (selected) {
            Icon(
                Icons.Outlined.CheckCircle,
                contentDescription = "Selected",
                tint = LocalSemanticColors.current.viewfinderTarget,
                modifier = Modifier.size(22.dp).align(Alignment.TopStart)
            )
        } else if (isNew && !isOnDevice) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = LocalStrings.current.newBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        val shortDate = remember(item.dateTime) { formatCompactCardDate(item.dateTime) }
        if (shortDate != null || item.isProtected) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.isProtected) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = "Protected",
                            tint = LocalSemanticColors.current.warning,
                            modifier = Modifier.padding(4.dp).size(13.dp)
                        )
                    }
                }
                if (shortDate != null) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = shortDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        val durationSuffix = item.durationSec?.takeIf { it > 0 }?.let { " · ${formatCompactDuration(it)}" }.orEmpty()
        val badge = when (item.kind) {
            MediaKind.RAW_JPEG -> "RAW+JPG"
            MediaKind.RAW -> "RW2"
            MediaKind.JPEG -> "JPG"
            MediaKind.MOV -> "MOV$durationSuffix"
            MediaKind.AVCHD -> "AVCHD$durationSuffix"
            MediaKind.MP4 -> "MP4$durationSuffix"
        }
        Surface(
            color = Color.Black.copy(alpha = 0.65f),
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier.align(Alignment.BottomStart)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Icon(
                    imageVector = mediaKindIcon(item.kind),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        if (isOnDevice) {
            Surface(
                color = LocalSemanticColors.current.ready.copy(alpha = 0.9f),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                Text(
                    text = LocalStrings.current.savedBadge + if (copyCount > 1) " ×$copyCount" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Black,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
        }
    }
}

@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
private fun SinglePreviewDialog(
    item: MediaItem,
    isConnected: Boolean,
    isSimulator: Boolean,
    copies: List<ExportCopy>,
    indexLabel: String? = null,
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    videoPlaybackState: UdpVideoPlaybackState = UdpVideoPlaybackState(),
    onStartVideoPlayback: (MediaItem) -> Unit = {},
    onPauseVideoPlayback: () -> Unit = {},
    onToggleVideoPlaybackPause: () -> Unit = {},
    onSeekVideoPlayback: (Long, Boolean) -> Unit = { _, _ -> },
    onStopVideoPlayback: () -> Unit = {},
    onSaveVideoTrimDraft: (String, Long, Long, Long) -> Unit = { _, _, _, _ -> },
    onConsumeVideoTrimDraft: (String) -> Pair<Long, Long>? = { null },
    onDismiss: () -> Unit,
    onTransfer: (Long?, Long?, Long?) -> Unit,
    onSetRating: (Int) -> Unit,
    onToggleProtect: () -> Unit = {},
    onDelete: () -> Unit
) {
    val s = LocalStrings.current
    val reportedDuration = videoPlaybackState.durationMs.takeIf {
        it > 0L && videoPlaybackState.objectId == item.objectId
    }
    val totalDurationMs = if (item.isVideo) {
        reportedDuration ?: ((item.durationSec ?: 0) * 1000L)
    } else {
        0L
    }
    val itemTrimKey = item.transferKey()
    val restoredTrimDraft = remember(itemTrimKey) {
        if (item.isVideo) onConsumeVideoTrimDraft(itemTrimKey) else null
    }
    var trimStartMs by remember(itemTrimKey) { mutableStateOf(restoredTrimDraft?.first ?: 0L) }
    var trimEndMs by remember(itemTrimKey) { mutableStateOf(restoredTrimDraft?.second ?: totalDurationMs) }
    var trimTouched by remember(itemTrimKey) { mutableStateOf(restoredTrimDraft != null) }
    var isFullscreen by remember { mutableStateOf(false) }

    val liveVideoPlayback = item.isVideo && isConnected && !isSimulator
    val videoThumbnail = if (item.isVideo) rememberThumbnail(item) else null
    var decodedVideoFrame by remember(item.objectId) { mutableStateOf<ImageBitmap?>(null) }

    val photoThumbnail = if (!item.isVideo) rememberThumbnail(item) else null
    val photoLargeThumbnail by produceState<ImageBitmap?>(
        null,
        item.thumbnails,
        item.cameraKey,
        item.objectId,
        item.largeThumbUrl
    ) {
        value = null
        if (item.isVideo || item.largeThumbUrl.isBlank() || item.largeThumbUrl == item.thumbUrl) {
            return@produceState
        }
        val bytes = item.thumbnails?.loadLarge(
            item.cameraKey,
            item.objectId,
            item.largeThumbUrl
        ) ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { bytes.decodeToImageBitmap() }.getOrNull()
        }
    }
    val photoPreviewBitmap = photoLargeThumbnail ?: photoThumbnail
    val currentHasPrevious by rememberUpdatedState(hasPrevious)
    val currentHasNext by rememberUpdatedState(hasNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val detailHaptics = LocalHapticFeedback.current
    val detailScope = rememberCoroutineScope()
    var navDirection by remember { mutableStateOf(0) }
    val cardOffsetX = remember { Animatable(0f) }
    val cardAlpha = remember { Animatable(1f) }
    val navigatePrevious: () -> Unit = {
        if (currentHasPrevious) {
            navDirection = -1
            detailHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnPrevious()
        }
    }
    val navigateNext: () -> Unit = {
        if (currentHasNext) {
            navDirection = 1
            detailHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            currentOnNext()
        }
    }
    val currentNavigatePrevious by rememberUpdatedState(navigatePrevious)
    val currentNavigateNext by rememberUpdatedState(navigateNext)

    LaunchedEffect(item.objectId) {
        if (navDirection != 0) {
            cardOffsetX.snapTo(navDirection * 240f)
            cardAlpha.snapTo(0.3f)
            launch { cardOffsetX.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
            launch { cardAlpha.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing)) }
        }
    }

    if (liveVideoPlayback) {
        DisposableEffect(item.objectId) {
            onStartVideoPlayback(item)
            onDispose { onStopVideoPlayback() }
        }
        val latestVideoBytes by rememberUpdatedState(videoPlaybackState.frameJpeg)
        LaunchedEffect(item.objectId) {
            snapshotFlow { latestVideoBytes }
                .conflate()
                .collect { bytes ->
                    if (bytes == null) return@collect
                    val decoded = withContext(Dispatchers.Default) {
                        runCatching { bytes.decodeToImageBitmap() }.getOrNull()
                    }
                    if (decoded != null) {
                        decodedVideoFrame = decoded
                    }
                }
        }
    }

    val displayPositionMs = if (videoPlaybackState.objectId != item.objectId) 0L else if (totalDurationMs > 0L) {
        videoPlaybackState.positionMs.coerceIn(0L, totalDurationMs)
    } else {
        videoPlaybackState.positionMs.coerceAtLeast(0L)
    }

    val togglePlayPause = {
        if (
            !videoPlaybackState.isPlaying &&
            totalDurationMs > 0L &&
            videoPlaybackState.positionMs >= trimEndMs - 200L
        ) {
            onSeekVideoPlayback(trimStartMs, false)
        } else {
            onToggleVideoPlaybackPause()
        }
    }

    LaunchedEffect(item.objectId, totalDurationMs) {
        if (totalDurationMs > 0L) {
            if (!trimTouched) {
                trimEndMs = totalDurationMs
            } else {
                trimStartMs = trimStartMs.coerceIn(0L, totalDurationMs)
                trimEndMs = trimEndMs.coerceIn(trimStartMs, totalDurationMs)
            }
        }
    }

    var trimPausedAtEnd by remember(item.objectId) { mutableStateOf(false) }

    LaunchedEffect(
        videoPlaybackState.positionMs,
        videoPlaybackState.isPlaying,
        videoPlaybackState.isLoading,
        trimEndMs,
        totalDurationMs
    ) {
        if (videoPlaybackState.positionMs < trimEndMs - 250L) {
            trimPausedAtEnd = false
        }
        if (
            !trimPausedAtEnd &&
            item.isVideo &&
            isConnected &&
            !isSimulator &&
            videoPlaybackState.isPlaying &&
            !videoPlaybackState.isLoading &&
            totalDurationMs > 0L &&
            trimEndMs < totalDurationMs &&
            videoPlaybackState.positionMs >= trimEndMs
        ) {
            trimPausedAtEnd = true
            onPauseVideoPlayback()
        }
    }

    TeslaDialog(
        title = if (indexLabel != null) "${item.title} · $indexLabel" else item.title,
        onDismiss = onDismiss,
        modifier = Modifier
            .graphicsLayer {
                val dx = cardOffsetX.value
                translationX = dx
                rotationZ = (dx / 55f).coerceIn(-3.5f, 3.5f)
                alpha = (cardAlpha.value * (1f - abs(dx) / 950f)).coerceIn(0.45f, 1f)
            }
            .pointerInput(item.objectId) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val next = cardOffsetX.value + dragAmount
                        val damped = when {
                            next > 0f && !currentHasPrevious -> next * 0.22f
                            next < 0f && !currentHasNext -> next * 0.22f
                            else -> next
                        }.coerceIn(-260f, 260f)
                        detailScope.launch { cardOffsetX.snapTo(damped) }
                    },
                    onDragCancel = {
                        detailScope.launch {
                            cardOffsetX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 500f))
                        }
                    },
                    onDragEnd = {
                        val delta = cardOffsetX.value
                        if (delta > 84f && currentHasPrevious) {
                            detailScope.launch {
                                cardOffsetX.animateTo(320f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                                currentNavigatePrevious()
                            }
                        } else if (delta < -84f && currentHasNext) {
                            detailScope.launch {
                                cardOffsetX.animateTo(-320f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                                currentNavigateNext()
                            }
                        } else {
                            detailScope.launch {
                                cardOffsetX.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 500f))
                            }
                        }
                    }
                )
            },
        footer = {
            IconButton(onClick = onDelete, enabled = isConnected) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete",
                    tint = if (isConnected) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    }
                )
            }
            Button(
                onClick = {
                    val isTrimmed = item.isVideo && totalDurationMs > 0L &&
                        (trimStartMs > 0L || trimEndMs < totalDurationMs)
                    onTransfer(
                        if (isTrimmed) trimStartMs else null,
                        if (isTrimmed) trimEndMs else null,
                        totalDurationMs.takeIf { it > 0L }
                    )
                },
                enabled = isConnected,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(s.transfer)
            }
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val playbackUrl = item.videoStreamUrl ?: item.videoUrl
            Box(modifier = Modifier.fillMaxWidth()) {
            if (liveVideoPlayback) {
                val videoFrame = decodedVideoFrame
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            videoFrame != null -> {
                                Image(
                                    bitmap = videoFrame,
                                    contentDescription = item.title,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .videoRotation(videoPlaybackState.orientationDegrees),
                                    contentScale = ContentScale.Fit
                                )
                            }
                            videoThumbnail != null -> {
                                Image(
                                    bitmap = videoThumbnail,
                                    contentDescription = item.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Outlined.Videocam,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        if (videoPlaybackState.isLoading) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = Color.White.copy(alpha = 0.92f)
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { isFullscreen = true },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Fullscreen,
                                    contentDescription = "Fullscreen",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    videoPlaybackState.error?.let { err ->
                        Text(
                            text = com.panafixed.gh5.ui.theme.localizeErrorMessage(err, s),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = togglePlayPause,
                            enabled = !videoPlaybackState.isLoading,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (videoPlaybackState.isPlaying) {
                                    Icons.Outlined.Pause
                                } else {
                                    Icons.Outlined.PlayArrow
                                },
                                contentDescription = if (videoPlaybackState.isPlaying) "Pause" else "Play"
                            )
                        }
                        Text(
                            text = playbackTimeLabel(displayPositionMs, totalDurationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            } else if (isConnected && item.isVideo && isSimulator && playbackUrl != null) {
                StreamVideoPlayer(
                    url = playbackUrl,
                    title = item.title,
                    durationSec = item.durationSec ?: 15,
                    isSimulator = isSimulator
                )
            } else if (!item.isVideo) {
                val previewBitmap = photoPreviewBitmap
                if (previewBitmap != null) {
                    val ratio = (previewBitmap.width.toFloat() / previewBitmap.height.coerceAtLeast(1).toFloat())
                        .coerceIn(0.4f, 2.5f)
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = item.title,
                            modifier = Modifier
                                .heightIn(max = 420.dp)
                                .aspectRatio(ratio, matchHeightConstraintsFirst = false)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { isFullscreen = true },
                            contentScale = ContentScale.Fit
                        )
                        Surface(
                            onClick = { isFullscreen = true },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.52f),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Fullscreen, contentDescription = "Fullscreen", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = item.resolution.ifEmpty { item.kind.name },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    val thumbnail = rememberThumbnail(item)
                    if (thumbnail != null) {
                        Image(thumbnail, item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Videocam,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = item.resolution.ifEmpty { item.kind.name },
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
            }
            if (hasPrevious || hasNext) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChevronLeft,
                                contentDescription = "Previous",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (hasPrevious) 0.9f else 0.28f),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasPrevious) { navigatePrevious() }
                                    .padding(2.dp)
                            )
                            Text(
                                text = indexLabel ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = "Next",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (hasNext) 0.9f else 0.28f),
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasNext) { navigateNext() }
                                    .padding(2.dp)
                            )
                        }
                    }
                }
            }
            if (item.isVideo) {
                val livePlayback = isConnected && !isSimulator
                VideoTrimRangeSlider(
                    durationMs = totalDurationMs,
                    startMs = trimStartMs,
                    endMs = trimEndMs,
                    onRangeChange = { newStart, newEnd ->
                        trimTouched = true
                        trimStartMs = newStart
                        trimEndMs = newEnd
                        onSaveVideoTrimDraft(itemTrimKey, newStart, newEnd, totalDurationMs)
                    },
                    playheadMs = if (livePlayback) videoPlaybackState.positionMs else null,
                    onSeek = if (livePlayback) { targetMs -> onSeekVideoPlayback(targetMs, false) } else null,
                    onTrimStartCommit = if (livePlayback) { newStartMs -> onSeekVideoPlayback(newStartMs, false) } else null,
                    onTrimEndCommit = if (livePlayback) { newEndMs ->
                        trimPausedAtEnd = true
                        onSeekVideoPlayback(newEndMs, true)
                    } else null
                )
            }
            if (item.isVideo && isConnected && !isSimulator) {
                Text(
                    text = s.videoPreviewQualityNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (copies.isNotEmpty()) {
                Text(
                    text = s.alreadySavedOnDevice + "\n" + copies.summary(s),
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalSemanticColors.current.ready
                )
                val open = rememberCopyOpener()
                val share = rememberCopySharer()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { open(copies) }) {
                        Icon(Icons.Outlined.OpenInNew, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (copies.size > 1) s.home.openFiles else s.home.openFile)
                    }
                    TextButton(onClick = { share(copies) }) {
                        Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.home.shareFile)
                    }
                }
            }
            val meta = listOf(item.slot.localizedLabel(s), item.aperture, item.shutterSpeed, item.iso)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val formattedDate = item.dateTime.takeIf { it.isNotBlank() }?.let(::formatMediaDateTime)
            val sizeSummary = buildList {
                if (item.jpegSizeBytes > 0) add("JPG ${formatBytes(item.jpegSizeBytes)}")
                if (item.rawSizeBytes > 0) add("RW2 ${formatBytes(item.rawSizeBytes)}")
                if (item.videoSizeBytes > 0) add("Video ${formatBytes(item.videoSizeBytes)}")
                if (formattedDate != null) add(formattedDate)
            }.joinToString(" · ")
            if (sizeSummary.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = mediaKindIcon(item.kind),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = sizeSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (isFullscreen && !item.isVideo) {
        FullscreenPhotoDialog(
            itemKey = item.objectId,
            navDirection = navDirection,
            title = if (indexLabel != null) "${item.title} · $indexLabel" else item.title,
            bitmap = photoPreviewBitmap,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPrevious = navigatePrevious,
            onNext = navigateNext,
            onDismiss = { isFullscreen = false }
        )
    }

    if (isFullscreen && item.isVideo) {
        FullscreenVideoDialog(
            itemKey = item.objectId,
            navDirection = navDirection,
            title = if (indexLabel != null) "${item.title} · $indexLabel" else item.title,
            videoBitmap = decodedVideoFrame,
            thumbnail = videoThumbnail,
            videoOrientation = videoPlaybackState.orientationDegrees,
            isLoading = videoPlaybackState.isLoading,
            isPlaying = videoPlaybackState.isPlaying,
            displayPositionMs = displayPositionMs,
            totalDurationMs = totalDurationMs,
            trimStartMs = trimStartMs,
            trimEndMs = trimEndMs,
            playheadMs = if (liveVideoPlayback) videoPlaybackState.positionMs else null,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPrevious = navigatePrevious,
            onNext = navigateNext,
            onTogglePlayPause = togglePlayPause,
            onRangeChange = { newStart, newEnd ->
                trimTouched = true
                trimStartMs = newStart
                trimEndMs = newEnd
                onSaveVideoTrimDraft(itemTrimKey, newStart, newEnd, totalDurationMs)
            },
            onSeek = if (liveVideoPlayback) { targetMs -> onSeekVideoPlayback(targetMs, false) } else null,
            onTrimStartCommit = if (liveVideoPlayback) { newStartMs -> onSeekVideoPlayback(newStartMs, false) } else null,
            onTrimEndCommit = if (liveVideoPlayback) { newEndMs ->
                trimPausedAtEnd = true
                onSeekVideoPlayback(newEndMs, true)
            } else null,
            onDismiss = { isFullscreen = false }
        )
    }
}

@Composable
private fun FullscreenPhotoDialog(
    itemKey: String,
    navDirection: Int,
    title: String,
    bitmap: ImageBitmap?,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val scaleAnim = remember(itemKey) { Animatable(1f) }
    val offsetXAnim = remember(itemKey) { Animatable(0f) }
    val offsetYAnim = remember(itemKey) { Animatable(0f) }
    val swipeDragX = remember(itemKey) { Animatable(0f) }
    val fsProgress = remember { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    val currentHasPrevious by rememberUpdatedState(hasPrevious)
    val currentHasNext by rememberUpdatedState(hasNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentNavDirection by rememberUpdatedState(navDirection)

    LaunchedEffect(Unit) {
        fsProgress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow))
    }

    val dismissAnimated: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            scope.launch {
                fsProgress.animateTo(0f, tween(durationMillis = 165, easing = FastOutSlowInEasing))
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = dismissAnimated,
        properties = fullscreenDialogProperties()
    ) {
        PlatformFullscreenEffect(enabled = true)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = fsProgress.value.coerceIn(0f, 1f))),
            contentAlignment = Alignment.Center
        ) {
            val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val p = fsProgress.value.coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 0.90f + 0.10f * p
                        scaleX = s
                        scaleY = s
                        alpha = p
                    }
                    .pointerInput(itemKey) {
                        detectTapGestures(
                            onTap = { showControls = !showControls },
                            onDoubleTap = {
                                scope.launch {
                                    if (scaleAnim.value > 1.05f) {
                                        launch { scaleAnim.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                                        launch { offsetXAnim.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                                        launch { offsetYAnim.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                                    } else {
                                        launch { scaleAnim.animateTo(2.75f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                                        launch { offsetXAnim.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                                        launch { offsetYAnim.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(itemKey) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scaleAnim.value * zoom).coerceIn(1f, 6f)
                            scope.launch {
                                scaleAnim.snapTo(newScale)
                                if (newScale > 1.02f) {
                                    swipeDragX.snapTo(0f)
                                    val maxX = (maxW * (newScale - 1f)) / 2f
                                    val maxY = (maxH * (newScale - 1f)) / 2f
                                    offsetXAnim.snapTo((offsetXAnim.value + pan.x).coerceIn(-maxX, maxX))
                                    offsetYAnim.snapTo((offsetYAnim.value + pan.y).coerceIn(-maxY, maxY))
                                } else {
                                    offsetXAnim.snapTo(0f)
                                    offsetYAnim.snapTo(0f)
                                    val nextDrag = swipeDragX.value + pan.x
                                    val damped = when {
                                        nextDrag > 0f && !currentHasPrevious -> nextDrag * 0.22f
                                        nextDrag < 0f && !currentHasNext -> nextDrag * 0.22f
                                        else -> nextDrag
                                    }.coerceIn(-260f, 260f)
                                    swipeDragX.snapTo(damped)
                                    if (damped > 140f && currentHasPrevious) {
                                        swipeDragX.snapTo(0f)
                                        currentOnPrevious()
                                    } else if (damped < -140f && currentHasNext) {
                                        swipeDragX.snapTo(0f)
                                        currentOnNext()
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                LaunchedEffect(swipeDragX.value) {
                    if (swipeDragX.value != 0f) {
                        delay(120L)
                        swipeDragX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 480f))
                    }
                }
                AnimatedContent(
                    targetState = Triple(itemKey, bitmap, title),
                    contentKey = { it.first },
                    transitionSpec = {
                        val dir = if (currentNavDirection < 0) -1 else 1
                        (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { fullWidth ->
                            dir * (fullWidth / 3)
                        } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { fullWidth ->
                            -dir * (fullWidth / 3)
                        } + fadeOut(tween(170)))
                    },
                    modifier = Modifier.fillMaxSize()
                ) { (_, currentBitmap, currentTitle) ->
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (currentBitmap != null) {
                            Image(
                                bitmap = currentBitmap,
                                contentDescription = currentTitle,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = scaleAnim.value
                                        scaleY = scaleAnim.value
                                        translationX = offsetXAnim.value + swipeDragX.value
                                        translationY = offsetYAnim.value
                                    }
                            )
                        } else {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = p }
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 4.dp)
                        )
                        IconButton(onClick = dismissAnimated) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showControls && scaleAnim.value <= 1.05f && hasPrevious,
                    enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
                    exit = fadeOut(tween(170)) + scaleOut(tween(170), targetScale = 0.85f),
                    modifier = Modifier.align(Alignment.CenterStart).padding(12.dp)
                ) {
                    Surface(
                        onClick = onPrevious,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showControls && scaleAnim.value <= 1.05f && hasNext,
                    enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
                    exit = fadeOut(tween(170)) + scaleOut(tween(170), targetScale = 0.85f),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(12.dp)
                ) {
                    Surface(
                        onClick = onNext,
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }
    }
}

// A quarter-turn swaps the space available to ContentScale.Fit before drawing.
private fun Modifier.videoRotation(degrees: Int) = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val frame = measurable.measure(
        if (degrees % 180 == 0) constraints else Constraints.fixed(height, width)
    )
    layout(width, height) {
        frame.placeWithLayer((width - frame.width) / 2, (height - frame.height) / 2) {
            rotationZ = degrees.toFloat()
        }
    }
}

@Composable
private fun FullscreenVideoDialog(
    itemKey: String,
    navDirection: Int,
    title: String,
    videoBitmap: ImageBitmap?,
    thumbnail: ImageBitmap?,
    videoOrientation: Int,
    isLoading: Boolean,
    isPlaying: Boolean,
    displayPositionMs: Long,
    totalDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    playheadMs: Long?,
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    onTogglePlayPause: () -> Unit,
    onRangeChange: (Long, Long) -> Unit,
    onSeek: ((Long) -> Unit)?,
    onTrimStartCommit: ((Long) -> Unit)?,
    onTrimEndCommit: ((Long) -> Unit)?,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val fsProgress = remember { Animatable(0f) }
    val swipeDragX = remember(itemKey) { Animatable(0f) }
    var isDismissing by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var isScrubbing by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableStateOf(0) }
    val currentHasPrevious by rememberUpdatedState(hasPrevious)
    val currentHasNext by rememberUpdatedState(hasNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentNavDirection by rememberUpdatedState(navDirection)

    LaunchedEffect(Unit) {
        fsProgress.animateTo(1f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow))
    }

    val dismissAnimated: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            scope.launch {
                fsProgress.animateTo(0f, tween(durationMillis = 165, easing = FastOutSlowInEasing))
                onDismiss()
            }
        }
    }

    LaunchedEffect(showControls, isPlaying, isScrubbing, interactionTick) {
        if (showControls && isPlaying && !isScrubbing) {
            delay(3500L)
            showControls = false
        }
    }

    Dialog(
        onDismissRequest = dismissAnimated,
        properties = fullscreenDialogProperties()
    ) {
        PlatformFullscreenEffect(enabled = true)
        val p = fsProgress.value.coerceIn(0f, 1f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = p))
                .pointerInput(itemKey) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, dragAmount ->
                            val nextDrag = swipeDragX.value + dragAmount
                            val damped = when {
                                nextDrag > 0f && !currentHasPrevious -> nextDrag * 0.22f
                                nextDrag < 0f && !currentHasNext -> nextDrag * 0.22f
                                else -> nextDrag
                            }.coerceIn(-260f, 260f)
                            scope.launch { swipeDragX.snapTo(damped) }
                        },
                        onDragCancel = {
                            scope.launch {
                                swipeDragX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 480f))
                            }
                        },
                        onDragEnd = {
                            val delta = swipeDragX.value
                            if (delta > 96f && currentHasPrevious) {
                                scope.launch { swipeDragX.snapTo(0f) }
                                interactionTick++
                                currentOnPrevious()
                            } else if (delta < -96f && currentHasNext) {
                                scope.launch { swipeDragX.snapTo(0f) }
                                interactionTick++
                                currentOnNext()
                            } else {
                                scope.launch {
                                    swipeDragX.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 480f))
                                }
                            }
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    showControls = !showControls
                    if (showControls) interactionTick++
                },
            contentAlignment = Alignment.Center
        ) {
            val s = LocalStrings.current
            AnimatedContent(
                targetState = itemKey,
                transitionSpec = {
                    val dir = if (currentNavDirection < 0) -1 else 1
                    (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { fullWidth ->
                        dir * (fullWidth / 3)
                    } + fadeIn(tween(220))) togetherWith (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { fullWidth ->
                        -dir * (fullWidth / 3)
                    } + fadeOut(tween(170)))
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val sc = 0.90f + 0.10f * p
                        scaleX = sc
                        scaleY = sc
                        alpha = p
                        translationX = swipeDragX.value
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when {
                        videoBitmap != null -> {
                            Image(
                                bitmap = videoBitmap,
                                contentDescription = title,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .videoRotation(videoOrientation),
                                contentScale = ContentScale.Fit
                            )
                        }
                        thumbnail != null -> {
                            Image(
                                bitmap = thumbnail,
                                contentDescription = title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.size(56.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isLoading,
                enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.85f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.85f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            strokeWidth = 3.dp,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            // The frame is edge-to-edge. Measure both control rows inside the same safe bounds.
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = p }
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                val landscape = maxWidth > maxHeight
                AnimatedVisibility(
                    visible = showControls && hasPrevious,
                    enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
                    exit = fadeOut(tween(170)) + scaleOut(tween(170), targetScale = 0.85f),
                    modifier = Modifier.align(Alignment.CenterStart).padding(12.dp)
                ) {
                    Surface(
                        onClick = {
                            interactionTick++
                            onPrevious()
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showControls && hasNext,
                    enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
                    exit = fadeOut(tween(170)) + scaleOut(tween(170), targetScale = 0.85f),
                    modifier = Modifier.align(Alignment.CenterEnd).padding(12.dp)
                ) {
                    Surface(
                        onClick = {
                            interactionTick++
                            onNext()
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.48f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = if (landscape) 2.dp else 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        IconButton(
                            onClick = dismissAnimated,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FullscreenExit,
                                contentDescription = "Exit fullscreen",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                                )
                            )
                            .padding(horizontal = 20.dp)
                            .padding(top = if (landscape) 8.dp else 28.dp, bottom = if (landscape) 4.dp else 16.dp),
                        verticalArrangement = Arrangement.spacedBy(if (landscape) 0.dp else 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    onTogglePlayPause()
                                },
                                enabled = !isLoading,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) {
                                        Icons.Outlined.Pause
                                    } else {
                                        Icons.Outlined.PlayArrow
                                    },
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            if (landscape) {
                                Text(
                                    text = if (totalDurationMs > 0L) {
                                        s.trimRangeLabel(formatPlaybackTime(trimStartMs), formatPlaybackTime(trimEndMs))
                                    } else s.trimRangeLabel("--:--", "--:--"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (totalDurationMs > 0L && (trimStartMs > 0L || trimEndMs < totalDurationMs)) {
                                    TextButton(onClick = {
                                        interactionTick++
                                        onRangeChange(0L, totalDurationMs)
                                        onTrimStartCommit?.invoke(0L)
                                    }) { Text(s.trimReset, color = Color.White) }
                                }
                            }
                            Text(
                                text = playbackTimeLabel(displayPositionMs, totalDurationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1
                            )
                        }

                        VideoTrimRangeSlider(
                            compact = landscape,
                            durationMs = totalDurationMs,
                            startMs = trimStartMs,
                            endMs = trimEndMs,
                            onRangeChange = onRangeChange,
                            playheadMs = playheadMs,
                            onSeek = onSeek,
                            onTrimStartCommit = onTrimStartCommit,
                            onTrimEndCommit = onTrimEndCommit,
                            onScrubStart = { isScrubbing = true },
                            onScrubEnd = {
                                isScrubbing = false
                                interactionTick++
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransferReviewDialog(
    items: List<MediaItem>,
    initialTrimStartMs: Long? = null,
    initialTrimEndMs: Long? = null,
    videoDurationMs: Long? = null,
    onTrimRangeChanged: (String, Long, Long, Long) -> Unit = { _, _, _, _ -> },
    onDismiss: () -> Unit,
    onConfirm: (DownloadVariant, ExportPreset, Boolean, Long?, Long?, Boolean) -> Unit
) {
    val hasPairs = items.any { it.kind == MediaKind.RAW_JPEG }
    var chosenVariant by remember {
        mutableStateOf(
            when {
                hasPairs -> DownloadVariant.JPEG
                items.all { it.isVideo } -> DownloadVariant.VIDEO
                items.all { it.kind == MediaKind.RAW } -> DownloadVariant.RAW
                else -> DownloadVariant.JPEG
            }
        )
    }
    var validSize by remember { mutableStateOf(true) }
    var exportPreset by remember { mutableStateOf(ExportPreset.ORIGINAL_ONLY) }
    var keepOriginal by remember { mutableStateOf(true) }
    var keepWholeVideo by remember { mutableStateOf(false) }
    var keepFullClip by remember { mutableStateOf(false) }

    val singleVideo = if (items.size == 1 && items.first().isVideo) items.first() else null
    val totalDurationMs = if (singleVideo != null) {
        videoDurationMs?.takeIf { it > 0L } ?: ((singleVideo.durationSec ?: 0) * 1000L)
    } else {
        0L
    }
    val canTrim = singleVideo != null && totalDurationMs > 0L
    var trimStartMs by remember(singleVideo?.objectId, totalDurationMs, initialTrimStartMs) {
        mutableStateOf((initialTrimStartMs ?: 0L).coerceIn(0L, totalDurationMs))
    }
    var trimEndMs by remember(singleVideo?.objectId, totalDurationMs, initialTrimEndMs) {
        mutableStateOf((initialTrimEndMs ?: totalDurationMs).coerceIn(trimStartMs, totalDurationMs))
    }
    val isTrimmed = canTrim && (trimStartMs > 0L || trimEndMs < totalDurationMs)
    val trimScale = if (isTrimmed && totalDurationMs > 0L) {
        val trimmedMs = (trimEndMs - trimStartMs).coerceAtLeast(0L)
        (trimmedMs.toDouble() / totalDurationMs.toDouble()).coerceIn(0.05, 1.0)
    } else {
        1.0
    }

    val maxItemBytes = remember(items, chosenVariant, trimScale) {
        val rawMax = items.maxOfOrNull { item ->
            when (chosenVariant) {
                DownloadVariant.JPEG -> item.jpegSizeBytes.takeIf { it > 0L } ?: item.primarySizeBytes
                DownloadVariant.RAW -> item.rawSizeBytes.takeIf { it > 0L } ?: item.primarySizeBytes
                DownloadVariant.VIDEO -> item.videoSizeBytes.takeIf { it > 0L } ?: item.primarySizeBytes
                DownloadVariant.BOTH_RAW_AND_JPEG -> maxOf(item.jpegSizeBytes, item.rawSizeBytes)
                    .takeIf { it > 0L } ?: item.primarySizeBytes
            }
        } ?: 0L
        if (trimScale < 1.0) (rawMax * trimScale).toLong() else rawMax
    }

    val availablePresets = remember(maxItemBytes) {
        ExportPreset.entries.filter { preset ->
            val targetBytes = preset.maxBytes
            targetBytes == null || maxItemBytes <= 0L || targetBytes < maxItemBytes
        }
    }
    val hasCompressionOptions = chosenVariant != DownloadVariant.RAW || items.any { it.isVideo || it.kind == MediaKind.JPEG }

    LaunchedEffect(availablePresets) {
        if (!exportPreset.custom && exportPreset !in availablePresets) exportPreset = ExportPreset.ORIGINAL_ONLY
    }

    val estimatedBytes = items.sumOf { item ->
        val base = when (chosenVariant) {
            DownloadVariant.JPEG -> item.jpegSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
            DownloadVariant.RAW -> item.rawSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
            DownloadVariant.VIDEO -> item.videoSizeBytes.takeIf { it > 0 } ?: item.primarySizeBytes
            DownloadVariant.BOTH_RAW_AND_JPEG -> item.primarySizeBytes
        }
        base
    }

    val videoOnlyWithoutCompression =
        items.all { it.isVideo } && !MediaCompressor.supportsVideoCompression
    val effectivePreset = if (videoOnlyWithoutCompression || !hasCompressionOptions) {
        ExportPreset.ORIGINAL_ONLY
    } else {
        exportPreset
    }

    val totalExportBytes = items.sumOf { item ->
        val base = when (chosenVariant) {
            DownloadVariant.JPEG -> item.jpegSizeBytes.takeIf { it > 0L } ?: item.primarySizeBytes
            DownloadVariant.RAW -> item.rawSizeBytes.takeIf { it > 0L } ?: item.primarySizeBytes
            DownloadVariant.VIDEO -> item.videoSizeBytes.takeIf { it > 0L } ?: item.primarySizeBytes
            DownloadVariant.BOTH_RAW_AND_JPEG -> item.primarySizeBytes
        }
        val trimmedBase = if (isTrimmed) (base * trimScale).toLong() else base
        val primaryBytes = if (effectivePreset == ExportPreset.ORIGINAL_ONLY) {
            trimmedBase
        } else {
            val limit = effectivePreset.maxBytes
            if (limit != null && (trimmedBase <= 0L || limit < trimmedBase)) limit else trimmedBase
        }
        val extraClipBytes = if (isTrimmed && effectivePreset != ExportPreset.ORIGINAL_ONLY && keepFullClip) trimmedBase else 0L
        val extraWholeVideoBytes = if (isTrimmed && keepWholeVideo) base else 0L
        val extraOriginalBytes = if (!isTrimmed && effectivePreset != ExportPreset.ORIGINAL_ONLY && keepOriginal) base else 0L
        primaryBytes + extraClipBytes + extraWholeVideoBytes + extraOriginalBytes
    }
    val isEstimatedExportSize = effectivePreset != ExportPreset.ORIGINAL_ONLY || isTrimmed
    val freeStorageBytes = remember { availableExportStorageBytes() }
    val notEnoughStorage = freeStorageBytes != null && totalExportBytes > 0L && freeStorageBytes < totalExportBytes

    val s = LocalStrings.current
    TeslaDialog(
        title = "${s.transfer} (${items.size})",
        onDismiss = onDismiss,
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
                    onConfirm(
                        chosenVariant,
                        effectivePreset,
                        if (isTrimmed) keepWholeVideo else keepOriginal,
                        if (isTrimmed) trimStartMs else null,
                        if (isTrimmed) trimEndMs else null,
                        isTrimmed && effectivePreset != ExportPreset.ORIGINAL_ONLY && keepFullClip
                    )
                },
                shape = RoundedCornerShape(10.dp),
                enabled = !notEnoughStorage && (validSize || !hasCompressionOptions || videoOnlyWithoutCompression),
                modifier = Modifier.weight(1.3f)
            ) {
                Text(s.downloadCount(items.size))
            }
        }
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (canTrim) {
                VideoTrimRangeSlider(
                    durationMs = totalDurationMs,
                    startMs = trimStartMs,
                    endMs = trimEndMs,
                    onRangeChange = { newStart, newEnd ->
                        trimStartMs = newStart
                        trimEndMs = newEnd
                        singleVideo?.let { video ->
                            onTrimRangeChanged(video.transferKey(), newStart, newEnd, totalDurationMs)
                        }
                    }
                )
            }
            if (hasPairs) {
                PairOptions(chosenVariant) { chosenVariant = it }
            }
            if (videoOnlyWithoutCompression) {
                Text(
                    text = s.videoCompressionNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!hasCompressionOptions) {
                Text(
                    text = s.home.rawNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = s.exportPreset,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExportOptions(exportPreset, availablePresets) {
                    validSize = it != null
                    if (it != null) exportPreset = it
                }
                if (exportPreset != ExportPreset.ORIGINAL_ONLY && items.any { it.isVideo }) {
                    Text(
                        text = s.home.videoCompressFullDownloadNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isTrimmed) {
                    if (exportPreset != ExportPreset.ORIGINAL_ONLY) {
                        ExtraCopyOption(s.home.extraClip, keepFullClip) { keepFullClip = it }
                    }
                    ExtraCopyOption(s.home.extraVideo, keepWholeVideo) { keepWholeVideo = it }
                } else {
                    OriginalFileOption(exportPreset, keepOriginal) { keepOriginal = it }
                }
            }
            Text(
                text = if (isEstimatedExportSize) {
                    "${s.home.totalSizeLabel} · ~${formatBytes(totalExportBytes)}"
                } else {
                    "${s.home.downloadSize} · ${formatBytes(totalExportBytes)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (freeStorageBytes != null) {
                Text(
                    text = "${s.home.freeStorage}: ${formatBytes(freeStorageBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (notEnoughStorage) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (notEnoughStorage) {
                Text(
                    text = s.home.notEnoughStorage,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = s.backgroundTransferNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TransferQueueView(
    queue: List<TransferTask>,
    downloadHistory: List<DownloadHistoryEntry> = emptyList(),
    onBackToGrid: () -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onClearCompleted: () -> Unit,
    onDeleteHistoryEntry: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onDeleteExportedFiles: (compressedOnly: Boolean) -> Unit = {}
) {
    val s = LocalStrings.current
    val semantic = LocalSemanticColors.current
    val haptics = LocalHapticFeedback.current
    var showDeleteExportedDialog by remember { mutableStateOf(false) }
    val open = rememberCopyOpener()
    val share = rememberCopySharer()
    var showHistory by remember { mutableStateOf(false) }
    val visibleHistory = downloadHistory
    val totalBytes = queue.sumOf { it.totalBytes }
    val transferredBytes = queue.sumOf { it.bytesTransferred }
    val savedCount = queue.count { it.status == TransferStatus.COMPLETED }
    val processing = queue.firstOrNull { it.processing }
    val activeTask = queue.firstOrNull { it.status == TransferStatus.DOWNLOADING }
    val hasActiveTransfers = queue.any {
        it.status == TransferStatus.QUEUED ||
            it.status == TransferStatus.DOWNLOADING ||
            it.processing
    }
    val overallProgress by animateFloatAsState(
        targetValue = if (queue.isNotEmpty() && savedCount == queue.size) 1f else (transferredBytes.toFloat() / totalBytes.coerceAtLeast(1L)).coerceIn(0f, 0.99f),
        animationSpec = motionTween(150),
        label = "Queue progress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                com.panafixed.gh5.ui.components.ExportFolders()
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showDeleteExportedDialog = true
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = s.home.deleteExportedFilesTitle,
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
            TextButton(
                onClick = onClearCompleted,
                enabled = savedCount > 0,
                contentPadding = PaddingValues(horizontal = 4.dp)
            ) {
                Text(s.clearSaved)
            }
        }

        if (showDeleteExportedDialog) {
            TeslaDialog(
                title = s.home.deleteExportedFilesTitle,
                onDismiss = { showDeleteExportedDialog = false },
                footer = {
                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showDeleteExportedDialog = false
                            onDeleteExportedFiles(true)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1.1f)
                    ) {
                        Text(s.home.deleteCompressedOnlyButton, textAlign = TextAlign.Center)
                    }
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showDeleteExportedDialog = false
                            onDeleteExportedFiles(false)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.home.deleteExportedFilesButton, textAlign = TextAlign.Center)
                    }
                }
            ) {
                Text(
                    text = s.home.deleteExportedFilesConfirmBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Matte Summary Panel (borderless)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = s.savedOfTotal(savedCount, queue.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${formatBytes(transferredBytes)} / ${formatBytes(totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (processing != null) LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp))
                else LinearProgressIndicator(
                    progress = { overallProgress },
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                    color = if (savedCount == queue.size && queue.isNotEmpty()) semantic.ready else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
                val speedText = activeTask?.speedBytesPerSec?.takeIf { it > 0 }?.let { "${formatBytes(it)}/s" } ?: s.idle
                val etaText = activeTask?.etaSeconds?.let { " · ~${it}s" } ?: ""
                Text(
                    text = when (processing?.status) {
                        TransferStatus.COMPRESSING -> s.compressingWithPreset(processing.exportPreset.shortLabel)
                        TransferStatus.SAVING -> s.home.saving
                        else -> "$speedText$etaText"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hasActiveTransfers) {
                    Text(
                        text = s.backgroundTransferNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (queue.isEmpty() && visibleHistory.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(s.noQueuedFiles, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                if (queue.isEmpty()) {
                    item(key = "empty-queue-hint") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = s.noQueuedFiles,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(queue, key = { it.id }) { task ->
                    val copies = remember(task) { task.copies() }
                    val progress by animateFloatAsState(
                        task.progress, motionTween(150), label = "File progress"
                    )
                    Column(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = motionTween(),
                                placementSpec = motionTween(220),
                                fadeOutSpec = motionTween(150)
                            )
                            .fillMaxWidth()
                            .then(if (copies.isNotEmpty()) Modifier.clickable(
                                role = androidx.compose.ui.semantics.Role.Button,
                                onClickLabel = s.home.openFile
                            ) { open(copies) } else Modifier)
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TransferThumbnail(task.mediaItem, copies.firstOrNull()?.path)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${task.mediaItem.displayTitle()} · ${task.variant.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val statusLabel = when (task.status) {
                                    TransferStatus.QUEUED -> s.queuedLabel
                                    TransferStatus.DOWNLOADING -> "${formatBytes(task.bytesTransferred)} / ${formatBytes(task.totalBytes)} · ${formatBytes(task.speedBytesPerSec)}/s"
                                    TransferStatus.COMPRESSING -> s.compressingWithPreset(task.exportPreset.shortLabel)
                                    TransferStatus.PAUSED -> s.pausedWithPercent((task.progress * 100).toInt())
                                    TransferStatus.SAVING -> s.home.saving
                                    TransferStatus.COMPLETED -> s.savedBadge + " · " + copies.summary(s)
                                    TransferStatus.FAILED -> when (task.errorMessage) {
                                        "ENCODE_ERROR" -> s.home.encodeError
                                        "CUSTOM_LIMIT" -> s.home.tooLarge
                                        "EXPORT_FOLDER" -> s.home.publishError
                                        else -> task.errorMessage?.let { com.panafixed.gh5.ui.theme.localizeErrorMessage(it, s) } ?: s.failedLabel
                                    } + if (copies.isNotEmpty()) "\n${s.savedBadge} · ${copies.summary(s)}" else ""
                                }
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (task.status) {
                                        TransferStatus.COMPLETED -> semantic.ready
                                        TransferStatus.FAILED -> MaterialTheme.colorScheme.error
                                        TransferStatus.COMPRESSING -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = Int.MAX_VALUE,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            when (task.status) {
                                TransferStatus.DOWNLOADING, TransferStatus.QUEUED -> IconButton(onClick = { onPause(task.id) }) {
                                    Icon(Icons.Outlined.Pause, contentDescription = "Pause")
                                }
                                TransferStatus.COMPRESSING, TransferStatus.SAVING -> Text(
                                    "…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                                TransferStatus.PAUSED -> IconButton(onClick = { onResume(task.id) }) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = "Resume")
                                }
                                TransferStatus.FAILED -> IconButton(onClick = { onRetry(task.id) }) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Retry")
                                }
                                TransferStatus.COMPLETED -> Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (copies.isNotEmpty()) {
                                        IconButton(onClick = { share(copies) }) {
                                            Icon(
                                                Icons.Outlined.Share,
                                                contentDescription = s.home.shareFile,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Outlined.ChevronRight,
                                        contentDescription = null,
                                        tint = semantic.ready,
                                        modifier = Modifier.padding(end = 12.dp).size(20.dp)
                                    )
                                }
                            }
                        }
                        if (task.processing) LinearProgressIndicator(Modifier.fillMaxWidth().height(3.dp))
                        else LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                            color = if (task.status == TransferStatus.COMPLETED) semantic.ready else MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            strokeCap = StrokeCap.Round
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
                if (visibleHistory.isNotEmpty()) {
                    item(key = "previous-downloads-header") {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showHistory = !showHistory }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${s.home.previousDownloads} (${visibleHistory.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (showHistory) {
                                    TextButton(
                                        onClick = onClearHistory,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text(
                                            text = s.home.clearHistory,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (showHistory) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    if (showHistory) {
                        items(visibleHistory, key = { "history-${it.entryId}" }) { entry ->
                            val historyItem = remember(entry) { entry.toMediaItem() }
                            val existingCopies = remember(entry.copies) {
                                entry.copies.filter { fileExistsOnDevice(it.path) }
                            }
                            val whenText = remember(entry.downloadedAtEpochMs, s) {
                                entry.downloadedAtEpochMs.takeIf { it > 0L }?.let {
                                    com.panafixed.gh5.ui.theme.formatRelativeTime(it, s)
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = motionTween(),
                                        placementSpec = motionTween(220),
                                        fadeOutSpec = motionTween(150)
                                    )
                                    .fillMaxWidth()
                                    .then(
                                        if (existingCopies.isNotEmpty()) {
                                            Modifier.clickable(
                                                role = androidx.compose.ui.semantics.Role.Button,
                                                onClickLabel = s.home.openFile
                                            ) { open(existingCopies) }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TransferThumbnail(historyItem, existingCopies.firstOrNull()?.path)
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${entry.displayTitle()} · ${entry.variant.label}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subtitle = buildString {
                                        if (whenText != null) append(whenText).append(" · ")
                                        append(
                                            if (existingCopies.isNotEmpty()) existingCopies.summary(s)
                                            else "${entry.copies.summary(s)} · ${s.home.removedFromDevice}"
                                        )
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (existingCopies.isNotEmpty()) semantic.ready else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = Int.MAX_VALUE,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (existingCopies.isNotEmpty()) {
                                    IconButton(onClick = { share(existingCopies) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Share,
                                            contentDescription = s.home.shareFile,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                val entryHaptics = LocalHapticFeedback.current
                                IconButton(onClick = {
                                    entryHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDeleteHistoryEntry(entry.entryId)
                                }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = s.home.deleteHistoryItem,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }
    }
}

private fun mediaKindIcon(kind: MediaKind) =
    if (kind == MediaKind.MP4 || kind == MediaKind.MOV || kind == MediaKind.AVCHD) {
        Icons.Outlined.Videocam
    } else {
        Icons.Outlined.Image
    }

internal fun playbackTimeLabel(positionMs: Long, durationMs: Long): String {
    val total = if (durationMs > 0L) formatPlaybackTime(durationMs) else "--:--"
    return "${formatPlaybackTime(positionMs)} / $total"
}

private fun formatPlaybackTime(ms: Long): String {
    val totalSec = ms.coerceAtLeast(0L) / 1000L
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    val secStr = if (seconds < 10L) "0$seconds" else "$seconds"
    return "$minutes:$secStr"
}

private fun formatMediaDateTime(raw: String): String {
    val cleaned = raw.trim().replace('T', ' ')
    return if (cleaned.length >= 16 && cleaned[10] == ' ' && cleaned[13] == ':') {
        cleaned.substring(0, 16)
    } else {
        cleaned
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1_000L) return "$bytes B"
    if (bytes < 1_000_000L) return "${bytes / 1_000L} KB"
    if (bytes < 1_000_000_000L) {
        val mb = bytes / 1_000_000.0
        val rounded = ((mb * 10).toInt()) / 10.0
        return "$rounded MB"
    }
    val gb = bytes / 1_000_000_000.0
    val rounded = ((gb * 10).toInt()) / 10.0
    return "$rounded GB"
}

private fun List<ExportCopy>.summary(s: AppStrings): String =
    groupBy { copy ->
        val trimSpec = if (copy.trimmed && (copy.trimStartMs != null || copy.trimEndMs != null)) {
            val start = formatPlaybackTime(copy.trimStartMs ?: 0L)
            val end = copy.trimEndMs?.let { formatPlaybackTime(it) } ?: "…"
            " ($start–$end)"
        } else {
            ""
        }
        buildList {
            if (copy.variant == DownloadVariant.RAW) add("RAW")
            if (copy.variant == DownloadVariant.JPEG) add("JPEG")
            when {
                copy.compressed && copy.trimmed -> add("${s.home.trim}$trimSpec · ${s.home.compressed}")
                copy.compressed -> add(s.home.compressed)
                copy.trimmed -> add("${s.home.clipQuality}$trimSpec")
                copy.variant == DownloadVariant.VIDEO -> add(s.home.fullVideo)
                else -> add(s.home.full)
            }
            add(formatBytes(copy.bytes))
        }.joinToString(" · ")
    }.entries.joinToString("\n") { (label, copies) ->
        if (copies.size > 1) "${copies.size} × $label" else label
    }

@Composable
private fun TransferThumbnail(item: MediaItem, path: String?) {
    val thumbnail = rememberThumbnail(item, path)
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnail != null) Image(rememberCroppedThumbnailPainter(thumbnail), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(mediaKindIcon(item.kind), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun rememberCopyOpener(): (List<ExportCopy>) -> Unit =
    rememberCopyAction(LocalStrings.current.home.openFile, LocalStrings.current.home.transferredFiles, Icons.Outlined.OpenInNew, ::openExportCopy)

@Composable
private fun rememberCopySharer(): (List<ExportCopy>) -> Unit =
    rememberCopyAction(LocalStrings.current.home.shareFile, LocalStrings.current.home.shareFile, Icons.Outlined.Share, ::shareExportCopy)

@Composable
private fun rememberCopyAction(
    singleDialogTitle: String,
    multiDialogTitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    perform: (ExportCopy) -> Boolean
): (List<ExportCopy>) -> Unit {
    val s = LocalStrings.current
    var choices by remember { mutableStateOf(emptyList<ExportCopy>()) }
    var failed by remember { mutableStateOf(false) }
    fun run(copy: ExportCopy) {
        failed = !perform(copy)
        if (!failed) choices = emptyList()
    }
    if (failed || choices.isNotEmpty()) {
        val dismiss = { choices = emptyList<ExportCopy>(); failed = false }
        val title = if (choices.size > 1) multiDialogTitle else singleDialogTitle
        TeslaDialog(title = title, onDismiss = dismiss, footer = {
            TextButton(onClick = dismiss) { Text(s.cancel) }
        }) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (failed) Text(s.home.openError, color = MaterialTheme.colorScheme.error)
                choices.forEachIndexed { index, copy ->
                    Surface(onClick = { run(copy) }, shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index + 1}. " + listOf(copy).summary(s), Modifier.weight(1f))
                            Icon(icon, null)
                        }
                    }
                }
            }
        }
    }
    return { copies ->
        if (copies.size == 1) run(copies.single()) else choices = copies
    }
}
