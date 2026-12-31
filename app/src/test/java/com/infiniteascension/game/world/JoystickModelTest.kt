package com.infiniteascension.game.world

import com.infiniteascension.core.domain.world.MoveDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JoystickModelTest {
    private val stick = JoystickModel(centerX = 100f, centerY = 200f, radius = 50f)

    private fun direction(x: Float, y: Float) = stick.vector(x, y).let { MoveDirection.fromStick(it.x, it.y) }

    @Test
    fun capturesOnlyTouchesOnOrNearTheBase() {
        assertTrue(stick.captures(100f, 200f))
        assertTrue(stick.captures(155f, 200f))
        assertFalse(stick.captures(170f, 200f))
        assertFalse(stick.captures(400f, 100f))
    }

    @Test
    fun aDragBeyondTheBaseIsClamped() {
        assertEquals(StickVector(1f, 0f), stick.vector(900f, 200f))
        val diagonal = stick.vector(900f, 1000f)
        assertEquals(1f, diagonal.x * diagonal.x + diagonal.y * diagonal.y, 0.001f)
    }

    @Test
    fun reachesAllEightDirectionsAndRestsInTheMiddle() {
        assertNull(direction(100f, 200f))
        assertNull(direction(105f, 205f))
        assertEquals(MoveDirection.RIGHT, direction(150f, 200f))
        assertEquals(MoveDirection.DOWN_RIGHT, direction(140f, 240f))
        assertEquals(MoveDirection.DOWN, direction(100f, 250f))
        assertEquals(MoveDirection.DOWN_LEFT, direction(60f, 240f))
        assertEquals(MoveDirection.LEFT, direction(50f, 200f))
        assertEquals(MoveDirection.UP_LEFT, direction(60f, 160f))
        assertEquals(MoveDirection.UP, direction(100f, 150f))
        assertEquals(MoveDirection.UP_RIGHT, direction(140f, 160f))
    }

    @Test
    fun hudRegionsAreForgottenWhenTheWidgetLeaves() {
        val regions = HudRegions()
        regions.set("panel", 10f, 10f, 50f, 50f)
        assertTrue(regions.contains(20f, 20f))
        assertFalse(regions.contains(50f, 20f))
        regions.remove("panel")
        assertFalse(regions.contains(20f, 20f))
    }
}
