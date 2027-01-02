package com.infiniteascension.core.application.repository

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.training.TrainingSession
import kotlinx.coroutines.flow.Flow

/** Running training sessions, at most one per Hero. */
interface TrainingRepository {
    suspend fun all(): List<TrainingSession>
    fun observeAll(): Flow<List<TrainingSession>>
    suspend fun find(heroId: HeroId): TrainingSession?
    suspend fun save(session: TrainingSession)
    suspend fun delete(heroId: HeroId)
}
