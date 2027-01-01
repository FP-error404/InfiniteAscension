package com.infiniteascension.core.domain.combat

import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleEngineTest {
    private val enemy = FloorCatalog.FLOOR_01.enemy

    private fun fight(seed: Long = 1, level: Int = 1, hp: Int = 100) = BattleState(
        round = 0,
        party = listOf(Fighter("h", "Arlen", 100, hp, HeroStats.baseline(HeroClassType.WARRIOR, level))),
        enemy = enemy,
        enemyHp = enemy.maxHp,
        seed = seed
    )

    private fun play(start: BattleState, choose: (BattleState) -> BattleAction): BattleState {
        var state = start
        while (state.outcome == BattleOutcome.ONGOING) {
            state = BattleEngine.resolveRound(state, choose(state)).state
        }
        return state
    }

    private val smart = { state: BattleState ->
        when {
            state.enemyCharging -> BattleAction.GUARD
            BattleEngine.canUse(state, BattleAction.POWER_STRIKE) -> BattleAction.POWER_STRIKE
            else -> BattleAction.ATTACK
        }
    }

    @Test
    fun damageComesFromAttackAndDefense() {
        assertEquals(13, BattleEngine.damage(15, 4, 1.0, 1.0, false))
        assertEquals(25, BattleEngine.damage(15, 4, 1.8, 1.0, false))
        assertEquals(20, BattleEngine.damage(15, 4, 1.0, 1.0, true))
        assertEquals("never below one", 1, BattleEngine.damage(1, 100, 1.0, 1.0, false))
    }

    @Test
    fun aRoundChangesBothSidesByTheReportedDamage() {
        val result = BattleEngine.resolveRound(fight(), BattleAction.ATTACK)
        val dealt = result.events.filterIsInstance<BattleEvent.HeroHit>().single()
        val taken = result.events.filterIsInstance<BattleEvent.EnemyHit>().single()
        assertEquals(enemy.maxHp - dealt.damage, result.state.enemyHp)
        assertEquals(100 - taken.damage, result.state.party[0].hp)
        assertTrue("the faster Hero strikes first", result.events.indexOf(dealt) < result.events.indexOf(taken))
    }

    @Test
    fun theSameSeedReplaysTheSameFight() {
        assertEquals(
            BattleEngine.resolveRound(fight(9), BattleAction.ATTACK),
            BattleEngine.resolveRound(fight(9), BattleAction.ATTACK)
        )
    }

    @Test
    fun theHeavyBlowIsAnnouncedOneRoundAhead() {
        var state = fight()
        state = BattleEngine.resolveRound(state, BattleAction.ATTACK).state
        assertFalse(state.enemyCharging)
        val second = BattleEngine.resolveRound(state, BattleAction.ATTACK)
        assertTrue(second.state.enemyCharging)
        assertTrue(BattleEvent.EnemyCharging in second.events)
        val third = BattleEngine.resolveRound(second.state, BattleAction.GUARD)
        val blow = third.events.filterIsInstance<BattleEvent.EnemyHit>().single()
        assertTrue(blow.heavy && blow.guarded)
        assertTrue("guarding deals no damage", third.events.none { it is BattleEvent.HeroHit })
    }

    @Test
    fun powerStrikeNeedsTwoOtherRoundsBeforeItReturns() {
        var state = BattleEngine.resolveRound(fight(), BattleAction.POWER_STRIKE).state
        repeat(2) {
            assertFalse(BattleEngine.canUse(state, BattleAction.POWER_STRIKE))
            assertThrows(IllegalArgumentException::class.java) {
                BattleEngine.resolveRound(state, BattleAction.POWER_STRIKE)
            }
            state = BattleEngine.resolveRound(state, BattleAction.ATTACK).state
        }
        assertTrue(BattleEngine.canUse(state, BattleAction.POWER_STRIKE))
    }

    @Test
    fun aWoundedHeroCanLose() {
        val end = play(fight(hp = 5)) { BattleAction.ATTACK }
        assertEquals(BattleOutcome.DEFEAT, end.outcome)
        assertEquals(0, end.party[0].hp)
    }

    @Test
    fun floorOneRewardsReadingTheEnemy() {
        val seeds = 1L..500L
        val careless = seeds.count { play(fight(it)) { BattleAction.ATTACK }.outcome == BattleOutcome.VICTORY }
        val careful = seeds.count { play(fight(it), smart).outcome == BattleOutcome.VICTORY }
        assertTrue("attack only wins $careless of 500", careless < 50)
        assertTrue("careful play wins $careful of 500", careful > 420)
    }

    @Test
    fun aPartyFightsTogether() {
        val two = fight().let { it.copy(party = it.party + it.party[0].copy(id = "g")) }
        val result = BattleEngine.resolveRound(two, BattleAction.ATTACK)
        assertEquals(listOf(0, 1), result.events.filterIsInstance<BattleEvent.HeroHit>().map { it.member })
    }
}
