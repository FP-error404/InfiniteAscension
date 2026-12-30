package com.infiniteascension.game.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.usecase.GetHeroDetailsUseCase
import com.infiniteascension.core.application.usecase.ObserveHeroRosterUseCase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

@OptIn(ExperimentalCoroutinesApi::class)
class HeroManagementViewModel(
    observeRoster: ObserveHeroRosterUseCase,
    getDetails: GetHeroDetailsUseCase,
    private val state: SavedStateHandle
) : ViewModel() {
    private val sharing = SharingStarted.WhileSubscribed(5_000)

    /** Null while loading. */
    val roster: StateFlow<List<Hero>?> = observeRoster().stateIn(viewModelScope, sharing, null)

    val selected: StateFlow<Hero?> = state.getStateFlow<String?>(KEY, null)
        .flatMapLatest { id -> if (id == null) flowOf(null) else getDetails(HeroId(id)) }
        .stateIn(viewModelScope, sharing, null)

    fun select(id: String) {
        state[KEY] = id
    }

    companion object {
        private const val KEY = "heroId"

        fun factory(repository: HeroRepository) = viewModelFactory {
            initializer {
                HeroManagementViewModel(
                    ObserveHeroRosterUseCase(repository),
                    GetHeroDetailsUseCase(repository),
                    createSavedStateHandle()
                )
            }
        }
    }
}
