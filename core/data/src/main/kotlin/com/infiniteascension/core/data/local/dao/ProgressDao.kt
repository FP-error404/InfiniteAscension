package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.FloorProgressEntity
import com.infiniteascension.core.data.local.entity.HeroRecoveryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Upsert
    suspend fun upsertFloor(floor: FloorProgressEntity)

    @Query("SELECT * FROM floor_progress ORDER BY floorNumber ASC")
    suspend fun floors(): List<FloorProgressEntity>

    @Query("SELECT * FROM floor_progress ORDER BY floorNumber ASC")
    fun observeFloors(): Flow<List<FloorProgressEntity>>

    @Upsert
    suspend fun upsertRecovery(recovery: HeroRecoveryEntity)

    @Query("SELECT * FROM hero_recovery")
    suspend fun recoveries(): List<HeroRecoveryEntity>

    @Query("SELECT * FROM hero_recovery")
    fun observeRecoveries(): Flow<List<HeroRecoveryEntity>>

    @Query("DELETE FROM hero_recovery WHERE heroId = :heroId")
    suspend fun deleteRecovery(heroId: String)
}
