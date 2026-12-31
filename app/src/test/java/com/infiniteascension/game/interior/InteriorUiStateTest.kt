package com.infiniteascension.game.interior

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InteriorUiStateTest {
    private val closed = InteriorUiState()

    @Test
    fun nothingIsOpenOnEnteringARoom() {
        assertFalse(closed.rosterOpen)
        assertFalse(closed.modal)
        assertNull("back leaves the room", closed.back())
    }

    @Test
    fun theRosterOpensAndCloses() {
        val open = closed.toggleRoster()
        assertTrue(open.rosterOpen)
        assertTrue(open.modal)
        assertEquals(closed, open.toggleRoster())
        assertEquals(closed, open.close())
        assertEquals(closed, open.back())
    }

    @Test
    fun aHeroOpenedFromTheRosterReturnsToIt() {
        val roster = closed.toggleRoster()
        val detail = roster.selectHero("h")
        assertEquals("h", detail.heroId)
        assertEquals(roster, detail.back())
    }

    @Test
    fun aHeroTappedInTheRoomClosesBackToTheRoom() {
        assertEquals(closed, closed.selectHero("h").back())
    }

    @Test
    fun oneInteractionOpensOnce() {
        val open = closed.interact(HotspotKind.FORGE)
        assertEquals(HotspotKind.FORGE, open.dialog)
        assertEquals(open, open.interact(HotspotKind.FORGE))
        assertEquals(open, open.interact(HotspotKind.MATERIAL_TABLE))
    }

    @Test
    fun theRosterBoardOpensTheRoster() {
        assertEquals(closed.toggleRoster(), closed.interact(HotspotKind.ROSTER_BOARD))
    }

    @Test
    fun interactingWithNothingDoesNothing() {
        assertEquals(closed, closed.interact(null))
    }

    @Test
    fun everyInteractionBlocksMovementWhileOpen() {
        HotspotKind.entries.forEach { assertTrue(it.name, closed.interact(it).modal) }
    }
}
