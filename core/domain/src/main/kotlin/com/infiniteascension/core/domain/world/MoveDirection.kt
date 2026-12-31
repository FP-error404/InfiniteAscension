package com.infiniteascension.core.domain.world

import com.infiniteascension.core.domain.player.FacingDirection
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val DIAGONAL = 0.70710677f

/**
 * The eight movement directions, listed clockwise from the positive x axis.
 * [dx] and [dy] form a unit vector, so diagonal movement is not faster.
 */
enum class MoveDirection(val dx: Float, val dy: Float) {
    RIGHT(1f, 0f),
    DOWN_RIGHT(DIAGONAL, DIAGONAL),
    DOWN(0f, 1f),
    DOWN_LEFT(-DIAGONAL, DIAGONAL),
    LEFT(-1f, 0f),
    UP_LEFT(-DIAGONAL, -DIAGONAL),
    UP(0f, -1f),
    UP_RIGHT(DIAGONAL, -DIAGONAL);

    /**
     * The sprite has four facings. A diagonal keeps the current facing when that is one
     * of its two components (no flicker while steering) and otherwise faces sideways.
     */
    fun facingFrom(current: FacingDirection): FacingDirection {
        val horizontal = when {
            dx > 0f -> FacingDirection.RIGHT
            dx < 0f -> FacingDirection.LEFT
            else -> null
        }
        val vertical = when {
            dy > 0f -> FacingDirection.DOWN
            dy < 0f -> FacingDirection.UP
            else -> null
        }
        return if (current == horizontal || current == vertical) current
        else requireNotNull(horizontal ?: vertical)
    }

    companion object {
        const val DEFAULT_DEAD_ZONE = 0.25f

        /** Maps a stick vector (-1..1 per axis, y down) to a direction; null inside the dead zone. */
        fun fromStick(x: Float, y: Float, deadZone: Float = DEFAULT_DEAD_ZONE): MoveDirection? {
            if (!x.isFinite() || !y.isFinite() || hypot(x, y) <= deadZone) return null
            val octant = (atan2(y, x) / (PI.toFloat() / 4f)).roundToInt()
            return entries[Math.floorMod(octant, entries.size)]
        }
    }
}
