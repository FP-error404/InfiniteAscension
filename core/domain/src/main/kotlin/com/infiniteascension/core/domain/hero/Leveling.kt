package com.infiniteascension.core.domain.hero

import kotlin.math.pow
import kotlin.math.roundToLong

/** [HeroProgression.experience] counts towards the next level and restarts on a level up. */
object LevelCurve {
    const val MAX_LEVEL = 30
    private const val FIRST_STEP = 50.0

    /** Experience needed to leave [level]; 0 at the level cap. */
    fun experienceToNext(level: Int): Long {
        require(level >= 1) { "Level must be at least 1" }
        return if (level >= MAX_LEVEL) 0L else (FIRST_STEP * level.toDouble().pow(1.5)).roundToLong()
    }
}

data class ExperienceResult(
    val hero: Hero,
    val levelsGained: Int,
    val maxHpGained: Int,
    val statsGained: HeroStats
)

/** Adds experience, applying every level up it pays for. Experience past the cap is dropped. */
fun Hero.gainExperience(amount: Long): ExperienceResult {
    require(amount >= 0L) { "Experience cannot be negative" }
    require(lifeState != HeroLifeState.DEAD) { "A DEAD Hero gains no experience" }

    val profile = ClassProfile.of(identity.classType)
    var level = progression.level
    var experience = Math.addExact(progression.experience, amount)
    while (level < LevelCurve.MAX_LEVEL && experience >= LevelCurve.experienceToNext(level)) {
        experience -= LevelCurve.experienceToNext(level)
        level++
    }
    if (level >= LevelCurve.MAX_LEVEL) experience = 0L

    val levels = (level - progression.level).coerceAtLeast(0)
    val hpGain = profile.hpPerLevel * levels
    val statGain = HeroStats(
        profile.growth.attack * levels, profile.growth.defense * levels, profile.growth.speed * levels
    )
    val grown = copy(
        progression = progression.copy(level = level, experience = experience),
        condition = condition.copy(
            maxHp = condition.maxHp + hpGain,
            currentHp = if (condition.currentHp == 0) 0 else condition.currentHp + hpGain
        ),
        stats = stats + statGain
    )
    return ExperienceResult(grown, levels, hpGain, statGain)
}
