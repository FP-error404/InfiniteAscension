package com.infiniteascension.core.domain.training

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.LevelCurve
import com.infiniteascension.core.domain.hero.PersonalityTrait

/** What the Training Room offers. A short drill is quick; sparring is easier on the body per point. */
enum class TrainingProgram(
    val title: String,
    val durationMs: Long,
    val experience: Long,
    val fatigue: Int,
    val stress: Int
) {
    DRILL("Drill", 60_000L, 12L, 15, 0),
    SPARRING("Sparring", 300_000L, 45L, 35, 5)
}

/** One Hero's running session, timed by the wall clock so it also passes while the app is closed. */
data class TrainingSession(
    val heroId: HeroId,
    val program: TrainingProgram,
    val startedAtEpochMs: Long,
    val endsAtEpochMs: Long
) {
    init {
        require(endsAtEpochMs > startedAtEpochMs) { "A session must take some time" }
    }

    fun isFinished(now: Long): Boolean = now >= endsAtEpochMs

    fun remainingMs(now: Long): Long = (endsAtEpochMs - now).coerceAtLeast(0L)

    fun progress(now: Long): Float =
        ((now - startedAtEpochMs).toFloat() / (endsAtEpochMs - startedAtEpochMs)).coerceIn(0f, 1f)

    /** How long both sessions ran side by side. */
    fun overlapMs(other: TrainingSession): Long =
        (minOf(endsAtEpochMs, other.endsAtEpochMs) - maxOf(startedAtEpochMs, other.startedAtEpochMs))
            .coerceAtLeast(0L)
}

/** Why a Hero may not start training. */
enum class TrainingBlock {
    DEAD, CRITICAL, ON_EXPEDITION, INJURED, ALREADY_TRAINING, RESTING, TOO_STRESSED, TOO_TIRED, MAX_LEVEL
}

fun trainingFatigue(program: TrainingProgram, traits: Set<PersonalityTrait>): Int {
    fun extra(trait: PersonalityTrait, amount: Int) = if (trait in traits) amount else 0
    return program.fatigue +
        extra(PersonalityTrait.IMPULSIVE, 5) + extra(PersonalityTrait.AMBITIOUS, 3) -
        extra(PersonalityTrait.DISCIPLINED, 3) - extra(PersonalityTrait.CAUTIOUS, 3)
}

fun trainingExperience(program: TrainingProgram, traits: Set<PersonalityTrait>, stress: Int): Long {
    var percent = 100L
    if (PersonalityTrait.DISCIPLINED in traits) percent += 15
    if (PersonalityTrait.AMBITIOUS in traits) percent += 25
    if (stress >= ConditionRules.HIGH_STRESS) percent -= 25
    return program.experience * percent / 100
}

/** Null when the Hero may start [program] now. */
fun Hero.trainingBlock(program: TrainingProgram): TrainingBlock? = when {
    lifeState == HeroLifeState.DEAD -> TrainingBlock.DEAD
    lifeState == HeroLifeState.CRITICAL -> TrainingBlock.CRITICAL
    activityState == HeroActivityState.EXPEDITION -> TrainingBlock.ON_EXPEDITION
    lifeState == HeroLifeState.INJURED -> TrainingBlock.INJURED
    activityState == HeroActivityState.TRAINING -> TrainingBlock.ALREADY_TRAINING
    activityState == HeroActivityState.RESTING -> TrainingBlock.RESTING
    condition.stress >= ConditionRules.BREAKING_STRESS -> TrainingBlock.TOO_STRESSED
    condition.fatigue >= ConditionRules.SPENT_FATIGUE ||
        condition.fatigue + trainingFatigue(program, identity.personalityTraits) > 100 -> TrainingBlock.TOO_TIRED
    progression.level >= LevelCurve.MAX_LEVEL -> TrainingBlock.MAX_LEVEL
    else -> null
}
