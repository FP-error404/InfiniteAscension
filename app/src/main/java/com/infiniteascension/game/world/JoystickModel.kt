package com.infiniteascension.game.world

import kotlin.math.hypot

/** A stick deflection, each axis in -1..1 with y pointing down. */
data class StickVector(val x: Float, val y: Float) {
    companion object {
        val ZERO = StickVector(0f, 0f)
    }
}

/** Geometry of the virtual joystick in screen pixels. */
data class JoystickModel(val centerX: Float, val centerY: Float, val radius: Float) {
    init {
        require(radius > 0f) { "Joystick radius must be positive" }
    }

    /** Whether a new touch at this point grabs the stick. Slightly larger than the art. */
    fun captures(x: Float, y: Float): Boolean =
        hypot(x - centerX, y - centerY) <= radius * CAPTURE_SCALE

    /** Deflection for a finger that may have dragged well outside the base. */
    fun vector(x: Float, y: Float): StickVector {
        val dx = (x - centerX) / radius
        val dy = (y - centerY) / radius
        val length = hypot(dx, dy)
        return if (length <= 1f) StickVector(dx, dy) else StickVector(dx / length, dy / length)
    }

    private companion object {
        const val CAPTURE_SCALE = 1.15f
    }
}
