package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.TrainingRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.HeroTrainingEntity
import com.infiniteascension.core.domain.training.TrainingProgram
import com.infiniteascension.core.domain.training.TrainingSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomTrainingRepository(database: GameDatabase) : TrainingRepository {
    private val dao = database.trainingDao()

    override suspend fun all(): List<TrainingSession> = dao.all().mapNotNull { it.toDomain() }

    override fun observeAll(): Flow<List<TrainingSession>> =
        dao.observeAll().map { rows -> rows.mapNotNull { it.toDomain() } }

    override suspend fun find(heroId: HeroId): TrainingSession? = dao.find(heroId.value)?.toDomain()

    override suspend fun save(session: TrainingSession) {
        dao.upsert(
            HeroTrainingEntity(
                session.heroId.value, session.program.name,
                session.startedAtEpochMs, session.endsAtEpochMs
            )
        )
    }

    override suspend fun delete(heroId: HeroId) {
        dao.delete(heroId.value)
    }
}

/** A program this version does not know is ignored; the Hero is then released without a reward. */
private fun HeroTrainingEntity.toDomain(): TrainingSession? {
    val known = TrainingProgram.entries.firstOrNull { it.name == program } ?: return null
    return TrainingSession(HeroId(heroId), known, startedAt, endsAt)
}
