package com.infiniteascension.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "heroes",
    indices = [
        Index(value = ["lifeState"]),
        Index(value = ["activityState"])
    ]
)
data class HeroEntity(
    @androidx.room.PrimaryKey val id: String,
    val templateId: String,
    val name: String,
    val rarity: String,
    val classType: String,
    val level: Int,
    val experience: Long,
    val advancementRank: Int,
    val currentHp: Int,
    val maxHp: Int,
    val fatigue: Int,
    val stress: Int,
    val loyalty: Int,
    /** ISO-8601 UTC instant; preserves nanosecond precision. */
    val criticalDeadline: String?,
    val lifeState: String,
    val activityState: String,
    /** A single column, so a Hero can never be in two places. */
    @ColumnInfo(defaultValue = "LOBBY") val location: String
)

@Entity(
    tableName = "hero_traits",
    primaryKeys = ["heroId", "trait"],
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["heroId"])]
)
data class HeroTraitEntity(
    val heroId: String,
    val trait: String
)

@Entity(
    tableName = "hero_skills",
    primaryKeys = ["heroId", "skillId"],
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["heroId"])]
)
data class HeroSkillEntity(
    val heroId: String,
    val skillId: String,
    val level: Int
)
