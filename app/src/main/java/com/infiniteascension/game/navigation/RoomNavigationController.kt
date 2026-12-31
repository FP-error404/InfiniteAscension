package com.infiniteascension.game.navigation

import com.infiniteascension.core.application.base.BuildingInteraction
import com.infiniteascension.core.application.base.BuildingInteractionHandler
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType

/**
 * Where the player is in the base: outside (optionally reading the status panel of a
 * closed building) or inside one interior. Never both.
 */
data class NavigationState(val interior: RoomType? = null, val inspected: RoomType? = null)

class RoomNavigationController(
    private val interactions: BuildingInteractionHandler = BuildingInteractionHandler()
) {
    /** A null [type] is a tap on open ground, which closes the status panel. */
    fun tap(state: NavigationState, type: RoomType?, rooms: List<Room>): NavigationState {
        if (state.interior != null) return state
        if (type == null) return NavigationState()
        return when (interactions.interact(type, rooms.firstOrNull { it.type == type })) {
            is BuildingInteraction.Enter -> NavigationState(interior = type)
            is BuildingInteraction.ShowStatus -> NavigationState(inspected = type)
        }
    }

    /** Leaves the interior or closes the panel. The world itself is left untouched. */
    fun back(): NavigationState = NavigationState()
}
