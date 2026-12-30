package com.infiniteascension.core.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "resource_balances")
data class ResourceBalanceEntity(
    @PrimaryKey val resourceType: String,
    val amount: Long
) {
    init {
        require(amount >= 0L) { "Persisted resource balance cannot be negative" }
    }
}
