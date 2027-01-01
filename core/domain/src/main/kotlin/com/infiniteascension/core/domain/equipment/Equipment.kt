package com.infiniteascension.core.domain.equipment

import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.HeroStats

enum class EquipmentSlot { WEAPON, ARMOR, TRINKET }

data class EquipmentTemplate(
    val id: String,
    val name: String,
    val slot: EquipmentSlot,
    val bonus: HeroStats,
    val description: String
)

object EquipmentCatalog {
    val all: List<EquipmentTemplate> = listOf(
        EquipmentTemplate(
            "passage-blade", "Passage Blade", EquipmentSlot.WEAPON, HeroStats(4, 0, 0),
            "A blade left in the passage, still keen."
        ),
        EquipmentTemplate(
            "shardward-charm", "Shardward Charm", EquipmentSlot.TRINKET, HeroStats(0, 2, 1),
            "A crystal splinter on a cord that hums before a blow."
        )
    )

    fun find(id: String): EquipmentTemplate? = all.firstOrNull { it.id == id }
}

/** One item the player owns. */
data class OwnedEquipment(
    val id: EquipmentId,
    val template: EquipmentTemplate,
    val equippedBy: HeroId? = null
)

/** A Hero's attributes with everything it wears. */
fun effectiveStats(base: HeroStats, heroId: HeroId, items: List<OwnedEquipment>): HeroStats =
    items.filter { it.equippedBy == heroId }.fold(base) { total, item -> total + item.template.bonus }
