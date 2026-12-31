package com.infiniteascension.game.interior

/**
 * What is open over a room. Nothing is open on entering. While [modal] is true the open
 * panel owns the input and the player character does not move.
 */
data class InteriorUiState(
    val rosterOpen: Boolean = false,
    val dialog: HotspotKind? = null,
    val heroId: String? = null
) {
    val modal: Boolean get() = rosterOpen || dialog != null || heroId != null

    fun toggleRoster(): InteriorUiState =
        if (rosterOpen) InteriorUiState() else InteriorUiState(rosterOpen = true)

    fun close(): InteriorUiState = InteriorUiState()

    /** Opens a Hero over whatever is showing, so Back returns to it. */
    fun selectHero(id: String): InteriorUiState = copy(heroId = id)

    /** Ignored while something is open, so one target can never be opened twice. */
    fun interact(target: HotspotKind?): InteriorUiState = when {
        modal || target == null -> this
        target == HotspotKind.ROSTER_BOARD -> InteriorUiState(rosterOpen = true)
        else -> InteriorUiState(dialog = target)
    }

    /** One step back, or null when the next step is leaving the room. */
    fun back(): InteriorUiState? = when {
        heroId != null -> copy(heroId = null)
        modal -> InteriorUiState()
        else -> null
    }
}
