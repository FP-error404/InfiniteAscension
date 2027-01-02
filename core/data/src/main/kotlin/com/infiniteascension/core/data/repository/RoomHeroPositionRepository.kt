package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.HeroPositionRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.HeroPositionEntity
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.life.HeroPosition
import com.infiniteascension.core.domain.player.WorldPosition

class RoomHeroPositionRepository(database: GameDatabase) : HeroPositionRepository {
    private val dao = database.heroPositionDao()

    override suspend fun all(): List<HeroPosition> = dao.all().map {
        HeroPosition(
            HeroId(it.heroId),
            enumValueOf<HeroLocation>(it.location),
            WorldPosition(it.worldX, it.worldY),
            it.facingLeft
        )
    }

    override suspend fun saveAll(positions: List<HeroPosition>) {
        dao.upsert(
            positions.map {
                HeroPositionEntity(
                    it.heroId.value, it.location.name, it.position.x, it.position.y, it.facingLeft
                )
            }
        )
    }
}
