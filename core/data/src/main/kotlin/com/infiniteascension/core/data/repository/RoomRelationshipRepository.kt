package com.infiniteascension.core.data.repository

import com.infiniteascension.core.application.repository.RelationshipRepository
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.HeroRelationshipEntity
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.Relationship
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRelationshipRepository(database: GameDatabase) : RelationshipRepository {
    private val dao = database.relationshipDao()

    override suspend fun find(pair: HeroPair): Relationship? =
        dao.find(pair.first.value, pair.second.value)?.toDomain()

    override suspend fun save(relationship: Relationship) {
        with(relationship) {
            dao.upsert(
                HeroRelationshipEntity(
                    pair.first.value, pair.second.value, friendship, trust, respect, rivalry,
                    lastSharedTimeAtEpochMs
                )
            )
        }
    }

    override fun observeAll(): Flow<List<Relationship>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }
}

private fun HeroRelationshipEntity.toDomain() = Relationship(
    HeroPair(HeroId(heroA), HeroId(heroB)), friendship, trust, respect, rivalry, lastSharedTimeAt
)
