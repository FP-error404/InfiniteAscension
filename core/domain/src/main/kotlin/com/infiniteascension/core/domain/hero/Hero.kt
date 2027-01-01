package com.infiniteascension.core.domain.hero

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.common.SkillId
import java.time.Instant

/** Presentation-independent gameplay classifications. */
enum class HeroRarity {
    COMMON,
    UNCOMMON,
    RARE,
    EPIC,
    LEGENDARY
}

enum class HeroClassType {
    TANK,
    WARRIOR,
    ASSASSIN,
    ARCHER,
    MAGE,
    HEALER
}

enum class PersonalityTrait {
    BRAVE,
    CAUTIOUS,
    DISCIPLINED,
    IMPULSIVE,
    LOYAL,
    AMBITIOUS
}

enum class HeroLifeState {
    ALIVE,
    INJURED,
    CRITICAL,
    DEAD
}

enum class HeroActivityState {
    AVAILABLE,
    TRAINING,
    RESTING,
    EXPEDITION,
    NONE
}

data class HeroIdentity(
    val id: HeroId,
    val templateId: HeroTemplateId,
    val name: String,
    val rarity: HeroRarity,
    val classType: HeroClassType,
    val personalityTraits: Set<PersonalityTrait> = emptySet()
) {
    init {
        require(name.isNotBlank()) { "Hero name must not be blank" }
    }
}

data class HeroProgression(
    val level: Int = 1,
    val experience: Long = 0L,
    val advancementRank: Int = 0,
    val skillLevels: Map<SkillId, Int> = emptyMap()
) {
    init {
        require(level >= 1) { "Hero level must be at least 1" }
        require(experience >= 0L) { "Experience cannot be negative" }
        require(advancementRank >= 0) { "Advancement rank cannot be negative" }
        require(skillLevels.values.all { it >= 1 }) { "Skill levels must be at least 1" }
    }
}

data class HeroCondition(
    val currentHp: Int,
    val maxHp: Int,
    val fatigue: Int = 0,
    val stress: Int = 0,
    val loyalty: Int = 100,
    val criticalDeadline: Instant? = null
) {
    init {
        require(maxHp > 0) { "Maximum HP must be positive" }
        require(currentHp in 0..maxHp) { "Current HP must be between 0 and max HP" }
        require(fatigue in 0..100) { "Fatigue must be between 0 and 100" }
        require(stress in 0..100) { "Stress must be between 0 and 100" }
        require(loyalty in 0..100) { "Loyalty must be between 0 and 100" }
    }
}

/**
 * Aggregate root for a Hero. Life state and activity state are deliberately separate.
 * A Hero can only enter CRITICAL while assigned to an expedition.
 */
data class Hero(
    val identity: HeroIdentity,
    val progression: HeroProgression,
    val condition: HeroCondition,
    val lifeState: HeroLifeState = HeroLifeState.ALIVE,
    val activityState: HeroActivityState = HeroActivityState.AVAILABLE,
    val stats: HeroStats = HeroStats.baseline(identity.classType, progression.level),
    val location: HeroLocation = HeroLocation.defaultFor(lifeState, activityState)
) {
    val id: HeroId get() = identity.id

    init {
        require((lifeState == HeroLifeState.DEAD) == (location == HeroLocation.NONE)) {
            "Only a DEAD Hero has no location"
        }
        require((activityState == HeroActivityState.EXPEDITION) == (location == HeroLocation.EXPEDITION)) {
            "A Hero is at the EXPEDITION location exactly while on an expedition"
        }
        when (lifeState) {
            HeroLifeState.ALIVE -> {
                require(condition.currentHp > 0) { "An ALIVE Hero must have HP above zero" }
                require(condition.criticalDeadline == null) { "An ALIVE Hero cannot have a critical deadline" }
                require(activityState != HeroActivityState.NONE) { "A living Hero cannot have NONE activity" }
            }
            HeroLifeState.INJURED -> {
                require(condition.currentHp > 0) { "An INJURED Hero must have HP above zero" }
                require(condition.criticalDeadline == null) { "An INJURED Hero cannot have a critical deadline" }
                require(activityState == HeroActivityState.EXPEDITION || activityState == HeroActivityState.RESTING) {
                    "An INJURED Hero must be in an expedition or resting"
                }
            }
            HeroLifeState.CRITICAL -> {
                require(condition.currentHp == 0) { "A CRITICAL Hero must have zero HP" }
                require(condition.criticalDeadline != null) { "A CRITICAL Hero requires a deadline" }
                require(activityState == HeroActivityState.EXPEDITION) {
                    "A CRITICAL Hero must belong to an expedition until rescued or resolved"
                }
            }
            HeroLifeState.DEAD -> {
                require(condition.currentHp == 0) { "A DEAD Hero must have zero HP" }
                require(condition.criticalDeadline == null) { "A DEAD Hero cannot retain a critical deadline" }
                require(activityState == HeroActivityState.NONE) { "A DEAD Hero must have NONE activity" }
            }
        }
    }

    /** Marks an expedition Hero as injured without making the Hero available for other work. */
    fun markInjured(remainingHp: Int): Hero {
        require(lifeState == HeroLifeState.ALIVE) { "Only an ALIVE Hero can become INJURED" }
        require(activityState == HeroActivityState.EXPEDITION) { "Only an expedition Hero can be injured by expedition combat" }
        require(remainingHp in 1..condition.maxHp) { "Injured HP must be between 1 and max HP" }

        return copy(
            lifeState = HeroLifeState.INJURED,
            condition = condition.copy(currentHp = remainingHp)
        )
    }

    /** Marks an expedition Hero as CRITICAL and starts the absolute UTC deadline. */
    fun markCritical(deadline: Instant): Hero {
        require(lifeState == HeroLifeState.ALIVE || lifeState == HeroLifeState.INJURED) {
            "Only an ALIVE or INJURED Hero can become CRITICAL"
        }
        require(activityState == HeroActivityState.EXPEDITION) {
            "Only an expedition Hero can become CRITICAL"
        }

        return copy(
            lifeState = HeroLifeState.CRITICAL,
            condition = condition.copy(currentHp = 0, criticalDeadline = deadline)
        )
    }

    /**
     * Rescues a CRITICAL Hero before the deadline. The rescued Hero returns to the base
     * in RESTING state and remains INJURED until a separate recovery rule is applied.
     */
    fun rescueFromCritical(rescuedAt: Instant, restoredHp: Int): Hero {
        require(lifeState == HeroLifeState.CRITICAL) { "Only a CRITICAL Hero can be rescued" }
        val deadline = requireNotNull(condition.criticalDeadline)
        require(rescuedAt.isBefore(deadline)) { "Critical deadline has already expired" }
        require(restoredHp in 1..condition.maxHp) { "Restored HP must be between 1 and max HP" }

        return copy(
            lifeState = HeroLifeState.INJURED,
            activityState = HeroActivityState.RESTING,
            location = HeroLocation.RECREATION_ROOM,
            condition = condition.copy(
                currentHp = restoredHp,
                criticalDeadline = null
            )
        )
    }

    /** Resolves the absolute deadline. Calling this repeatedly is safe and deterministic. */
    fun resolveCriticalDeadline(now: Instant): Hero {
        if (lifeState != HeroLifeState.CRITICAL) return this
        val deadline = requireNotNull(condition.criticalDeadline)
        if (now.isBefore(deadline)) return this

        return copy(
            lifeState = HeroLifeState.DEAD,
            activityState = HeroActivityState.NONE,
            location = HeroLocation.NONE,
            condition = condition.copy(currentHp = 0, criticalDeadline = null)
        )
    }

    /** A Hero that survived an expedition comes home fully rested and available. */
    fun returnFromExpedition(): Hero {
        require(lifeState == HeroLifeState.ALIVE) { "Only an ALIVE Hero returns unhurt" }
        require(activityState == HeroActivityState.EXPEDITION) { "Only an expedition Hero can return" }
        return copy(
            activityState = HeroActivityState.AVAILABLE,
            location = HeroLocation.LOBBY,
            condition = condition.copy(currentHp = condition.maxHp)
        )
    }

    /** Ends a finished recovery: an INJURED Hero who rested is healthy and available again. */
    fun recover(): Hero {
        require(lifeState == HeroLifeState.INJURED) { "Only an INJURED Hero can recover" }
        require(activityState == HeroActivityState.RESTING) { "A Hero recovers only while resting" }
        return copy(
            lifeState = HeroLifeState.ALIVE,
            activityState = HeroActivityState.AVAILABLE,
            location = HeroLocation.LOBBY,
            condition = condition.copy(currentHp = condition.maxHp)
        )
    }

    /** Assigns a living Hero to an activity while enforcing life-state restrictions. */
    fun startActivity(
        activity: HeroActivityState,
        at: HeroLocation = HeroLocation.defaultFor(lifeState, activity)
    ): Hero {
        require(activity != HeroActivityState.NONE) { "NONE is reserved for DEAD Heroes" }
        when (lifeState) {
            HeroLifeState.ALIVE -> Unit
            HeroLifeState.INJURED -> require(activity == HeroActivityState.RESTING) {
                "An INJURED Hero can only be assigned to RESTING"
            }
            HeroLifeState.CRITICAL -> throw IllegalStateException("A CRITICAL Hero cannot start another activity")
            HeroLifeState.DEAD -> throw IllegalStateException("A DEAD Hero cannot start an activity")
        }
        return copy(activityState = activity, location = at)
    }

    /**
     * Walks an idle Hero to another place in the base. A Hero who trains or rests stays with
     * that activity, and expeditions are entered and left through their own rules.
     */
    fun moveTo(destination: HeroLocation): Hero {
        require(activityState == HeroActivityState.AVAILABLE) { "Only an AVAILABLE Hero can be moved" }
        require(destination.isAtBase) { "A Hero can only be moved within the base" }
        return copy(location = destination)
    }
}
