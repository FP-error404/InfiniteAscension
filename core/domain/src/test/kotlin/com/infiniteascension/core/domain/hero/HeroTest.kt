package com.infiniteascension.core.domain.hero

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant

class HeroTest {
    private val deadline = Instant.parse("2026-12-30T08:00:00Z")

    private fun expeditionHero(): Hero = Hero(
        identity = HeroIdentity(
            id = HeroId("hero-001"),
            templateId = HeroTemplateId("template-knight"),
            name = "Astra",
            rarity = HeroRarity.RARE,
            classType = HeroClassType.TANK,
            personalityTraits = setOf(PersonalityTrait.BRAVE)
        ),
        progression = HeroProgression(level = 1),
        condition = HeroCondition(currentHp = 100, maxHp = 100),
        lifeState = HeroLifeState.ALIVE,
        activityState = HeroActivityState.EXPEDITION
    )

    @Test
    fun expeditionHeroCanBecomeInjured() {
        val injured = expeditionHero().markInjured(35)

        assertEquals(HeroLifeState.INJURED, injured.lifeState)
        assertEquals(35, injured.condition.currentHp)
        assertEquals(HeroActivityState.EXPEDITION, injured.activityState)
    }

    @Test
    fun expeditionHeroCanBecomeCriticalWithDeadline() {
        val critical = expeditionHero().markCritical(deadline)

        assertEquals(HeroLifeState.CRITICAL, critical.lifeState)
        assertEquals(0, critical.condition.currentHp)
        assertEquals(deadline, critical.condition.criticalDeadline)
    }

    @Test
    fun criticalHeroCanBeRescuedBeforeDeadline() {
        val critical = expeditionHero().markCritical(deadline)
        val rescued = critical.rescueFromCritical(
            rescuedAt = Instant.parse("2026-12-30T07:59:59Z"),
            restoredHp = 25
        )

        assertEquals(HeroLifeState.INJURED, rescued.lifeState)
        assertEquals(HeroActivityState.RESTING, rescued.activityState)
        assertEquals(25, rescued.condition.currentHp)
        assertEquals(null, rescued.condition.criticalDeadline)
    }

    @Test
    fun criticalHeroDiesAtExactDeadline() {
        val critical = expeditionHero().markCritical(deadline)
        val dead = critical.resolveCriticalDeadline(deadline)

        assertEquals(HeroLifeState.DEAD, dead.lifeState)
        assertEquals(HeroActivityState.NONE, dead.activityState)
        assertEquals(0, dead.condition.currentHp)
        assertEquals(null, dead.condition.criticalDeadline)
    }

    @Test
    fun resolvingBeforeDeadlineDoesNotKillHero() {
        val critical = expeditionHero().markCritical(deadline)
        val unchanged = critical.resolveCriticalDeadline(Instant.parse("2026-12-30T07:59:59Z"))

        assertSame(critical, unchanged)
    }

    @Test
    fun rescueAtOrAfterDeadlineIsRejected() {
        val critical = expeditionHero().markCritical(deadline)

        assertThrows(IllegalArgumentException::class.java) {
            critical.rescueFromCritical(deadline, restoredHp = 20)
        }
    }

    @Test
    fun heroAtBaseCannotBecomeCriticalFromOfflineSimulation() {
        val atBase = expeditionHero().startActivity(HeroActivityState.RESTING)

        assertThrows(IllegalArgumentException::class.java) {
            atBase.markCritical(deadline)
        }
    }

    @Test
    fun deadHeroCannotStartActivity() {
        val dead = expeditionHero().markCritical(deadline).resolveCriticalDeadline(deadline)

        assertThrows(IllegalStateException::class.java) {
            dead.startActivity(HeroActivityState.TRAINING)
        }
    }

    @Test
    fun invalidHeroConditionIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            HeroCondition(currentHp = 101, maxHp = 100)
        }
    }
}
