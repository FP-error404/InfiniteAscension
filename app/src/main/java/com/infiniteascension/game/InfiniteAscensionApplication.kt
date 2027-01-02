package com.infiniteascension.game

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.infiniteascension.core.application.player.InteriorPositionStore
import com.infiniteascension.core.application.player.PlayerStateSaver
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.application.usecase.SaveHeroPositionsUseCase
import com.infiniteascension.core.application.usecase.SeedBaseRoomsUseCase
import com.infiniteascension.core.application.usecase.SeedDevelopmentHeroUseCase
import com.infiniteascension.core.application.usecase.SyncFacilityUnlocksUseCase
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomExpeditionRepository
import com.infiniteascension.core.data.repository.RoomHeroPositionRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomInteriorPositionRepository
import com.infiniteascension.core.data.repository.RoomInventoryRepository
import com.infiniteascension.core.data.repository.RoomPlayerBaseRepository
import com.infiniteascension.core.data.repository.RoomProgressRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.core.data.repository.RoomTransactionRunner
import com.infiniteascension.core.domain.life.HeroPosition
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.world.WorldAssets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InfiniteAscensionApplication : Application() {
    val database: GameDatabase by lazy { GameDatabase.create(this) }
    val heroRepository: RoomHeroRepository by lazy { RoomHeroRepository(database) }
    val baseRepository: RoomBaseRepository by lazy { RoomBaseRepository(database) }
    val resourceRepository: RoomResourceRepository by lazy { RoomResourceRepository(database) }
    val worldAssets: WorldAssets by lazy { WorldAssets.load(assets) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val transaction: RoomTransactionRunner by lazy { RoomTransactionRunner(database) }
    val expeditionRepository: RoomExpeditionRepository by lazy { RoomExpeditionRepository(database) }
    val progressRepository: RoomProgressRepository by lazy { RoomProgressRepository(database) }
    val inventoryRepository: RoomInventoryRepository by lazy { RoomInventoryRepository(database) }
    val facilityUnlocks: SyncFacilityUnlocksUseCase by lazy {
        SyncFacilityUnlocksUseCase(transaction, baseRepository, progressRepository)
    }
    val recovery: RecoverHeroesUseCase by lazy {
        RecoverHeroesUseCase(transaction, heroRepository, progressRepository, System::currentTimeMillis)
    }
    val playerRepository: RoomPlayerBaseRepository by lazy { RoomPlayerBaseRepository(database) }

    /** Lives as long as the process, so a save requested while leaving still completes. */
    val playerStateSaver: PlayerStateSaver by lazy {
        PlayerStateSaver(playerRepository, scope) { Log.e("PlayerState", "Position not saved", it) }
    }

    /** Also process-wide, for the same reason. One position per room. */
    val interiorPositions: InteriorPositionStore by lazy {
        InteriorPositionStore(RoomInteriorPositionRepository(database), scope) {
            Log.e("PlayerState", "Interior position not saved or read", it)
        }
    }

    val heroPositionRepository: RoomHeroPositionRepository by lazy { RoomHeroPositionRepository(database) }
    private val positionWrites = Mutex()

    /** Process-wide as well, so the places saved while leaving are not lost. */
    fun saveHeroPositions(positions: List<HeroPosition>) {
        scope.launch {
            positionWrites.withLock {
                runCatching {
                    SaveHeroPositionsUseCase(transaction, heroRepository, heroPositionRepository)(positions)
                }.onFailure { Log.e("HeroLife", "Positions not saved", it) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val debug = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        // In order, because unlocks and recovery read what the first steps create.
        scope.launch {
            step { SeedBaseRoomsUseCase(baseRepository)() }
            if (debug) step { seedDevelopmentResources() }
            step { SeedDevelopmentHeroUseCase(heroRepository)() }
            step { facilityUnlocks() }
            step { recovery.resolve() }
        }
    }

    private suspend fun step(block: suspend () -> Unit) {
        runCatching { block() }.onFailure { Log.e("GameInit", "Initialization failed", it) }
    }

    /** Provisional economy values, debug builds only. */
    private suspend fun seedDevelopmentResources() {
        if (!resourceRepository.isEmpty()) return
        resourceRepository.save(
            ResourceWallet.of(
                mapOf(
                    ResourceType.GOLD to 12_500L,
                    ResourceType.CRYSTAL to 250L,
                    ResourceType.SUMMON_TICKET to 3L
                )
            )
        )
    }
}
