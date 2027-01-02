package com.infiniteascension.game.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.InventoryRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.RelationshipRepository
import com.infiniteascension.core.application.repository.TrainingRepository
import com.infiniteascension.core.application.usecase.GetHeroDetailsUseCase
import com.infiniteascension.core.application.usecase.ManageEquipmentUseCase
import com.infiniteascension.core.application.usecase.MoveHeroUseCase
import com.infiniteascension.core.application.usecase.ObserveHeroRosterUseCase
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.application.usecase.TrainingStartResult
import com.infiniteascension.core.application.usecase.TrainingUseCase
import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.isOpenToHeroes
import com.infiniteascension.core.domain.training.TrainingProgram
import com.infiniteascension.game.InfiniteAscensionApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HeroManagementViewModel(
    observeRoster: ObserveHeroRosterUseCase,
    getDetails: GetHeroDetailsUseCase,
    inventoryRepository: InventoryRepository,
    progress: ProgressRepository,
    baseRepository: BaseRepository,
    trainingRepository: TrainingRepository,
    relationshipRepository: RelationshipRepository,
    private val moveHero: MoveHeroUseCase,
    private val equipment: ManageEquipmentUseCase,
    private val recovery: RecoverHeroesUseCase,
    private val training: TrainingUseCase,
    private val state: SavedStateHandle
) : ViewModel() {
    private val sharing = SharingStarted.WhileSubscribed(5_000)
    private val trainingNotice = MutableStateFlow<String?>(null)

    /** Null while loading. */
    val roster: StateFlow<List<Hero>?> = observeRoster().stateIn(viewModelScope, sharing, null)

    val selectedId: StateFlow<String?> = state.getStateFlow<String?>(KEY, null)

    val selected: StateFlow<Hero?> = selectedId
        .flatMapLatest { id -> if (id == null) flowOf(null) else getDetails(HeroId(id)) }
        .stateIn(viewModelScope, sharing, null)

    private val belongings = combine(
        inventoryRepository.observeAll(),
        progress.observeRecoveries(),
        baseRepository.observeRooms()
    ) { inventory, recoveries, rooms ->
        val open = rooms.filter { it.isOpenToHeroes() }.map { HeroLocation.of(it.type) }
        HeroGear(inventory, recoveries, listOf(HeroLocation.BASE_WORLD) + open.sortedBy { it.ordinal })
    }

    /** Equipment, timers, relationships and the places a Hero can be sent to. */
    val gear: StateFlow<HeroGear> =
        combine(
            belongings,
            trainingRepository.observeAll(),
            relationshipRepository.observeAll(),
            trainingNotice
        ) { base, sessions, relationships, notice ->
            base.copy(
                training = sessions.associateBy { it.heroId },
                relationships = relationships,
                trainingNotice = notice
            )
        }
            .stateIn(viewModelScope, sharing, HeroGear())

    fun select(id: String) {
        state[KEY] = id
    }

    fun clearSelection() {
        state[KEY] = null
    }

    fun equip(itemId: String, heroId: String) {
        viewModelScope.launch { equipment.equip(EquipmentId(itemId), HeroId(heroId)) }
    }

    fun unequip(itemId: String) {
        viewModelScope.launch { equipment.unequip(EquipmentId(itemId)) }
    }

    fun rest(heroId: String) {
        viewModelScope.launch { recovery.startRest(HeroId(heroId)) }
    }

    fun move(heroId: String, destination: HeroLocation) {
        viewModelScope.launch { moveHero(HeroId(heroId), destination) }
    }

    fun startTraining(heroId: String, program: TrainingProgram) {
        viewModelScope.launch {
            val refusal = when (val result = training.start(HeroId(heroId), program)) {
                is TrainingStartResult.Started -> null
                is TrainingStartResult.Blocked -> blockText(result.reason)
                TrainingStartResult.RoomClosed -> "The Training Room is not open yet."
                TrainingStartResult.UnknownHero -> "That hero is gone."
            }
            trainingNotice.value = refusal
            if (refusal != null) {
                delay(NOTICE_MILLIS)
                trainingNotice.compareAndSet(refusal, null)
            }
        }
    }

    fun stopTraining(heroId: String) {
        viewModelScope.launch {
            training.stop(HeroId(heroId))
            trainingNotice.value = null
        }
    }

    companion object {
        private const val KEY = "heroId"
        private const val NOTICE_MILLIS = 4_000L

        fun factory(game: InfiniteAscensionApplication) = viewModelFactory {
            initializer {
                val repository: HeroRepository = game.heroRepository
                HeroManagementViewModel(
                    ObserveHeroRosterUseCase(repository),
                    GetHeroDetailsUseCase(repository),
                    game.inventoryRepository,
                    game.progressRepository,
                    game.baseRepository,
                    game.trainingRepository,
                    game.relationshipRepository,
                    MoveHeroUseCase(game.transaction, repository, game.baseRepository),
                    ManageEquipmentUseCase(game.transaction, repository, game.inventoryRepository),
                    game.recovery,
                    game.training,
                    createSavedStateHandle()
                )
            }
        }
    }
}
