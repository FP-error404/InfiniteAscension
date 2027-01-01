package com.infiniteascension.core.domain.expedition

import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.combat.BattleState

enum class ExpeditionStatus { IN_PROGRESS, VICTORY, DEFEAT, RETREATED }

/**
 * What a finished expedition actually granted. It is a record for the result screen;
 * reading it never grants anything. Levels and experience are those of the lead Hero.
 */
data class ExpeditionRewards(
    val experience: Long = 0L,
    val gold: Long = 0L,
    val material: Long = 0L,
    /** Equipment template ids. */
    val equipment: List<String> = emptyList(),
    val firstClear: Boolean = false,
    val unlockedRooms: List<RoomType> = emptyList(),
    val levelBefore: Int = 1,
    val experienceBefore: Long = 0L,
    val levelAfter: Int = 1,
    val experienceAfter: Long = 0L
)

/**
 * One run into a floor. It is stored after every round, so closing the game neither loses nor
 * re-rolls a fight. [acknowledged] turns true once the player has left the result screen.
 */
data class Expedition(
    val id: ExpeditionId,
    val floorId: DungeonId,
    val status: ExpeditionStatus,
    val battle: BattleState,
    val startedAtEpochMs: Long,
    val rewards: ExpeditionRewards = ExpeditionRewards(),
    val acknowledged: Boolean = false
)
