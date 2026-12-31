package com.infiniteascension.core.domain.player

/** Feet position of the player character in world units (origin top-left, y grows downwards). */
data class WorldPosition(val x: Float, val y: Float) {
    init { require(x.isFinite() && y.isFinite()) { "World position must be finite" } }
}

enum class FacingDirection { UP, DOWN, LEFT, RIGHT }

enum class MovementState { IDLE, WALKING }

/**
 * Where the player character (MC) stands in the base world. The MC is not a Hero:
 * nothing here reads or changes the roster or any HeroActivityState.
 */
data class PlayerBaseState(
    val position: WorldPosition,
    val facing: FacingDirection = FacingDirection.DOWN,
    val movement: MovementState = MovementState.IDLE
)
