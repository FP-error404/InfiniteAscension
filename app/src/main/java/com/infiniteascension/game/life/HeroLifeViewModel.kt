package com.infiniteascension.game.life

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.infiniteascension.core.application.life.AmbientEngine
import com.infiniteascension.core.application.usecase.MoveHeroUseCase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.isOpenToHeroes
import com.infiniteascension.core.domain.life.AmbientActor
import com.infiniteascension.core.domain.life.AmbientSimulation
import com.infiniteascension.core.domain.life.HeroPosition
import com.infiniteascension.core.domain.life.Scene
import com.infiniteascension.core.domain.life.TravelRequest
import com.infiniteascension.game.InfiniteAscensionApplication
import com.infiniteascension.game.world.Point
import com.infiniteascension.game.world.WorldHeroActor
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Connects the ambient simulation to the app. It runs only while the game is in front and the
 * base can be seen. Ticks and path searches happen off the main thread in [AmbientEngine];
 * views only ever receive finished snapshots.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HeroLifeViewModel(
    loadScenes: () -> Map<HeroLocation, Scene>,
    heroes: Flow<List<Hero>>,
    rooms: Flow<List<Room>>,
    loadPositions: suspend () -> List<HeroPosition>,
    savePositions: (List<HeroPosition>) -> Unit,
    private val move: suspend (HeroId, HeroLocation, HeroLocation) -> Unit,
    seed: Long
) : ViewModel() {
    private val mutableActors = MutableStateFlow<Map<HeroLocation, List<WorldHeroActor>>>(emptyMap())

    /** Who is drawn where. Views collect this directly, so a tick recomposes nothing. */
    val actors: StateFlow<Map<HeroLocation, List<WorldHeroActor>>> = mutableActors.asStateFlow()

    // One lane of the CPU pool: the simulation is not thread safe and needs no more than that.
    private val engine = AmbientEngine(
        Dispatchers.Default.limitedParallelism(1), ::publish, ::travel, savePositions
    )
    private var resumed = false
    private var visible = true

    init {
        viewModelScope.launch { engine.run() }
        viewModelScope.launch {
            val scenes = runCatching { withContext(Dispatchers.Default) { loadScenes() } }
                // The world view reports the same failure to the player.
                .onFailure { Log.e(TAG, "Floors not built", it) }
                .getOrNull() ?: return@launch
            val saved = runCatching { loadPositions() }
                .onFailure { Log.e(TAG, "Positions not read", it) }
                .getOrDefault(emptyList())
            combine(heroes, rooms) { roster, base -> roster to base }.collect { (roster, base) ->
                val open = base.filter { it.isOpenToHeroes() }.map { HeroLocation.of(it.type) }
                engine.sync(
                    { AmbientSimulation(scenes, seed, saved) },
                    roster,
                    open.toSet() + HeroLocation.BASE_WORLD
                )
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

    private fun updateClock() = engine.setRunning(resumed && visible)

    private fun travel(request: TravelRequest) {
        viewModelScope.launch {
            // The use case decides; a refusal just leaves the Hero where they are.
            runCatching { move(request.heroId, request.destination, request.origin) }
                .onFailure { Log.e(TAG, "Hero not moved", it) }
        }
    }

    private fun publish(actors: List<AmbientActor>) {
        mutableActors.value = actors.groupBy({ it.location }) {
            WorldHeroActor(
                it.heroId.value,
                Point(it.position.x.roundToInt(), it.position.y.roundToInt()),
                it.facingLeft,
                it.action
            )
        }
    }

    companion object {
        private const val TAG = "HeroLife"

        fun factory(game: InfiniteAscensionApplication) = viewModelFactory {
            initializer {
                val move = MoveHeroUseCase(game.transaction, game.heroRepository, game.baseRepository)
                HeroLifeViewModel(
                    { HeroScenes.build(game.worldAssets.manifest) },
                    game.heroRepository.observeAll(),
                    game.baseRepository.observeRooms(),
                    { game.heroPositionRepository.all() },
                    game::saveHeroPositions,
                    { id, destination, origin -> move(id, destination, origin) },
                    System.currentTimeMillis()
                )
            }
        }
    }
}
