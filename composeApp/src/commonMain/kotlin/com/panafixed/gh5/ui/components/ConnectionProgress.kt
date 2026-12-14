package com.panafixed.gh5.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.panafixed.gh5.protocol.ConnectionPhase
import com.panafixed.gh5.protocol.ConnectionPhase.*
import com.panafixed.gh5.protocol.readConfigText
import com.panafixed.gh5.protocol.writeConfigText
import com.panafixed.gh5.ui.theme.AppStrings
import com.panafixed.gh5.ui.theme.LocalStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.concurrent.Volatile
import kotlin.time.TimeSource

internal object LearnedPhaseTimings {
    private const val FILE_NAME = "connection_phase_timings.json"
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var loaded = false

    @Volatile
    private var durations: MutableMap<String, Long> = mutableMapOf()

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val raw = runCatching { readConfigText(FILE_NAME) }.getOrNull() ?: return
        val parsed = runCatching { json.decodeFromString<Map<String, Long>>(raw) }.getOrNull() ?: return
        durations = parsed.toMutableMap()
    }

    fun durationMs(phase: ConnectionPhase): Long? {
        val defaultMs = phase.defaultDurationMs() ?: return null
        ensureLoaded()
        return durations[phase.name]?.coerceIn(100L, 60_000L) ?: defaultMs
    }

    fun record(phase: ConnectionPhase, actualMs: Long) {
        val defaultMs = phase.defaultDurationMs() ?: return
        if (actualMs !in 50L..90_000L) return
        ensureLoaded()
        val prev = durations[phase.name] ?: defaultMs
        val updated = (prev * 0.6 + actualMs * 0.4).toLong().coerceIn(100L, 60_000L)
        durations[phase.name] = updated
    }

    fun persist() {
        ensureLoaded()
        val snapshot = durations.toMap()
        if (snapshot.isEmpty()) return
        runCatching { writeConfigText(FILE_NAME, json.encodeToString(snapshot)) }
    }

    internal fun resetForTests() {
        loaded = true
        durations.clear()
    }
}

internal fun ConnectionPhase.defaultDurationMs(): Long? = when (this) {
    BLE_SCANNING -> 1_500L
    BLE_CONNECTING -> 1_400L
    BLE_WAKING -> 13_000L
    BLE_DISCOVERING -> 10_500L
    BLE_AUTHENTICATING -> 1_000L
    BLE_HANDOVER -> 500L
    WIFI_WAITING_BEACON -> 2_200L
    WIFI_FALLBACK, WIFI_CONNECTING -> 8_500L
    WIFI_WAITING_IP -> 150L
    SSDP_DISCOVERING -> 1_500L
    SESSION_AUTH -> 550L
    SYNCING_STATE -> 300L
    else -> null
}

// Adaptive per-phone/camera timings seeded with median Pixel 6 / GH5 priors.
// Allocate only the work ahead, so a direct Wi-Fi or reused BLE session doesn't start halfway.
internal data class PhaseBudget(val durationMs: Long, val remainingMs: Long) {
    fun fraction(elapsedMs: Long): Float {
        val ratio = elapsedMs.toFloat() / durationMs
        return if (ratio <= 1f) ratio * 0.94f else 1f - 0.06f / ratio
    }

    fun overall(start: Float, elapsedMs: Long): Float =
        start + (0.99f - start) * durationMs / (durationMs + remainingMs) * fraction(elapsedMs)
}

internal fun ConnectionPhase.budget(): PhaseBudget? {
    val dur = LearnedPhaseTimings.durationMs(this) ?: return null
    val tailPhases: List<ConnectionPhase> = when (this) {
        BLE_SCANNING -> listOf(BLE_CONNECTING, BLE_DISCOVERING, BLE_AUTHENTICATING, BLE_HANDOVER, WIFI_WAITING_BEACON, WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        BLE_CONNECTING -> listOf(BLE_DISCOVERING, BLE_AUTHENTICATING, BLE_HANDOVER, WIFI_WAITING_BEACON, WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        BLE_WAKING -> listOf(BLE_CONNECTING, BLE_DISCOVERING, BLE_AUTHENTICATING, BLE_HANDOVER, WIFI_WAITING_BEACON, WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        BLE_DISCOVERING -> listOf(BLE_AUTHENTICATING, BLE_HANDOVER, WIFI_WAITING_BEACON, WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        BLE_AUTHENTICATING -> listOf(BLE_HANDOVER, WIFI_WAITING_BEACON, WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        BLE_HANDOVER -> listOf(WIFI_WAITING_BEACON, WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        WIFI_WAITING_BEACON -> listOf(WIFI_CONNECTING, WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        WIFI_FALLBACK, WIFI_CONNECTING -> listOf(WIFI_WAITING_IP, SESSION_AUTH, SYNCING_STATE)
        WIFI_WAITING_IP -> listOf(SESSION_AUTH, SYNCING_STATE)
        SSDP_DISCOVERING -> listOf(SESSION_AUTH, SYNCING_STATE)
        SESSION_AUTH -> listOf(SYNCING_STATE)
        SYNCING_STATE -> emptyList()
        else -> return null
    }
    val remaining = tailPhases.sumOf { LearnedPhaseTimings.durationMs(it) ?: 0L }
    return PhaseBudget(dur, remaining)
}

@Stable
internal class ConnectionProgressState {
    var overall by mutableFloatStateOf(0f)
        internal set
    var step by mutableFloatStateOf(0f)
        internal set
    var seconds by mutableLongStateOf(0L)
        internal set
    var etaSeconds by mutableStateOf<Long?>(null)
        internal set
    var isSlowWarning by mutableStateOf(false)
        internal set

    internal fun reset(overall: Float = 0f, step: Float = 0f) {
        this.overall = overall
        this.step = step
        this.seconds = 0L
        this.etaSeconds = null
        this.isSlowWarning = false
    }
}

internal val LocalConnectionProgress = staticCompositionLocalOf { ConnectionProgressState() }

internal fun ConnectionPhase.initialEtaSeconds(): Long? =
    budget()?.let { ((it.durationMs + it.remainingMs + 999L) / 1000L).coerceAtLeast(1L) }

@Composable
internal fun rememberConnectionProgress(phase: ConnectionPhase): ConnectionProgressState {
    val progress = remember { ConnectionProgressState() }
    val prevPhase = remember { mutableStateOf<ConnectionPhase?>(null) }
    val prevMark = remember { mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null) }

    LaunchedEffect(phase) {
        val previous = prevPhase.value
        val previousClock = prevMark.value
        if (previous != null && previous != phase && previousClock != null && phase != ERROR && phase != IDLE) {
            LearnedPhaseTimings.record(previous, previousClock.elapsedNow().inWholeMilliseconds)
        }
        val budget = phase.budget()
        if (budget == null) {
            prevPhase.value = null
            prevMark.value = null
            if (phase == READY) {
                launch(Dispatchers.Default) { LearnedPhaseTimings.persist() }
                progress.seconds = 0L
                progress.etaSeconds = null
                progress.isSlowWarning = false
                val startOverall = progress.overall.coerceIn(0f, 1f)
                val startStep = progress.step.coerceIn(0f, 1f)
                val finishClock = TimeSource.Monotonic.markNow()
                val finishDurationMs = 240L
                while (true) {
                    val t = (finishClock.elapsedNow().inWholeMilliseconds.toFloat() / finishDurationMs).coerceIn(0f, 1f)
                    val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                    progress.overall = startOverall + (1f - startOverall) * eased
                    progress.step = startStep + (1f - startStep) * eased
                    if (t >= 1f) break
                    withFrameNanos {}
                }
                progress.overall = 1f
                progress.step = 1f
            } else {
                progress.reset()
            }
            return@LaunchedEffect
        }
        val clock = TimeSource.Monotonic.markNow()
        prevPhase.value = phase
        prevMark.value = clock
        // Smoothly finish the previous step's bar to 100% before starting the new step's bar,
        // while the real connection pipeline is already running the new step immediately.
        if (previous != null && previous != phase && progress.step in 0.02f..0.995f) {
            val fromStep = progress.step
            val glideClock = TimeSource.Monotonic.markNow()
            val glideMs = 180L
            while (true) {
                val t = (glideClock.elapsedNow().inWholeMilliseconds.toFloat() / glideMs).coerceIn(0f, 1f)
                val eased = 1f - (1f - t) * (1f - t) * (1f - t)
                progress.step = fromStep + (1f - fromStep) * eased
                if (t >= 1f) break
                withFrameNanos {}
            }
            progress.step = 1f
            delay(35L)
            progress.step = 0f
        }
        val start = progress.overall.takeIf { it < 1f } ?: 0f
        val stepCatchUpClock = TimeSource.Monotonic.markNow()
        while (true) {
            val ms = clock.elapsedNow().inWholeMilliseconds
            val remainingTotalMs = (budget.durationMs - ms).coerceAtLeast(0L) + budget.remainingMs
            val etaSec = ((remainingTotalMs + 999L) / 1000L).coerceAtLeast(1L)
            val slowThresholdMs = (budget.durationMs * 2.2 + 8_000L).toLong().coerceAtLeast(25_000L)
            val isSlow = ms > slowThresholdMs
            val sec = ms / 1000L
            val nextEta = if (isSlow) null else etaSec

            val targetOverall = budget.overall(start, ms)
            val targetStep = budget.fraction(ms)
            // Ease the new step bar in from 0f over 180ms so it doesn't jump after the previous step finished.
            val rampT = (stepCatchUpClock.elapsedNow().inWholeMilliseconds.toFloat() / 180f).coerceIn(0f, 1f)
            val rampEased = 1f - (1f - rampT) * (1f - rampT)
            progress.overall = targetOverall
            progress.step = targetStep * rampEased
            if (progress.seconds != sec) progress.seconds = sec
            if (progress.etaSeconds != nextEta) progress.etaSeconds = nextEta
            if (progress.isSlowWarning != isSlow) progress.isSlowWarning = isSlow

            withFrameNanos {}
        }
    }
    return progress
}

internal fun ConnectionPhase.hint(s: AppStrings, seconds: Long): String {
    val usual = when (this) {
        BLE_SCANNING -> s.phaseHintBleScanning
        BLE_CONNECTING -> s.phaseHintBleConnecting
        BLE_WAKING -> s.phaseHintBleWaking
        BLE_DISCOVERING -> s.phaseHintBleDiscovering
        BLE_AUTHENTICATING -> s.home.phaseHintBleAuthenticating
        BLE_HANDOVER -> s.phaseHintBleHandover
        WIFI_WAITING_BEACON -> s.home.phaseHintWifiWaitingBeacon
        WIFI_FALLBACK -> s.phaseHintWifiFallback
        WIFI_CONNECTING -> s.phaseHintWifiConnecting
        WIFI_WAITING_IP -> s.phaseHintWifiWaitingIp
        SSDP_DISCOVERING -> s.phaseHintSsdpDiscovering
        SESSION_AUTH -> s.phaseHintSessionAuth
        SYNCING_STATE -> s.phaseHintSyncingState
        READY -> s.ready
        else -> s.connectingShort
    }
    val expected = budget() ?: return usual
    val hintThresholdMs = (expected.durationMs * 2.0 + 6_000L).toLong().coerceAtLeast(22_000L)
    if (seconds * 1000L <= hintThresholdMs) return usual
    return when (this) {
        WIFI_CONNECTING, WIFI_FALLBACK -> s.home.wifiDelay
        SESSION_AUTH -> s.home.checkCamera
        else -> s.home.stillConnecting
    } + " · ${seconds} s"
}

@Composable
internal fun ConnectingScreen(phase: ConnectionPhase, message: String) {
    val progress = LocalConnectionProgress.current
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        LinearProgressIndicator(progress = { progress.overall }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        Text(phase.hint(s, progress.seconds), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, minLines = 2)
    }
}
