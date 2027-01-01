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
import com.infiniteascension.core.application.usecase.GetHeroDetailsUseCase
import com.infiniteascension.core.application.usecase.ManageEquipmentUseCase
import com.infiniteascension.core.application.usecase.MoveHeroUseCase
import com.infiniteascension.core.application.usecase.ObserveHeroRosterUseCase
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.common.EquipmentId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.isOpenToHeroes
import com.infiniteascension.game.InfiniteAscensionApplication
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HeroManagementViewModel(
    observeRoster: ObserveHeroRosterUseCase,
    getDetails: GetHeroDetailsUseCase,
    inventoryRepository: InventoryRepository,
    progress: ProgressRepository,
    baseRepository: BaseRepository,
    private val moveHero: MoveHeroUseCase,
    private val equipment: ManageEquipmentUseCase,
    private val recovery: RecoverHeroesUseCase,
    private val state: SavedStateHandle
) : ViewModel() {
    private val sharing = SharingStarted.WhileSubscribed(5_000)
    private var resolving = false

    /** Null while loading. */
    val roster: StateFlow<List<Hero>?> = observeRoster().stateIn(viewModelScope, sharing, null)

    val selectedId: StateFlow<String?> = state.getStateFlow<String?>(KEY, null)

    val selected: StateFlow<Hero?> = selectedId
        .flatMapLatest { id -> if (id == null) flowOf(null) else getDetails(HeroId(id)) }
        .stateIn(viewModelScope, sharing, null)

    /** Equipment, rest timers and the places a Hero can be sent to. */
    val gear: StateFlow<HeroGear> =
        combine(
            inventoryRepository.observeAll(),
            progress.observeRecoveries(),
            baseRepository.observeRooms()
        ) { inventory, recoveries, rooms ->
            val open = rooms.filter { it.isOpenToHeroes() }.map { HeroLocation.of(it.type) }
            HeroGear(inventory, recoveries, listOf(HeroLocation.BASE_WORLD) + open.sortedBy { it.ordinal })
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

    /** Called on a timer while somebody rests; overlapping calls are dropped. */
    fun resolveRecoveries() {
        if (resolving) return
        resolving = true
        viewModelScope.launch {
            try {
                recovery.resolve()
            } finally {
                resolving = false
            }
        }
    }

    companion object {
        private const val KEY = "heroId"

        fun factory(game: InfiniteAscensionApplication) = viewModelFactory {
            initializer {
                val repository: HeroRepository = game.heroRepository
                HeroManagementViewModel(
                    ObserveHeroRosterUseCase(repository),
                    GetHeroDetailsUseCase(repository),
                    game.inventoryRepository,
                    game.progressRepository,
                    game.baseRepository,
                    MoveHeroUseCase(game.transaction, repository, game.baseRepository),
                    ManageEquipmentUseCase(game.transaction, repository, game.inventoryRepository),
                    game.recovery,
                    createSavedStateHandle()
                )
            }
        }
    }
}
