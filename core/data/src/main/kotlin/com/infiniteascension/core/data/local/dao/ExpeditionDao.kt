package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import com.infiniteascension.core.data.local.entity.ExpeditionEntity
import com.infiniteascension.core.data.local.entity.ExpeditionMemberEntity
import kotlinx.coroutines.flow.Flow

data class ExpeditionWithMembers(
    @Embedded val expedition: ExpeditionEntity,
    @Relation(parentColumn = "id", entityColumn = "expeditionId")
    val members: List<ExpeditionMemberEntity>
)

@Dao
interface ExpeditionDao {
    @Upsert
    suspend fun upsert(expedition: ExpeditionEntity)

    @Upsert
    suspend fun upsertMembers(members: List<ExpeditionMemberEntity>)

    @Transaction
    @Query("SELECT * FROM expeditions WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ExpeditionWithMembers?

    @Transaction
    @Query(
        "SELECT * FROM expeditions WHERE status = 'IN_PROGRESS' OR acknowledged = 0 " +
            "ORDER BY startedAt DESC LIMIT 1"
    )
    suspend fun findOpen(): ExpeditionWithMembers?

    @Transaction
    @Query(
        "SELECT * FROM expeditions WHERE status = 'IN_PROGRESS' OR acknowledged = 0 " +
            "ORDER BY startedAt DESC LIMIT 1"
    )
    fun observeOpen(): Flow<ExpeditionWithMembers?>
}
