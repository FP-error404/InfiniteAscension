package com.infiniteascension.core.domain.world

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InteractionTest {
    private val reach = WorldBox(0f, 10f, 60f, 40f)
    private val left = Hotspot("left", WorldBox(0f, 0f, 10f, 10f), reach)
    private val right = Hotspot("right", WorldBox(40f, 0f, 50f, 10f), reach)

    @Test
    fun nothingOutsideAZoneIsInReach() {
        assertNull(nearestHotspot(100f, 100f, listOf(left, right)))
        assertNull(nearestHotspot(30f, 50f, listOf(left, right)))
        assertNull(nearestHotspot(5f, 20f, emptyList()))
        assertNotNull(nearestHotspot(60f, 40f, listOf(left, right)))
    }

    @Test
    fun theNearestObjectWins() {
        assertEquals("left", nearestHotspot(5f, 20f, listOf(left, right))?.id)
        assertEquals("right", nearestHotspot(45f, 20f, listOf(left, right))?.id)
    }

    @Test
    fun anExactTieIsDecidedByIdNotByListOrder() {
        assertEquals("left", nearestHotspot(25f, 20f, listOf(left, right))?.id)
        assertEquals("left", nearestHotspot(25f, 20f, listOf(right, left))?.id)
    }
}
