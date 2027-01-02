package com.infiniteascension.core.domain.training

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.hero.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrainingTest {
    private val base = Hero(
        HeroIdentity(HeroId("h"), HeroTemplateId("t"), "Hero", HeroRarity.COMMON, HeroClassType.WARRIOR),
        HeroProgression(),
        HeroCondition(100, 100)
    )

    private fun block(hero: Hero) = hero.trainingBlock(TrainingProgram.SPARRING)

    private fun tired(fatigue: Int, stress: Int = 0) =
        base.copy(condition = base.condition.copy(fatigue = fatigue, stress = stress))

    @Test
    fun onlyAHealthyIdleHeroMayTrain() {
        assertNull(block(base))
        val away = base.startActivity(HeroActivityState.EXPEDITION)
        assertEquals(TrainingBlock.ON_EXPEDITION, block(away))
        assertEquals(TrainingBlock.CRITICAL, block(away.markCritical(java.time.Instant.EPOCH)))
        val hurt = away.markInjured(5).startActivity(HeroActivityState.RESTING)
        assertEquals(TrainingBlock.INJURED, block(hurt))
        val dead = away.markCritical(java.time.Instant.EPOCH).resolveCriticalDeadline(java.time.Instant.EPOCH)
        assertEquals(TrainingBlock.DEAD, block(dead))
        assertEquals(TrainingBlock.ALREADY_TRAINING, block(base.startActivity(HeroActivityState.TRAINING)))
        assertEquals(TrainingBlock.RESTING, block(base.startActivity(HeroActivityState.RESTING)))
        assertEquals(TrainingBlock.TOO_STRESSED, block(tired(0, 90)))
        assertEquals(TrainingBlock.TOO_TIRED, block(tired(66)))
        assertNull(block(tired(65)))
        val capped = base.copy(progression = HeroProgression(level = LevelCurve.MAX_LEVEL))
        assertEquals(TrainingBlock.MAX_LEVEL, block(capped))
    }

    @Test
    fun traitsAndStressShapeTheReward() {
        val drill = TrainingProgram.DRILL
        assertEquals(12L, trainingExperience(drill, emptySet(), 0))
        assertEquals(13L, trainingExperience(drill, setOf(PersonalityTrait.DISCIPLINED), 0))
        assertEquals(15L, trainingExperience(drill, setOf(PersonalityTrait.AMBITIOUS), 0))
        assertEquals(9L, trainingExperience(drill, emptySet(), 70))
    }

    @Test
    fun progressIsTheShareOfTimePassed() {
        val session = TrainingSession(base.id, TrainingProgram.DRILL, 1_000L, 61_000L)
        assertEquals(0f, session.progress(0L))
        assertEquals(0.5f, session.progress(31_000L))
        assertEquals(1f, session.progress(99_000L))
        assertEquals(30_000L, session.remainingMs(31_000L))
    }
}
