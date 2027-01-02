package com.infiniteascension.game.expedition

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.usecase.AcknowledgeExpeditionUseCase
import com.infiniteascension.core.application.usecase.PlayRoundUseCase
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.application.usecase.RetreatExpeditionUseCase
import com.infiniteascension.core.application.usecase.StartExpeditionUseCase
import com.infiniteascension.core.application.usecase.StartRejection
import com.infiniteascension.core.application.usecase.StartResult
import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.combat.BattleAction
import com.infiniteascension.core.domain.combat.BattleEngine
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.progression.FloorRecord
import com.infiniteascension.game.InfiniteAscensionApplication
import com.infiniteascension.game.battle.Playback
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExpeditionStep { CLOSED, MISSIONS, PREPARATION, BATTLE, RESULT }

data class ExpeditionUiState(
    val step: ExpeditionStep = ExpeditionStep.CLOSED,
    val floorId: String? = null,
    /** The run being fought or reported, or one waiting to be resumed. */
    val run: Expedition? = null,
    /** The round being animated; commands wait until it is over. */
    val playback: Playback? = null,
    val message: String? = null,
    val busy: Boolean = false
)

/** Walks the player from the reception desk through a floor and back. */
class ExpeditionViewModel(
    private val expeditions: ExpeditionRepository,
    progress: ProgressRepository,
    private val startExpedition: StartExpeditionUseCase,
    private val playRound: PlayRoundUseCase,
    private val retreatExpedition: RetreatExpeditionUseCase,
    private val acknowledge: AcknowledgeExpeditionUseCase,
    private val recovery: RecoverHeroesUseCase,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val mutable = MutableStateFlow(ExpeditionUiState(floorId = saved[FLOOR]))
    val state: StateFlow<ExpeditionUiState> = mutable

    val floorRecords: StateFlow<List<FloorRecord>> = progress.observeFloorRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var playbacks = 0

    init {
        // After process death: come back to the screen the player was on.
        val step = ExpeditionStep.entries.firstOrNull { it.name == saved.get<String>(STEP) }
        if (step != null && step != ExpeditionStep.CLOSED) {
            perform("The expedition could not be loaded.") {
                val run = expeditions.findOpen()
                mutable.update { it.copy(run = run) }
                show(
                    when {
                        run != null && run.status != ExpeditionStatus.IN_PROGRESS -> ExpeditionStep.RESULT
                        step == ExpeditionStep.BATTLE && run != null -> ExpeditionStep.BATTLE
                        step == ExpeditionStep.PREPARATION && mutable.value.floorId != null -> step
                        step == ExpeditionStep.RESULT -> ExpeditionStep.CLOSED
                        else -> ExpeditionStep.MISSIONS
                    }
                )
            }
        }
    }

    /** The reception desk: a result that was never seen comes first. */
    fun open() {
        show(ExpeditionStep.MISSIONS)
        perform("Missions could not be loaded.") {
            recovery.resolve()
            val run = expeditions.findOpen()
            mutable.update { it.copy(run = run, playback = null) }
            if (run != null && run.status != ExpeditionStatus.IN_PROGRESS) show(ExpeditionStep.RESULT)
        }
    }

    fun chooseFloor(id: String) {
        saved[FLOOR] = id
        mutable.update { it.copy(floorId = id, message = null) }
        show(ExpeditionStep.PREPARATION)
    }

    fun start(heroId: String) {
        val floor = mutable.value.floorId ?: return
        perform("The expedition could not start.") {
            when (val result = startExpedition(DungeonId(floor), listOf(HeroId(heroId)))) {
                is StartResult.Started -> {
                    mutable.update { it.copy(run = result.expedition, playback = null) }
                    show(ExpeditionStep.BATTLE)
                }
                is StartResult.Rejected -> mutable.update { it.copy(message = explain(result.reason)) }
            }
        }
    }

    fun resume() {
        if (mutable.value.run?.status == ExpeditionStatus.IN_PROGRESS) show(ExpeditionStep.BATTLE)
    }

    fun act(action: BattleAction) {
        val current = mutable.value
        val run = current.run ?: return
        if (current.playback != null || run.status != ExpeditionStatus.IN_PROGRESS ||
            !BattleEngine.canUse(run.battle, action)
        ) return
        perform("That action could not be saved. Try again.") {
            val lead = run.battle.leadIndex
            val played = playRound(run.id, run.battle.round, action)
            if (played == null) {
                // The stored fight has moved on; show it as it is.
                val latest = expeditions.findById(run.id)
                mutable.update { it.copy(run = latest) }
                if (latest?.status != ExpeditionStatus.IN_PROGRESS) show(ExpeditionStep.RESULT)
            } else {
                val playback = Playback(
                    ++playbacks, played.events, run.battle.party[lead].hp, run.battle.enemyHp
                )
                mutable.update { it.copy(run = played.expedition, playback = playback) }
            }
        }
    }

    fun playbackFinished(id: Int) {
        val current = mutable.value
        if (current.playback?.id != id) return
        mutable.update { it.copy(playback = null) }
        if (current.run?.status != ExpeditionStatus.IN_PROGRESS) show(ExpeditionStep.RESULT)
    }

    fun retreat() {
        val run = mutable.value.run ?: return
        if (mutable.value.playback != null) return
        perform("The retreat could not be saved.") {
            retreatExpedition(run.id)
            val latest = expeditions.findById(run.id)
            mutable.update { it.copy(run = latest) }
            show(ExpeditionStep.RESULT)
        }
    }

    /** Leaves the result screen and returns to the room. Nothing is granted here. */
    fun finish() {
        val run = mutable.value.run
        perform("The result could not be closed.") {
            if (run != null) acknowledge(run.id)
            saved[FLOOR] = null
            mutable.update { it.copy(run = null, playback = null, floorId = null) }
            show(ExpeditionStep.CLOSED)
        }
    }

    /** One step back. A running battle is left only through [retreat]. */
    fun back() {
        when (mutable.value.step) {
            ExpeditionStep.MISSIONS -> show(ExpeditionStep.CLOSED)
            ExpeditionStep.PREPARATION -> show(ExpeditionStep.MISSIONS)
            ExpeditionStep.RESULT -> finish()
            ExpeditionStep.BATTLE, ExpeditionStep.CLOSED -> Unit
        }
    }

    private fun show(step: ExpeditionStep) {
        saved[STEP] = step.name
        mutable.update { it.copy(step = step) }
    }

    /** One database action at a time, so a double tap cannot do anything twice. */
    private fun perform(failure: String, block: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("Expedition", failure, error)
                mutable.update { it.copy(message = failure) }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }

    private fun explain(reason: StartRejection) = when (reason) {
        StartRejection.UNKNOWN_FLOOR -> "This floor does not exist."
        StartRejection.FLOOR_LOCKED -> "This floor is still locked."
        StartRejection.EXPEDITION_IN_PROGRESS -> "An expedition is already under way."
        StartRejection.INVALID_PARTY -> "This party cannot enter."
        StartRejection.HERO_UNAVAILABLE -> "That hero cannot leave right now."
        StartRejection.HERO_EXHAUSTED -> "That hero is too tired. Let them rest first."
    }

    companion object {
        private const val STEP = "expeditionStep"
        private const val FLOOR = "expeditionFloor"

        fun factory(game: InfiniteAscensionApplication) = viewModelFactory {
            initializer {
                val clock: () -> Long = System::currentTimeMillis
                ExpeditionViewModel(
                    game.expeditionRepository,
                    game.progressRepository,
                    StartExpeditionUseCase(
                        game.transaction, game.heroRepository, game.expeditionRepository,
                        game.progressRepository, game.inventoryRepository,
                        clock, { Random.nextLong() }, { UUID.randomUUID().toString() }
                    ),
                    PlayRoundUseCase(
                        game.transaction, game.heroRepository, game.expeditionRepository,
                        game.progressRepository, game.inventoryRepository, game.resourceRepository,
                        game.facilityUnlocks, game.baseRepository, game.relationships, clock
                    ),
                    RetreatExpeditionUseCase(
                        game.transaction, game.heroRepository, game.expeditionRepository, game.baseRepository,
                        game.progressRepository, game.relationships, clock
                    ),
                    AcknowledgeExpeditionUseCase(game.transaction, game.expeditionRepository),
                    game.recovery,
                    createSavedStateHandle()
                )
            }
        }
    }
}
