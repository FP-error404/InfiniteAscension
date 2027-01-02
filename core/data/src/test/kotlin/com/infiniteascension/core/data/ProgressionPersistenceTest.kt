package com.infiniteascension.core.data

import com.infiniteascension.core.application.usecase.AcknowledgeExpeditionUseCase
import com.infiniteascension.core.application.usecase.ManageEquipmentUseCase
import com.infiniteascension.core.application.usecase.PlayRoundUseCase
import com.infiniteascension.core.application.usecase.RecordRelationshipUseCase
import com.infiniteascension.core.application.usecase.RecoverHeroesUseCase
import com.infiniteascension.core.application.usecase.SeedBaseRoomsUseCase
import com.infiniteascension.core.application.usecase.SeedDevelopmentHeroUseCase
import com.infiniteascension.core.application.usecase.StartExpeditionUseCase
import com.infiniteascension.core.application.usecase.StartResult
import com.infiniteascension.core.application.usecase.SyncFacilityUnlocksUseCase
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomExpeditionRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomInventoryRepository
import com.infiniteascension.core.data.repository.RoomProgressRepository
import com.infiniteascension.core.data.repository.RoomRelationshipRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.core.data.repository.RoomTransactionRunner
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.combat.BattleAction
import com.infiniteascension.core.domain.combat.BattleEngine
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.resource.ResourceType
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

/** The real use cases over the real database, closed and reopened like an app restart. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgressionPersistenceTest {
    private class Game(val db: GameDatabase, clock: () -> Long) {
        val tx = RoomTransactionRunner(db)
        val heroes = RoomHeroRepository(db)
        val rooms = RoomBaseRepository(db)
        val wallet = RoomResourceRepository(db)
        val expeditions = RoomExpeditionRepository(db)
        val progress = RoomProgressRepository(db)
        val inventory = RoomInventoryRepository(db)
        val unlocks = SyncFacilityUnlocksUseCase(tx, rooms, progress)
        val start = StartExpeditionUseCase(
            tx, heroes, expeditions, progress, inventory, clock, { 1L }, { "run-1" }
        )
        val relationships = RecordRelationshipUseCase(tx, heroes, RoomRelationshipRepository(db), clock)
        val play = PlayRoundUseCase(
            tx, heroes, expeditions, progress, inventory, wallet, unlocks, rooms, relationships, clock
        )
        val acknowledge = AcknowledgeExpeditionUseCase(tx, expeditions)
        val recovery = RecoverHeroesUseCase(tx, heroes, progress, rooms, clock)
        val equipment = ManageEquipmentUseCase(tx, heroes, inventory)
    }

    private val app get() = RuntimeEnvironment.getApplication()
    private var now = 1_000L
    private var game: Game? = null
    private val hero = SeedDevelopmentHeroUseCase.ID

    private fun open(): Game {
        game?.db?.close()
        return Game(GameDatabase.create(app), { now }).also { game = it }
    }

    @Before
    fun newGame() {
        runBlocking {
            app.deleteDatabase(GameDatabase.DATABASE_NAME)
            val first = open()
            SeedBaseRoomsUseCase(first.rooms)()
            SeedDevelopmentHeroUseCase(first.heroes)()
        }
    }

    @After
    fun tearDown() {
        game?.db?.close()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    private suspend fun fight(game: Game, run: Expedition, choose: (Expedition) -> BattleAction): Expedition {
        var current = run
        while (current.status == ExpeditionStatus.IN_PROGRESS) {
            current = requireNotNull(game.play(current.id, current.battle.round, choose(current))).expedition
        }
        return current
    }

    private fun smart(run: Expedition) = when {
        run.battle.enemyCharging -> BattleAction.GUARD
        BattleEngine.canUse(run.battle, BattleAction.POWER_STRIKE) -> BattleAction.POWER_STRIKE
        else -> BattleAction.ATTACK
    }

    private suspend fun begin(game: Game) =
        (game.start(FloorCatalog.FLOOR_01.id, listOf(hero)) as StartResult.Started).expedition

    @Test
    fun aRunInProgressSurvivesARestartUnchanged() = runBlocking {
        val first = requireNotNull(game)
        val run = begin(first)
        val played = requireNotNull(first.play(run.id, 0, BattleAction.ATTACK)).expedition

        assertEquals(played, open().expeditions.findOpen())
    }

    @Test
    fun aVictoryAndItsUnlockSurviveARestartWithoutBeingGrantedAgain() = runBlocking {
        val first = requireNotNull(game)
        val done = fight(first, begin(first), ::smart)
        assertEquals(ExpeditionStatus.VICTORY, done.status)

        val second = open()
        assertEquals(done, second.expeditions.findOpen())
        val grown = requireNotNull(second.heroes.findById(hero))
        assertEquals(2, grown.progression.level)
        assertEquals(18, grown.stats.attack)
        assertEquals(120L, second.wallet.current().balanceOf(ResourceType.GOLD))
        assertEquals(1, second.progress.floorRecords().single().clears)
        assertEquals(RoomStatus.ACTIVE, second.rooms.findById(RoomId("room-training"))?.status)
        val blade = second.inventory.all().single()
        second.equipment.equip(blade.id, hero)
        assertNull(second.play(done.id, done.battle.round, BattleAction.ATTACK))
        second.acknowledge(done.id)

        val third = open()
        assertNull(third.expeditions.findOpen())
        assertEquals(hero, third.inventory.all().single().equippedBy)
        assertEquals(120L, third.wallet.current().balanceOf(ResourceType.GOLD))
    }

    @Test
    fun anInjuryAndItsRestTimerSurviveARestart() = runBlocking {
        val first = requireNotNull(game)
        fight(first, begin(first)) { BattleAction.GUARD }
        first.recovery.startRest(hero)

        val second = open()
        assertEquals(HeroLifeState.INJURED, second.heroes.findById(hero)?.lifeState)
        assertEquals(now + RecoverHeroesUseCase.REST_MILLIS, second.progress.recoveries()[hero])
        now += RecoverHeroesUseCase.REST_MILLIS
        second.recovery.resolve()
        assertEquals(HeroLifeState.ALIVE, second.heroes.findById(hero)?.lifeState)
    }
}
