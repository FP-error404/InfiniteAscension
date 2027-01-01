package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import com.infiniteascension.core.data.local.entity.BaseRoomEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BaseRoomDao {
    @Upsert
    suspend fun upsert(room: BaseRoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rooms: List<BaseRoomEntity>)

    @Query("SELECT * FROM base_rooms ORDER BY type ASC")
    fun observeAll(): Flow<List<BaseRoomEntity>>

    @Query("SELECT * FROM base_rooms ORDER BY type ASC")
    suspend fun all(): List<BaseRoomEntity>

    @Query("SELECT * FROM base_rooms WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): BaseRoomEntity?

    @Query("SELECT COUNT(*) FROM base_rooms")
    suspend fun count(): Int
}
