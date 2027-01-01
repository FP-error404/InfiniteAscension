package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.progression.FacilityUnlocks
import com.infiniteascension.core.domain.progression.ProgressSnapshot

/**
 * Opens every facility whose requirement the stored progress meets. Only LOCKED rooms change,
 * so it is safe to call at any time and never closes anything.
 */
class SyncFacilityUnlocksUseCase(
    private val transaction: TransactionRunner,
    private val rooms: BaseRepository,
    private val progress: ProgressRepository
) {
    /** The rooms this call opened. */
    suspend operator fun invoke(): List<RoomType> = transaction.inTransaction {
        val cleared = progress.floorRecords().map { it.floorNumber }.toSet()
        val earned = FacilityUnlocks.earned(ProgressSnapshot(clearedFloors = cleared))
        rooms.all()
            .filter { it.status == RoomStatus.LOCKED && it.type in earned }
            .map {
                rooms.save(it.copy(status = RoomStatus.ACTIVE))
                it.type
            }
            .sortedBy { it.ordinal }
    }
}
