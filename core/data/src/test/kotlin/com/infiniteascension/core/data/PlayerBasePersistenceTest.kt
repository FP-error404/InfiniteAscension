package com.infiniteascension.core.data

import android.app.Application
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomPlayerBaseRepository
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroCondition
import com.infiniteascension.core.domain.hero.HeroIdentity
import com.infiniteascension.core.domain.hero.HeroProgression
import com.infiniteascension.core.domain.hero.HeroRarity
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.core.domain.player.MovementState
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

/** Uses the production database factory, so a "restart" is exactly what the app does. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerBasePersistenceTest {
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

    @Test
    fun nothingIsStoredOnAFreshInstall() = runBlocking {
        assertNull(RoomPlayerBaseRepository(database).load())
    }

    @Test
    fun positionAndFacingSurviveARestart() = runBlocking {
        RoomPlayerBaseRepository(database).save(
            PlayerBaseState(WorldPosition(10f, 20f), FacingDirection.UP)
        )
        RoomPlayerBaseRepository(database).save(
            PlayerBaseState(WorldPosition(412.5f, 233.25f), FacingDirection.LEFT, MovementState.WALKING)
        )

        restart()

        assertEquals(
            PlayerBaseState(WorldPosition(412.5f, 233.25f), FacingDirection.LEFT, MovementState.IDLE),
            RoomPlayerBaseRepository(database).load()
        )
    }

    @Test
    fun savingThePlayerDoesNotTouchHeroActivity() = runBlocking {
        val heroes = RoomHeroRepository(database)
        val hero = Hero(
            HeroIdentity(HeroId("h"), HeroTemplateId("t"), "Ari", HeroRarity.RARE, HeroClassType.TANK),
            HeroProgression(),
            HeroCondition(currentHp = 80, maxHp = 100),
            activityState = HeroActivityState.TRAINING
        )
        heroes.save(hero)

        RoomPlayerBaseRepository(database).save(PlayerBaseState(WorldPosition(1f, 2f)))

        assertEquals(hero, heroes.findById(hero.id))
    }
}
