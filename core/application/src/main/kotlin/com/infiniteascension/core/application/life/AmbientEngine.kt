package com.infiniteascension.core.application.life

import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.life.AmbientActor
import com.infiniteascension.core.domain.life.AmbientRules
import com.infiniteascension.core.domain.life.AmbientSimulation
import com.infiniteascension.core.domain.life.HeroPosition
import com.infiniteascension.core.domain.life.TravelRequest
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/**
 * Drives an [AmbientSimulation] in fixed steps away from the UI thread. The simulation is only
 * touched while holding [lock], so a tick and a change of location never run together.
 * [publish], [travel] and [save] are called on [context] and must be safe to call from there.
 */
class AmbientEngine(
    private val context: CoroutineContext,
    private val publish: (List<AmbientActor>) -> Unit,
    private val travel: (TravelRequest) -> Unit,
    private val save: (List<HeroPosition>) -> Unit,
    private val nanoTime: () -> Long = System::nanoTime,
    private val pause: suspend (Long) -> Unit = { delay((it + 999_999L) / 1_000_000L) }
) {
    private val lock = Mutex()
    private var simulation: AmbientSimulation? = null
    private val running = MutableStateFlow(false)
    private val ready = MutableStateFlow(false)

    fun setRunning(value: Boolean) {
        running.value = value
    }

    /** Hands the latest Heroes to the simulation, which [create] builds the first time. */
    suspend fun sync(create: () -> AmbientSimulation, heroes: List<Hero>, open: Set<HeroLocation>) {
        withContext(context) {
            lock.withLock {
                val current = simulation ?: create().also { simulation = it }
                current.sync(heroes, open)
                publish(current.actors())
            }
            ready.value = true
        }
    }

    /** Runs the clock until cancelled. Call it once. */
    suspend fun run(): Unit = withContext(context) {
        combine(running, ready) { on, built -> on && built }
            .distinctUntilChanged()
            .collectLatest { on -> if (on) tickUntilStopped() }
    }

    private suspend fun tickUntilStopped() {
        var due = nanoTime() + TICK_NANOS
        var ticks = 0
        try {
            while (true) {
                val wait = due - nanoTime()
                if (wait > 0) {
                    pause(wait)
                    continue
                }
                // After a stall, carry on from now instead of replaying everything missed.
                if (-wait > MAX_LAG_NANOS) due = nanoTime()
                lock.withLock {
                    val current = simulation ?: return@withLock
                    val requests = current.tick()
                    publish(current.actors())
                    requests.forEach(travel)
                    if (++ticks % SAVE_EVERY_TICKS == 0) save(current.positions())
                }
                due += TICK_NANOS
                yield()
            }
        } finally {
            withContext(NonCancellable) {
                lock.withLock { simulation?.let { save(it.positions()) } }
            }
        }
    }

    companion object {
        const val TICK_NANOS = 1_000_000_000L / AmbientRules.TICKS_PER_SECOND
        const val MAX_LAG_NANOS = TICK_NANOS * 5
        const val SAVE_EVERY_TICKS = 5 * AmbientRules.TICKS_PER_SECOND
    }
}
