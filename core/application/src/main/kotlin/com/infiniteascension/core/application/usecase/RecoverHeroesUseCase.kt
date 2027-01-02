package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.condition.canStartRest
import com.infiniteascension.core.domain.condition.finishRest
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.restingLocation

/** Rest for injured or worn out Heroes, timed by the wall clock so it also passes while the app is closed. */
class RecoverHeroesUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val progress: ProgressRepository,
    private val rooms: BaseRepository,
    private val clock: () -> Long
) {
    /** False when resting would do nothing, or the Hero is busy or already resting on a timer. */
    suspend fun startRest(id: HeroId): Boolean = transaction.inTransaction {
        val hero = heroes.findById(id)
        if (hero == null || !hero.canStartRest || id in progress.recoveries()) {
            false
        } else {
            if (hero.activityState != HeroActivityState.RESTING) {
                heroes.save(hero.startActivity(HeroActivityState.RESTING, restingLocation(rooms.all())))
            }
            progress.saveRecovery(id, clock() + REST_MILLIS)
            true
        }
    }

    /**
     * Ends every rest that is over. Reading, healing and removing the timer are one
     * transaction, so calling it twice, even at the same time, applies each rest once.
     */
    suspend fun resolve() {
        transaction.inTransaction {
            val now = clock()
            for ((id, readyAt) in progress.recoveries()) {
                if (readyAt > now) continue
                val hero = heroes.findById(id)
                // Only a living, resting Hero is healed. For anyone else the timer is just dropped.
                if (hero != null && hero.activityState == HeroActivityState.RESTING) {
                    heroes.save(hero.finishRest())
                }
                progress.clearRecovery(id)
            }
        }
    }

    companion object {
        const val REST_MILLIS = 60_000L
    }
}
