package com.infiniteascension.core.application.player

import com.infiniteascension.core.application.repository.InteriorPositionRepository
import com.infiniteascension.core.application.repository.PlayerBaseRepository
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.CollisionWorld
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope

/**
 * Opens a [PlayerSession] for a room and writes its position. Every room has its own ordered
 * writer, so a save for one room can never replace a pending save for another. Give it a
 * scope that outlives screens.
 *
 * Not thread safe: use from the main thread.
 */
class InteriorPositionStore(
    private val repository: InteriorPositionRepository,
    scope: CoroutineScope,
    private val onError: (Throwable) -> Unit = {}
) {
    /** The last submitted state, so re-entering a room never reads a write still in flight. */
    private val latest = HashMap<RoomType, PlayerBaseState>()

    private val savers: Map<RoomType, PlayerStateSaver> = RoomType.entries.associateWith { room ->
        PlayerStateSaver(RoomSlot(room), scope, onError)
    }

    /** The player enters facing into the room when nothing has been saved for it. */
    suspend fun open(room: RoomType, collision: CollisionWorld, spawn: WorldPosition): PlayerSession {
        val restored = latest[room] ?: read(room)
        val start = restored ?: PlayerBaseState(spawn, FacingDirection.UP)
        return PlayerSession(collision, start) { state -> submit(room, state) }
    }

    /** Writes anything still pending, then stops accepting states. */
    suspend fun close() {
        savers.values.forEach { it.close() }
    }

    private fun submit(room: RoomType, state: PlayerBaseState) {
        latest[room] = state
        savers.getValue(room).submit(state)
    }

    private suspend fun read(room: RoomType): PlayerBaseState? =
        try {
            repository.load(room)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            onError(failure)
            null
        }

    private inner class RoomSlot(private val room: RoomType) : PlayerBaseRepository {
        override suspend fun load(): PlayerBaseState? = repository.load(room)
        override suspend fun save(state: PlayerBaseState) = repository.save(room, state)
    }
}
