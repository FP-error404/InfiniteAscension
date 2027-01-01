package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * Every table here was added in schema version 4. Existing tables are unchanged.
 */

/** Combat attributes of a Hero. A Hero without a row has the baseline for its class and level. */
@Entity(
    tableName = "hero_stats",
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class HeroStatsEntity(
    @PrimaryKey val heroId: String,
    val attack: Int,
    val defense: Int,
    val speed: Int
)

@Entity(
    tableName = "hero_recovery",
    foreignKeys = [
        ForeignKey(
            entity = HeroEntity::class,
            parentColumns = ["id"],
            childColumns = ["heroId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class HeroRecoveryEntity(
    @PrimaryKey val heroId: String,
    /** Epoch milliseconds. */
    val readyAt: Long
)

@Entity(tableName = "floor_progress")
data class FloorProgressEntity(
    @PrimaryKey val floorId: String,
    val floorNumber: Int,
    val clears: Int,
    val firstClearedAt: Long
)

/** One owned item. A Hero can wear only one item per slot. */
@Entity(
    tableName = "equipment_items",
    indices = [Index(value = ["equippedHeroId", "slot"], unique = true)]
)
data class EquipmentEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val equippedHeroId: String?,
    val slot: String
)

@Entity(tableName = "expeditions", indices = [Index(value = ["status"])])
data class ExpeditionEntity(
    @PrimaryKey val id: String,
    val floorId: String,
    val status: String,
    val round: Int,
    val seed: Long,
    val enemyHp: Int,
    val startedAt: Long,
    val acknowledged: Boolean,
    val rewardExperience: Long,
    val rewardGold: Long,
    val rewardMaterial: Long,
    /** Comma separated equipment template ids. */
    val rewardEquipment: String,
    val firstClear: Boolean,
    /** Comma separated room types. */
    val unlockedRooms: String,
    val levelBefore: Int,
    val experienceBefore: Long,
    val levelAfter: Int,
    val experienceAfter: Long
)

@Entity(
    tableName = "expedition_members",
    primaryKeys = ["expeditionId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = ExpeditionEntity::class,
            parentColumns = ["id"],
            childColumns = ["expeditionId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ExpeditionMemberEntity(
    val expeditionId: String,
    val position: Int,
    val heroId: String,
    val name: String,
    val hp: Int,
    val maxHp: Int,
    val attack: Int,
    val defense: Int,
    val speed: Int,
    val skillCooldown: Int
)
