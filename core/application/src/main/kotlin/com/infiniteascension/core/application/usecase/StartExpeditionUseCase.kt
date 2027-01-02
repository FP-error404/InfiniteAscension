package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.InventoryRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.combat.BattleState
import com.infiniteascension.core.domain.combat.Fighter
import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.dungeon.MissionStatus
import com.infiniteascension.core.domain.dungeon.missionStatus
import com.infiniteascension.core.domain.equipment.effectiveStats
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState

enum class StartRejection {
    UNKNOWN_FLOOR, FLOOR_LOCKED, EXPEDITION_IN_PROGRESS, INVALID_PARTY, HERO_UNAVAILABLE, HERO_EXHAUSTED
}

sealed interface StartResult {
    data class Started(val expedition: Expedition) : StartResult
    data class Rejected(val reason: StartRejection) : StartResult
}

/** Sends a party into a floor: the Heroes become deployed and the fight is stored. */
class StartExpeditionUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val expeditions: ExpeditionRepository,
    private val progress: ProgressRepository,
    private val inventory: InventoryRepository,
    private val clock: () -> Long,
    private val newSeed: () -> Long,
    private val newId: () -> String
) {
    suspend operator fun invoke(floorId: DungeonId, party: List<HeroId>): StartResult =
        transaction.inTransaction { start(floorId, party) }

    private suspend fun start(floorId: DungeonId, party: List<HeroId>): StartResult {
        val floor = FloorCatalog.find(floorId) ?: return reject(StartRejection.UNKNOWN_FLOOR)
        val open = expeditions.findOpen()
        if (open != null) {
            if (open.status == ExpeditionStatus.IN_PROGRESS) return reject(StartRejection.EXPEDITION_IN_PROGRESS)
            expeditions.save(open.copy(acknowledged = true))
        }
        val cleared = progress.floorRecords().map { it.floorNumber }.toSet()
        if (missionStatus(floor, cleared) == MissionStatus.LOCKED) return reject(StartRejection.FLOOR_LOCKED)
        if (party.isEmpty() || party.size > floor.partySize || party.distinct().size != party.size) {
            return reject(StartRejection.INVALID_PARTY)
        }
        val members = party.map { heroes.findById(it) ?: return reject(StartRejection.HERO_UNAVAILABLE) }
        if (members.any { it.lifeState != HeroLifeState.ALIVE || it.activityState != HeroActivityState.AVAILABLE }) {
            return reject(StartRejection.HERO_UNAVAILABLE)
        }
        if (members.any { it.condition.fatigue >= ConditionRules.SPENT_FATIGUE }) {
            return reject(StartRejection.HERO_EXHAUSTED)
        }

        val items = inventory.all()
        val fighters = members.map { hero ->
            Fighter(
                id = hero.id.value,
                name = hero.identity.name,
                maxHp = hero.condition.maxHp,
                hp = hero.condition.currentHp,
                // Fatigue and stress weaken a Hero for the whole fight.
                stats = ConditionRules.fightingStats(effectiveStats(hero.stats, hero.id, items), hero.condition)
            )
        }
        val expedition = Expedition(
            id = ExpeditionId(newId()),
            floorId = floor.id,
            status = ExpeditionStatus.IN_PROGRESS,
            battle = BattleState(0, fighters, floor.enemy, floor.enemy.maxHp, newSeed()),
            startedAtEpochMs = clock()
        )
        members.forEach { heroes.save(it.startActivity(HeroActivityState.EXPEDITION)) }
        expeditions.save(expedition)
        return StartResult.Started(expedition)
    }

    private fun reject(reason: StartRejection) = StartResult.Rejected(reason)
}
