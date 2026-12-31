package com.infiniteascension.game.world

import com.infiniteascension.core.domain.player.FacingDirection

/**
 * Sheet column of the player character. Walking follows the time spent walking, so a new
 * walk always starts on the same pose; standing follows the shared idle clock.
 */
fun PlayerSpriteDef.column(walking: Boolean, walkSeconds: Float, idleElapsedMs: Long): Int {
    if (walking) {
        val step = (walkSeconds * 1000f / walkFrameMs).toLong()
        return walkFirstColumn + step.mod(walkFrames.toLong()).toInt()
    }
    var time = idleElapsedMs.mod(idleDurationsMs.sum())
    var index = 0
    while (time >= idleDurationsMs[index]) {
        time -= idleDurationsMs[index]
        index++
    }
    return idleFirstColumn + index
}

fun PlayerSpriteDef.row(facing: FacingDirection): Int = rows.getValue(facing)
