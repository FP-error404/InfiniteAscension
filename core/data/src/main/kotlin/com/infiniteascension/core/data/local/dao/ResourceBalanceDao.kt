package com.infiniteascension.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.infiniteascension.core.data.local.entity.ResourceBalanceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ResourceBalanceDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(balances: List<ResourceBalanceEntity>)

    @Query("DELETE FROM resource_balances")
    suspend fun clear()

    @Query("SELECT * FROM resource_balances ORDER BY resourceType ASC")
    fun observeAll(): Flow<List<ResourceBalanceEntity>>

    @Query("SELECT * FROM resource_balances")
    suspend fun all(): List<ResourceBalanceEntity>

    @Query("SELECT COUNT(*) FROM resource_balances")
    suspend fun count(): Int
}
