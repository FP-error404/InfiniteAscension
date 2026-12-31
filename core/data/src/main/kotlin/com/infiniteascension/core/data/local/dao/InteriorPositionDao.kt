package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.InteriorPositionEntity

@Dao
interface InteriorPositionDao {
    @Upsert
    suspend fun upsert(position: InteriorPositionEntity)

    @Query("SELECT * FROM interior_player_positions WHERE roomType = :roomType LIMIT 1")
    suspend fun findByRoom(roomType: String): InteriorPositionEntity?
}
