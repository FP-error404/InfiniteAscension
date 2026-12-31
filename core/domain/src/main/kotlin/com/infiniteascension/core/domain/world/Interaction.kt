package com.infiniteascension.core.domain.world

import kotlin.math.hypot
import kotlin.math.max

/**
 * Something the player can interact with. [visual] is what gets highlighted and [zone] is
 * where the walker's feet must be. Neither of them is a collision shape.
 */
data class Hotspot(val id: String, val visual: WorldBox, val zone: WorldBox)

/**
 * The target for a walker standing at ([x], [y]): among the hotspots whose zone holds the
 * point, the one whose picture is nearest; ties go to the nearer centre, then the lower id.
 * Null when nothing is in reach. Allocates nothing, so it can run on every frame.
 */
fun nearestHotspot(x: Float, y: Float, hotspots: List<Hotspot>): Hotspot? {
    var best: Hotspot? = null
    var bestEdge = 0f
    var bestCentre = 0f
    for (i in hotspots.indices) {
        val spot = hotspots[i]
        val zone = spot.zone
        if (x < zone.left || x > zone.right || y < zone.top || y > zone.bottom) continue
        val box = spot.visual
        val edge = hypot(
            max(max(box.left - x, x - box.right), 0f),
            max(max(box.top - y, y - box.bottom), 0f)
        )
        val centre = hypot((box.left + box.right) / 2f - x, (box.top + box.bottom) / 2f - y)
        val current = best
        val better = current == null || edge < bestEdge ||
            (edge == bestEdge && (centre < bestCentre || (centre == bestCentre && spot.id < current.id)))
        if (better) {
            best = spot
            bestEdge = edge
            bestCentre = centre
        }
    }
    return best
}
