package com.infiniteascension.game.interior

import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.Hotspot
import com.infiniteascension.core.domain.world.WorldBox
import com.infiniteascension.game.world.Area
import com.infiniteascension.game.world.InteriorDef
import com.infiniteascension.game.world.WorldManifest

/** Turns a room's manifest data into the domain collision and interaction models. */
object InteriorWorld {
    fun collision(manifest: WorldManifest, interior: InteriorDef): CollisionWorld {
        val body = manifest.playerBody
        return CollisionWorld(
            bounds = box(interior.walkable),
            obstacles = interior.collision.map(::box),
            body = BodyShape(body.halfWidth.toFloat(), body.above.toFloat(), body.below.toFloat())
        )
    }

    /** Same order as [InteriorDef.hotspots]. */
    fun hotspots(interior: InteriorDef): List<Hotspot> =
        interior.hotspots.map { Hotspot(it.id, box(it.visual), box(it.zone)) }

    private fun box(area: Area) = WorldBox(
        area.x.toFloat(), area.y.toFloat(),
        (area.x + area.w).toFloat(), (area.y + area.h).toFloat()
    )
}
