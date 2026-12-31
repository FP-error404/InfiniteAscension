package com.infiniteascension.core.domain.world

import com.infiniteascension.core.domain.player.FacingDirection
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoveDirectionTest {
    private fun stick(degrees: Double, length: Float = 1f) = MoveDirection.fromStick(
        (cos(Math.toRadians(degrees)) * length).toFloat(),
        (sin(Math.toRadians(degrees)) * length).toFloat()
    )

    @Test
    fun stickAnglesMapToEightDirections() {
        // y grows downwards, so 90 degrees is DOWN.
        val expected = listOf(
            MoveDirection.RIGHT, MoveDirection.DOWN_RIGHT, MoveDirection.DOWN, MoveDirection.DOWN_LEFT,
            MoveDirection.LEFT, MoveDirection.UP_LEFT, MoveDirection.UP, MoveDirection.UP_RIGHT
        )
        expected.forEachIndexed { i, direction ->
            assertEquals(direction, stick(i * 45.0))
            assertEquals(direction, stick(i * 45.0 + 20))
            assertEquals(direction, stick(i * 45.0 - 20))
        }
    }

    @Test
    fun everyDirectionHasUnitLengthSoDiagonalsAreNotFaster() {
        MoveDirection.entries.forEach { assertEquals(it.name, 1f, hypot(it.dx, it.dy), 0.0001f) }
    }

    @Test
    fun deadZoneAndInvalidInputMeanNoMovement() {
        assertNull(MoveDirection.fromStick(0f, 0f))
        assertNull(stick(30.0, length = 0.2f))
        assertEquals(MoveDirection.DOWN_RIGHT, stick(45.0, length = 0.3f))
        assertNull(MoveDirection.fromStick(Float.NaN, 0f))
        assertNull(MoveDirection.fromStick(0f, Float.POSITIVE_INFINITY))
    }

    @Test
    fun diagonalsKeepAMatchingFacingAndOtherwiseTurnSideways() {
        assertEquals(FacingDirection.UP, MoveDirection.UP_RIGHT.facingFrom(FacingDirection.UP))
        assertEquals(FacingDirection.RIGHT, MoveDirection.UP_RIGHT.facingFrom(FacingDirection.RIGHT))
        assertEquals(FacingDirection.RIGHT, MoveDirection.UP_RIGHT.facingFrom(FacingDirection.LEFT))
        assertEquals(FacingDirection.LEFT, MoveDirection.DOWN_LEFT.facingFrom(FacingDirection.UP))
        assertEquals(FacingDirection.UP, MoveDirection.UP.facingFrom(FacingDirection.LEFT))
        assertEquals(FacingDirection.DOWN, MoveDirection.DOWN.facingFrom(FacingDirection.UP))
    }
}
