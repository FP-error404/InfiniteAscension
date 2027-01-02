package com.infiniteascension.game

import android.app.Activity
import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import com.infiniteascension.core.application.life.ConditionCoordinator
import com.infiniteascension.core.application.life.nextConditionDeadline
import com.infiniteascension.core.application.player.InteriorPositionStore
import com.infiniteascension.core.application.player.PlayerStateSaver
import com.infiniteascension.core.application.usecase.GrantStarterTraitsUseCase
import com.infiniteascension.core.application.usecase.RecordRelationshipUseCase
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.application.usecase.SaveHeroPositionsUseCase
import com.infiniteascension.core.application.usecase.SeedBaseRoomsUseCase
import com.infiniteascension.core.application.usecase.SeedDevelopmentHeroUseCase
import com.infiniteascension.core.application.usecase.SyncFacilityUnlocksUseCase
import com.infiniteascension.core.application.usecase.TrainingUseCase
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomExpeditionRepository
import com.infiniteascension.core.data.repository.RoomHeroPositionRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomInteriorPositionRepository
import com.infiniteascension.core.data.repository.RoomInventoryRepository
import com.infiniteascension.core.data.repository.RoomPlayerBaseRepository
import com.infiniteascension.core.data.repository.RoomProgressRepository
import com.infiniteascension.core.data.repository.RoomRelationshipRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.core.data.repository.RoomTrainingRepository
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
    val trainingRepository: RoomTrainingRepository by lazy { RoomTrainingRepository(database) }
    val relationshipRepository: RoomRelationshipRepository by lazy { RoomRelationshipRepository(database) }
    val relationships: RecordRelationshipUseCase by lazy {
        RecordRelationshipUseCase(transaction, heroRepository, relationshipRepository, System::currentTimeMillis)
    }
    val recovery: RecoverHeroesUseCase by lazy {
        RecoverHeroesUseCase(
            transaction, heroRepository, progressRepository, baseRepository, System::currentTimeMillis
        )
    }
    val training: TrainingUseCase by lazy {
        TrainingUseCase(
            transaction, heroRepository, baseRepository, trainingRepository, progressRepository,
            relationships, System::currentTimeMillis
        )
    }

    /** Finishes rests and training for the whole process, whichever screen is open. */
    private val conditions: ConditionCoordinator by lazy {
        ConditionCoordinator(
            deadlines = nextConditionDeadline(progressRepository, trainingRepository),
            resolve = {
                // Training first: finishing it can send a spent Hero straight to rest.
                training.resolve()
                recovery.resolve()
            },
            sharedTime = relationships::sharedTime,
            clock = System::currentTimeMillis,
            onError = { Log.e("HeroLife", "Conditions not resolved", it) }
        )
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
        watchForeground()
        // In order, because unlocks and the coordinator read what the first steps create.
        scope.launch {
            step { SeedBaseRoomsUseCase(baseRepository)() }
            if (debug) step { seedDevelopmentResources() }
            step { SeedDevelopmentHeroUseCase(heroRepository)() }
            // Saves made before personality existed get the starter's traits once.
            step { GrantStarterTraitsUseCase(transaction, heroRepository)() }
            step { facilityUnlocks() }
            // Never returns; it resolves as soon as the app is in front.
            step { conditions.run() }
        }
    }

    /** In front while any activity is started, so coming back resolves what ended meanwhile. */
    private fun watchForeground() {
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0

            override fun onActivityStarted(activity: Activity) {
                if (++started == 1) conditions.setForeground(true)
            }

            override fun onActivityStopped(activity: Activity) {
                if (--started == 0) conditions.setForeground(false)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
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
