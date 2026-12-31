package com.infiniteascension.game.world

/**
 * Keeps at most one frame callback in flight, so restarting a screen can never create a
 * second movement loop. [post] requests one frame; [cancel] withdraws that request.
 */
class FrameLoop(private val post: () -> Unit, private val cancel: () -> Unit) {
    var isRunning = false
        private set
    private var posted = false

    fun start() {
        isRunning = true
        schedule()
    }

    fun stop() {
        isRunning = false
        if (posted) {
            posted = false
            cancel()
        }
    }

    /** Call from the frame callback. [frame] returns false when no further frame is needed. */
    fun dispatch(frame: () -> Boolean) {
        posted = false
        if (!isRunning) return
        if (!frame()) stop()
        if (isRunning) schedule()
    }

    private fun schedule() {
        if (posted) return
        posted = true
        post()
    }
}
