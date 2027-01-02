package com.infiniteascension.core.domain.world

import com.infiniteascension.core.domain.player.WorldPosition
import kotlin.math.abs

/** Axis aligned box in world units. */
data class WorldBox(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    init { require(right > left && bottom > top) { "A box needs a positive size" } }

    fun overlaps(other: WorldBox): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}

/** The walker's footprint around its feet anchor. */
data class BodyShape(val halfWidth: Float, val above: Float, val below: Float) {
    init {
        require(halfWidth >= 0f && above >= 0f && below >= 0f) { "Body extents cannot be negative" }
    }
}

/**
 * Static collision data. Obstacles are grown by the body shape once, so the walker can be
 * treated as a point afterwards. Touching an edge is allowed, entering is not.
 *
 * [moveX] and [moveY] are swept, so no step length can tunnel through an obstacle, and
 * resolving the axes separately makes the walker slide along walls.
 */
class CollisionWorld(
    bounds: WorldBox,
    obstacles: List<WorldBox>,
    body: BodyShape
) {
    private val minX = bounds.left + body.halfWidth
    private val maxX = bounds.right - body.halfWidth
    private val minY = bounds.top + body.above
    private val maxY = bounds.bottom - body.below

    private val blocked: Array<WorldBox> = obstacles.map {
        WorldBox(
            it.left - body.halfWidth,
            it.top - body.below,
            it.right + body.halfWidth,
            it.bottom + body.above
        )
    }.toTypedArray()

    init {
        require(maxX >= minX && maxY >= minY) { "The body does not fit inside the world bounds" }
    }

    fun isFree(x: Float, y: Float): Boolean {
        if (x < minX || x > maxX || y < minY || y > maxY) return false
        for (box in blocked) {
            if (x > box.left && x < box.right && y > box.top && y < box.bottom) return false
        }
        return true
    }

    /** True when the straight walk between two points never enters an obstacle. */
    fun isClear(from: WorldPosition, to: WorldPosition): Boolean {
        if (!isFree(from.x, from.y) || !isFree(to.x, to.y)) return false
        val dx = to.x - from.x
        val dy = to.y - from.y
        for (box in blocked) {
            var enter = 0f
            var leave = 1f
            if (dx == 0f) {
                if (from.x <= box.left || from.x >= box.right) continue
            } else {
                val a = (box.left - from.x) / dx
                val b = (box.right - from.x) / dx
                enter = maxOf(enter, minOf(a, b))
                leave = minOf(leave, maxOf(a, b))
            }
            if (dy == 0f) {
                if (from.y <= box.top || from.y >= box.bottom) continue
            } else {
                val a = (box.top - from.y) / dy
                val b = (box.bottom - from.y) / dy
                enter = maxOf(enter, minOf(a, b))
                leave = minOf(leave, maxOf(a, b))
            }
            if (enter < leave) return false
        }
        return true
    }

    /** New x after moving horizontally by [dx] from a free position. */
    fun moveX(x: Float, y: Float, dx: Float): Float {
        var target = (x + dx).coerceIn(minX, maxX)
        for (box in blocked) {
            if (y <= box.top || y >= box.bottom) continue
            if (dx > 0f && x <= box.left && target > box.left) target = box.left
            if (dx < 0f && x >= box.right && target < box.right) target = box.right
        }
        return target
    }

    /** New y after moving vertically by [dy] from a free position. */
    fun moveY(x: Float, y: Float, dy: Float): Float {
        var target = (y + dy).coerceIn(minY, maxY)
        for (box in blocked) {
            if (x <= box.left || x >= box.right) continue
            if (dy > 0f && y <= box.top && target > box.top) target = box.top
            if (dy < 0f && y >= box.bottom && target < box.bottom) target = box.bottom
        }
        return target
    }

    /**
     * The given position, or the closest free one. Used when a saved position no longer
     * fits the collision data, so the player is never stuck inside an object.
     */
    fun nearestFree(position: WorldPosition): WorldPosition {
        val x = position.x.coerceIn(minX, maxX)
        val y = position.y.coerceIn(minY, maxY)
        if (isFree(x, y)) return WorldPosition(x, y)

        val limit = (maxOf(maxX - minX, maxY - minY) / SEARCH_STEP).toInt() + 1
        for (ring in 1..limit) {
            var best: WorldPosition? = null
            var bestDistance = Float.MAX_VALUE
            for (i in -ring..ring) {
                for (j in -ring..ring) {
                    if (maxOf(abs(i), abs(j)) != ring) continue
                    val cx = x + i * SEARCH_STEP
                    val cy = y + j * SEARCH_STEP
                    val distance = (cx - x) * (cx - x) + (cy - y) * (cy - y)
                    if (distance < bestDistance && isFree(cx, cy)) {
                        best = WorldPosition(cx, cy)
                        bestDistance = distance
                    }
                }
            }
            if (best != null) return best
        }
        error("The collision world has no free position")
    }

    private companion object {
        const val SEARCH_STEP = 2f
    }
}
