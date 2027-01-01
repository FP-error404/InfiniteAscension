package com.infiniteascension.core.application.repository

import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.domain.expedition.Expedition
import kotlinx.coroutines.flow.Flow

interface ExpeditionRepository {
    suspend fun save(expedition: Expedition)
    suspend fun findById(id: ExpeditionId): Expedition?

    /** The expedition that still needs the player: running, or finished but not yet seen. */
    suspend fun findOpen(): Expedition?
    fun observeOpen(): Flow<Expedition?>
}
