package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.HeroTrainingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingDao {
    @Upsert
    suspend fun upsert(session: HeroTrainingEntity)

    @Query("SELECT * FROM hero_training")
    suspend fun all(): List<HeroTrainingEntity>

    @Query("SELECT * FROM hero_training")
    fun observeAll(): Flow<List<HeroTrainingEntity>>

    @Query("SELECT * FROM hero_training WHERE heroId = :heroId LIMIT 1")
    suspend fun find(heroId: String): HeroTrainingEntity?

    @Query("DELETE FROM hero_training WHERE heroId = :heroId")
    suspend fun delete(heroId: String)
}
