package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.HeroEntity
import com.infiniteascension.core.data.local.entity.HeroSkillEntity
import com.infiniteascension.core.data.local.entity.HeroStatsEntity
import com.infiniteascension.core.data.local.entity.HeroTraitEntity
import kotlinx.coroutines.flow.Flow

data class HeroWithDetails(
    @Embedded val hero: HeroEntity,
    @Relation(parentColumn = "id", entityColumn = "heroId")
    val traits: List<HeroTraitEntity>,
    @Relation(parentColumn = "id", entityColumn = "heroId")
    val skills: List<HeroSkillEntity>,
    @Relation(parentColumn = "id", entityColumn = "heroId")
    val stats: HeroStatsEntity?
)

@Dao
interface HeroDao {
    @Upsert
    suspend fun upsertHero(hero: HeroEntity)

    @Upsert
    suspend fun upsertStats(stats: HeroStatsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTraits(traits: List<HeroTraitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSkills(skills: List<HeroSkillEntity>)

    @Query("DELETE FROM hero_traits WHERE heroId = :heroId")
    suspend fun deleteTraits(heroId: String)

    @Query("DELETE FROM hero_skills WHERE heroId = :heroId")
    suspend fun deleteSkills(heroId: String)

    @Query("DELETE FROM heroes WHERE id = :heroId")
    suspend fun deleteHero(heroId: String)

    @Transaction
    @Query("SELECT * FROM heroes WHERE id = :heroId LIMIT 1")
    suspend fun findById(heroId: String): HeroWithDetails?

    @Transaction
    @Query("SELECT * FROM heroes ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<HeroWithDetails>>

    @Query("SELECT COUNT(*) FROM heroes")
    suspend fun count(): Int
}
