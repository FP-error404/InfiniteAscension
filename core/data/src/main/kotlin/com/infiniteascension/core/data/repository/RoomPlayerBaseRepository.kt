package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.PlayerBaseRepository
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.PlayerBaseEntity
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition

class RoomPlayerBaseRepository(
    database: GameDatabase
) : PlayerBaseRepository {
    private val dao = database.playerBaseDao()

    override suspend fun load(): PlayerBaseState? = dao.findById(PLAYER_ROW)?.toDomain()

    override suspend fun save(state: PlayerBaseState) {
        dao.upsert(
            PlayerBaseEntity(
                id = PLAYER_ROW,
                worldX = state.position.x,
                worldY = state.position.y,
                facing = state.facing.name
            )
        )
    }

    private companion object {
        const val PLAYER_ROW = "player"
    }
}

/** A damaged row is treated as "nothing saved" so the game falls back to the spawn point. */
private fun PlayerBaseEntity.toDomain(): PlayerBaseState? {
    if (!worldX.isFinite() || !worldY.isFinite()) return null
    return PlayerBaseState(
        position = WorldPosition(worldX, worldY),
        facing = FacingDirection.entries.firstOrNull { it.name == facing } ?: FacingDirection.DOWN
    )
}
