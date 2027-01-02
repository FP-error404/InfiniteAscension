package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.PersonalityTrait
import java.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryTest {
    private val world = FakeWorld()
    private val rest = RecoverHeroesUseCase.REST_MILLIS

    @Test
    fun aTiredHeroRestsAndRecoversAtTheDeadline() = runBlocking {
        val id = world.add("a", fatigue = 80, stress = 40)
        assertTrue(world.recovery.startRest(id))
        assertFalse(world.recovery.startRest(id))
        assertEquals(HeroActivityState.RESTING, world.hero("a").activityState)

        world.now += rest - 1
        world.recovery.resolve()
        assertEquals(80, world.hero("a").condition.fatigue)

        world.now += 1
        world.recovery.resolve()
        assertEquals(20, world.hero("a").condition.fatigue)
        assertEquals(10, world.hero("a").condition.stress)
        assertEquals(HeroActivityState.AVAILABLE, world.hero("a").activityState)
        assertTrue(world.recoveryRows.value.isEmpty())
    }

    @Test
    fun resolvingTwiceAtOnceHealsOnlyOnce() = runBlocking {
        val id = world.add("a", fatigue = 100)
        world.recovery.startRest(id)
        world.now += rest
        val saves = world.heroSaves
        List(2) { async { world.recovery.resolve() } }.awaitAll()
        assertEquals(saves + 1, world.heroSaves)
        assertEquals(40, world.hero("a").condition.fatigue)
    }

    @Test
    fun aDeadHeroIsNeverHealed() = runBlocking {
        val id = world.add("a")
        val dead = world.hero("a")
            .startActivity(HeroActivityState.EXPEDITION)
            .markCritical(Instant.EPOCH)
            .resolveCriticalDeadline(Instant.EPOCH)
        world.put(dead)
        world.progress.saveRecovery(id, world.now - 1)

        world.recovery.resolve()
        assertEquals(HeroLifeState.DEAD, world.hero("a").lifeState)
        assertEquals(0, world.hero("a").condition.currentHp)
        assertTrue(world.recoveryRows.value.isEmpty())
        assertFalse(world.recovery.startRest(id))
    }

    @Test
    fun theStarterGetsTraitsOnceAndKeepsStoredOnes() = runBlocking {
        val grant = GrantStarterTraitsUseCase(world.transaction, world.heroes)
        assertFalse("no hero yet", grant())
        val id = world.add(SeedDevelopmentHeroUseCase.ID.value, fatigue = 12)
        assertTrue(grant())
        assertFalse(grant())
        assertEquals(SeedDevelopmentHeroUseCase.TRAITS, world.hero(id.value).identity.personalityTraits)
        assertEquals(12, world.hero(id.value).condition.fatigue)

        world.add(id.value, PersonalityTrait.LOYAL)
        assertFalse(grant())
        assertEquals(setOf(PersonalityTrait.LOYAL), world.hero(id.value).identity.personalityTraits)
    }

    @Test
    fun aNewGameStartsWithTraits() = runBlocking {
        val heroes: HeroRepository = world.heroes
        assertTrue(SeedDevelopmentHeroUseCase(heroes)())
        val arlen = heroes.observeAll().first().single()
        assertEquals(SeedDevelopmentHeroUseCase.TRAITS, arlen.identity.personalityTraits)
    }

    @Test
    fun aLateMoveRequestIsRefused() = runBlocking {
        val id: HeroId = world.add("a")
        val move = MoveHeroUseCase(world.transaction, world.heroes, world.rooms)
        assertEquals(MoveResult.MOVED, move(id, HeroLocation.BASE_WORLD))
        assertEquals(
            MoveResult.HERO_ELSEWHERE,
            move(id, HeroLocation.TRAINING_ROOM, from = HeroLocation.LOBBY)
        )
        assertEquals(HeroLocation.BASE_WORLD, world.hero("a").location)
    }
}
