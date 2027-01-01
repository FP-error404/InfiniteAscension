package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import kotlin.math.abs

/** [position] is the feet anchor in world units. */
data class WorldHeroActor(val heroId: String, val position: Point)

sealed interface WorldHitTarget {
    data class Building(val type: RoomType) : WorldHitTarget
    data class HeroTarget(val heroId: String) : WorldHitTarget
    data object None : WorldHitTarget
}

private val COLUMNS = listOf(0, -1, 1, -2, 2, -3, 3, -4, 4)
private val ROWS = listOf(0, 1, -1, 2)
private const val SPACING_X = 28
private const val SPACING_Y = 38

/** Two feet positions this close would draw one character on top of the other. */
internal fun crowds(a: Point, b: Point): Boolean = abs(a.x - b.x) < 24 && abs(a.y - b.y) <= 36

/** True when a building standing further forward would be drawn over a hero at [at]. */
private fun hiddenByBuilding(manifest: WorldManifest, at: Point): Boolean =
    manifest.buildings.any { building ->
        val sprite = manifest.sprite(building.asset)
        val left = building.pos.x - sprite.anchor.x
        val top = building.pos.y - sprite.anchor.y
        building.pos.y > at.y &&
            at.x - 12 < left + sprite.src.w && at.x + 12 > left &&
            at.y - 31 < top + sprite.src.h && at.y > top
    }

/**
 * Draws only the Heroes whose location is the base world. Deterministic: ordered by id, they
 * take the free spots of the plaza by the Lobby, then the other yards. Nobody is placed inside
 * an obstacle, behind a building, on the player spawn or on top of another Hero; Heroes beyond
 * the room available are only listed in the roster.
 */
fun placeHeroes(heroes: List<Hero>, manifest: WorldManifest): List<WorldHeroActor> {
    val collision = WorldCollisionData.create(manifest)
    fun below(type: RoomType) = manifest.buildings.first { it.type == type }.pos.let { Point(it.x, it.y + 24) }
    val zones = listOf(manifest.hero.pos, below(RoomType.TRAINING), below(RoomType.RECREATION))
    val spots = zones.asSequence()
        .flatMap { zone ->
            ROWS.asSequence().flatMap { row ->
                COLUMNS.asSequence().map { Point(zone.x + it * SPACING_X, zone.y + row * SPACING_Y) }
            }
        }
        .filter { collision.isFree(it.x.toFloat(), it.y.toFloat()) }
        .filterNot { hiddenByBuilding(manifest, it) || crowds(it, manifest.playerSpawn) }
        .iterator()
    val taken = mutableListOf<Point>()
    return heroes.filter { it.location == HeroLocation.BASE_WORLD }.sortedBy { it.id.value }.mapNotNull { hero ->
        var spot: Point? = null
        while (spot == null && spots.hasNext()) {
            val candidate = spots.next()
            if (taken.none { crowds(it, candidate) }) spot = candidate
        }
        spot?.let {
            taken += it
            WorldHeroActor(hero.id.value, it)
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
