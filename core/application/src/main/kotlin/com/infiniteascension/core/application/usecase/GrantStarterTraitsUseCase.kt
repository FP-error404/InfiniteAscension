package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.TransactionRunner

/**
 * Gives the starter its personality in saves made before it had one. Traits that are already
 * stored are never touched, so running it again changes nothing.
 */
class GrantStarterTraitsUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository
) {
    /** True when traits were added. */
    suspend operator fun invoke(): Boolean = transaction.inTransaction {
        val hero = heroes.findById(SeedDevelopmentHeroUseCase.ID)
        if (hero == null || hero.identity.personalityTraits.isNotEmpty()) {
            false
        } else {
            heroes.save(
                hero.copy(identity = hero.identity.copy(personalityTraits = SeedDevelopmentHeroUseCase.TRAITS))
            )
            true
        }
    }
}
