package com.panafixed.gh5.protocol

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Hand ownership to a waiting interactive command before any background poll. */
internal class PriorityCgiDispatcher {
    enum class Lane { HIGH, LOW }
    private val lock = Mutex()
    private val high = ArrayDeque<CompletableDeferred<Unit>>()
    private val low = ArrayDeque<CompletableDeferred<Unit>>()
    private var running = false

    suspend fun <T> submit(lane: Lane, block: suspend () -> T): T {
        val turn = CompletableDeferred<Unit>()
        val queue = if (lane == Lane.HIGH) high else low
        lock.withLock {
            if (running) queue.addLast(turn) else {
                running = true
                turn.complete(Unit)
            }
        }
        var started = false
        var cancelledMidFlight = false
        try {
            turn.await()
            started = true
            return block()
        } catch (e: CancellationException) {
            if (started) cancelledMidFlight = true
            throw e
        } finally {
            withContext(NonCancellable) {
                if (cancelledMidFlight) {
                    // Give the GH5's single-flight port-80 CGI handler time to finish the aborted
                    // request before handing ownership to the next waiter.
                    delay(300L)
                }
                lock.withLock {
                    // A cancelled caller may still be queued, or already own the turn.
                    if (!queue.remove(turn)) {
                        val next = high.removeFirstOrNull() ?: low.removeFirstOrNull()
                        if (next == null) running = false else next.complete(Unit)
                    }
                }
            }
        }
    }
}
