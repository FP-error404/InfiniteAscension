package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SeedDevelopmentHeroUseCaseTest {
    private class FakeRepository : HeroRepository {
        val saved = mutableMapOf<HeroId, Hero>()
        override suspend fun save(hero: Hero) { saved[hero.id] = hero }
        override suspend fun findById(id: HeroId) = saved[id]
        override fun observeAll() = flowOf(saved.values.toList())
        override suspend fun delete(id: HeroId) { saved.remove(id) }
    }

    @Test
    fun createsOnceAndKeepsPlayerProgress() = runBlocking {
        val repo = FakeRepository()
        val seed = SeedDevelopmentHeroUseCase(repo)
        assertTrue(seed())
        val hero = repo.saved.values.single()
        val played = hero.copy(progression = hero.progression.copy(level = 7))
        repo.save(played)
        assertFalse(seed())
        assertEquals(listOf(played), repo.saved.values.toList())
    }
}
