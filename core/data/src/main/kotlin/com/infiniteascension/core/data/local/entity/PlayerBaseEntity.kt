package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One row: where the player character stands. Added in schema version 2. */
@Entity(tableName = "player_base_state")
data class PlayerBaseEntity(
    @PrimaryKey val id: String,
    val worldX: Float,
    val worldY: Float,
    val facing: String
)
