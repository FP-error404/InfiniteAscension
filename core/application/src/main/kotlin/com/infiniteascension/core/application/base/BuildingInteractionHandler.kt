package com.infiniteascension.core.application.base

import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType

sealed interface BuildingInteraction {
    val type: RoomType

    /** Open the interior of this building. */
    data class Enter(override val type: RoomType) : BuildingInteraction

    /** The building cannot be entered. [status] is null while room data is still loading. */
    data class ShowStatus(override val type: RoomType, val status: RoomStatus?) : BuildingInteraction
}

/**
 * Decides what a tap on a building does, from stored room data only.
 * UPGRADING rooms stay open: the domain lets them keep occupants, unlike
 * LOCKED, BUILDING, and DISABLED rooms.
 */
class BuildingInteractionHandler {
    fun interact(type: RoomType, room: Room?): BuildingInteraction {
        require(room == null || room.type == type) { "Room data does not belong to this building" }
        return when (val status = room?.status) {
            RoomStatus.ACTIVE, RoomStatus.UPGRADING -> BuildingInteraction.Enter(type)
            RoomStatus.LOCKED, RoomStatus.BUILDING, RoomStatus.DISABLED, null ->
                BuildingInteraction.ShowStatus(type, status)
        }
    }
}
