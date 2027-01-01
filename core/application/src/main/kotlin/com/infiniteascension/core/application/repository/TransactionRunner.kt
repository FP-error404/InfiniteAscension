package com.infiniteascension.core.application.repository

/** Runs [block] so that either all of its writes happen or none. Calls may be nested. */
interface TransactionRunner {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
