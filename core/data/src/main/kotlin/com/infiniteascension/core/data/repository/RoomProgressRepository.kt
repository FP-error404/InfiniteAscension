package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.FloorProgressEntity
import com.infiniteascension.core.data.local.entity.HeroRecoveryEntity
import com.infiniteascension.core.domain.progression.FloorRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomProgressRepository(
    database: GameDatabase
) : ProgressRepository {
    private val dao = database.progressDao()

    override suspend fun floorRecords(): List<FloorRecord> = dao.floors().map { it.toDomain() }

    override fun observeFloorRecords(): Flow<List<FloorRecord>> =
        dao.observeFloors().map { rows -> rows.map { it.toDomain() } }

    override suspend fun saveFloorRecord(record: FloorRecord) {
        dao.upsertFloor(
            FloorProgressEntity(
                floorId = record.floorId.value,
                floorNumber = record.floorNumber,
                clears = record.clears,
                firstClearedAt = record.firstClearedAtEpochMs
            )
        )
    }

    override suspend fun recoveries(): Map<HeroId, Long> =
        dao.recoveries().associate { HeroId(it.heroId) to it.readyAt }

    override fun observeRecoveries(): Flow<Map<HeroId, Long>> =
        dao.observeRecoveries().map { rows -> rows.associate { HeroId(it.heroId) to it.readyAt } }

    override suspend fun saveRecovery(heroId: HeroId, readyAtEpochMs: Long) {
        dao.upsertRecovery(HeroRecoveryEntity(heroId.value, readyAtEpochMs))
    }

    override suspend fun clearRecovery(heroId: HeroId) {
        dao.deleteRecovery(heroId.value)
    }
}

private fun FloorProgressEntity.toDomain() =
    FloorRecord(DungeonId(floorId), floorNumber, clears, firstClearedAt)
