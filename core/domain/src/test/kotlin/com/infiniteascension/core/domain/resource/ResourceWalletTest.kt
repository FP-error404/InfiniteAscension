package com.infiniteascension.core.domain.resource

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ResourceWalletTest {
    @Test
    fun emptyWalletReturnsZeroForEveryResource() {
        assertEquals(0L, ResourceWallet.EMPTY.balanceOf(ResourceType.GOLD))
        assertEquals(0L, ResourceWallet.EMPTY.balanceOf(ResourceType.CRYSTAL))
    }

    @Test
    fun creditAndDebitReturnNewWallets() {
        val initial = ResourceWallet.EMPTY
        val credited = initial.credit(ResourceType.GOLD, 500L)
        val debited = credited.debit(ResourceType.GOLD, 125L)

        assertEquals(0L, initial.balanceOf(ResourceType.GOLD))
        assertEquals(500L, credited.balanceOf(ResourceType.GOLD))
        assertEquals(375L, debited.balanceOf(ResourceType.GOLD))
    }

    @Test
    fun negativeInitialBalanceIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            ResourceWallet.of(mapOf(ResourceType.GOLD to -1L))
        }
    }

    @Test
    fun insufficientDebitIsRejectedWithoutMutatingOriginalWallet() {
        val wallet = ResourceWallet.of(mapOf(ResourceType.GOLD to 100L))

        assertThrows(InsufficientResourceException::class.java) {
            wallet.debit(ResourceType.GOLD, 101L)
        }
        assertEquals(100L, wallet.balanceOf(ResourceType.GOLD))
    }

    @Test
    fun multiResourceTransactionAppliesAtomically() {
        val wallet = ResourceWallet.of(
            mapOf(
                ResourceType.GOLD to 1_000L,
                ResourceType.CRYSTAL to 10L
            )
        )

        val updated = wallet.applyTransaction(
            debits = mapOf(ResourceType.GOLD to 250L, ResourceType.CRYSTAL to 2L),
            credits = mapOf(ResourceType.ESSENCE to 5L)
        )

        assertEquals(750L, updated.balanceOf(ResourceType.GOLD))
        assertEquals(8L, updated.balanceOf(ResourceType.CRYSTAL))
        assertEquals(5L, updated.balanceOf(ResourceType.ESSENCE))
        assertEquals(1_000L, wallet.balanceOf(ResourceType.GOLD))
    }

    @Test
    fun failedMultiResourceTransactionDoesNotReturnPartialWallet() {
        val wallet = ResourceWallet.of(
            mapOf(
                ResourceType.GOLD to 1_000L,
                ResourceType.CRYSTAL to 1L
            )
        )

        assertThrows(InsufficientResourceException::class.java) {
            wallet.applyTransaction(
                debits = mapOf(ResourceType.GOLD to 200L, ResourceType.CRYSTAL to 2L)
            )
        }
        assertEquals(1_000L, wallet.balanceOf(ResourceType.GOLD))
        assertEquals(1L, wallet.balanceOf(ResourceType.CRYSTAL))
    }

    @Test
    fun nonPositiveTransactionAmountIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            ResourceWallet.EMPTY.credit(ResourceType.GOLD, 0L)
        }
    }

    @Test
    fun balanceOverflowIsRejected() {
        val wallet = ResourceWallet.of(mapOf(ResourceType.GOLD to Long.MAX_VALUE))

        assertThrows(ArithmeticException::class.java) {
            wallet.credit(ResourceType.GOLD, 1L)
        }
    }
}
