package com.infiniteascension.core.application.player

import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.MovementState
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.WorldBox
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerMovementControllerTest {
    private val body = BodyShape(6f, 7f, 1f)
    private val open = CollisionWorld(WorldBox(0f, 0f, 1000f, 1000f), emptyList(), body)

    private fun controller(world: CollisionWorld = open, x: Float = 500f, y: Float = 500f) =
        PlayerMovementController(world, PlayerBaseState(WorldPosition(x, y)), speed = 60f)

    /** Feeds frames at [fps] for [seconds], starting at [startNanos]. */
    private fun PlayerMovementController.run(fps: Int, seconds: Double, startNanos: Long = 0L): Long {
        val frames = (fps * seconds).toInt()
        for (i in 0..frames) onFrame(startNanos + i * 1_000_000_000L / fps)
        return startNanos + frames * 1_000_000_000L / fps
    }

    @Test
    fun allEightDirectionsMoveTheSameDistance() {
        val sticks = listOf(1f to 0f, 1f to 1f, 0f to 1f, -1f to 1f, -1f to 0f, -1f to -1f, 0f to -1f, 1f to -1f)
        sticks.forEach { (sx, sy) ->
            val player = controller()
            player.setStick(sx, sy)
            player.run(fps = 60, seconds = 1.0)
            val end = player.snapshot().position
            assertEquals("$sx,$sy", 60f, hypot(end.x - 500f, end.y - 500f), 0.05f)
            assertEquals(Math.signum(sx), Math.signum(Math.round(end.x - 500f).toFloat()))
            assertEquals(Math.signum(sy), Math.signum(Math.round(end.y - 500f).toFloat()))
        }
    }

    @Test
    fun distanceDoesNotDependOnTheFrameRate() {
        listOf(20, 30, 60, 90, 120, 144).forEach { fps ->
            val player = controller()
            player.setStick(1f, 0f)
            player.run(fps, seconds = 2.0)
            assertEquals("$fps fps", 620f, player.snapshot().position.x, 1.01f)
        }
    }

    @Test
    fun releasingTheStickStopsImmediately() {
        val player = controller()
        player.setStick(1f, 0f)
        val time = player.run(60, 0.5)
        assertEquals(MovementState.WALKING, player.snapshot().movement)

        assertTrue("releasing ends the walk", player.setStick(0f, 0f))
        assertFalse("already idle", player.setStick(0f, 0f))
        val stoppedAt = player.snapshot().position
        player.run(60, 1.0, startNanos = time)
        assertEquals(stoppedAt, player.snapshot().position)
        assertEquals(MovementState.IDLE, player.snapshot().movement)
        assertEquals(stoppedAt.x, player.renderX, 0f)
        assertEquals(0f, player.walkSeconds, 0f)
    }

    @Test
    fun timeStandingStillIsNotReplayedWhenWalkingStartsAgain() {
        val player = controller()
        player.setStick(1f, 0f)
        player.onFrame(0L)
        player.setStick(0f, 0f)
        player.setStick(1f, 0f)
        player.onFrame(10_000_000_000L)
        assertEquals(500f, player.snapshot().position.x, 0f)
    }

    @Test
    fun aLongHitchIsCappedInsteadOfTeleporting() {
        val player = controller()
        player.setStick(1f, 0f)
        player.onFrame(0L)
        player.onFrame(30_000_000_000L)
        assertEquals(515f, player.snapshot().position.x, 1.01f)
    }

    @Test
    fun pauseStopsMovementAndResumeDoesNotJumpOrRestart() {
        val player = controller()
        player.setStick(0f, 1f)
        val time = player.run(60, 0.5)
        player.pause()
        val paused = player.snapshot()
        assertEquals(MovementState.IDLE, paused.movement)

        player.setStick(1f, 0f)
        player.run(60, 1.0, startNanos = time)
        assertEquals("input and frames are ignored while paused", paused, player.snapshot())

        player.resume()
        player.resume()
        player.run(60, 1.0, startNanos = time + 60_000_000_000L)
        assertEquals("needs fresh input after resume", paused, player.snapshot())

        player.setStick(1f, 0f)
        player.run(60, 1.0, startNanos = time + 120_000_000_000L)
        assertEquals("one walk, one speed", paused.position.x + 60f, player.snapshot().position.x, 0.05f)
    }

    @Test
    fun repeatedFrameTimesDoNotDoubleTheSpeed() {
        // A second frame loop would deliver every timestamp twice.
        val player = controller()
        player.setStick(1f, 0f)
        for (i in 0..60) repeat(2) { player.onFrame(i * 1_000_000_000L / 60) }
        assertEquals(560f, player.snapshot().position.x, 0.05f)
    }

    @Test
    fun thePlayerNeverLeavesTheWorld() {
        val small = CollisionWorld(WorldBox(0f, 0f, 100f, 100f), emptyList(), body)
        val player = controller(small, 50f, 50f)
        listOf(-1f to -1f, 1f to 1f, -1f to 1f, 1f to -1f).forEachIndexed { i, (sx, sy) ->
            player.setStick(sx, sy)
            player.run(60, 3.0, startNanos = i * 10_000_000_000L)
            player.setStick(0f, 0f)
            val p = player.snapshot().position
            assertTrue("$p", p.x in 6f..94f && p.y in 7f..99f)
        }
    }

    @Test
    fun obstaclesStopTheWalk() {
        val walled = CollisionWorld(
            WorldBox(0f, 0f, 1000f, 1000f), listOf(WorldBox(540f, 400f, 560f, 600f)), body
        )
        val player = controller(walled)
        player.setStick(1f, 0f)
        player.run(60, 3.0)
        assertEquals(534f, player.snapshot().position.x, 0.001f)
    }

    @Test
    fun restoresPositionAndFacingAndRescuesAPositionInsideAnObstacle() {
        val saved = PlayerBaseState(WorldPosition(321f, 222f), FacingDirection.LEFT)
        assertEquals(saved, PlayerMovementController(open, saved).snapshot())

        val walled = CollisionWorld(
            WorldBox(0f, 0f, 1000f, 1000f), listOf(WorldBox(300f, 200f, 340f, 240f)), body
        )
        val moved = PlayerMovementController(walled, saved).snapshot().position
        assertTrue(walled.isFree(moved.x, moved.y))
    }

    @Test
    fun facingFollowsTheStick() {
        val player = controller()
        player.setStick(0f, -1f)
        assertEquals(FacingDirection.UP, player.facing)
        player.setStick(1f, -1f)
        assertEquals(FacingDirection.UP, player.facing)
        player.setStick(1f, 0f)
        assertEquals(FacingDirection.RIGHT, player.facing)
        player.setStick(0f, 0f)
        assertEquals("facing survives stopping", FacingDirection.RIGHT, player.facing)
    }
}
