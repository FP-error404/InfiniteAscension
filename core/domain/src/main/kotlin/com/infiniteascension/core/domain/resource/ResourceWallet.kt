package com.infiniteascension.core.domain.resource

import java.util.Collections

enum class ResourceType {
    GOLD,
    CRYSTAL,
    SUMMON_TICKET,
    MATERIAL,
    FOOD,
    ESSENCE
}

class InsufficientResourceException(
    val resource: ResourceType,
    val available: Long,
    val required: Long
) : IllegalStateException(
    "Insufficient $resource: available=$available, required=$required"
)

/**
 * Immutable resource snapshot. All changes return a new wallet, so a failed
 * multi-resource transaction cannot partially mutate the current balance.
 */
class ResourceWallet private constructor(initialBalances: Map<ResourceType, Long>) {
    private val values: Map<ResourceType, Long> =
        Collections.unmodifiableMap(initialBalances.filterValues { it > 0L }.toMap())

    fun balanceOf(resource: ResourceType): Long = values[resource] ?: 0L

    fun snapshot(): Map<ResourceType, Long> = values

    fun credit(resource: ResourceType, amount: Long): ResourceWallet =
        applyTransaction(credits = mapOf(resource to amount))

    fun debit(resource: ResourceType, amount: Long): ResourceWallet =
        applyTransaction(debits = mapOf(resource to amount))

    /** Apply all debits and credits atomically and return a new wallet. */
    fun applyTransaction(
        debits: Map<ResourceType, Long> = emptyMap(),
        credits: Map<ResourceType, Long> = emptyMap()
    ): ResourceWallet {
        require(debits.values.all { it > 0L }) { "Debit amounts must be positive" }
        require(credits.values.all { it > 0L }) { "Credit amounts must be positive" }

        val resourceTypes = values.keys + debits.keys + credits.keys
        val updated = buildMap {
            resourceTypes.forEach { resource ->
                val available = balanceOf(resource)
                val debit = debits[resource] ?: 0L
                val credit = credits[resource] ?: 0L

                if (available < debit) {
                    throw InsufficientResourceException(resource, available, debit)
                }

                val afterDebit = Math.subtractExact(available, debit)
                val afterCredit = Math.addExact(afterDebit, credit)
                if (afterCredit > 0L) put(resource, afterCredit)
            }
        }
        return ResourceWallet(updated)
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is ResourceWallet && values == other.values)

    override fun hashCode(): Int = values.hashCode()

    override fun toString(): String = "ResourceWallet(values=$values)"

    companion object {
        val EMPTY: ResourceWallet = ResourceWallet(emptyMap())

        fun of(balances: Map<ResourceType, Long>): ResourceWallet {
            require(balances.values.all { it >= 0L }) { "Resource balances cannot be negative" }
            return ResourceWallet(balances)
        }
    }
}
