package com.infiniteascension.game.ui

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.infiniteascension.core.application.player.InteriorPositionStore
import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.application.player.PlayerStateSaver
import com.infiniteascension.core.application.repository.PlayerBaseRepository
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.game.interior.InteriorWorld
import com.infiniteascension.game.navigation.NavigationState
import com.infiniteascension.game.navigation.RoomNavigationController
import com.infiniteascension.game.world.WorldAssets
import com.infiniteascension.game.world.WorldCollisionData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [assets] and [session] arrive together once the world and the saved position are read. */
data class BaseWorldUiState(
    val assets: WorldAssets? = null,
    val session: PlayerSession? = null,
    val loadFailed: Boolean = false,
    val navigation: NavigationState = NavigationState(),
    /** The walk inside the current room; null outside and while its position is being read. */
    val interiorSession: PlayerSession? = null
)

/**
 * Holds what must survive the screen: the player session and where the player is in the
 * base. Both outlive entering a room, so coming back never moves or reloads anything.
 */
class BaseWorldViewModel(
    loadAssets: () -> WorldAssets,
    private val repository: PlayerBaseRepository,
    private val saver: PlayerStateSaver,
    private val interiors: InteriorPositionStore,
    private val saved: SavedStateHandle
) : ViewModel() {
    private val navigator = RoomNavigationController()
    private var foreground = false
    private var interiorRoom: RoomType? = null
    private var interiorJob: Job? = null

    private val mutableState = MutableStateFlow(
        BaseWorldUiState(navigation = NavigationState(interior = roomIn(INTERIOR), inspected = roomIn(INSPECTED)))
    )
    val state: StateFlow<BaseWorldUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val assets = try {
                withContext(Dispatchers.IO) { loadAssets() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e(TAG, "World assets could not be loaded", failure)
                mutableState.update { it.copy(loadFailed = true) }
                return@launch
            }
            val session = PlayerSession(
                WorldCollisionData.create(assets.manifest), restore(assets), saver::submit
            )
            if (!foreground) session.pause()
            mutableState.update { it.copy(assets = assets, session = session) }
            // The app may have been recreated while the player was inside a room.
            openInterior(mutableState.value.navigation.interior)
        }
    }

    private suspend fun restore(assets: WorldAssets): PlayerBaseState {
        val stored = try {
            repository.load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e(TAG, "Saved position could not be read", failure)
            null
        }
        val spawn = assets.manifest.playerSpawn
        return stored ?: PlayerBaseState(WorldPosition(spawn.x.toFloat(), spawn.y.toFloat()))
    }

    fun resume() {
        foreground = true
        mutableState.value.session?.resume()
        mutableState.value.interiorSession?.resume()
    }

    /** Called when the app leaves the foreground: movement stops and the position is saved. */
    fun pause() {
        foreground = false
        mutableState.value.session?.pause()
        mutableState.value.interiorSession?.pause()
    }

    fun tapBuilding(type: RoomType?, rooms: List<Room>) {
        val next = navigator.tap(mutableState.value.navigation, type, rooms)
        if (next.interior != null) {
            mutableState.value.session?.let {
                it.release()
                it.save()
            }
        }
        show(next)
    }

    fun back() = show(navigator.back())

    private fun show(navigation: NavigationState) {
        saved[INTERIOR] = navigation.interior?.name
        saved[INSPECTED] = navigation.inspected?.name
        mutableState.update { it.copy(navigation = navigation) }
        openInterior(navigation.interior)
    }

    /** Keeps at most one interior session: the room on screen. Leaving stops and saves it. */
    private fun openInterior(room: RoomType?) {
        if (room == interiorRoom) return
        val assets = mutableState.value.assets ?: return
        interiorJob?.cancel()
        mutableState.value.interiorSession?.let {
            it.release()
            it.save()
        }
        mutableState.update { it.copy(interiorSession = null) }
        interiorRoom = room
        if (room == null) return
        interiorJob = viewModelScope.launch {
            val interior = assets.manifest.interiors.getValue(room)
            val session = interiors.open(
                room,
                InteriorWorld.collision(assets.manifest, interior),
                WorldPosition(interior.player.x.toFloat(), interior.player.y.toFloat())
            )
            if (!foreground) session.pause()
            mutableState.update { it.copy(interiorSession = session) }
        }
    }

    private fun roomIn(key: String): RoomType? =
        saved.get<String>(key)?.let { name -> RoomType.entries.firstOrNull { it.name == name } }

    companion object {
        private const val TAG = "BaseWorld"
        private const val INTERIOR = "interior"
        private const val INSPECTED = "inspected"

        fun factory(
            loadAssets: () -> WorldAssets,
            repository: PlayerBaseRepository,
            saver: PlayerStateSaver,
            interiors: InteriorPositionStore
        ) = viewModelFactory {
            initializer {
                BaseWorldViewModel(loadAssets, repository, saver, interiors, createSavedStateHandle())
            }
        }
    }
}
