package com.infiniteascension.core.data

import android.app.Application
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomInteriorPositionRepository
import com.infiniteascension.core.data.repository.RoomPlayerBaseRepository
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroCondition
import com.infiniteascension.core.domain.hero.HeroIdentity
import com.infiniteascension.core.domain.hero.HeroProgression
import com.infiniteascension.core.domain.hero.HeroRarity
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class InteriorPositionPersistenceTest {
    private lateinit var app: Application
    private lateinit var database: GameDatabase

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
        database = GameDatabase.create(app)
    }

    @After
    fun tearDown() {
        database.close()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    private fun restart() {
        database.close()
        database = GameDatabase.create(app)
    }

    private fun positions() = RoomInteriorPositionRepository(database)

    private fun state(offset: Int) =
        PlayerBaseState(WorldPosition(100f + offset, 200f + offset), FacingDirection.LEFT)

    @Test
    fun nothingIsStoredOnAFreshInstall() = runBlocking {
        RoomType.entries.forEach { assertNull(positions().load(it)) }
    }

    @Test
    fun everyRoomKeepsItsOwnRowAcrossARestart() = runBlocking {
        RoomType.entries.forEachIndexed { i, room -> positions().save(room, state(i)) }
        restart()
        RoomType.entries.forEachIndexed { i, room -> assertEquals(state(i), positions().load(room)) }
    }

    @Test
    fun savingAgainReplacesOnlyThatRoom() = runBlocking {
        positions().save(RoomType.LOBBY, state(1))
        positions().save(RoomType.TRAINING, state(2))
        positions().save(RoomType.LOBBY, state(3))

        assertEquals(state(3), positions().load(RoomType.LOBBY))
        assertEquals(state(2), positions().load(RoomType.TRAINING))
    }

    @Test
    fun theBaseWorldPositionAndHeroesAreUntouched() = runBlocking {
        val base = PlayerBaseState(WorldPosition(320f, 232f), FacingDirection.DOWN)
        RoomPlayerBaseRepository(database).save(base)
        val heroes = RoomHeroRepository(database)
        val hero = Hero(
            HeroIdentity(HeroId("h"), HeroTemplateId("t"), "Ari", HeroRarity.RARE, HeroClassType.TANK),
            HeroProgression(),
            HeroCondition(currentHp = 80, maxHp = 100),
            activityState = HeroActivityState.TRAINING
        )
        heroes.save(hero)

        positions().save(RoomType.TRAINING, state(9))

        assertEquals(base, RoomPlayerBaseRepository(database).load())
        assertEquals(hero, heroes.findById(hero.id))
    }
}
