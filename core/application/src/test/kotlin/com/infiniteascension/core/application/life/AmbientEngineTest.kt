package com.infiniteascension.core.application.life

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.hero.*
import com.infiniteascension.core.domain.life.AmbientActor
import com.infiniteascension.core.domain.life.AmbientSimulation
import com.infiniteascension.core.domain.life.HeroPosition
import com.infiniteascension.core.domain.life.Scene
import com.infiniteascension.core.domain.life.SpotKind
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.WorldBox
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientEngineTest {
    private var now = 0L
    private val wake = Channel<Unit>(Channel.UNLIMITED)
    private var sleeping = 0
    private var mostSleeping = 0
    private val published = mutableListOf<List<AmbientActor>>()
    private val saved = mutableListOf<List<HeroPosition>>()

    private val engine = AmbientEngine(
        EmptyCoroutineContext,
        publish = { published += it },
        travel = {},
        save = { saved += it },
        nanoTime = { now },
        pause = { nanos ->
            sleeping++
            mostSleeping = maxOf(mostSleeping, sleeping)
            try {
                wake.receive()
                now += nanos
            } finally {
                sleeping--
            }
        }
    )

    private val scene = Scene(
        CollisionWorld(WorldBox(0f, 0f, 400f, 300f), emptyList(), BodyShape(6f, 7f, 1f)),
        listOf(WorldPosition(50f, 50f)),
        mapOf(SpotKind.FLOOR to listOf(WorldPosition(50f, 50f), WorldPosition(300f, 200f))),
        emptyMap()
    )

    private val hero = Hero(
        HeroIdentity(HeroId("a"), HeroTemplateId("t"), "a", HeroRarity.COMMON, HeroClassType.WARRIOR),
        HeroProgression(),
        HeroCondition(100, 100)
    )

    private suspend fun settle() = repeat(50) { yield() }

    private suspend fun ticks(count: Int) {
        repeat(count) {
            wake.send(Unit)
            settle()
        }
    }

    @Test
    fun ticksAreFixedNeverDoubledAndStopWhenPaused() = runBlocking {
        val job = launch { engine.run() }
        engine.sync({ AmbientSimulation(mapOf(HeroLocation.LOBBY to scene), 1L) }, listOf(hero), emptySet())
        assertEquals("sync publishes a snapshot", 1, published.size)
        settle()
        assertEquals("not running yet", 0, sleeping)

        engine.setRunning(true)
        engine.setRunning(true)
        settle()
        ticks(10)
        assertEquals(11, published.size)
        assertEquals(10 * AmbientEngine.TICK_NANOS, now)

        engine.setRunning(false)
        settle()
        assertEquals(0, sleeping)
        assertEquals("positions are saved on pause", 1, saved.size)
        assertEquals(11, published.size)

        engine.setRunning(true)
        settle()
        ticks(5)
        assertEquals(16, published.size)
        assertEquals("only one clock at a time", 1, mostSleeping)
        job.cancel()
        job.join()
    }

    @Test
    fun aLongStallIsNotReplayed() = runBlocking {
        val job = launch { engine.run() }
        engine.sync({ AmbientSimulation(mapOf(HeroLocation.LOBBY to scene), 1L) }, listOf(hero), emptySet())
        engine.setRunning(true)
        settle()
        now += 60_000_000_000L
        ticks(1)
        assertTrue("a burst of ${published.size} ticks", published.size <= 3)
        job.cancel()
        job.join()
    }

    @Test
    fun positionsAreSavedEveryFewSecondsNotEveryTick() = runBlocking {
        val job = launch { engine.run() }
        engine.sync({ AmbientSimulation(mapOf(HeroLocation.LOBBY to scene), 1L) }, listOf(hero), emptySet())
        engine.setRunning(true)
        settle()
        ticks(AmbientEngine.SAVE_EVERY_TICKS)
        assertEquals(1, saved.size)
        job.cancel()
        job.join()
    }
}
