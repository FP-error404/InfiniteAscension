package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.InteriorPositionRepository
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.InteriorPositionEntity
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition

class RoomInteriorPositionRepository(
    database: GameDatabase
) : InteriorPositionRepository {
    private val dao = database.interiorPositionDao()

    /** A damaged row counts as "nothing saved", so the player appears at the door. */
    override suspend fun load(room: RoomType): PlayerBaseState? {
        val row = dao.findByRoom(room.name) ?: return null
        if (!row.worldX.isFinite() || !row.worldY.isFinite()) return null
        return PlayerBaseState(
            position = WorldPosition(row.worldX, row.worldY),
            facing = FacingDirection.entries.firstOrNull { it.name == row.facing } ?: FacingDirection.UP
        )
    }

    override suspend fun save(room: RoomType, state: PlayerBaseState) {
        dao.upsert(
            InteriorPositionEntity(
                roomType = room.name,
                worldX = state.position.x,
                worldY = state.position.y,
                facing = state.facing.name
            )
        )
    }
}
