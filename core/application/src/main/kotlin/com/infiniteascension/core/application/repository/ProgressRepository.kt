package com.infiniteascension.core.application.repository

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.progression.FloorRecord
import kotlinx.coroutines.flow.Flow

/** Floor progress and recovery timers. */
interface ProgressRepository {
    suspend fun floorRecords(): List<FloorRecord>
    fun observeFloorRecords(): Flow<List<FloorRecord>>
    suspend fun saveFloorRecord(record: FloorRecord)

    /** Hero to the epoch millisecond at which its rest is over. */
    suspend fun recoveries(): Map<HeroId, Long>
    fun observeRecoveries(): Flow<Map<HeroId, Long>>
    suspend fun saveRecovery(heroId: HeroId, readyAtEpochMs: Long)
    suspend fun clearRecovery(heroId: HeroId)
}
