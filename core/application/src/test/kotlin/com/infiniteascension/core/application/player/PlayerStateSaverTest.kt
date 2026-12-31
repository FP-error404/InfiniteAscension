package com.infiniteascension.core.application.player

import com.infiniteascension.core.application.repository.PlayerBaseRepository
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerStateSaverTest {
    private fun state(x: Float) = PlayerBaseState(WorldPosition(x, 1f))

    private class FakeRepository : PlayerBaseRepository {
        val written = mutableListOf<PlayerBaseState>()
        var gate = CompletableDeferred<Unit>().apply { complete(Unit) }
        var failures = 0
        override suspend fun load(): PlayerBaseState? = written.lastOrNull()
        override suspend fun save(state: PlayerBaseState) {
            gate.await()
            if (failures > 0) {
                failures--
                error("disk full")
            }
            written += state
        }
    }

    @Test
    fun theNewestStateWinsWhileAWriteIsSlow() = runBlocking {
        val repository = FakeRepository().apply { gate = CompletableDeferred() }
        val saver = PlayerStateSaver(repository, this)
        saver.submit(state(1f))
        yield() // the writer takes the first state and blocks on the gate
        saver.submit(state(2f))
        saver.submit(state(3f))
        repository.gate.complete(Unit)
        saver.close()
        assertEquals(listOf(state(1f), state(3f)), repository.written)
    }

    @Test
    fun aFailedWriteIsReportedAndDoesNotStopLaterSaves() = runBlocking {
        val repository = FakeRepository().apply { failures = 1 }
        val errors = mutableListOf<String?>()
        val saver = PlayerStateSaver(repository, this) { errors += it.message }
        saver.submit(state(1f))
        yield()
        saver.submit(state(2f))
        saver.close()
        assertEquals(listOf("disk full"), errors)
        assertEquals(listOf(state(2f)), repository.written)
    }
}
