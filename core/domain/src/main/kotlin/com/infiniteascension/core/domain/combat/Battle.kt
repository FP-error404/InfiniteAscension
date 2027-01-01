package com.infiniteascension.core.domain.combat

import com.infiniteascension.core.domain.hero.HeroStats
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class BattleAction { ATTACK, POWER_STRIKE, GUARD }

enum class BattleOutcome { ONGOING, VICTORY, DEFEAT }

/** One party member as it entered the fight; [hp] and [skillCooldown] change per round. */
data class Fighter(
    val id: String,
    val name: String,
    val maxHp: Int,
    val hp: Int,
    val stats: HeroStats,
    val skillCooldown: Int = 0
) {
    init {
        require(maxHp > 0 && hp in 0..maxHp) { "Fighter HP must be between 0 and max HP" }
        require(skillCooldown >= 0) { "Cooldown cannot be negative" }
    }

    val alive: Boolean get() = hp > 0
}

/** A monster. Every [heavyEvery]th round it uses its heavy attack, announced one round ahead. */
data class EnemyProfile(
    val id: String,
    val name: String,
    val maxHp: Int,
    val stats: HeroStats,
    val heavyEvery: Int,
    val heavyName: String
) {
    init {
        require(maxHp > 0 && heavyEvery > 1) { "Invalid enemy profile" }
    }

    fun isHeavyRound(round: Int): Boolean = round % heavyEvery == 0
}

/**
 * The whole fight. [round] counts finished rounds. Randomness comes only from [seed] and the
 * round number, so a fight restored from storage continues exactly as it would have.
 */
data class BattleState(
    val round: Int,
    val party: List<Fighter>,
    val enemy: EnemyProfile,
    val enemyHp: Int,
    val seed: Long
) {
    init {
        require(round >= 0) { "Round cannot be negative" }
        require(party.isNotEmpty()) { "A battle needs at least one Hero" }
        require(enemyHp in 0..enemy.maxHp) { "Enemy HP out of range" }
    }

    val outcome: BattleOutcome
        get() = when {
            enemyHp == 0 -> BattleOutcome.VICTORY
            party.none { it.alive } -> BattleOutcome.DEFEAT
            else -> BattleOutcome.ONGOING
        }

    /** True while the enemy is winding up its heavy attack for the next round. */
    val enemyCharging: Boolean
        get() = outcome == BattleOutcome.ONGOING && enemy.isHeavyRound(round + 1)

    /** The member the player commands. */
    val leadIndex: Int get() = party.indexOfFirst { it.alive }.coerceAtLeast(0)
}

/** What happened, in order. Every number shown on screen comes from one of these. */
sealed interface BattleEvent {
    data class Guarded(val member: Int) : BattleEvent
    data class HeroHit(
        val member: Int,
        val damage: Int,
        val critical: Boolean,
        val skill: Boolean,
        val enemyHp: Int
    ) : BattleEvent
    data class EnemyHit(
        val member: Int,
        val damage: Int,
        val critical: Boolean,
        val heavy: Boolean,
        val guarded: Boolean,
        val memberHp: Int
    ) : BattleEvent
    data object EnemyDefeated : BattleEvent
    data class MemberDefeated(val member: Int) : BattleEvent
    data object EnemyCharging : BattleEvent
}

data class RoundResult(val state: BattleState, val events: List<BattleEvent>)

object BattleEngine {
    const val SKILL_MULTIPLIER = 1.8
    const val HEAVY_MULTIPLIER = 2.1
    const val GUARD_FACTOR = 0.35
    const val SKILL_COOLDOWN = 3
    private const val DEFENSE_WEIGHT = 0.5
    private const val CRIT_MULTIPLIER = 1.5
    private const val CRIT_CHANCE = 0.1
    private const val VARIANCE = 0.1

    /** Attack times [multiplier] minus half the defense, then variance and critical; at least 1. */
    fun damage(attack: Int, defense: Int, multiplier: Double, variance: Double, critical: Boolean): Int {
        val raw = (attack * multiplier - defense * DEFENSE_WEIGHT) * variance *
            (if (critical) CRIT_MULTIPLIER else 1.0)
        return max(1, raw.roundToInt())
    }

    fun canUse(state: BattleState, action: BattleAction): Boolean =
        state.outcome == BattleOutcome.ONGOING &&
            (action != BattleAction.POWER_STRIKE || state.party[state.leadIndex].skillCooldown == 0)

    /**
     * One round: [action] applies to the lead Hero, the rest of a party attacks. Heroes at
     * least as fast as the enemy act before it, slower ones after it.
     */
    fun resolveRound(state: BattleState, action: BattleAction): RoundResult {
        require(canUse(state, action)) { "$action cannot be used now" }
        val round = state.round + 1
        val random = Random(state.seed * 31 + round)
        val events = mutableListOf<BattleEvent>()
        val party = state.party.toMutableList()
        val lead = state.leadIndex
        var enemyHp = state.enemyHp
        val guarding = action == BattleAction.GUARD
        if (guarding) events += BattleEvent.Guarded(lead)

        fun heroTurn(index: Int) {
            val hero = party[index]
            if (!hero.alive || enemyHp == 0) return
            if (index == lead && guarding) return
            val skill = index == lead && action == BattleAction.POWER_STRIKE
            val variance = variance(random)
            val critical = random.nextDouble() < CRIT_CHANCE
            val dealt = damage(
                hero.stats.attack, state.enemy.stats.defense,
                if (skill) SKILL_MULTIPLIER else 1.0, variance, critical
            )
            enemyHp = max(0, enemyHp - dealt)
            events += BattleEvent.HeroHit(index, dealt, critical, skill, enemyHp)
            if (skill) party[index] = hero.copy(skillCooldown = SKILL_COOLDOWN)
            if (enemyHp == 0) events += BattleEvent.EnemyDefeated
        }

        fun enemyTurn() {
            if (enemyHp == 0) return
            val index = party.indexOfFirst { it.alive }
            if (index < 0) return
            val target = party[index]
            val heavy = state.enemy.isHeavyRound(round)
            val variance = variance(random)
            val critical = random.nextDouble() < CRIT_CHANCE
            var dealt = damage(
                state.enemy.stats.attack, target.stats.defense,
                if (heavy) HEAVY_MULTIPLIER else 1.0, variance, critical
            )
            val guarded = guarding && index == lead
            if (guarded) dealt = max(1, (dealt * GUARD_FACTOR).roundToInt())
            val hp = max(0, target.hp - dealt)
            party[index] = target.copy(hp = hp)
            events += BattleEvent.EnemyHit(index, dealt, critical, heavy, guarded, hp)
            if (hp == 0) events += BattleEvent.MemberDefeated(index)
        }

        val enemySpeed = state.enemy.stats.speed
        val order = party.indices.sortedByDescending { party[it].stats.speed }
        order.filter { party[it].stats.speed >= enemySpeed }.forEach(::heroTurn)
        enemyTurn()
        order.filter { party[it].stats.speed < enemySpeed }.forEach(::heroTurn)

        for (i in party.indices) {
            val used = i == lead && action == BattleAction.POWER_STRIKE
            val cooldown = party[i].skillCooldown
            // The round a skill is used counts as the first of its cooldown.
            if (cooldown > 0 && (used || state.party[i].skillCooldown > 0)) {
                party[i] = party[i].copy(skillCooldown = cooldown - 1)
            }
        }

        val next = state.copy(round = round, party = party, enemyHp = enemyHp)
        if (next.enemyCharging) events += BattleEvent.EnemyCharging
        return RoundResult(next, events)
    }

    private fun variance(random: Random): Double = 1.0 - VARIANCE + random.nextDouble() * VARIANCE * 2
}
