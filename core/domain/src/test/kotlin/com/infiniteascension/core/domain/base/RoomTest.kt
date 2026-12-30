package com.infiniteascension.core.domain.base

import com.infiniteascension.core.common.RoomId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class RoomTest {
    private fun activeLobby(capacity: Int = 4) = Room(
        id = RoomId("room-lobby"),
        type = RoomType.LOBBY,
        level = 1,
        capacity = capacity,
        status = RoomStatus.ACTIVE
    )

    @Test
    fun activeRoomAcceptsOccupantsWithinCapacity() {
        val updated = activeLobby().assignOccupants(3)

        assertEquals(3, updated.occupantCount)
        assertEquals(1, updated.availableCapacity)
        assertTrue(updated.canAcceptOccupants(1))
    }

    @Test
    fun roomRejectsCapacityOverflow() {
        val room = activeLobby(capacity = 2).assignOccupants(2)

        assertFalse(room.canAcceptOccupants(1))
        assertThrows(IllegalArgumentException::class.java) {
            room.assignOccupants(1)
        }
    }

    @Test
    fun lockedRoomCannotAcceptOccupants() {
        val locked = Room(
            id = RoomId("room-training"),
            type = RoomType.TRAINING,
            capacity = 4,
            status = RoomStatus.LOCKED
        )

        assertFalse(locked.canAcceptOccupants())
        assertThrows(IllegalArgumentException::class.java) {
            locked.assignOccupants(1)
        }
    }

    @Test
    fun releaseOccupantsRestoresCapacity() {
        val room = activeLobby().assignOccupants(3).releaseOccupants(2)

        assertEquals(1, room.occupantCount)
        assertEquals(3, room.availableCapacity)
    }

    @Test
    fun invalidOccupantCountIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            activeLobby(capacity = 2).copy(occupantCount = 3)
        }
    }
}
