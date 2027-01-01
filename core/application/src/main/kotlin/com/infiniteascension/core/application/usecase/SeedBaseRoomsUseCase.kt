package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType

/** Creates the base of a new game: only the Lobby is open. Existing rooms are never touched. */
class SeedBaseRoomsUseCase(private val rooms: BaseRepository) {
    suspend operator fun invoke() {
        if (rooms.count() != 0) return
        rooms.saveAll(
            RoomType.entries.map { type ->
                Room(
                    id = RoomId("room-${type.name.lowercase()}"),
                    type = type,
                    level = 1,
                    capacity = 0,
                    status = if (type == RoomType.LOBBY) RoomStatus.ACTIVE else RoomStatus.LOCKED,
                    occupantCount = 0
                )
            }
        )
    }
}
