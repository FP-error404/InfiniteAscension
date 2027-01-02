package com.infiniteascension.core.domain.life

import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.PersonalityTrait

/** How personality traits bias what an idle Hero chooses to do. */
data class Temperament(
    val idle: Int,
    val look: Int,
    val walk: Int,
    val facility: Int,
    val company: Int,
    val pauseFactor: Float,
    val stayFactor: Float,
    val destinations: Map<HeroLocation, Int>
) {
    fun appeal(location: HeroLocation): Int = destinations[location] ?: 1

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
