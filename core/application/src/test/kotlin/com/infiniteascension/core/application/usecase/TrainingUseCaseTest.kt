package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.PersonalityTrait
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.training.TrainingBlock
import com.infiniteascension.core.domain.training.TrainingProgram
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingUseCaseTest {
    private val world = FakeWorld()
    private val drill = TrainingProgram.DRILL

    @Test
    fun startingOccupiesTheHeroWithoutAnyReward() = runBlocking {
        val id = world.add("a")
        val result = world.trainer.start(id, drill)
        assertTrue(result is TrainingStartResult.Started)
        val hero = world.hero("a")
        assertEquals(HeroActivityState.TRAINING, hero.activityState)
        assertEquals(HeroLocation.TRAINING_ROOM, hero.location)
        assertEquals(0L, hero.progression.experience)
        assertEquals(0, hero.condition.fatigue)
        assertEquals(
            TrainingStartResult.Blocked(TrainingBlock.ALREADY_TRAINING), world.trainer.start(id, drill)
        )
    }

    @Test
    fun theRewardComesOnceAndOnlyAfterTheDuration() = runBlocking {
        val id = world.add("a")
        world.trainer.start(id, drill)
        world.now += drill.durationMs - 1
        world.trainer.resolve()
        assertEquals(HeroActivityState.TRAINING, world.hero("a").activityState)

        world.now += 1
        List(3) { async { world.trainer.resolve() } }.awaitAll()
        val hero = world.hero("a")
        assertEquals(12L, hero.progression.experience)
        assertEquals(15, hero.condition.fatigue)
        assertEquals(51, hero.condition.loyalty)
        assertEquals(HeroActivityState.AVAILABLE, hero.activityState)
        assertTrue(world.trainingRows.value.isEmpty())
    }

    @Test
    fun stoppingEarlyCostsTimeSpentAndPaysNothing() = runBlocking {
        val id = world.add("a")
        world.trainer.start(id, drill)
        world.now += drill.durationMs / 2
        assertTrue(world.trainer.stop(id))
        assertFalse(world.trainer.stop(id))
        val hero = world.hero("a")
        assertEquals(0L, hero.progression.experience)
        assertEquals(7, hero.condition.fatigue)
        assertEquals(HeroActivityState.AVAILABLE, hero.activityState)
    }

    @Test
    fun stoppingAFinishedSessionCompletesIt() = runBlocking {
        val id = world.add("a")
        world.trainer.start(id, drill)
        world.now += drill.durationMs
        assertTrue(world.trainer.stop(id))
        assertEquals(12L, world.hero("a").progression.experience)
    }

    @Test
    fun extremeFatigueForcesARestTimedFromTheEndOfTraining() = runBlocking {
        val id = world.add("a", fatigue = 60)
        world.trainer.start(id, TrainingProgram.SPARRING)
        val end = world.now + TrainingProgram.SPARRING.durationMs
        world.now = end
        world.trainer.resolve()
        assertEquals(95, world.hero("a").condition.fatigue)
        assertEquals(HeroActivityState.RESTING, world.hero("a").activityState)
        assertEquals(end + RecoverHeroesUseCase.REST_MILLIS, world.recoveryRows.value[id])

        // Closed for an hour: training and the forced rest are both over in one pass.
        val other = world.add("b", fatigue = 60)
        world.trainer.start(other, TrainingProgram.SPARRING)
        world.now += 3_600_000L
        world.trainer.resolve()
        world.recovery.resolve()
        assertEquals(HeroActivityState.AVAILABLE, world.hero("b").activityState)
        assertEquals(35, world.hero("b").condition.fatigue)
    }

    @Test
    fun heroesWhoCannotTrainAreRefused() = runBlocking {
        val tired = world.add("a", fatigue = 95)
        assertEquals(TrainingStartResult.Blocked(TrainingBlock.TOO_TIRED), world.trainer.start(tired, drill))
        assertEquals(TrainingStartResult.UnknownHero, world.trainer.start(HeroId("nobody"), drill))
        val ready = world.add("b")
        world.roomRows[RoomType.TRAINING] =
            world.roomRows.getValue(RoomType.TRAINING).copy(status = RoomStatus.LOCKED)
        assertEquals(TrainingStartResult.RoomClosed, world.trainer.start(ready, drill))
        assertTrue(world.trainingRows.value.isEmpty())
    }

    @Test
    fun aHeroLeftTrainingWithoutASessionIsFreed() = runBlocking {
        world.add("a")
        world.put(world.hero("a").startActivity(HeroActivityState.TRAINING))
        world.trainer.resolve()
        assertEquals(HeroActivityState.AVAILABLE, world.hero("a").activityState)
    }

    @Test
    fun trainingSideBySideCountsOncePerPair() = runBlocking {
        val a = world.add("a")
        val b = world.add("b", PersonalityTrait.AMBITIOUS)
        world.trainer.start(a, drill)
        world.trainer.start(b, drill)
        world.now += drill.durationMs
        world.trainer.resolve()
        val bond = world.relationshipRows.value.getValue(HeroPair.of(a, b))
        assertEquals(listOf(2, 0, 2, 3), listOf(bond.friendship, bond.trust, bond.respect, bond.rivalry))
    }

    @Test
    fun aBriefOverlapOrAStoppedSessionIsNotTrainingTogether() = runBlocking {
        val a = world.add("a")
        val b = world.add("b")
        world.trainer.start(a, drill)
        world.now += drill.durationMs - 1_000
        world.trainer.start(b, drill)
        world.now += drill.durationMs
        world.trainer.resolve()
        assertTrue(world.relationshipRows.value.isEmpty())
    }
}
