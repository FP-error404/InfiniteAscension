package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.Relationship
import kotlinx.coroutines.flow.Flow

interface RelationshipRepository {
    suspend fun find(pair: HeroPair): Relationship?
    suspend fun save(relationship: Relationship)
    fun observeAll(): Flow<List<Relationship>>
}
