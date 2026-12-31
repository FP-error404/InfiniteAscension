package com.infiniteascension.core.domain.world

import com.infiniteascension.core.domain.player.WorldPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollisionWorldTest {
    private val bounds = WorldBox(0f, 0f, 200f, 100f)
    private val body = BodyShape(halfWidth = 5f, above = 6f, below = 2f)
    private val wall = WorldBox(80f, 20f, 120f, 60f)
    private val world = CollisionWorld(bounds, listOf(wall), body)

    @Test
    fun aWallStopsTheBodyAtItsEdge() {
        // Left side: feet stop where the body's right edge meets the wall.
        assertEquals(75f, world.moveX(50f, 40f, 100f), 0f)
        assertEquals(125f, world.moveX(150f, 40f, -100f), 0f)
        // From above the feet stop "below" units early, from below "above" units early.
        assertEquals(18f, world.moveY(100f, 5f, 90f).coerceAtMost(18f), 0f)
        assertEquals(18f, world.moveY(100f, 10f, 90f), 0f)
        assertEquals(66f, world.moveY(100f, 90f, -90f), 0f)
    }

    @Test
    fun aHugeStepCannotTunnelThroughAThinObstacle() {
        val thin = CollisionWorld(bounds, listOf(WorldBox(100f, 0f, 101f, 100f)), body)
        assertEquals(95f, thin.moveX(20f, 50f, 10_000f), 0f)
    }

    @Test
    fun movingDiagonallyIntoAWallSlidesAlongIt() {
        var x = 75f
        var y = 30f
        repeat(10) {
            x = world.moveX(x, y, 1f)
            y = world.moveY(x, y, 1f)
        }
        assertEquals(75f, x, 0f)
        assertEquals(40f, y, 0f)
    }

    @Test
    fun aGapWiderThanTheBodyCanBeWalkedThrough() {
        // Two blocks leave a 12 unit gap for a 10 unit wide body.
        val corridor = CollisionWorld(
            bounds, listOf(WorldBox(0f, 40f, 90f, 60f), WorldBox(102f, 40f, 200f, 60f)), body
        )
        assertEquals(90f, corridor.moveY(96f, 10f, 80f), 0f)
        // A 9 unit gap is too narrow.
        val narrow = CollisionWorld(
            bounds, listOf(WorldBox(0f, 40f, 90f, 60f), WorldBox(99f, 40f, 200f, 60f)), body
        )
        assertEquals(38f, narrow.moveY(94.5f, 10f, 80f), 0f)
    }

    @Test
    fun theBodyStaysInsideTheBounds() {
        assertEquals(5f, world.moveX(50f, 80f, -500f), 0f)
        assertEquals(195f, world.moveX(50f, 80f, 500f), 0f)
        assertEquals(6f, world.moveY(50f, 50f, -500f), 0f)
        assertEquals(98f, world.moveY(50f, 50f, 500f), 0f)
        assertFalse(world.isFree(4f, 50f))
        assertTrue(world.isFree(5f, 50f))
    }

    @Test
    fun nearestFreeLeavesFreePositionsAloneAndRescuesStuckOnes() {
        assertEquals(WorldPosition(50f, 50f), world.nearestFree(WorldPosition(50f, 50f)))
        val rescued = world.nearestFree(WorldPosition(100f, 24f))
        assertTrue(world.isFree(rescued.x, rescued.y))
        assertEquals(100f, rescued.x, 0f)
        assertEquals(18f, rescued.y, 0f)
        val clamped = world.nearestFree(WorldPosition(-999f, 999f))
        assertEquals(WorldPosition(5f, 98f), clamped)
    }
}
