package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.condition.canStartRest
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.restingLocation

/**
 * A spent Hero goes to bed without waiting for the player. [from] is when it happened, so a
 * rest that began while the app was closed is timed from then. The caller saves the Hero and
 * must already be inside a transaction.
 */
internal suspend fun forceRestIfSpent(
    hero: Hero,
    from: Long,
    progress: ProgressRepository,
    rooms: BaseRepository
): Hero {
    if (hero.condition.fatigue < ConditionRules.SPENT_FATIGUE || !hero.canStartRest) return hero
    val resting = if (hero.activityState == HeroActivityState.RESTING) {
        hero
    } else {
        hero.startActivity(HeroActivityState.RESTING, restingLocation(rooms.all()))
    }
    progress.saveRecovery(hero.id, from + RecoverHeroesUseCase.REST_MILLIS)
    return resting
}
