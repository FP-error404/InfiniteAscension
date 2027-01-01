package com.infiniteascension.core.data.repository

import androidx.room.withTransaction
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.data.local.GameDatabase

class RoomTransactionRunner(private val database: GameDatabase) : TransactionRunner {
    override suspend fun <T> inTransaction(block: suspend () -> T): T = database.withTransaction { block() }
}
