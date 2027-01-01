package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.common.RoomId
import androidx.room.withTransaction
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.BaseRoomEntity
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomBaseRepository(
    private val database: GameDatabase
) : BaseRepository {
    private val dao = database.baseRoomDao()

    override suspend fun save(room: Room) {
        dao.upsert(room.toEntity())
    }

    override suspend fun saveAll(rooms: List<Room>) {
        require(rooms.map { it.type }.distinct().size == rooms.size) {
            "A base can contain only one room of each type"
        }
        database.withTransaction {
            dao.upsertAll(rooms.map { it.toEntity() })
        }
    }

    override suspend fun findById(id: RoomId): Room? =
        dao.findById(id.value)?.toDomain()

    override fun observeRooms(): Flow<List<Room>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun all(): List<Room> = dao.all().map { it.toDomain() }

    override suspend fun count(): Int = dao.count()
}

private fun Room.toEntity() = BaseRoomEntity(
    id = id.value,
    type = type.name,
    level = level,
    capacity = capacity,
    status = status.name,
    occupantCount = occupantCount
)

private fun BaseRoomEntity.toDomain() = Room(
    id = RoomId(id),
    type = enumValueOf<RoomType>(type),
    level = level,
    capacity = capacity,
    status = enumValueOf<RoomStatus>(status),
    occupantCount = occupantCount
)
