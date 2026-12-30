package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState

/** [position] is the feet anchor in world units. */
data class WorldHeroActor(val heroId: String, val position: Point)

sealed interface WorldHitTarget {
    data class Building(val type: RoomType) : WorldHitTarget
    data class HeroTarget(val heroId: String) : WorldHitTarget
    data object None : WorldHitTarget
}

/** Deterministic: Heroes are ordered by id and fill a 5-column grid in their zone. */
fun placeHeroes(heroes: List<Hero>, manifest: WorldManifest): List<WorldHeroActor> {
    fun below(type: RoomType) = manifest.buildings.first { it.type == type }.pos.let { Point(it.x, it.y + 24) }
    return heroes
        .filter { it.lifeState != HeroLifeState.DEAD }
        .sortedBy { it.id.value }
        .groupBy { it.activityState }
        .flatMap { (activity, group) ->
            val zone = when (activity) {
                HeroActivityState.AVAILABLE -> manifest.hero.pos
                HeroActivityState.TRAINING -> below(RoomType.TRAINING)
                HeroActivityState.RESTING -> below(RoomType.RECREATION)
                HeroActivityState.EXPEDITION, HeroActivityState.NONE -> return@flatMap emptyList<WorldHeroActor>()
            }
            group.mapIndexed { i, hero ->
                val column = listOf(0, -1, 1, -2, 2)[i % 5]
                WorldHeroActor(hero.id.value, Point(zone.x + column * 28, zone.y + i / 5 * 38))
            }
        }
}

/** Heroes are tested first, front to back, matching how they are drawn over their zone. */
fun worldHit(manifest: WorldManifest, actors: List<WorldHeroActor>, x: Float, y: Float): WorldHitTarget {
    val hero = actors.sortedByDescending { it.position.y }.firstOrNull {
        x >= it.position.x - 12 && x < it.position.x + 12 && y >= it.position.y - 36 && y <= it.position.y
    }
    if (hero != null) return WorldHitTarget.HeroTarget(hero.heroId)
    return WorldScene.hitTest(manifest, x, y)?.let { WorldHitTarget.Building(it) } ?: WorldHitTarget.None
}
