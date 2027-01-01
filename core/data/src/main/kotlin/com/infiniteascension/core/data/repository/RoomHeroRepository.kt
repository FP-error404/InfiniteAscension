package com.infiniteascension.core.data.repository

import androidx.room.withTransaction
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.common.SkillId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.dao.HeroWithDetails
import com.infiniteascension.core.data.local.entity.HeroEntity
import com.infiniteascension.core.data.local.entity.HeroSkillEntity
import com.infiniteascension.core.data.local.entity.HeroStatsEntity
import com.infiniteascension.core.data.local.entity.HeroTraitEntity
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroCondition
import com.infiniteascension.core.domain.hero.HeroIdentity
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.HeroProgression
import com.infiniteascension.core.domain.hero.HeroRarity
import com.infiniteascension.core.domain.hero.HeroStats
import com.infiniteascension.core.domain.hero.PersonalityTrait
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

class RoomHeroRepository(
    private val database: GameDatabase
) : HeroRepository {
    private val dao = database.heroDao()

    override suspend fun save(hero: Hero) {
        database.withTransaction {
            dao.upsertHero(hero.toEntity())
            dao.deleteTraits(hero.id.value)
            dao.deleteSkills(hero.id.value)

            val traits = hero.identity.personalityTraits.map {
                HeroTraitEntity(hero.id.value, it.name)
            }
            val skills = hero.progression.skillLevels.map { (skillId, level) ->
                HeroSkillEntity(hero.id.value, skillId.value, level)
            }
            if (traits.isNotEmpty()) dao.insertTraits(traits)
            if (skills.isNotEmpty()) dao.insertSkills(skills)
            dao.upsertStats(
                HeroStatsEntity(hero.id.value, hero.stats.attack, hero.stats.defense, hero.stats.speed)
            )
        }
    }

    override suspend fun findById(id: HeroId): Hero? =
        dao.findById(id.value)?.toDomain()

    override fun observeAll(): Flow<List<Hero>> =
        dao.observeAll().map { heroes -> heroes.map { it.toDomain() } }

    override suspend fun delete(id: HeroId) {
        dao.deleteHero(id.value)
    }
}

private fun Hero.toEntity() = HeroEntity(
    id = id.value,
    templateId = identity.templateId.value,
    name = identity.name,
    rarity = identity.rarity.name,
    classType = identity.classType.name,
    level = progression.level,
    experience = progression.experience,
    advancementRank = progression.advancementRank,
    currentHp = condition.currentHp,
    maxHp = condition.maxHp,
    fatigue = condition.fatigue,
    stress = condition.stress,
    loyalty = condition.loyalty,
    criticalDeadline = condition.criticalDeadline?.toString(),
    lifeState = lifeState.name,
    activityState = activityState.name,
    location = location.name
)

private fun HeroWithDetails.toDomain(): Hero {
    val entity = hero
    val classType = enumValueOf<HeroClassType>(entity.classType)
    return Hero(
        identity = HeroIdentity(
            id = HeroId(entity.id),
            templateId = HeroTemplateId(entity.templateId),
            name = entity.name,
            rarity = enumValueOf<HeroRarity>(entity.rarity),
            classType = classType,
            personalityTraits = traits.map { enumValueOf<PersonalityTrait>(it.trait) }.toSet()
        ),
        progression = HeroProgression(
            level = entity.level,
            experience = entity.experience,
            advancementRank = entity.advancementRank,
            skillLevels = skills.associate { SkillId(it.skillId) to it.level }
        ),
        condition = HeroCondition(
            currentHp = entity.currentHp,
            maxHp = entity.maxHp,
            fatigue = entity.fatigue,
            stress = entity.stress,
            loyalty = entity.loyalty,
            criticalDeadline = entity.criticalDeadline?.let(Instant::parse)
        ),
        lifeState = enumValueOf<HeroLifeState>(entity.lifeState),
        activityState = enumValueOf<HeroActivityState>(entity.activityState),
        stats = stats?.let { HeroStats(it.attack, it.defense, it.speed) }
            ?: HeroStats.baseline(classType, entity.level),
        location = enumValueOf<HeroLocation>(entity.location)
    )
}
