package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.InventoryRepository
import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.EquipmentEntity
import com.infiniteascension.core.domain.equipment.EquipmentCatalog
import com.infiniteascension.core.domain.equipment.OwnedEquipment
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomInventoryRepository(
    database: GameDatabase
) : InventoryRepository {
    private val dao = database.inventoryDao()

    override suspend fun all(): List<OwnedEquipment> = dao.all().mapNotNull { it.toDomain() }

    override fun observeAll(): Flow<List<OwnedEquipment>> =
        dao.observeAll().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun save(item: OwnedEquipment) {
        dao.upsert(
            EquipmentEntity(
                id = item.id.value,
                templateId = item.template.id,
                equippedHeroId = item.equippedBy?.value,
                slot = item.template.slot.name
            )
        )
    }
}

/** An item this version does not know is kept in the database and simply not shown. */
private fun EquipmentEntity.toDomain(): OwnedEquipment? {
    val template = EquipmentCatalog.find(templateId) ?: return null
    return OwnedEquipment(EquipmentId(id), template, equippedHeroId?.let(::HeroId))
}
