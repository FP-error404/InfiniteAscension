package com.infiniteascension.core.domain.condition

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.hero.*
import com.infiniteascension.core.domain.hero.PersonalityTrait.AMBITIOUS
import com.infiniteascension.core.domain.hero.PersonalityTrait.BRAVE
import com.infiniteascension.core.domain.hero.PersonalityTrait.CAUTIOUS
import com.infiniteascension.core.domain.hero.PersonalityTrait.DISCIPLINED
import com.infiniteascension.core.domain.hero.PersonalityTrait.IMPULSIVE
import com.infiniteascension.core.domain.hero.PersonalityTrait.LOYAL
import com.infiniteascension.core.domain.life.Temperament
import com.infiniteascension.core.domain.training.TrainingProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConditionTest {
    private fun hero(
        vararg traits: PersonalityTrait,
        fatigue: Int = 0,
        stress: Int = 0,
        loyalty: Int = 50
    ) = Hero(
        HeroIdentity(
            HeroId("h"), HeroTemplateId("t"), "Hero", HeroRarity.COMMON, HeroClassType.WARRIOR, traits.toSet()
        ),
        HeroProgression(),
        HeroCondition(100, 100, fatigue, stress, loyalty)
    )

    private val won = ConditionEvent.ExpeditionWon(0)
    private val drill = ConditionEvent.TrainingCompleted(TrainingProgram.DRILL)

    private fun change(event: ConditionEvent, vararg traits: PersonalityTrait) =
        conditionChange(event, traits.toSet())

    @Test
    fun heavyWorkTiresAndRestRelieves() {
        val tired = hero().applyCondition(won).applyCondition(drill)
        assertEquals(35, tired.condition.fatigue)
        assertEquals(5, tired.condition.stress)
        val rested = tired.applyCondition(ConditionEvent.Rested)
        assertEquals(0, rested.condition.fatigue)
        assertEquals(0, rested.condition.stress)
    }

    @Test
    fun valuesNeverLeaveTheirRange() {
        var hero = hero(fatigue = 95, stress = 95, loyalty = 1)
        repeat(5) { hero = hero.applyCondition(ConditionEvent.ExpeditionLost) }
        assertEquals(listOf(100, 100, 0), hero.condition.run { listOf(fatigue, stress, loyalty) })
        var fresh = hero(loyalty = 99)
        repeat(3) { fresh = fresh.applyCondition(won).applyCondition(ConditionEvent.Rested) }
        assertEquals(listOf(0, 0, 100), fresh.condition.run { listOf(fatigue, stress, loyalty) })
    }

    @Test
    fun loyaltyFollowsEventsOnly() {
        assertEquals(2, change(won).loyalty)
        assertEquals(-5, change(ConditionEvent.ExpeditionLost).loyalty)
        assertEquals(-2, change(ConditionEvent.ExpeditionRetreated).loyalty)
        assertEquals(1, change(drill).loyalty)
        assertEquals(0, change(ConditionEvent.Rested).loyalty)
        assertEquals(0, change(ConditionEvent.TrainingStopped(TrainingProgram.DRILL, 50)).loyalty)
    }

    @Test
    fun aStoppedSessionCostsOnlyTheTimeSpent() {
        assertEquals(7, change(ConditionEvent.TrainingStopped(TrainingProgram.DRILL, 50)).fatigue)
        assertEquals(0, change(ConditionEvent.TrainingStopped(TrainingProgram.DRILL, 0)).fatigue)
    }

    @Test
    fun tirednessAndStressWeakenAFighter() {
        fun percent(fatigue: Int, stress: Int) =
            ConditionRules.performancePercent(hero(fatigue = fatigue, stress = stress).condition)
        assertEquals(100, percent(49, 69))
        assertEquals(90, percent(50, 0))
        assertEquals(75, percent(70, 0))
        assertEquals(60, percent(90, 0))
        assertEquals(65, percent(70, 70))
        val spent = hero(fatigue = 70)
        assertEquals(HeroStats(11, 8, 6), ConditionRules.fightingStats(HeroStats(15, 10, 8), spent.condition))
    }

    @Test
    fun braveHeroesAreShakenLessAndWalkOut() {
        assertEquals(12, change(ConditionEvent.ExpeditionLost, BRAVE).stress)
        assertEquals(25, change(ConditionEvent.ExpeditionLost).stress)
        assertTrue(Temperament.of(setOf(BRAVE)).walk > Temperament.of(emptySet()).walk)
    }

    @Test
    fun cautiousHeroesAreShakenMoreButSootheBetter() {
        assertEquals(31, change(ConditionEvent.ExpeditionLost, CAUTIOUS).stress)
        assertEquals(-40, change(ConditionEvent.Rested, CAUTIOUS).stress)
        assertEquals(12, change(drill, CAUTIOUS).fatigue)
        assertTrue(Temperament.of(setOf(CAUTIOUS)).look > Temperament.of(emptySet()).look)
    }

    @Test
    fun disciplinedHeroesTrainWithLessStrain() {
        assertEquals(12, change(drill, DISCIPLINED).fatigue)
        val place = HeroLocation.TRAINING_ROOM
        assertTrue(Temperament.of(setOf(DISCIPLINED)).appeal(place) > Temperament.of(emptySet()).appeal(place))
    }

    @Test
    fun impulsiveHeroesTireFasterAndBounceBack() {
        assertEquals(20, change(drill, IMPULSIVE).fatigue)
        assertEquals(-70, change(ConditionEvent.Rested, IMPULSIVE).fatigue)
        assertTrue(Temperament.of(setOf(IMPULSIVE)).pauseFactor < 1f)
    }

    @Test
    fun loyalHeroesLoseHalfAsMuchFaith() {
        assertEquals(-2, change(ConditionEvent.ExpeditionLost, LOYAL).loyalty)
        assertEquals(-1, change(ConditionEvent.ExpeditionRetreated, LOYAL).loyalty)
        assertTrue(Temperament.of(setOf(LOYAL)).company > Temperament.of(emptySet()).company)
    }

    @Test
    fun ambitiousHeroesTakeDefeatHard() {
        assertEquals(35, change(ConditionEvent.ExpeditionLost, AMBITIOUS).stress)
        assertEquals(-7, change(ConditionEvent.ExpeditionLost, AMBITIOUS).loyalty)
        assertEquals(18, change(drill, AMBITIOUS).fatigue)
        assertTrue(Temperament.of(setOf(AMBITIOUS)).facility > Temperament.of(emptySet()).facility)
    }

    @Test
    fun aStressedOrTiredHeroBehavesDifferently() {
        val calm = Temperament.of(emptySet())
        val stressed = calm.under(hero(stress = 70))
        assertTrue(stressed.walk < calm.walk && stressed.idle > calm.idle)
        assertTrue(stressed.appeal(HeroLocation.RECREATION_ROOM) > calm.appeal(HeroLocation.RECREATION_ROOM))
        assertEquals(1f, stressed.pace)
        assertTrue(calm.under(hero(fatigue = 50)).pace < 1f)
        assertEquals(calm, calm.under(hero(fatigue = 49, stress = 69)))
    }

    @Test
    fun restIsOfferedOnlyWhenItWouldHelp() {
        assertFalse(hero().canStartRest)
        assertTrue(hero(fatigue = 1).canStartRest)
        assertTrue(hero(stress = 1).canStartRest)
        assertFalse(hero(fatigue = 40).startActivity(HeroActivityState.TRAINING).canStartRest)
        val done = hero(fatigue = 80).startActivity(HeroActivityState.RESTING).finishRest()
        assertEquals(20, done.condition.fatigue)
        assertEquals(HeroActivityState.AVAILABLE, done.activityState)
    }
}
