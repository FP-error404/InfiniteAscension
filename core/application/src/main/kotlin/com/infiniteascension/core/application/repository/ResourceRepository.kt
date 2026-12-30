package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.resource.ResourceWallet
import kotlinx.coroutines.flow.Flow

/** Persists the entire wallet as one atomic snapshot. */
interface ResourceRepository {
    suspend fun save(wallet: ResourceWallet)
    fun observeWallet(): Flow<ResourceWallet>
    suspend fun isEmpty(): Boolean
}
