package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One row per room: where the player character stands inside it. Added in schema version 3. */
@Entity(tableName = "interior_player_positions")
data class InteriorPositionEntity(
    @PrimaryKey val roomType: String,
    val worldX: Float,
    val worldY: Float,
    val facing: String
)
