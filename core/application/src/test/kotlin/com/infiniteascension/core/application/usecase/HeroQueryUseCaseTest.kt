package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.*
import com.infiniteascension.core.domain.hero.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HeroQueryUseCaseTest {
    private fun hero(name: String, dead: Boolean = false) = Hero(
        HeroIdentity(HeroId(name), HeroTemplateId("t"), name, HeroRarity.COMMON, HeroClassType.TANK),
        HeroProgression(),
        HeroCondition(if (dead) 0 else 10, 10),
        if (dead) HeroLifeState.DEAD else HeroLifeState.ALIVE,
        if (dead) HeroActivityState.NONE else HeroActivityState.AVAILABLE
    )

    private class Fake(private val list: List<Hero>) : HeroRepository {
        override suspend fun save(hero: Hero): Unit = error("read only")
        override suspend fun findById(id: HeroId) = list.firstOrNull { it.id == id }
        override fun observeAll() = flowOf(list)
        override suspend fun delete(id: HeroId): Unit = error("read only")
    }

    private val repo = Fake(listOf(hero("A", dead = true), hero("C"), hero("B")))

    @Test
    fun rosterPutsDeadLast() = runBlocking {
        assertEquals(listOf("B", "C", "A"), ObserveHeroRosterUseCase(repo)().first().map { it.id.value })
    }

    @Test
    fun detailsFindByIdOrNull() = runBlocking {
        assertEquals("C", GetHeroDetailsUseCase(repo)(HeroId("C")).first()?.identity?.name)
        assertNull(GetHeroDetailsUseCase(repo)(HeroId("missing")).first())
    }
}
