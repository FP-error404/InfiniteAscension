package com.infiniteascension.core.application.player

import com.infiniteascension.core.application.repository.PlayerBaseRepository
import com.infiniteascension.core.domain.player.PlayerBaseState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Single ordered writer for the player position. [submit] never blocks; if writes fall
 * behind, only the newest state is kept. Give it a scope that outlives screens so a save
 * requested while leaving still completes.
 */
class PlayerStateSaver(
    private val repository: PlayerBaseRepository,
    scope: CoroutineScope,
    private val onError: (Throwable) -> Unit = {}
) {
    private val pending = Channel<PlayerBaseState>(Channel.CONFLATED)

    private val writer = scope.launch {
        for (state in pending) {
            try {
                repository.save(state)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                onError(failure)
            }
        }
    }

    fun submit(state: PlayerBaseState) {
        pending.trySend(state)
    }

    /** Writes anything still pending, then stops accepting states. */
    suspend fun close() {
        pending.close()
        writer.join()
    }
}
