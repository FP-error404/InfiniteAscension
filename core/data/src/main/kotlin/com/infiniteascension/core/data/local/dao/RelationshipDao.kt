package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.HeroRelationshipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RelationshipDao {
    @Upsert
    suspend fun upsert(relationship: HeroRelationshipEntity)

    @Query("SELECT * FROM hero_relationships WHERE heroA = :heroA AND heroB = :heroB LIMIT 1")
    suspend fun find(heroA: String, heroB: String): HeroRelationshipEntity?

    @Query("SELECT * FROM hero_relationships ORDER BY heroA, heroB")
    fun observeAll(): Flow<List<HeroRelationshipEntity>>
}
