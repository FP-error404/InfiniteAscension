package com.infiniteascension.game.battle

import com.infiniteascension.core.domain.combat.BattleEvent

enum class Side { HERO, ENEMY }

enum class PopupStyle { NORMAL, SKILL, CRITICAL, HEAVY, GUARDED }

/** An animation that starts at [startMs] and lasts until the next one for the same side. */
data class Clip(val side: Side, val animation: String, val startMs: Long, val lunge: Boolean = false)

/** The moment a blow lands on [target]: its HP, a number and a flash all come from here. */
data class Impact(
    val target: Side,
    val atMs: Long,
    val amount: Int,
    val hpAfter: Int,
    val style: PopupStyle
)

/**
 * The script of one round, built only from what the battle engine reported. Times are in
 * milliseconds from the start of the playback. Only the party member [member] is shown.
 */
data class BattleTimeline(
    val clips: List<Clip>,
    val impacts: List<Impact>,
    val durationMs: Long,
    private val hero: BattleSpriteDef,
    private val enemy: BattleSpriteDef
) {
    data class Pose(
        val animation: String,
        val frame: Int,
        /** 0 at home, 1 fully stepped towards the other side. */
        val lunge: Float,
        val flash: Boolean
    )

    /** The pose at [t], or null while [side] has nothing scripted and should rest. */
    fun pose(side: Side, t: Long): Pose? {
        val clip = clips.lastOrNull { it.side == side && it.startMs <= t } ?: return null
        val sheet = if (side == Side.HERO) hero else enemy
        val animation = sheet.animation(clip.animation)
        val elapsed = t - clip.startMs
        val loop = clip.animation in LOOPING
        if (!loop && clip.animation !in HOLDING && elapsed >= animation.totalMs) return null
        val flash = impacts.any { it.target == side && t >= it.atMs && t < it.atMs + FLASH_MS }
        return Pose(
            clip.animation,
            animation.frameAt(elapsed, loop),
            if (clip.lunge) lunge(elapsed.toFloat() / animation.totalMs) else 0f,
            flash
        )
    }

    /** HP of [side] at [t], starting from [before]. */
    fun hp(side: Side, t: Long, before: Int): Int =
        impacts.lastOrNull { it.target == side && it.atMs <= t }?.hpAfter ?: before

    /** Damage numbers on screen at [t], with how far through their life they are. */
    fun popups(t: Long): List<Pair<Impact, Float>> = impacts
        .filter { t >= it.atMs && t < it.atMs + POPUP_MS }
        .map { it to (t - it.atMs).toFloat() / POPUP_MS }

    /** Horizontal camera jolt in world units after a heavy blow. */
    fun shake(t: Long): Int {
        val blow = impacts.lastOrNull {
            it.style == PopupStyle.HEAVY && t >= it.atMs && t < it.atMs + SHAKE_MS
        } ?: return 0
        return if (((t - blow.atMs) / 40L) % 2L == 0L) 2 else -2
    }

    private fun lunge(progress: Float): Float = when {
        progress < 0.35f -> progress / 0.35f
        progress < 0.75f -> 1f
        progress < 1f -> (1f - progress) / 0.25f
        else -> 0f
    }

    companion object {
        const val FLASH_MS = 110L
        const val POPUP_MS = 900L
        const val SHAKE_MS = 240L
        private const val PAUSE_MS = 160L
        private val LOOPING = setOf("idle", "charge")
        private val HOLDING = setOf("death", "victory", "guard")

        /** The frame of an attack on which the blow connects. */
        private const val HERO_STRIKE_FRAME = 2
        private const val ENEMY_STRIKE_FRAME = 2

        fun of(
            events: List<BattleEvent>,
            hero: BattleSpriteDef,
            enemy: BattleSpriteDef,
            member: Int = 0
        ): BattleTimeline {
            val clips = mutableListOf<Clip>()
            val impacts = mutableListOf<Impact>()
            var cursor = 0L
            var end = 0L

            fun clip(side: Side, name: String, at: Long, lunge: Boolean = false) {
                clips += Clip(side, name, at, lunge)
                val sheet = if (side == Side.HERO) hero else enemy
                end = maxOf(end, at + sheet.animation(name).totalMs)
            }

            fun impact(value: Impact) {
                impacts += value
                end = maxOf(end, value.atMs + POPUP_MS / 2)
            }

            events.forEach { event ->
                when (event) {
                    is BattleEvent.Guarded -> if (event.member == member) {
                        clip(Side.HERO, "guard", cursor)
                        cursor += PAUSE_MS
                    }
                    is BattleEvent.HeroHit -> if (event.member == member) {
                        clip(Side.HERO, "attack", cursor, lunge = true)
                        val at = cursor + hero.animation("attack").startOf(HERO_STRIKE_FRAME)
                        val style = when {
                            event.critical -> PopupStyle.CRITICAL
                            event.skill -> PopupStyle.SKILL
                            else -> PopupStyle.NORMAL
                        }
                        impact(Impact(Side.ENEMY, at, event.damage, event.enemyHp, style))
                        // A killing blow drops the enemy at once instead of staggering it.
                        clip(Side.ENEMY, if (event.enemyHp > 0) "hurt" else "death", at)
                        cursor += hero.animation("attack").totalMs + PAUSE_MS
                    }
                    is BattleEvent.EnemyHit -> {
                        clip(Side.ENEMY, "attack", cursor, lunge = true)
                        val at = cursor + enemy.animation("attack").startOf(ENEMY_STRIKE_FRAME)
                        if (event.member == member) {
                            val style = when {
                                event.guarded -> PopupStyle.GUARDED
                                event.heavy -> PopupStyle.HEAVY
                                event.critical -> PopupStyle.CRITICAL
                                else -> PopupStyle.NORMAL
                            }
                            impact(Impact(Side.HERO, at, event.damage, event.memberHp, style))
                            when {
                                event.memberHp == 0 -> clip(Side.HERO, "death", at)
                                !event.guarded -> clip(Side.HERO, "hurt", at)
                            }
                        }
                        cursor += enemy.animation("attack").totalMs + PAUSE_MS
                    }
                    BattleEvent.EnemyDefeated -> {
                        cursor = maxOf(cursor, end) + PAUSE_MS
                        clip(Side.HERO, "victory", cursor)
                        cursor += hero.animation("victory").totalMs
                    }
                    // The fall already started with the blow that caused it.
                    is BattleEvent.MemberDefeated -> cursor = maxOf(cursor, end) + PAUSE_MS
                    BattleEvent.EnemyCharging -> clip(Side.ENEMY, "charge", cursor)
                }
            }
            return BattleTimeline(clips, impacts, maxOf(cursor, end), hero, enemy)
        }
    }
}
