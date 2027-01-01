package com.infiniteascension.core.data.repository

import androidx.room.withTransaction
import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.dao.ExpeditionWithMembers
import com.infiniteascension.core.data.local.entity.ExpeditionEntity
import com.infiniteascension.core.data.local.entity.ExpeditionMemberEntity
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.combat.BattleState
import com.infiniteascension.core.domain.combat.Fighter
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionRewards
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.HeroStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomExpeditionRepository(
    private val database: GameDatabase
) : ExpeditionRepository {
    private val dao = database.expeditionDao()

    override suspend fun save(expedition: Expedition) {
        database.withTransaction {
            dao.upsert(expedition.toEntity())
            dao.upsertMembers(expedition.toMembers())
        }
    }

    override suspend fun findById(id: ExpeditionId): Expedition? = dao.findById(id.value)?.toDomain()

    override suspend fun findOpen(): Expedition? = dao.findOpen()?.toDomain()

    override fun observeOpen(): Flow<Expedition?> = dao.observeOpen().map { it?.toDomain() }
}

private fun Expedition.toEntity() = ExpeditionEntity(
    id = id.value,
    floorId = floorId.value,
    status = status.name,
    round = battle.round,
    seed = battle.seed,
    enemyHp = battle.enemyHp,
    startedAt = startedAtEpochMs,
    acknowledged = acknowledged,
    rewardExperience = rewards.experience,
    rewardGold = rewards.gold,
    rewardMaterial = rewards.material,
    rewardEquipment = rewards.equipment.joinToString(","),
    firstClear = rewards.firstClear,
    unlockedRooms = rewards.unlockedRooms.joinToString(",") { it.name },
    levelBefore = rewards.levelBefore,
    experienceBefore = rewards.experienceBefore,
    levelAfter = rewards.levelAfter,
    experienceAfter = rewards.experienceAfter
)

private fun Expedition.toMembers() = battle.party.mapIndexed { position, member ->
    ExpeditionMemberEntity(
        expeditionId = id.value,
        position = position,
        heroId = member.id,
        name = member.name,
        hp = member.hp,
        maxHp = member.maxHp,
        attack = member.stats.attack,
        defense = member.stats.defense,
        speed = member.stats.speed,
        skillCooldown = member.skillCooldown
    )
}

/** A run on a floor this version does not know is ignored instead of crashing the game. */
private fun ExpeditionWithMembers.toDomain(): Expedition? {
    val row = expedition
    val floor = FloorCatalog.find(DungeonId(row.floorId)) ?: return null
    if (members.isEmpty()) return null
    val party = members.sortedBy { it.position }.map {
        Fighter(
            id = it.heroId,
            name = it.name,
            maxHp = it.maxHp,
            hp = it.hp,
            stats = HeroStats(it.attack, it.defense, it.speed),
            skillCooldown = it.skillCooldown
        )
    }
    return Expedition(
        id = ExpeditionId(row.id),
        floorId = floor.id,
        status = enumValueOf<ExpeditionStatus>(row.status),
        battle = BattleState(
            round = row.round,
            party = party,
            enemy = floor.enemy,
            enemyHp = row.enemyHp.coerceIn(0, floor.enemy.maxHp),
            seed = row.seed
        ),
        startedAtEpochMs = row.startedAt,
        rewards = ExpeditionRewards(
            experience = row.rewardExperience,
            gold = row.rewardGold,
            material = row.rewardMaterial,
            equipment = row.rewardEquipment.split(",").filter { it.isNotEmpty() },
            firstClear = row.firstClear,
            unlockedRooms = row.unlockedRooms.split(",")
                .mapNotNull { name -> RoomType.entries.firstOrNull { it.name == name } },
            levelBefore = row.levelBefore,
            experienceBefore = row.experienceBefore,
            levelAfter = row.levelAfter,
            experienceAfter = row.experienceAfter
        ),
        acknowledged = row.acknowledged
    )
}
