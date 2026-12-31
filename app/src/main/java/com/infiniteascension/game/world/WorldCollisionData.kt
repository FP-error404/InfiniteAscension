package com.infiniteascension.game.world

import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.WorldBox

/** Turns the manifest's ground footprints into the domain collision model. */
object WorldCollisionData {
    fun obstacles(manifest: WorldManifest): List<WorldBox> {
        val buildings = manifest.buildings.flatMap { building ->
            building.collision.map { boxAt(building.pos, it) }
        }
        val footprints = manifest.propCollision.associateBy { it.asset to it.frame }
        val props = manifest.props.mapNotNull { prop ->
            footprints[prop.asset to prop.frame]?.let { boxAt(prop.pos, it.box) }
        }
        // Most of the forest lies outside the walkable area and can never be reached.
        val reach = manifest.playerBody.let { maxOf(it.halfWidth, it.above, it.below) }.toFloat()
        val area = manifest.walkable
        val relevant = WorldBox(
            area.x - reach, area.y - reach, area.x + area.w + reach, area.y + area.h + reach
        )
        return (buildings + props).filter { it.overlaps(relevant) }
    }

    fun create(manifest: WorldManifest): CollisionWorld {
        val area = manifest.walkable
        val body = manifest.playerBody
        return CollisionWorld(
            bounds = WorldBox(
                area.x.toFloat(), area.y.toFloat(),
                (area.x + area.w).toFloat(), (area.y + area.h).toFloat()
            ),
            obstacles = obstacles(manifest),
            body = BodyShape(body.halfWidth.toFloat(), body.above.toFloat(), body.below.toFloat())
        )
    }

    private fun boxAt(pos: Point, box: Area) = WorldBox(
        (pos.x + box.x).toFloat(),
        (pos.y + box.y).toFloat(),
        (pos.x + box.x + box.w).toFloat(),
        (pos.y + box.y + box.h).toFloat()
    )
}
