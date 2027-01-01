package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.resource.ResourceWallet
import kotlinx.coroutines.flow.Flow

/** Persists the entire wallet as one atomic snapshot. */
interface ResourceRepository {
    suspend fun save(wallet: ResourceWallet)
    fun observeWallet(): Flow<ResourceWallet>

    /** A one-off read that is safe inside a transaction. */
    suspend fun current(): ResourceWallet
    suspend fun isEmpty(): Boolean
}
