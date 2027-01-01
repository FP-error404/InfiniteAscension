package com.infiniteascension.game.battle

import com.infiniteascension.core.domain.combat.BattleEvent
import com.infiniteascension.game.world.WorldManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BattleTimelineTest {
    private val battle =
        WorldManifest.parse(File("src/main/assets/game/manifest.json").readText()).battle
    private val hero = battle.hero
    private val monster = battle.monsters.getValue("gloomshard-stalker")

    private fun script(vararg events: BattleEvent) = BattleTimeline.of(events.toList(), hero, monster)

    private fun heroHit(hp: Int, damage: Int = 13) = BattleEvent.HeroHit(0, damage, false, false, hp)

    private fun enemyHit(hp: Int, heavy: Boolean = false, guarded: Boolean = false) =
        BattleEvent.EnemyHit(0, 100 - hp, false, heavy, guarded, hp)

    @Test
    fun healthDropsWhenTheBlowLandsNotBefore() {
        val script = script(heroHit(93), enemyHit(87))
        val (first, second) = script.impacts
        assertEquals(Side.ENEMY, first.target)
        assertEquals(13, first.amount)
        assertTrue(first.atMs < second.atMs)
        assertEquals(106, script.hp(Side.ENEMY, first.atMs - 1, 106))
        assertEquals(93, script.hp(Side.ENEMY, first.atMs, 106))
        assertEquals(100, script.hp(Side.HERO, second.atMs - 1, 100))
        assertEquals(87, script.hp(Side.HERO, second.atMs, 100))
    }

    @Test
    fun eachSideAttacksFlashesAndStaggers() {
        val script = script(heroHit(93), enemyHit(87))
        val (first, second) = script.impacts
        assertEquals("attack", script.pose(Side.HERO, 0)?.animation)
        val hurt = script.pose(Side.ENEMY, first.atMs)
        assertEquals("hurt", hurt?.animation)
        assertTrue(hurt!!.flash)
        assertEquals("hurt", script.pose(Side.HERO, second.atMs)?.animation)
        assertNull("rests again afterwards", script.pose(Side.HERO, script.durationMs))
        assertEquals(1, script.popups(first.atMs).size)
    }

    @Test
    fun guardingKeepsTheGuardPoseThroughTheBlow() {
        val script = script(BattleEvent.Guarded(0), enemyHit(86, heavy = true, guarded = true))
        val blow = script.impacts.single()
        assertEquals(PopupStyle.GUARDED, blow.style)
        assertEquals("guard", script.pose(Side.HERO, blow.atMs + 50)?.animation)
        assertEquals("a guarded blow does not shake", 0, script.shake(blow.atMs))
    }

    @Test
    fun aHeavyBlowShakesTheScreen() {
        val script = script(enemyHit(66, heavy = true))
        assertTrue(script.shake(script.impacts.single().atMs) != 0)
    }

    @Test
    fun theKillingBlowEndsInDeathThenVictory() {
        val script = script(heroHit(0), BattleEvent.EnemyDefeated)
        val blow = script.impacts.single()
        assertEquals("death", script.pose(Side.ENEMY, blow.atMs)?.animation)
        assertEquals("death", script.pose(Side.ENEMY, script.durationMs)?.animation)
        assertEquals("victory", script.pose(Side.HERO, script.durationMs)?.animation)
        assertTrue(script.durationMs >= blow.atMs + monster.animation("death").totalMs)
    }

    @Test
    fun aDefeatedHeroFallsAndStaysDown() {
        val script = script(enemyHit(0), BattleEvent.MemberDefeated(0))
        val blow = script.impacts.single()
        assertEquals("death", script.pose(Side.HERO, blow.atMs)?.animation)
        assertEquals("death", script.pose(Side.HERO, script.durationMs)?.animation)
        assertTrue(script.durationMs >= blow.atMs + hero.animation("death").totalMs)
    }

    @Test
    fun aWarningStartsTheChargePose() {
        val script = script(heroHit(93), BattleEvent.EnemyCharging)
        assertEquals("charge", script.pose(Side.ENEMY, script.durationMs)?.animation)
    }
}
