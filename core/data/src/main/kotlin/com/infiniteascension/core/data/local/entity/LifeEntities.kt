package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/* Both tables were added in schema version 7. Existing tables are unchanged. */

/** A running training session. The primary key makes a second one per Hero impossible. */
@Entity(
    tableName = "hero_training",
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class HeroTrainingEntity(
    @PrimaryKey val heroId: String,
    val program: String,
    /** Epoch milliseconds. */
    val startedAt: Long,
    val endsAt: Long
)

/** One row per pair, with heroA ordered before heroB. */
@Entity(
    tableName = "hero_relationships",
    primaryKeys = ["heroA", "heroB"],
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroA"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroB"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["heroB"])]
)
data class HeroRelationshipEntity(
    val heroA: String,
    val heroB: String,
    val friendship: Int,
    val trust: Int,
    val respect: Int,
    val rivalry: Int,
    val lastSharedTimeAt: Long?
)
