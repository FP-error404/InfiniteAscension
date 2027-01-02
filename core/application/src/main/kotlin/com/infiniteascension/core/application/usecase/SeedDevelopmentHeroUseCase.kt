package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.hero.*

/**
 * Gives a new game its first Hero. The id and template keep their original values so that
 * existing installs are recognised and never get a second copy.
 */
class SeedDevelopmentHeroUseCase(private val heroes: HeroRepository) {
    /** Returns true if created. An existing Hero is never overwritten. */
    suspend operator fun invoke(): Boolean {
        if (heroes.findById(ID) != null) return false
        heroes.save(
            Hero(
                HeroIdentity(
                    ID, HeroTemplateId("template-dev-starter"), "Arlen", HeroRarity.COMMON,
                    HeroClassType.WARRIOR, TRAITS
                ),
                HeroProgression(),
                HeroCondition(
                    currentHp = ClassProfile.of(HeroClassType.WARRIOR).baseHp,
                    maxHp = ClassProfile.of(HeroClassType.WARRIOR).baseHp
                )
            )
        )
        return true
    }

    companion object {
        val ID = HeroId("hero-dev-starter-001")
        val TRAITS = setOf(PersonalityTrait.BRAVE, PersonalityTrait.DISCIPLINED)
    }
}
