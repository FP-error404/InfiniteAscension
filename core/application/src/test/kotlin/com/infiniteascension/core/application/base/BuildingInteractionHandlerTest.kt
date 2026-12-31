package com.infiniteascension.core.application.base

import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BuildingInteractionHandlerTest {
    private val handler = BuildingInteractionHandler()
    private fun room(type: RoomType, status: RoomStatus) =
        Room(RoomId("r-${type.name}"), type, capacity = 0, status = status)

    @Test
    fun activeAndUpgradingRoomsOpenTheirOwnInterior() {
        RoomType.entries.forEach { type ->
            assertEquals(BuildingInteraction.Enter(type), handler.interact(type, room(type, RoomStatus.ACTIVE)))
            assertEquals(BuildingInteraction.Enter(type), handler.interact(type, room(type, RoomStatus.UPGRADING)))
        }
    }

    @Test
    fun closedRoomsOnlyReportTheirStatus() {
        listOf(RoomStatus.LOCKED, RoomStatus.BUILDING, RoomStatus.DISABLED).forEach { status ->
            assertEquals(
                BuildingInteraction.ShowStatus(RoomType.TRAINING, status),
                handler.interact(RoomType.TRAINING, room(RoomType.TRAINING, status))
            )
        }
        assertEquals(
            BuildingInteraction.ShowStatus(RoomType.LOBBY, null),
            handler.interact(RoomType.LOBBY, null)
        )
    }

    @Test
    fun mismatchedRoomDataIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            handler.interact(RoomType.LOBBY, room(RoomType.TRAINING, RoomStatus.ACTIVE))
        }
    }
}
