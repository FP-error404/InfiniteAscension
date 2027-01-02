package com.infiniteascension.core.application.life

import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class ConditionCoordinatorTest {
    private var now = 0L
    private var resolved = 0
    private val deadlines = MutableStateFlow<Long?>(null)
    /** Every sleep that was asked for, in order; one permit ends one sleep. */
    private val sleeps = mutableListOf<Long>()
    private val wake = Channel<Unit>(Channel.UNLIMITED)

    private val coordinator = ConditionCoordinator(
        deadlines,
        resolve = {
            resolved++
            // As the database does: what is due disappears.
            if ((deadlines.value ?: Long.MAX_VALUE) <= now) deadlines.value = null
        },
        sharedTime = {},
        clock = { now },
        pause = { millis ->
            if (millis == ConditionCoordinator.SHARED_TIME_CHECK_MILLIS) awaitCancellation()
            sleeps += millis
            wake.receive()
            now += millis
        }
    )

    private suspend fun settle() = repeat(50) { yield() }

    private fun run(block: suspend () -> Unit) = runBlocking {
        val job: Job = launch { coordinator.run() }
        settle()
        block()
        job.cancel()
    }

    @Test
    fun itSleepsUntilTheDeadlineThenResolvesWithNoScreenInvolved() = run {
        deadlines.value = 20_000L
        coordinator.setForeground(true)
        settle()
        val atStart = resolved
        assertEquals(listOf(20_000L), sleeps)

        wake.send(Unit)
        settle()
        assertEquals(atStart + 1, resolved - 0)
        assertEquals(null, deadlines.value)
    }

    @Test
    fun nothingRunsInTheBackgroundAndResumeCatchesUp() = run {
        deadlines.value = 20_000L
        settle()
        assertEquals(0, resolved)

        // The process was away past the deadline.
        now = 100_000L
        coordinator.setForeground(true)
        settle()
        assertEquals(1, resolved)
        assertEquals(null, deadlines.value)

        coordinator.setForeground(false)
        deadlines.value = 100_500L
        settle()
        assertEquals(1, resolved)
    }

    @Test
    fun aNewEarlierDeadlineReplacesTheTimer() = run {
        coordinator.setForeground(true)
        deadlines.value = 25_000L
        settle()
        deadlines.value = 5_000L
        settle()
        assertEquals(listOf(25_000L, 5_000L), sleeps)
    }

    @Test
    fun aLongWaitIsTakenInBoundedSleeps() = run {
        deadlines.value = 100_000L
        coordinator.setForeground(true)
        settle()
        assertEquals(listOf(ConditionCoordinator.MAX_SLEEP_MILLIS), sleeps)
    }
}
