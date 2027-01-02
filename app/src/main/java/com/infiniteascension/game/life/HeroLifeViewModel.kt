package com.infiniteascension.game.life

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.infiniteascension.core.application.usecase.MoveHeroUseCase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.isOpenToHeroes
import com.infiniteascension.core.domain.life.AmbientRules
import com.infiniteascension.core.domain.life.AmbientSimulation
import com.infiniteascension.core.domain.life.HeroPosition
import com.infiniteascension.core.domain.life.Scene
import com.infiniteascension.game.InfiniteAscensionApplication
import com.infiniteascension.game.world.Point
import com.infiniteascension.game.world.WorldHeroActor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the clock of the ambient simulation. It runs only while the game is in front and the
 * base can be seen. Everything here happens on the main thread; a tick is a few heroes and an
 * occasional small path search.
 */
class HeroLifeViewModel(
    loadScenes: () -> Map<HeroLocation, Scene>,
    heroes: Flow<List<Hero>>,
    rooms: Flow<List<Room>>,
    loadPositions: suspend () -> List<HeroPosition>,
    private val savePositions: (List<HeroPosition>) -> Unit,
    private val move: suspend (HeroId, HeroLocation) -> Unit,
    seed: Long
) : ViewModel() {
    private val mutableActors = MutableStateFlow<Map<HeroLocation, List<WorldHeroActor>>>(emptyMap())

    /** Who is drawn where. Views collect this directly, so a tick recomposes nothing. */
    val actors: StateFlow<Map<HeroLocation, List<WorldHeroActor>>> = mutableActors.asStateFlow()

    private var simulation: AmbientSimulation? = null
    private var clock: Job? = null
    private var resumed = false
    private var visible = true

    init {
        viewModelScope.launch {
            val scenes = runCatching { withContext(Dispatchers.IO) { loadScenes() } }
                // The world view reports the same failure to the player.
                .onFailure { Log.e(TAG, "Floors not built", it) }
                .getOrNull() ?: return@launch
            val saved = runCatching { loadPositions() }
                .onFailure { Log.e(TAG, "Positions not read", it) }
                .getOrDefault(emptyList())
            val created = AmbientSimulation(scenes, seed, saved)
            combine(heroes, rooms) { roster, base -> roster to base }.collect { (roster, base) ->
                val open = base.filter { it.isOpenToHeroes() }.map { HeroLocation.of(it.type) }
                created.sync(roster, open.toSet() + HeroLocation.BASE_WORLD)
                simulation = created
                publish(created)
                updateClock()
            }
        }
    }

    fun resume() {
        resumed = true
        updateClock()
    }

    fun pause() {
        resumed = false
        updateClock()
    }

    /** False while another screen covers the base and its rooms. */
    fun setVisible(value: Boolean) {
        visible = value
        updateClock()
    }

    private fun updateClock() {
        val running = resumed && visible && simulation != null
        if (running && clock == null) {
            clock = viewModelScope.launch {
                var ticks = 0
                while (isActive) {
                    delay(1_000L / AmbientRules.TICKS_PER_SECOND)
                    step()
                    if (++ticks % SAVE_EVERY_TICKS == 0) save()
                }
            }
        } else if (!running && clock != null) {
            clock?.cancel()
            clock = null
            save()
        }
    }

    private fun step() {
        val current = simulation ?: return
        val requests = current.tick()
        publish(current)
        requests.forEach { request ->
            viewModelScope.launch {
                // The use case decides; a refusal just leaves the Hero where they are.
                runCatching { move(request.heroId, request.destination) }
                    .onFailure { Log.e(TAG, "Hero not moved", it) }
            }
        }
    }

    private fun publish(current: AmbientSimulation) {
        mutableActors.value = current.actors().groupBy({ it.location }) {
            WorldHeroActor(
                it.heroId.value,
                Point(it.position.x.roundToInt(), it.position.y.roundToInt()),
                it.facingLeft,
                it.action
            )
        }
    }

    private fun save() {
        simulation?.let { savePositions(it.positions()) }
    }

    companion object {
        private const val TAG = "HeroLife"
        private const val SAVE_EVERY_TICKS = 5 * AmbientRules.TICKS_PER_SECOND

        fun factory(game: InfiniteAscensionApplication) = viewModelFactory {
            initializer {
                val move = MoveHeroUseCase(game.transaction, game.heroRepository, game.baseRepository)
                HeroLifeViewModel(
                    { HeroScenes.build(game.worldAssets.manifest) },
                    game.heroRepository.observeAll(),
                    game.baseRepository.observeRooms(),
                    { game.heroPositionRepository.all() },
                    game::saveHeroPositions,
                    { id, destination -> move(id, destination) },
                    System.currentTimeMillis()
                )
            }
        }
    }
}
