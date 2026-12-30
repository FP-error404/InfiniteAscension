package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.hero.*

/** Demo data only, not balancing. The caller decides whether this build may seed. */
class SeedDevelopmentHeroUseCase(private val heroes: HeroRepository) {
    /** Returns true if created. An existing Hero is never overwritten. */
    suspend operator fun invoke(): Boolean {
        if (heroes.findById(ID) != null) return false
        heroes.save(
            Hero(
                HeroIdentity(ID, HeroTemplateId("template-dev-starter"), "Dev Starter", HeroRarity.COMMON, HeroClassType.WARRIOR),
                HeroProgression(),
                HeroCondition(currentHp = 100, maxHp = 100)
            )
        )
        return true
    }

    companion object {
        val ID = HeroId("hero-dev-starter-001")
    }
}
