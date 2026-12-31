package com.infiniteascension.core.application.player

import com.infiniteascension.core.domain.player.MovementState
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.world.CollisionWorld

/**
 * The player character's time in the base: movement plus the rule for when the position is
 * written. [persist] is called when a walk ends, on [pause], on [save] and every
 * [AUTOSAVE_SECONDS] of a long walk, and only when something actually changed. What is
 * persisted is always IDLE.
 *
 * Not thread safe: use from the main thread.
 */
class PlayerSession(
    collision: CollisionWorld,
    restored: PlayerBaseState,
    private val persist: (PlayerBaseState) -> Unit
) {
    private val controller = PlayerMovementController(collision, restored)
    private var saved = standing()
    private var nextAutosave = AUTOSAVE_SECONDS

    val x: Float get() = controller.renderX
    val y: Float get() = controller.renderY
    val facing get() = controller.facing
    val isWalking: Boolean get() = controller.isWalking
    val walkSeconds: Float get() = controller.walkSeconds

    /** Stick deflection, -1..1 per axis with y down. Ignored while paused. */
    fun steer(stickX: Float, stickY: Float) {
        if (controller.setStick(stickX, stickY)) walkEnded()
    }

    fun release() {
        if (controller.stop()) walkEnded()
    }

    fun onFrame(frameNanos: Long) {
        controller.onFrame(frameNanos)
        if (controller.walkSeconds >= nextAutosave) {
            nextAutosave += AUTOSAVE_SECONDS
            save()
        }
    }

    fun pause() {
        controller.pause()
        walkEnded()
    }

    fun resume() = controller.resume()

    fun save() {
        val now = standing()
        if (now == saved) return
        saved = now
        persist(now)
    }

    private fun walkEnded() {
        nextAutosave = AUTOSAVE_SECONDS
        save()
    }

    private fun standing() = controller.snapshot().copy(movement = MovementState.IDLE)

    companion object {
        const val AUTOSAVE_SECONDS = 2f
    }
}
