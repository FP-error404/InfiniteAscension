package com.infiniteascension.game.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameLoopTest {
    private var posted = 0
    private var cancelled = 0
    private var frames = 0
    private val loop = FrameLoop({ posted++ }, { cancelled++ })

    private fun tick(more: Boolean = true) = loop.dispatch { frames++; more }

    @Test
    fun startingTwiceStillRequestsOneFrame() {
        loop.start()
        loop.start()
        assertEquals(1, posted)
        tick()
        assertEquals(2, posted)
    }

    @Test
    fun aStoppedLoopCancelsItsRequestAndRunsNothing() {
        loop.start()
        loop.stop()
        loop.stop()
        assertEquals(1, cancelled)
        tick()
        assertEquals(0, frames)
        assertEquals(1, posted)
        assertFalse(loop.isRunning)
    }

    @Test
    fun comingBackNeverCreatesASecondLoop() {
        loop.start()
        repeat(3) {
            loop.stop()
            loop.start()
        }
        assertEquals("one request still in flight", 1, posted - cancelled)
        tick()
        assertEquals(1, posted - cancelled - frames)
    }

    @Test
    fun theLoopEndsWhenNoMoreFramesAreNeeded() {
        loop.start()
        tick()
        assertTrue(loop.isRunning)
        tick(more = false)
        assertFalse(loop.isRunning)
        assertEquals(2, posted)
    }

    @Test
    fun stoppingFromInsideAFrameWins() {
        loop.start()
        loop.dispatch {
            loop.stop()
            true
        }
        assertFalse(loop.isRunning)
        assertEquals(1, posted)
    }
}
