package com.infiniteascension.core.application.player

import com.infiniteascension.core.application.repository.InteriorPositionRepository
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.WorldBox
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InteriorPositionStoreTest {
    private val world = CollisionWorld(WorldBox(0f, 0f, 400f, 400f), emptyList(), BodyShape(1f, 1f, 1f))
    private val door = WorldPosition(100f, 100f)
    private var clock = 0L

    private class FakeRepository : InteriorPositionRepository {
        val rows = mutableMapOf<RoomType, PlayerBaseState>()
        var gate: CompletableDeferred<Unit>? = null
        var broken = false

        override suspend fun load(room: RoomType): PlayerBaseState? {
            check(!broken) { "unreadable" }
            return rows[room]
        }

        override suspend fun save(room: RoomType, state: PlayerBaseState) {
            gate?.await()
            rows[room] = state
        }
    }

    /** Half a second of walking, then releases the stick. */
    private fun PlayerSession.walk(x: Float, y: Float) {
        steer(x, y)
        repeat(31) {
            onFrame(clock)
            clock += 1_000_000_000L / 60
        }
        release()
    }

    @Test
    fun everyRoomKeepsItsOwnPosition() = runBlocking {
        val repository = FakeRepository()
        val store = InteriorPositionStore(repository, this)
        store.open(RoomType.LOBBY, world, door).walk(1f, 0f)
        store.open(RoomType.TRAINING, world, door).walk(0f, 1f)

        val lobby = store.open(RoomType.LOBBY, world, door)
        val training = store.open(RoomType.TRAINING, world, door)
        val synthesis = store.open(RoomType.SYNTHESIS, world, door)

        assertTrue(lobby.x > 130f)
        assertEquals(100f, lobby.y, 0f)
        assertEquals(FacingDirection.RIGHT, lobby.facing)
        assertEquals(100f, training.x, 0f)
        assertTrue(training.y > 130f)
        assertEquals(100f, synthesis.x, 0f)
        assertEquals(FacingDirection.UP, synthesis.facing)

        store.close()
        assertEquals(setOf(RoomType.LOBBY, RoomType.TRAINING), repository.rows.keys)
    }

    @Test
    fun aNewProcessReadsWhatWasWritten() = runBlocking {
        val repository = FakeRepository()
        val first = InteriorPositionStore(repository, this)
        first.open(RoomType.LOBBY, world, door).walk(1f, 0f)
        first.close()

        val second = InteriorPositionStore(repository, this)
        val restored = second.open(RoomType.LOBBY, world, door)
        assertEquals(repository.rows.getValue(RoomType.LOBBY).position.x, restored.x, 0f)
        second.close()
    }

    @Test
    fun reEnteringDoesNotWaitForAWriteStillInFlight() = runBlocking {
        val repository = FakeRepository()
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        val store = InteriorPositionStore(repository, this)
        store.open(RoomType.LOBBY, world, door).walk(1f, 0f)

        assertTrue(repository.rows.isEmpty())
        assertTrue(store.open(RoomType.LOBBY, world, door).x > 130f)

        gate.complete(Unit)
        store.close()
        assertEquals(setOf(RoomType.LOBBY), repository.rows.keys)
    }

    @Test
    fun anUnreadableRowStartsAtTheDoor() = runBlocking {
        val errors = mutableListOf<Throwable>()
        val repository = FakeRepository().apply { broken = true }
        val store = InteriorPositionStore(repository, this) { errors.add(it) }

        assertEquals(100f, store.open(RoomType.BLACKSMITH, world, door).x, 0f)
        assertEquals(1, errors.size)
        store.close()
    }

    @Test
    fun aPausedRoomIgnoresInputUntilResumed() = runBlocking {
        val store = InteriorPositionStore(FakeRepository(), this)
        val session = store.open(RoomType.LOBBY, world, door)
        session.pause()
        session.walk(1f, 0f)
        assertEquals(100f, session.x, 0f)
        session.resume()
        session.walk(1f, 0f)
        assertTrue(session.x > 130f)
        store.close()
    }
}
