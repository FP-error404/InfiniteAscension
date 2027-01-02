package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.InventoryRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.ResourceRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.combat.BattleAction
import com.infiniteascension.core.domain.combat.BattleEngine
import com.infiniteascension.core.domain.combat.BattleEvent
import com.infiniteascension.core.domain.combat.BattleOutcome
import com.infiniteascension.core.domain.condition.ConditionEvent
import com.infiniteascension.core.domain.condition.applyCondition
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.dungeon.FloorDefinition
import com.infiniteascension.core.domain.equipment.EquipmentCatalog
import com.infiniteascension.core.domain.equipment.OwnedEquipment
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionRewards
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.gainExperience
import com.infiniteascension.core.domain.hero.restingLocation
import com.infiniteascension.core.domain.progression.FloorRecord
import com.infiniteascension.core.domain.relationship.RelationshipEvent
import com.infiniteascension.core.domain.resource.ResourceType
import kotlin.random.Random

data class PlayedRound(val expedition: Expedition, val events: List<BattleEvent>)

/**
 * Plays one round and, when it ends the fight, settles everything in the same transaction.
 * The expedition leaves IN_PROGRESS together with its rewards, so they are granted once.
 */
class PlayRoundUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val expeditions: ExpeditionRepository,
    private val progress: ProgressRepository,
    private val inventory: InventoryRepository,
    private val resources: ResourceRepository,
    private val unlocks: SyncFacilityUnlocksUseCase,
    private val rooms: BaseRepository,
    private val relationships: RecordRelationshipUseCase,
    private val clock: () -> Long
) {
    /**
     * [expectedRound] is the number of rounds the player has seen. A repeated or late tap no
     * longer matches and returns null, as does an action that is not allowed.
     */
    suspend operator fun invoke(id: ExpeditionId, expectedRound: Int, action: BattleAction): PlayedRound? =
        transaction.inTransaction {
            val expedition = expeditions.findById(id)
            if (expedition == null || expedition.status != ExpeditionStatus.IN_PROGRESS ||
                expedition.battle.round != expectedRound || !BattleEngine.canUse(expedition.battle, action)
            ) {
                null
            } else {
                val result = BattleEngine.resolveRound(expedition.battle, action)
                val played = expedition.copy(battle = result.state)
                val next = when (result.state.outcome) {
                    BattleOutcome.ONGOING -> played
                    BattleOutcome.VICTORY -> win(played)
                    BattleOutcome.DEFEAT -> lose(played)
                }
                expeditions.save(next)
                PlayedRound(next, result.events)
            }
        }

    private suspend fun win(expedition: Expedition): Expedition {
        val floor = requireNotNull(FloorCatalog.find(expedition.floorId))
        val record = progress.floorRecords().firstOrNull { it.floorId == floor.id }
        val firstClear = record == null
        val reward = if (firstClear) floor.firstClearReward else floor.repeatReward
        val equipment = grantEquipment(floor, reward.equipment, firstClear, expedition.battle.seed)

        var lead: Pair<Hero, Hero>? = null
        for (member in expedition.battle.party) {
            val hero = heroes.findById(HeroId(member.id)) ?: continue
            val grown = hero.gainExperience(reward.experience).hero.returnFromExpedition()
            val hpLost = (member.maxHp - member.hp) * 100 / member.maxHp
            val after = grown.applyCondition(ConditionEvent.ExpeditionWon(hpLost))
            heroes.save(forceRestIfSpent(after, clock(), progress, rooms))
            if (lead == null) lead = hero to grown
        }
        relationships(expedition.battle.party.map { HeroId(it.id) }, RelationshipEvent.EXPEDITION_VICTORY)

        val credits = mapOf(ResourceType.GOLD to reward.gold, ResourceType.MATERIAL to reward.material)
            .filterValues { it > 0L }
        if (credits.isNotEmpty()) resources.save(resources.current().applyTransaction(credits = credits))

        progress.saveFloorRecord(
            FloorRecord(
                floor.id, floor.number,
                clears = (record?.clears ?: 0) + 1,
                firstClearedAtEpochMs = record?.firstClearedAtEpochMs ?: clock()
            )
        )
        val opened = unlocks()

        return expedition.copy(
            status = ExpeditionStatus.VICTORY,
            rewards = ExpeditionRewards(
                experience = reward.experience,
                gold = reward.gold,
                material = reward.material,
                equipment = equipment,
                firstClear = firstClear,
                unlockedRooms = opened,
                levelBefore = lead?.first?.progression?.level ?: 1,
                experienceBefore = lead?.first?.progression?.experience ?: 0L,
                levelAfter = lead?.second?.progression?.level ?: 1,
                experienceAfter = lead?.second?.progression?.experience ?: 0L
            )
        )
    }

    /** Items are unique per template, so nothing can ever be owned twice. */
    private suspend fun grantEquipment(
        floor: FloorDefinition,
        listed: List<String>,
        firstClear: Boolean,
        seed: Long
    ): List<String> {
        val owned = inventory.all().map { it.template.id }.toSet()
        val drop = floor.repeatDrop?.takeIf {
            !firstClear && Random(seed xor DROP_SALT).nextInt(100) < floor.repeatDropPercent
        }
        return (listed + listOfNotNull(drop)).distinct().filter { it !in owned }.onEach {
            val template = requireNotNull(EquipmentCatalog.find(it)) { "Unknown equipment $it" }
            inventory.save(OwnedEquipment(EquipmentId("item-$it"), template))
        }
    }

    /** A beaten Hero is carried home hurt and has to rest before going out again. */
    private suspend fun lose(expedition: Expedition): Expedition {
        val restAt = restingLocation(rooms.all())
        for (member in expedition.battle.party) {
            val hero = heroes.findById(HeroId(member.id)) ?: continue
            val carried = hero.markInjured(1).startActivity(HeroActivityState.RESTING, restAt)
                .applyCondition(ConditionEvent.ExpeditionLost)
            heroes.save(forceRestIfSpent(carried, clock(), progress, rooms))
        }
        relationships(expedition.battle.party.map { HeroId(it.id) }, RelationshipEvent.EXPEDITION_DEFEAT)
        return expedition.copy(status = ExpeditionStatus.DEFEAT)
    }

    private companion object {
        const val DROP_SALT = 0x5EED_D809L
    }
}
