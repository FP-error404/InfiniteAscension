package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.HeroActivityState

/** Gives up a running fight. No reward; a Hero below half HP comes home injured. */
class RetreatExpeditionUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val expeditions: ExpeditionRepository
) {
    suspend operator fun invoke(id: ExpeditionId): Boolean = transaction.inTransaction {
        val expedition = expeditions.findById(id)
        if (expedition == null || expedition.status != ExpeditionStatus.IN_PROGRESS) {
            false
        } else {
            for (member in expedition.battle.party) {
                val hero = heroes.findById(HeroId(member.id)) ?: continue
                heroes.save(
                    if (member.hp * 2 < member.maxHp) {
                        hero.markInjured(member.hp.coerceAtLeast(1)).startActivity(HeroActivityState.RESTING)
                    } else {
                        hero.returnFromExpedition()
                    }
                )
            }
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
