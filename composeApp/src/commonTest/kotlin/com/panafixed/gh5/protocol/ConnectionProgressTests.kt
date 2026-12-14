package com.panafixed.gh5.protocol

import com.panafixed.gh5.ui.components.LearnedPhaseTimings
import com.panafixed.gh5.ui.components.budget
import com.panafixed.gh5.ui.screens.playbackTimeLabel
import kotlin.test.*

class ConnectionProgressTests {
    @Test fun elapsedTimeDeterminesProgressWithoutEarlyCompletion() {
        LearnedPhaseTimings.resetForTests()
        var fraction = 0f
        for (phase in listOf(ConnectionPhase.BLE_SCANNING, ConnectionPhase.BLE_CONNECTING,
            ConnectionPhase.BLE_DISCOVERING, ConnectionPhase.BLE_HANDOVER, ConnectionPhase.WIFI_CONNECTING,
            ConnectionPhase.WIFI_WAITING_IP, ConnectionPhase.SESSION_AUTH, ConnectionPhase.SYNCING_STATE)) {
            val budget = checkNotNull(phase.budget())
            assertEquals(fraction, budget.overall(fraction, 0))
            val next = budget.overall(fraction, budget.durationMs)
            if (phase == ConnectionPhase.BLE_DISCOVERING) assertTrue(next - fraction > 0.35f)
            assertTrue(next > fraction)
            assertTrue(budget.overall(fraction, 60_000L) < 1f)
            fraction = next
        }
        assertTrue(fraction in 0.95f..0.99f)
    }

    @Test fun adaptiveTimingsLearnFromObservedPhaseDurations() {
        LearnedPhaseTimings.resetForTests()
        val initial = checkNotNull(ConnectionPhase.BLE_DISCOVERING.budget()).durationMs
        LearnedPhaseTimings.record(ConnectionPhase.BLE_DISCOVERING, 9_000L)
        val updated = checkNotNull(ConnectionPhase.BLE_DISCOVERING.budget()).durationMs
        assertTrue(updated < initial)
        assertTrue(updated > 9_000L)
    }

    @Test fun unknownDurationHasAPlaceholder() {
        assertEquals("0:00 / --:--", playbackTimeLabel(0, 0))
        assertEquals("0:04 / 1:15", playbackTimeLabel(4000, 75000))
    }
}
