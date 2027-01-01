package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.InventoryRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState

/** Puts equipment on and takes it off. Gear cannot change while its wearer is deployed. */
class ManageEquipmentUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val inventory: InventoryRepository
) {
    suspend fun equip(itemId: EquipmentId, heroId: HeroId): Boolean = transaction.inTransaction {
        val items = inventory.all()
        val item = items.firstOrNull { it.id == itemId }
        if (item == null || !changeable(heroId) || item.equippedBy?.let { !changeable(it) } == true) {
            false
        } else {
            // One item per slot: the old one comes off first.
            items.filter { it.id != itemId && it.equippedBy == heroId && it.template.slot == item.template.slot }
                .forEach { inventory.save(it.copy(equippedBy = null)) }
            inventory.save(item.copy(equippedBy = heroId))
            true
        }
    }

    suspend fun unequip(itemId: EquipmentId): Boolean = transaction.inTransaction {
        val item = inventory.all().firstOrNull { it.id == itemId }
        val wearer = item?.equippedBy
        if (item == null || wearer == null || !changeable(wearer)) {
            false
        } else {
            inventory.save(item.copy(equippedBy = null))
            true
        }
    }

    private suspend fun changeable(heroId: HeroId): Boolean {
        val hero = heroes.findById(heroId) ?: return false
        return hero.lifeState != HeroLifeState.DEAD && hero.activityState != HeroActivityState.EXPEDITION
    }
}
