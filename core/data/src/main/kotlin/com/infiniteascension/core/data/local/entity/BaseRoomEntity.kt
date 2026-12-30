package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "base_rooms",
    indices = [Index(value = ["type"], unique = true)]
)
data class BaseRoomEntity(
    @PrimaryKey val id: String,
    val type: String,
    val level: Int,
    val capacity: Int,
    val status: String,
    val occupantCount: Int
)
