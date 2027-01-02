package com.infiniteascension.core.domain.relationship

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.PersonalityTrait

/** Two different Heroes in a fixed order, so a pair is only ever stored once. */
data class HeroPair(val first: HeroId, val second: HeroId) {
    init {
        require(first.value < second.value) { "A pair needs two different Heroes in order" }
    }

    fun other(id: HeroId): HeroId? = when (id) {
        first -> second
        second -> first
        else -> null
    }

    companion object {
        /** Rejects a Hero paired with themselves. */
        fun of(a: HeroId, b: HeroId): HeroPair {
            require(a != b) { "A Hero has no relationship with themselves" }
            return if (a.value < b.value) HeroPair(a, b) else HeroPair(b, a)
        }
    }
}

enum class RelationshipEvent { SHARED_TIME, TRAINED_TOGETHER, EXPEDITION_VICTORY, EXPEDITION_DEFEAT, EXPEDITION_RETREAT }

/** What two Heroes are to each other. Every value stays inside 0..100. */
data class Relationship(
    val pair: HeroPair,
    val friendship: Int = 0,
    val trust: Int = 0,
    val respect: Int = 0,
    val rivalry: Int = 0,
    /** When time in the same place last counted. */
    val lastSharedTimeAtEpochMs: Long? = null
) {
    init {
        require(listOf(friendship, trust, respect, rivalry).all { it in 0..100 }) {
            "Relationship values must be between 0 and 100"
        }
    }

    /** The relationship after [event]; [first] and [second] are the traits of the two Heroes. */
    fun after(event: RelationshipEvent, first: Set<PersonalityTrait>, second: Set<PersonalityTrait>): Relationship {
        val loyal = PersonalityTrait.LOYAL in first || PersonalityTrait.LOYAL in second
        val oneAmbitious = PersonalityTrait.AMBITIOUS in first || PersonalityTrait.AMBITIOUS in second
        val bothAmbitious = PersonalityTrait.AMBITIOUS in first && PersonalityTrait.AMBITIOUS in second
        var friends = 0
        var trusting = 0
        var respecting = 0
        var rivals = 0
        when (event) {
            RelationshipEvent.SHARED_TIME -> friends = 1
            RelationshipEvent.TRAINED_TOGETHER -> {
                friends = 2
                respecting = 2
                if (oneAmbitious) rivals = 3
            }
            RelationshipEvent.EXPEDITION_VICTORY -> {
                friends = 3
                trusting = 5
                respecting = 3
            }
            RelationshipEvent.EXPEDITION_DEFEAT -> {
                friends = 1
                trusting = -3
                rivals = 3
            }
            RelationshipEvent.EXPEDITION_RETREAT -> trusting = -1
        }
        if (loyal) trusting = if (trusting > 0) trusting + 1 else trusting / 2
        if (bothAmbitious && rivals > 0) rivals += 2
        fun moved(value: Int, by: Int) = (value + by).coerceIn(0, 100)
        return copy(
            friendship = moved(friendship, friends),
            trust = moved(trust, trusting),
            respect = moved(respect, respecting),
            rivalry = moved(rivalry, rivals)
        )
    }

    companion object {
        /** Time in the same place counts once per this long, however often it is looked at. */
        const val SHARED_TIME_COOLDOWN_MS = 10 * 60_000L
    }
}
