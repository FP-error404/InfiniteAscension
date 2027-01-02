package com.infiniteascension.core.data

import android.app.Application
import com.infiniteascension.core.application.usecase.GrantStarterTraitsUseCase
import com.infiniteascension.core.application.usecase.RecordRelationshipUseCase
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.application.usecase.SeedBaseRoomsUseCase
import com.infiniteascension.core.application.usecase.SeedDevelopmentHeroUseCase
import com.infiniteascension.core.application.usecase.TrainingStartResult
import com.infiniteascension.core.application.usecase.TrainingUseCase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomProgressRepository
import com.infiniteascension.core.data.repository.RoomRelationshipRepository
import com.infiniteascension.core.data.repository.RoomTrainingRepository
import com.infiniteascension.core.data.repository.RoomTransactionRunner
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.RelationshipEvent
import com.infiniteascension.core.domain.training.TrainingProgram
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Training, rest, personality and relationships against the real database, across restarts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LifeSimulationPersistenceTest {
    private lateinit var app: Application
    private lateinit var database: GameDatabase
    private var now = 1_000_000L
    private val arlen = SeedDevelopmentHeroUseCase.ID

    @Before
    fun newGame(): Unit = runBlocking {
        app = RuntimeEnvironment.getApplication()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
        database = GameDatabase.create(app)
        val rooms = RoomBaseRepository(database)
        SeedBaseRoomsUseCase(rooms)()
        rooms.save(rooms.all().first { it.type == RoomType.TRAINING }.copy(status = RoomStatus.ACTIVE))
        SeedDevelopmentHeroUseCase(RoomHeroRepository(database))()
    }

    @After
    fun tearDown() {
        database.close()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    private fun reopen() {
        database.close()
        database = GameDatabase.create(app)
    }

    private fun heroes() = RoomHeroRepository(database)
    private fun transaction() = RoomTransactionRunner(database)
    private fun relationships() = RecordRelationshipUseCase(
        transaction(), heroes(), RoomRelationshipRepository(database), { now }
    )
    private fun trainer() = TrainingUseCase(
        transaction(), heroes(), RoomBaseRepository(database), RoomTrainingRepository(database),
        RoomProgressRepository(database), relationships(), { now }
    )
    private fun recovery() = RecoverHeroesUseCase(
        transaction(), heroes(), RoomProgressRepository(database), RoomBaseRepository(database), { now }
    )

    private suspend fun arlen(): Hero = requireNotNull(heroes().findById(arlen))

    @Test
    fun trainingSurvivesReopenAndPaysExactlyOnce() = runBlocking {
        assertTrue(trainer().start(arlen, TrainingProgram.DRILL) is TrainingStartResult.Started)
        reopen()
        assertEquals(HeroActivityState.TRAINING, arlen().activityState)

        now += TrainingProgram.DRILL.durationMs
        List(2) { async { trainer().resolve() } }.awaitAll()
        reopen()
        trainer().resolve()

        assertEquals(13L, arlen().progression.experience)
        assertEquals(12, arlen().condition.fatigue)
        assertEquals(HeroActivityState.AVAILABLE, arlen().activityState)
        assertTrue(RoomTrainingRepository(database).all().isEmpty())
    }

    @Test
    fun aRestFinishesAfterTheAppWasClosed() = runBlocking {
        val tired = arlen().let { it.copy(condition = it.condition.copy(fatigue = 70, stress = 20)) }
        heroes().save(tired)
        assertTrue(recovery().startRest(arlen))
        reopen()
        recovery().resolve()
        assertEquals(HeroActivityState.RESTING, arlen().activityState)

        now += RecoverHeroesUseCase.REST_MILLIS
        reopen()
        List(2) { async { recovery().resolve() } }.awaitAll()
        assertEquals(10, arlen().condition.fatigue)
        assertEquals(0, arlen().condition.stress)
        assertEquals(HeroActivityState.AVAILABLE, arlen().activityState)
    }

    @Test
    fun traitsStayAfterReopenAndAreNeverDoubled() = runBlocking {
        assertFalse(GrantStarterTraitsUseCase(transaction(), heroes())())
        reopen()
        heroes().save(arlen())
        assertEquals(SeedDevelopmentHeroUseCase.TRAITS, arlen().identity.personalityTraits)
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM hero_traits").use {
            assertTrue(it.moveToFirst())
            assertEquals(2, it.getInt(0))
        }
    }

    @Test
    fun anOldSaveWithoutTraitsGetsThemAndKeepsEverythingElse() = runBlocking {
        val old = arlen().let {
            it.copy(
                identity = it.identity.copy(personalityTraits = emptySet()),
                progression = it.progression.copy(level = 4, experience = 7)
            )
        }
        heroes().save(old)
        assertTrue(GrantStarterTraitsUseCase(transaction(), heroes())())
        reopen()
        assertEquals(SeedDevelopmentHeroUseCase.TRAITS, arlen().identity.personalityTraits)
        assertEquals(old.progression, arlen().progression)
    }

    @Test
    fun relationshipsPersistAndLeaveWithTheirHero() = runBlocking {
        val other = HeroId("hero-fixture")
        heroes().save(arlen().let { it.copy(identity = it.identity.copy(id = other, name = "Fixture")) })
        relationships()(listOf(arlen, other), RelationshipEvent.EXPEDITION_VICTORY)
        reopen()

        val pair = HeroPair.of(arlen, other)
        val stored = requireNotNull(RoomRelationshipRepository(database).find(pair))
        assertEquals(5, stored.trust)
        assertThrows(IllegalArgumentException::class.java) { HeroPair.of(arlen, arlen) }

        heroes().delete(other)
        assertTrue(RoomRelationshipRepository(database).observeAll().first().isEmpty())
    }
}
