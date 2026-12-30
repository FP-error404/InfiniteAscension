package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.HeroId
import kotlinx.coroutines.flow.map

/** Stays up to date while observed; emits null if the Hero does not exist. */
class GetHeroDetailsUseCase(private val heroes: HeroRepository) {
    operator fun invoke(id: HeroId) = heroes.observeAll().map { list -> list.firstOrNull { it.id == id } }
}
