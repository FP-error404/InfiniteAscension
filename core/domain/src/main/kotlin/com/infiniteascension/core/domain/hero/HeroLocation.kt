package com.infiniteascension.core.domain.hero

import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType

/**
 * Where a Hero physically is: exactly one place at a time. It is separate from
 * [HeroActivityState], which says what the Hero is doing. Scenes are drawn from this only.
 */
enum class HeroLocation(val room: RoomType?) {
    BASE_WORLD(null),
    LOBBY(RoomType.LOBBY),
    TRAINING_ROOM(RoomType.TRAINING),
    RECREATION_ROOM(RoomType.RECREATION),
    SYNTHESIS_ROOM(RoomType.SYNTHESIS),
    BLACKSMITH_ROOM(RoomType.BLACKSMITH),
    SUMMONING_ROOM(RoomType.SUMMONING),
    EXPEDITION(null),

    /** Reserved for DEAD Heroes. */
    NONE(null);

    val isAtBase: Boolean get() = this != EXPEDITION && this != NONE

    companion object {
        fun of(room: RoomType): HeroLocation = entries.first { it.room == room }

        /** Where a Hero in this state belongs when nothing more specific was chosen. */
        fun defaultFor(lifeState: HeroLifeState, activity: HeroActivityState): HeroLocation = when {
            lifeState == HeroLifeState.DEAD -> NONE
            activity == HeroActivityState.EXPEDITION -> EXPEDITION
            activity == HeroActivityState.TRAINING -> TRAINING_ROOM
            activity == HeroActivityState.RESTING -> RECREATION_ROOM
            else -> LOBBY
        }
    }
}

/** A Hero can stand in a room that is in use; UPGRADING rooms keep their occupants. */
fun Room.isOpenToHeroes(): Boolean = status == RoomStatus.ACTIVE || status == RoomStatus.UPGRADING

/** An injured Hero rests in the Recreation Room once it is open, and in the Lobby until then. */
fun restingLocation(rooms: List<Room>): HeroLocation =
    if (rooms.any { it.type == RoomType.RECREATION && it.isOpenToHeroes() }) {
        HeroLocation.RECREATION_ROOM
    } else {
        HeroLocation.LOBBY
    }
