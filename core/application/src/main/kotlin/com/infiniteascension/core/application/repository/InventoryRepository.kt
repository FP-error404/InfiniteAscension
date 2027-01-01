package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.equipment.OwnedEquipment
import kotlinx.coroutines.flow.Flow

interface InventoryRepository {
    suspend fun all(): List<OwnedEquipment>
    fun observeAll(): Flow<List<OwnedEquipment>>

    /** Adds the item or updates who wears it. */
    suspend fun save(item: OwnedEquipment)
}
