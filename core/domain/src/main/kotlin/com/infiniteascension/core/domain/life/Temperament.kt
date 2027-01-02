package com.infiniteascension.core.domain.life

import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.PersonalityTrait

/** How personality, and then condition, bias what an idle Hero chooses to do. */
data class Temperament(
    val idle: Int,
    val look: Int,
    val walk: Int,
    val facility: Int,
    val company: Int,
    val pauseFactor: Float,
    val stayFactor: Float,
    val destinations: Map<HeroLocation, Int>,
    /** Share of the normal walking speed. */
    val pace: Float = 1f
) {
    fun appeal(location: HeroLocation): Int = destinations[location] ?: 1

    /** A stressed Hero withdraws and seeks quiet; a tired or hurt one also walks slowly. */
    fun under(hero: Hero): Temperament {
        var result = this
        if (hero.condition.stress >= ConditionRules.HIGH_STRESS) {
            val quiet = destinations.toMutableMap()
            quiet[HeroLocation.RECREATION_ROOM] = appeal(HeroLocation.RECREATION_ROOM) + 4
            quiet[HeroLocation.LOBBY] = appeal(HeroLocation.LOBBY) + 2
            result = result.copy(
                idle = result.idle + 3,
                look = result.look + 2,
                walk = (result.walk - 2).coerceAtLeast(1),
                company = (result.company - 2).coerceAtLeast(0),
                facility = (result.facility - 1).coerceAtLeast(0),
                stayFactor = result.stayFactor * 1.5f,
                destinations = quiet
            )
        }
        if (hero.condition.fatigue >= ConditionRules.TIRED_FATIGUE || hero.lifeState == HeroLifeState.INJURED) {
            result = result.copy(
                idle = result.idle + 2,
                walk = (result.walk - 1).coerceAtLeast(1),
                pace = 0.7f
            )
        }
        return result
    }

    companion object {
        fun of(traits: Set<PersonalityTrait>): Temperament {
            var idle = 3
            var look = 2
            var walk = 4
            var facility = 2
            var company = 0
            var pause = 1f
            var stay = 1f
            val places = mutableMapOf(HeroLocation.BASE_WORLD to 3, HeroLocation.LOBBY to 3)
            fun draw(location: HeroLocation, amount: Int) {
                places[location] = (places[location] ?: 1) + amount
            }
            for (trait in traits.sorted()) {
                when (trait) {
                    PersonalityTrait.BRAVE -> {
                        walk += 2
                        draw(HeroLocation.BASE_WORLD, 3)
                    }
                    PersonalityTrait.CAUTIOUS -> {
                        look += 3
                        walk -= 1
                        stay *= 1.5f
                        draw(HeroLocation.LOBBY, 3)
                    }
                    PersonalityTrait.DISCIPLINED -> {
                        pause *= 1.4f
                        facility += 1
                        draw(HeroLocation.TRAINING_ROOM, 3)
                    }
                    PersonalityTrait.IMPULSIVE -> {
                        idle -= 2
                        walk += 2
                        pause *= 0.6f
                        stay *= 0.5f
                    }
                    PersonalityTrait.LOYAL -> {
                        company += 4
                        draw(HeroLocation.LOBBY, 1)
                    }
                    PersonalityTrait.AMBITIOUS -> {
                        facility += 3
                        draw(HeroLocation.TRAINING_ROOM, 4)
                        draw(HeroLocation.BLACKSMITH_ROOM, 2)
                    }
                }
            }
            return Temperament(idle, look, walk, facility, company, pause, stay, places)
        }
    }
}
