package com.infiniteascension.game

import android.app.Application
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.game.world.WorldAssets

class InfiniteAscensionApplication : Application() {
    val database: GameDatabase by lazy { GameDatabase.create(this) }
    val heroRepository: RoomHeroRepository by lazy { RoomHeroRepository(database) }
    val baseRepository: RoomBaseRepository by lazy { RoomBaseRepository(database) }
    val resourceRepository: RoomResourceRepository by lazy { RoomResourceRepository(database) }
    val worldAssets: WorldAssets by lazy { WorldAssets.load(assets) }
}
