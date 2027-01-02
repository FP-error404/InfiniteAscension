package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.condition.ConditionEvent
import com.infiniteascension.core.domain.condition.applyCondition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.restingLocation
import com.infiniteascension.core.domain.relationship.RelationshipEvent

/** Gives up a running fight. No reward; a Hero below half HP comes home injured. */
class RetreatExpeditionUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val expeditions: ExpeditionRepository,
    private val rooms: BaseRepository,
    private val progress: ProgressRepository,
    private val relationships: RecordRelationshipUseCase,
    private val clock: () -> Long
) {
    suspend operator fun invoke(id: ExpeditionId): Boolean = transaction.inTransaction {
        val expedition = expeditions.findById(id)
        if (expedition == null || expedition.status != ExpeditionStatus.IN_PROGRESS) {
            false
        } else {
            val restAt = restingLocation(rooms.all())
            for (member in expedition.battle.party) {
                val hero = heroes.findById(HeroId(member.id)) ?: continue
                val home = if (member.hp * 2 < member.maxHp) {
                    hero.markInjured(member.hp.coerceAtLeast(1)).startActivity(HeroActivityState.RESTING, restAt)
                } else {
                    hero.returnFromExpedition()
                }
                val after = home.applyCondition(ConditionEvent.ExpeditionRetreated)
                heroes.save(forceRestIfSpent(after, clock(), progress, rooms))
            }
            relationships(expedition.battle.party.map { HeroId(it.id) }, RelationshipEvent.EXPEDITION_RETREAT)
            expeditions.save(expedition.copy(status = ExpeditionStatus.RETREATED))
            true
        }
    }
}

/** The player has seen the result. Grants nothing. */
class AcknowledgeExpeditionUseCase(
    private val transaction: TransactionRunner,
    private val expeditions: ExpeditionRepository
) {
    suspend operator fun invoke(id: ExpeditionId) {
        transaction.inTransaction {
            val expedition = expeditions.findById(id)
            if (expedition != null && expedition.status != ExpeditionStatus.IN_PROGRESS) {
                expeditions.save(expedition.copy(acknowledged = true))
            }
        }
    }
}
