package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "hero_positions",
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class HeroPositionEntity(
    @PrimaryKey val heroId: String,
    val location: String,
    val worldX: Float,
    val worldY: Float,
    val facingLeft: Boolean
)
