package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLifeState
import kotlinx.coroutines.flow.map

/** Living Heroes first, DEAD last, each group ordered by name. */
class ObserveHeroRosterUseCase(private val heroes: HeroRepository) {
    operator fun invoke() = heroes.observeAll().map { list ->
        list.sortedWith(compareBy<Hero> { it.lifeState == HeroLifeState.DEAD }.thenBy { it.identity.name })
    }
}
