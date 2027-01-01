package com.infiniteascension.core.data

import android.app.Application
import com.infiniteascension.core.application.usecase.MoveHeroUseCase
import com.infiniteascension.core.application.usecase.MoveResult
import com.infiniteascension.core.application.usecase.SeedBaseRoomsUseCase
import com.infiniteascension.core.application.usecase.SeedDevelopmentHeroUseCase
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomTransactionRunner
import com.infiniteascension.core.domain.hero.HeroLocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Hero presence against the real database: survives a restart, never doubles, rolls back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HeroLocationPersistenceTest {
    private lateinit var app: Application
    private lateinit var database: GameDatabase

    @Before
    fun newGame(): Unit = runBlocking {
        app = RuntimeEnvironment.getApplication()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
        database = GameDatabase.create(app)
        SeedBaseRoomsUseCase(RoomBaseRepository(database))()
        SeedDevelopmentHeroUseCase(RoomHeroRepository(database))()
    }

    @After
    fun tearDown() {
        database.close()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    private suspend fun heroes() = RoomHeroRepository(database).observeAll().first()

    private suspend fun move(to: HeroLocation) = MoveHeroUseCase(
        RoomTransactionRunner(database), RoomHeroRepository(database), RoomBaseRepository(database)
    )(SeedDevelopmentHeroUseCase.ID, to)

    @Test
    fun arlenStartsOnceInTheLobby() = runBlocking {
        assertEquals(listOf(HeroLocation.LOBBY), heroes().map { it.location })
    }

    @Test
    fun aMoveSurvivesReopeningAndSeedingAgainAddsNoCopy() = runBlocking {
        assertEquals(MoveResult.MOVED, move(HeroLocation.BASE_WORLD))
        database.close()
        database = GameDatabase.create(app)
        assertFalse(SeedDevelopmentHeroUseCase(RoomHeroRepository(database))())

        assertEquals(listOf(HeroLocation.BASE_WORLD), heroes().map { it.location })
    }

    @Test
    fun aFailedTransactionLeavesTheHeroWhereTheyWere() = runBlocking {
        val repository = RoomHeroRepository(database)
        runCatching {
            RoomTransactionRunner(database).inTransaction<Unit> {
                val hero = requireNotNull(repository.findById(SeedDevelopmentHeroUseCase.ID))
                repository.save(hero.moveTo(HeroLocation.BASE_WORLD))
                error("the app failed half way")
            }
        }

        assertEquals(listOf(HeroLocation.LOBBY), heroes().map { it.location })
    }
}
