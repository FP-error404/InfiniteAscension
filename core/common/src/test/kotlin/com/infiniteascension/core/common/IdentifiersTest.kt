package com.infiniteascension.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IdentifiersTest {
    @Test
    fun sameIdentifierTypeAndValueAreEqual() {
        assertEquals(HeroId("hero-001"), HeroId("hero-001"))
    }

    @Test
    fun differentIdentifierTypesAreNotEqual() {
        assertNotEquals(HeroId("same-value"), RoomId("same-value"))
    }

    @Test
    fun blankIdentifierIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HeroId("   ")
        }
    }
}
