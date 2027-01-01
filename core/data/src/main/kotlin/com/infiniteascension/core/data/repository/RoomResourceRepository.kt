package com.infiniteascension.core.data.repository

import androidx.room.withTransaction
import com.infiniteascension.core.application.repository.ResourceRepository
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.entity.ResourceBalanceEntity
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomResourceRepository(
    private val database: GameDatabase
) : ResourceRepository {
    private val dao = database.resourceBalanceDao()

    override suspend fun save(wallet: ResourceWallet) {
        val rows = wallet.snapshot().map { (type, amount) ->
            ResourceBalanceEntity(resourceType = type.name, amount = amount)
        }
        database.withTransaction {
            dao.clear()
            if (rows.isNotEmpty()) dao.insertAll(rows)
        }
    }

    override fun observeWallet(): Flow<ResourceWallet> =
        dao.observeAll().map { it.toWallet() }

    override suspend fun current(): ResourceWallet = dao.all().toWallet()

    private fun List<ResourceBalanceEntity>.toWallet(): ResourceWallet =
        ResourceWallet.of(associate { enumValueOf<ResourceType>(it.resourceType) to it.amount })

    override suspend fun isEmpty(): Boolean = dao.count() == 0
}
