package com.infiniteascension.core.application.repository

import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import kotlinx.coroutines.flow.Flow

/** Application-owned port for the six base rooms. */
interface BaseRepository {
    suspend fun save(room: Room)
    suspend fun saveAll(rooms: List<Room>)
    suspend fun findById(id: RoomId): Room?
    fun observeRooms(): Flow<List<Room>>

    /** A one-off read that is safe inside a transaction. */
    suspend fun all(): List<Room>
    suspend fun count(): Int
}
