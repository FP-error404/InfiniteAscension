package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState

/** Rest for injured Heroes, timed by the wall clock so it also passes while the app is closed. */
class RecoverHeroesUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val progress: ProgressRepository,
    private val clock: () -> Long
) {
    /** False when the Hero is not injured or is already resting. */
    suspend fun startRest(id: HeroId): Boolean = transaction.inTransaction {
        val hero = heroes.findById(id)
        if (hero == null || !hero.canRest() || id in progress.recoveries()) {
            false
        } else {
            progress.saveRecovery(id, clock() + REST_MILLIS)
            true
        }
    }

    /** Heals every Hero whose rest is over. */
    suspend fun resolve() {
        transaction.inTransaction {
            val now = clock()
            for ((id, readyAt) in progress.recoveries()) {
                if (readyAt > now) continue
                val hero = heroes.findById(id)
                if (hero != null && hero.canRest()) heroes.save(hero.recover())
                progress.clearRecovery(id)
            }
        }
    }

    private fun Hero.canRest() =
        lifeState == HeroLifeState.INJURED && activityState == HeroActivityState.RESTING

    companion object {
        const val REST_MILLIS = 60_000L
    }
}
