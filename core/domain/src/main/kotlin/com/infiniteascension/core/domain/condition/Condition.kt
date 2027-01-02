package com.infiniteascension.core.domain.condition

import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroCondition
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.HeroStats
import com.infiniteascension.core.domain.hero.PersonalityTrait
import com.infiniteascension.core.domain.training.TrainingProgram
import com.infiniteascension.core.domain.training.trainingFatigue

/** The thresholds at which fatigue and stress start to matter, and what they cost. */
object ConditionRules {
    const val TIRED_FATIGUE = 50
    const val EXHAUSTED_FATIGUE = 70

    /** At this point a Hero goes to bed without waiting for the player. */
    const val SPENT_FATIGUE = 90
    const val HIGH_STRESS = 70
    const val BREAKING_STRESS = 90
    const val REST_FATIGUE_RELIEF = 60
    const val REST_STRESS_RELIEF = 30

    /** Share of attack, defense and speed a Hero can still bring to a fight. */
    fun performancePercent(condition: HeroCondition): Int {
        val tired = when {
            condition.fatigue >= SPENT_FATIGUE -> 40
            condition.fatigue >= EXHAUSTED_FATIGUE -> 25
            condition.fatigue >= TIRED_FATIGUE -> 10
            else -> 0
        }
        val stressed = if (condition.stress >= HIGH_STRESS) 10 else 0
        return 100 - tired - stressed
    }

    fun fightingStats(stats: HeroStats, condition: HeroCondition): HeroStats {
        val percent = performancePercent(condition)
        fun scaled(value: Int) = (value * percent + 50) / 100
        return HeroStats(scaled(stats.attack), scaled(stats.defense), scaled(stats.speed))
    }
}

data class ConditionChange(val fatigue: Int = 0, val stress: Int = 0, val loyalty: Int = 0)

/** The only things that change fatigue, stress or loyalty. Nothing here happens by chance. */
sealed interface ConditionEvent {
    /** [hpLostPercent] says how close the fight came. */
    data class ExpeditionWon(val hpLostPercent: Int) : ConditionEvent
    data object ExpeditionLost : ConditionEvent
    data object ExpeditionRetreated : ConditionEvent
    data class TrainingCompleted(val program: TrainingProgram) : ConditionEvent
    /** Left early, with [elapsedPercent] of the session done. */
    data class TrainingStopped(val program: TrainingProgram, val elapsedPercent: Int) : ConditionEvent
    data object Rested : ConditionEvent
}

/** What [event] does to a Hero with these [traits]. */
fun conditionChange(event: ConditionEvent, traits: Set<PersonalityTrait>): ConditionChange {
    fun extra(trait: PersonalityTrait, amount: Int) = if (trait in traits) amount else 0

    /** BRAVE shrugs off half of a fright, CAUTIOUS takes a quarter more. */
    fun fright(base: Int): Int {
        var gain = base
        if (PersonalityTrait.BRAVE in traits) gain /= 2
        if (PersonalityTrait.CAUTIOUS in traits) gain = gain * 5 / 4
        return gain
    }

    /** LOYAL halves every loss of loyalty. */
    fun doubt(loss: Int) = if (PersonalityTrait.LOYAL in traits) -(loss / 2) else -loss

    return when (event) {
        is ConditionEvent.ExpeditionWon -> ConditionChange(
            fatigue = 20,
            stress = fright(5 + event.hpLostPercent.coerceIn(0, 100) / 10),
            loyalty = 2
        )
        ConditionEvent.ExpeditionLost -> ConditionChange(
            fatigue = 25,
            stress = fright(25 + extra(PersonalityTrait.AMBITIOUS, 10)),
            loyalty = doubt(5 + extra(PersonalityTrait.AMBITIOUS, 2))
        )
        ConditionEvent.ExpeditionRetreated ->
            ConditionChange(fatigue = 10, stress = fright(10), loyalty = doubt(2))
        is ConditionEvent.TrainingCompleted -> ConditionChange(
            fatigue = trainingFatigue(event.program, traits),
            stress = event.program.stress,
            loyalty = 1
        )
        is ConditionEvent.TrainingStopped -> ConditionChange(
            fatigue = trainingFatigue(event.program, traits) * event.elapsedPercent.coerceIn(0, 100) / 100
        )
        ConditionEvent.Rested -> ConditionChange(
            fatigue = -(ConditionRules.REST_FATIGUE_RELIEF + extra(PersonalityTrait.IMPULSIVE, 10)),
            stress = -(ConditionRules.REST_STRESS_RELIEF + extra(PersonalityTrait.CAUTIOUS, 10))
        )
    }
}

/** Applies [event], keeping every value inside 0..100. */
fun Hero.applyCondition(event: ConditionEvent): Hero {
    require(lifeState != HeroLifeState.DEAD) { "A DEAD Hero has no condition to change" }
    val change = conditionChange(event, identity.personalityTraits)
    return copy(
        condition = condition.copy(
            fatigue = (condition.fatigue + change.fatigue).coerceIn(0, 100),
            stress = (condition.stress + change.stress).coerceIn(0, 100),
            loyalty = (condition.loyalty + change.loyalty).coerceIn(0, 100)
        )
    )
}

/** True when resting would do something for this Hero and nothing else keeps them busy. */
val Hero.canStartRest: Boolean
    get() = when (lifeState) {
        HeroLifeState.INJURED -> activityState == HeroActivityState.RESTING
        HeroLifeState.ALIVE ->
            (activityState == HeroActivityState.AVAILABLE || activityState == HeroActivityState.RESTING) &&
                (condition.fatigue > 0 || condition.stress > 0)
        HeroLifeState.CRITICAL, HeroLifeState.DEAD -> false
    }

/** Ends a finished rest: an injured Hero is healed, and anyone who rested is fresher. */
fun Hero.finishRest(): Hero {
    require(activityState == HeroActivityState.RESTING) { "Only a resting Hero can finish resting" }
    val up = if (lifeState == HeroLifeState.INJURED) {
        recover()
    } else {
        startActivity(HeroActivityState.AVAILABLE, HeroLocation.LOBBY)
    }
    return up.applyCondition(ConditionEvent.Rested)
}
