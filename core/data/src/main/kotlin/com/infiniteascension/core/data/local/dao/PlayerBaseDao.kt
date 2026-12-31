package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.PlayerBaseEntity

@Dao
interface PlayerBaseDao {
    @Upsert
    suspend fun upsert(state: PlayerBaseEntity)

    @Query("SELECT * FROM player_base_state WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): PlayerBaseEntity?
}
