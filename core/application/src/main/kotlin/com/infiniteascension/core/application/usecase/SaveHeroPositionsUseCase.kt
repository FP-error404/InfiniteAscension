package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroPositionRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.domain.life.HeroPosition

/** Keeps only positions that still match where their Hero is, so a late save cannot lie. */
class SaveHeroPositionsUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val positions: HeroPositionRepository
) {
    suspend operator fun invoke(latest: List<HeroPosition>) {
        transaction.inTransaction<Unit> {
            positions.saveAll(latest.filter { heroes.findById(it.heroId)?.location == it.location })
        }
    }
}
