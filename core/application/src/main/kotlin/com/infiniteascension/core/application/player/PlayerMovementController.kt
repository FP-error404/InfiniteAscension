package com.infiniteascension.core.application.player

import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.MovementState
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.MoveDirection

/**
 * Turns stick input into movement with a fixed timestep, so speed does not depend on the
 * rendering frame rate. The caller reports frames through [onFrame]; this class owns no
 * thread, coroutine, or callback, so nothing keeps running when the frames stop.
 *
 * Not thread safe: use from the main thread.
 */
class PlayerMovementController(
    private val collision: CollisionWorld,
    initial: PlayerBaseState,
    private val speed: Float = DEFAULT_SPEED
) {
    private var x: Float
    private var y: Float
    private var previousX: Float
    private var previousY: Float
    private var direction: MoveDirection? = null
    private var lastFrameNanos = NO_FRAME
    private var accumulator = 0.0

    var facing: FacingDirection = initial.facing
        private set

    var isPaused = false
        private set

    /** Seconds spent walking since the current walk began; drives the walk animation. */
    var walkSeconds = 0f
        private set

    init {
        require(speed > 0f) { "Speed must be positive" }
        val start = collision.nearestFree(initial.position)
        x = start.x
        y = start.y
        previousX = x
        previousY = y
    }

    val isWalking: Boolean get() = direction != null

    /** Position for drawing, interpolated between the last two simulation steps. */
    val renderX: Float get() = previousX + (x - previousX) * alpha()
    val renderY: Float get() = previousY + (y - previousY) * alpha()

    /**
     * Applies a stick vector (-1..1 per axis, y down). Input is ignored while paused.
     * Returns true when this call ended a walk, which is a good moment to persist.
     */
    fun setStick(stickX: Float, stickY: Float): Boolean {
        if (isPaused) return false
        val next = MoveDirection.fromStick(stickX, stickY)
        if (next == null) return stop()
        facing = next.facingFrom(facing)
        direction = next
        return false
    }

    /** Stops at the current simulated position. Returns true if the player was walking. */
    fun stop(): Boolean {
        val wasWalking = direction != null
        direction = null
        lastFrameNanos = NO_FRAME
        accumulator = 0.0
        walkSeconds = 0f
        previousX = x
        previousY = y
        return wasWalking
    }

    /** Stops and ignores input and frames until [resume]. */
    fun pause() {
        stop()
        isPaused = true
    }

    /** The player stays idle until new input arrives; time spent paused is never simulated. */
    fun resume() {
        isPaused = false
    }

    fun onFrame(frameNanos: Long) {
        val active = direction ?: return
        val last = lastFrameNanos
        lastFrameNanos = frameNanos
        if (last == NO_FRAME) return

        val elapsed = ((frameNanos - last) / 1_000_000_000.0).coerceIn(0.0, MAX_FRAME_SECONDS)
        accumulator += elapsed
        walkSeconds += elapsed.toFloat()
        val distance = speed * STEP_SECONDS.toFloat()
        while (accumulator >= STEP_SECONDS - STEP_TOLERANCE) {
            accumulator -= STEP_SECONDS
            previousX = x
            previousY = y
            x = collision.moveX(x, y, active.dx * distance)
            y = collision.moveY(x, y, active.dy * distance)
        }
    }

    fun snapshot(): PlayerBaseState = PlayerBaseState(
        position = WorldPosition(x, y),
        facing = facing,
        movement = if (isWalking) MovementState.WALKING else MovementState.IDLE
    )

    private fun alpha(): Float = (accumulator / STEP_SECONDS).toFloat().coerceIn(0f, 1f)

    companion object {
        /** World units per second; the visible world is 640 units wide. */
        const val DEFAULT_SPEED = 84f
        const val STEP_SECONDS = 1.0 / 60.0

        /** Longer gaps (a hitch or a debugger pause) are dropped, not replayed. */
        const val MAX_FRAME_SECONDS = 0.25
        private const val STEP_TOLERANCE = 1e-6
        private const val NO_FRAME = Long.MIN_VALUE
    }
}
