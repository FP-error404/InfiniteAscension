package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.HeroPositionEntity

@Dao
interface HeroPositionDao {
    @Query("SELECT * FROM hero_positions ORDER BY heroId")
    suspend fun all(): List<HeroPositionEntity>

    @Upsert
    suspend fun upsert(positions: List<HeroPositionEntity>)
}
