package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.EquipmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    @Upsert
    suspend fun upsert(item: EquipmentEntity)

    @Query("SELECT * FROM equipment_items ORDER BY id ASC")
    suspend fun all(): List<EquipmentEntity>

    @Query("SELECT * FROM equipment_items ORDER BY id ASC")
    fun observeAll(): Flow<List<EquipmentEntity>>
}
