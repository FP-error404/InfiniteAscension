package com.infiniteascension.core.application.repository

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import kotlinx.coroutines.flow.Flow

/** Application-owned port. Implementations belong to the Data module. */
interface HeroRepository {
    suspend fun save(hero: Hero)
    suspend fun findById(id: HeroId): Hero?
    fun observeAll(): Flow<List<Hero>>
    suspend fun delete(id: HeroId)
}
