package com.infiniteascension.game

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.infiniteascension.core.application.player.InteriorPositionStore
import com.infiniteascension.core.application.player.PlayerStateSaver
import com.infiniteascension.core.application.usecase.SeedDevelopmentHeroUseCase
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomInteriorPositionRepository
import com.infiniteascension.core.data.repository.RoomPlayerBaseRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.world.WorldAssets
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class InfiniteAscensionApplication : Application() {
    val database: GameDatabase by lazy { GameDatabase.create(this) }
    val heroRepository: RoomHeroRepository by lazy { RoomHeroRepository(database) }
    val baseRepository: RoomBaseRepository by lazy { RoomBaseRepository(database) }
    val resourceRepository: RoomResourceRepository by lazy { RoomResourceRepository(database) }
    val worldAssets: WorldAssets by lazy { WorldAssets.load(assets) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

    override fun onCreate() {
        super.onCreate()
        val debug = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        step { seedRooms() }
        if (debug) {
            step { seedDevelopmentResources() }
            step { SeedDevelopmentHeroUseCase(heroRepository)() }
        }
    }

    private fun step(block: suspend () -> Unit) {
        scope.launch {
            runCatching { block() }.onFailure { Log.e("GameInit", "Initialization failed", it) }
        }
    }

    private suspend fun seedRooms() {
        if (baseRepository.count() != 0) return
        baseRepository.saveAll(
            RoomType.entries.map { type ->
                Room(
                    id = RoomId("room-${type.name.lowercase(Locale.ROOT)}"),
                    type = type,
                    level = 1,
                    capacity = 0,
                    status = if (type == RoomType.LOBBY) RoomStatus.ACTIVE else RoomStatus.LOCKED,
                    occupantCount = 0
                )
            }
        )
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
