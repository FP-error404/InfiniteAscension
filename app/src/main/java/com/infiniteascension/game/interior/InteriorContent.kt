package com.infiniteascension.game.interior

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.game.world.InteriorDef
import com.infiniteascension.game.world.WorldHeroActor

/** Heroes physically in this room, in a stable order. Reads state, never changes it. */
fun heroesInside(type: RoomType, heroes: List<Hero>): List<Hero> {
    val here = HeroLocation.of(type)
    return heroes.filter { it.location == here }.sortedBy { it.id.value }
}

/** The Heroes listed in a room's side panel. The Lobby shows the whole roster. */
fun rosterFor(type: RoomType, heroes: List<Hero>): List<Hero> =
    if (type == RoomType.LOBBY) heroes else heroesInside(type, heroes)

/** Heroes beyond the number of spots are listed in the panel but not drawn. */
fun placeInside(type: RoomType, heroes: List<Hero>, interior: InteriorDef): List<WorldHeroActor> =
    heroesInside(type, heroes).zip(interior.heroSlots) { hero, spot ->
        WorldHeroActor(hero.id.value, spot)
    }
