package com.infiniteascension.core.domain.hero

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProgressionTest {
    private fun warrior(
        life: HeroLifeState = HeroLifeState.ALIVE,
        activity: HeroActivityState = HeroActivityState.AVAILABLE,
        hp: Int = 100
    ) = Hero(
        HeroIdentity(HeroId("h"), HeroTemplateId("t"), "Arlen", HeroRarity.COMMON, HeroClassType.WARRIOR),
        HeroProgression(),
        HeroCondition(hp, 100),
        life,
        activity
    )

    @Test
    fun aNewWarriorHasTheBaselineAttributes() {
        assertEquals(HeroStats(15, 10, 8), warrior().stats)
    }

    @Test
    fun experienceCurveGrows() {
        assertEquals(50L, LevelCurve.experienceToNext(1))
        assertEquals(141L, LevelCurve.experienceToNext(2))
        assertEquals(0L, LevelCurve.experienceToNext(LevelCurve.MAX_LEVEL))
    }

    @Test
    fun experienceBelowTheThresholdDoesNotLevel() {
        val result = warrior().gainExperience(49)
        assertEquals(1, result.hero.progression.level)
        assertEquals(49L, result.hero.progression.experience)
        assertEquals(0, result.levelsGained)
    }

    @Test
    fun aLevelUpCarriesTheRestAndGrowsAttributes() {
        val result = warrior().gainExperience(60)
        assertEquals(2, result.hero.progression.level)
        assertEquals(10L, result.hero.progression.experience)
        assertEquals(114, result.hero.condition.maxHp)
        assertEquals(114, result.hero.condition.currentHp)
        assertEquals(HeroStats(18, 12, 9), result.hero.stats)
        assertEquals(HeroStats(3, 2, 1), result.statsGained)
    }

    @Test
    fun oneRewardCanPayForSeveralLevels() {
        val result = warrior().gainExperience(50 + 141 + 5)
        assertEquals(3, result.hero.progression.level)
        assertEquals(5L, result.hero.progression.experience)
        assertEquals(2, result.levelsGained)
        assertEquals(HeroStats.baseline(HeroClassType.WARRIOR, 3), result.hero.stats)
    }

    @Test
    fun experienceStopsAtTheCap() {
        val result = warrior().gainExperience(10_000_000)
        assertEquals(LevelCurve.MAX_LEVEL, result.hero.progression.level)
        assertEquals(0L, result.hero.progression.experience)
    }

    @Test
    fun onlyARestingInjuredHeroRecovers() {
        val hurt = warrior(HeroLifeState.INJURED, HeroActivityState.RESTING, hp = 1)
        val healed = hurt.recover()
        assertEquals(HeroLifeState.ALIVE, healed.lifeState)
        assertEquals(HeroActivityState.AVAILABLE, healed.activityState)
        assertEquals(100, healed.condition.currentHp)
        assertThrows(IllegalArgumentException::class.java) { warrior().recover() }
    }

    @Test
    fun statusFollowsLifeAndActivity() {
        assertEquals(HeroStatus.IDLE, warrior().status(false))
        assertEquals(HeroStatus.DEPLOYED, warrior(activity = HeroActivityState.EXPEDITION).status(false))
        val hurt = warrior(HeroLifeState.INJURED, HeroActivityState.RESTING, hp = 1)
        assertEquals(HeroStatus.INJURED, hurt.status(false))
        assertEquals(HeroStatus.RECOVERING, hurt.status(true))
    }
}
