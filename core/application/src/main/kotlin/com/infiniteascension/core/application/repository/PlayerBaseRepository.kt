package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.player.PlayerBaseState

/** Persists where the player character stands. Separate from the Hero roster. */
interface PlayerBaseRepository {
    /** Null until a position has been saved. A restored state is always IDLE. */
    suspend fun load(): PlayerBaseState?
    suspend fun save(state: PlayerBaseState)
}
