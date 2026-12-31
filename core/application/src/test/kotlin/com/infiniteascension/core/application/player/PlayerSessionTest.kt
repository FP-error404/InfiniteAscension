package com.infiniteascension.core.application.player

import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.MovementState
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.WorldBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSessionTest {
    private val world = CollisionWorld(WorldBox(0f, 0f, 1000f, 1000f), emptyList(), BodyShape(1f, 1f, 1f))
    private val saves = mutableListOf<PlayerBaseState>()
    private var clock = 0L

    private fun session(start: PlayerBaseState = PlayerBaseState(WorldPosition(100f, 100f))) =
        PlayerSession(world, start) { saves += it }

    /** Feeds [seconds] of 60 Hz frames. */
    private fun PlayerSession.run(seconds: Double) {
        repeat((seconds * 60).toInt() + 1) {
            onFrame(clock)
            clock += 1_000_000_000L / 60
        }
    }

    @Test
    fun releasingTheStickSavesTheStandingPosition() {
        val session = session()
        session.steer(1f, 0f)
        session.run(1.0)
        assertTrue(saves.isEmpty())
        session.release()

        val saved = saves.single()
        assertTrue(saved.position.x > 150f)
        assertEquals(100f, saved.position.y, 0f)
        assertEquals(FacingDirection.RIGHT, saved.facing)
        assertEquals(MovementState.IDLE, saved.movement)
        assertFalse(session.isWalking)
    }

    @Test
    fun aStickReturningToTheCentreAlsoSaves() {
        val session = session()
        session.steer(0f, 1f)
        session.run(0.5)
        session.steer(0f, 0f)
        assertEquals(1, saves.size)
    }

    @Test
    fun aLongWalkIsSavedPeriodically() {
        val session = session()
        session.steer(1f, 0f)
        session.run(5.0)
        assertEquals(2, saves.size)
        assertTrue(saves[1].position.x > saves[0].position.x)
    }

    @Test
    fun nothingIsWrittenWhenNothingChanged() {
        val session = session()
        session.release()
        session.pause()
        session.save()
        assertTrue(saves.isEmpty())
    }

    @Test
    fun pausingStopsMovementAndSaves() {
        val session = session()
        session.steer(-1f, 0f)
        session.run(0.5)
        session.pause()
        val where = session.x
        assertEquals(1, saves.size)

        session.steer(-1f, 0f)
        session.run(1.0)
        assertEquals(where, session.x, 0f)

        session.resume()
        session.run(1.0)
        assertEquals("no movement without new input", where, session.x, 0f)
        session.steer(-1f, 0f)
        session.run(0.5)
        assertTrue(session.x < where)
    }

    @Test
    fun aSavedPositionIsRestored() {
        val session = session(PlayerBaseState(WorldPosition(321f, 123f), FacingDirection.UP))
        assertEquals(321f, session.x, 0f)
        assertEquals(123f, session.y, 0f)
        assertEquals(FacingDirection.UP, session.facing)
    }
}
