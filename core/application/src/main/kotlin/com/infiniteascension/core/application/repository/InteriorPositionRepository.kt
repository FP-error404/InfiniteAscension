package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.PlayerBaseState

/**
 * Where the player character last stood inside each room. Separate from the base world
 * position and from the Hero roster.
 */
interface InteriorPositionRepository {
    /** Null until the player has moved in that room. A restored state is always IDLE. */
    suspend fun load(room: RoomType): PlayerBaseState?
    suspend fun save(room: RoomType, state: PlayerBaseState)
}
