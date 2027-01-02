package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ExpeditionRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.InventoryRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.RelationshipRepository
import com.infiniteascension.core.application.repository.ResourceRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.ExpeditionId
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.combat.BattleAction
import com.infiniteascension.core.domain.combat.BattleEngine
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.equipment.OwnedEquipment
import com.infiniteascension.core.domain.expedition.Expedition
import com.infiniteascension.core.domain.expedition.ExpeditionStatus
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.progression.FloorRecord
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.Relationship
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExpeditionFlowTest {
    /** One Hero has nobody to relate to, so nothing may ever be stored. */
    private object NoRelationships : RelationshipRepository {
        override suspend fun find(pair: HeroPair): Relationship? = null
        override suspend fun save(relationship: Relationship) = error("no pair exists")
        override fun observeAll() = flowOf(emptyList<Relationship>())
    }

    /** Every write made by a use case must happen inside a transaction. */
    private class Tx : TransactionRunner {
        var depth = 0
        var seeding = true
        override suspend fun <T> inTransaction(block: suspend () -> T): T {
            depth++
            try {
                return block()
            } finally {
                depth--
            }
        }
        fun write() = check(seeding || depth > 0) { "write outside a transaction" }
    }

    private class Heroes(private val tx: Tx) : HeroRepository {
        val heroes = linkedMapOf<HeroId, Hero>()
        override suspend fun save(hero: Hero) { tx.write(); heroes[hero.id] = hero }
        override suspend fun findById(id: HeroId) = heroes[id]
        override fun observeAll() = flowOf(heroes.values.toList())
        override suspend fun delete(id: HeroId) { heroes.remove(id) }
    }

    private class Expeditions(private val tx: Tx) : ExpeditionRepository {
        val runs = linkedMapOf<ExpeditionId, Expedition>()
        override suspend fun save(expedition: Expedition) { tx.write(); runs[expedition.id] = expedition }
        override suspend fun findById(id: ExpeditionId) = runs[id]
        override suspend fun findOpen() =
            runs.values.lastOrNull { it.status == ExpeditionStatus.IN_PROGRESS || !it.acknowledged }
        override fun observeOpen() = flowOf<Expedition?>(null)
    }

    private class Progress(private val tx: Tx) : ProgressRepository {
        val floors = mutableListOf<FloorRecord>()
        val rest = linkedMapOf<HeroId, Long>()
        override suspend fun floorRecords() = floors.toList()
        override fun observeFloorRecords() = flowOf(floors.toList())
        override suspend fun saveFloorRecord(record: FloorRecord) {
            tx.write()
            floors.removeAll { it.floorId == record.floorId }
            floors += record
        }
        override suspend fun recoveries() = rest.toMap()
        override fun observeRecoveries() = flowOf(rest.toMap())
        override suspend fun saveRecovery(heroId: HeroId, readyAtEpochMs: Long) { tx.write(); rest[heroId] = readyAtEpochMs }
        override suspend fun clearRecovery(heroId: HeroId) { tx.write(); rest.remove(heroId) }
    }

    private class Inventory(private val tx: Tx) : InventoryRepository {
        val items = linkedMapOf<String, OwnedEquipment>()
        override suspend fun all() = items.values.toList()
        override fun observeAll() = flowOf(items.values.toList())
        override suspend fun save(item: OwnedEquipment) { tx.write(); items[item.id.value] = item }
    }

    private class Wallet(private val tx: Tx) : ResourceRepository {
        var wallet = ResourceWallet.EMPTY
        override suspend fun save(wallet: ResourceWallet) { tx.write(); this.wallet = wallet }
        override fun observeWallet() = flowOf(wallet)
        override suspend fun current() = wallet
        override suspend fun isEmpty() = wallet.snapshot().isEmpty()
    }

    private class Rooms(private val tx: Tx) : BaseRepository {
        val rooms = RoomType.entries.associate {
            val id = RoomId("room-${it.name.lowercase()}")
            id to Room(id, it, 1, 0, if (it == RoomType.LOBBY) RoomStatus.ACTIVE else RoomStatus.LOCKED)
        }.toMutableMap()
        override suspend fun save(room: Room) { tx.write(); rooms[room.id] = room }
        override suspend fun saveAll(rooms: List<Room>) = rooms.forEach { save(it) }
        override suspend fun findById(id: RoomId) = rooms[id]
        override fun observeRooms() = flowOf(rooms.values.toList())
        override suspend fun all() = rooms.values.toList()
        override suspend fun count() = rooms.size
        fun status(type: RoomType) = rooms.values.first { it.type == type }.status
    }

    private val tx = Tx()
    private val heroes = Heroes(tx)
    private val expeditions = Expeditions(tx)
    private val progress = Progress(tx)
    private val inventory = Inventory(tx)
    private val wallet = Wallet(tx)
    private val rooms = Rooms(tx)
    private var now = 1_000L
    private var seed = 1L
    private var ids = 0

    private val unlocks = SyncFacilityUnlocksUseCase(tx, rooms, progress)
    private val start = StartExpeditionUseCase(
        tx, heroes, expeditions, progress, inventory, { now }, { seed }, { "run-${++ids}" }
    )
    private val relationships = RecordRelationshipUseCase(tx, heroes, NoRelationships, { now })
    private val play =
        PlayRoundUseCase(tx, heroes, expeditions, progress, inventory, wallet, unlocks, rooms, relationships, { now })
    private val retreat =
        RetreatExpeditionUseCase(tx, heroes, expeditions, rooms, progress, relationships, { now })
    private val acknowledge = AcknowledgeExpeditionUseCase(tx, expeditions)
    private val recovery = RecoverHeroesUseCase(tx, heroes, progress, rooms, { now })
    private val equipment = ManageEquipmentUseCase(tx, heroes, inventory)
    private val move = MoveHeroUseCase(tx, heroes, rooms)
    private val floor = FloorCatalog.FLOOR_01.id
    private val arlen = SeedDevelopmentHeroUseCase.ID
    private val hero get() = heroes.heroes.getValue(arlen)

    @Before
    fun newGame(): Unit = runBlocking {
        SeedDevelopmentHeroUseCase(heroes)()
        tx.seeding = false
    }

    @Test
    fun aMoveIsWrittenInsideATransactionAndOnlyToAnOpenPlace() = runBlocking {
        assertEquals(HeroLocation.LOBBY, hero.location)
        assertEquals(MoveResult.MOVED, move(arlen, HeroLocation.BASE_WORLD))
        assertEquals(HeroLocation.BASE_WORLD, hero.location)
        assertEquals(MoveResult.ROOM_CLOSED, move(arlen, HeroLocation.SYNTHESIS_ROOM))
        assertEquals(MoveResult.INVALID_DESTINATION, move(arlen, HeroLocation.EXPEDITION))
        assertEquals(MoveResult.UNKNOWN_HERO, move(HeroId("nobody"), HeroLocation.LOBBY))
        assertEquals(HeroLocation.BASE_WORLD, hero.location)
        assertEquals(1, heroes.heroes.size)
    }

    @Test
    fun aDeployedHeroCannotBeMovedAndComesHomeToTheLobby() = runBlocking {
        move(arlen, HeroLocation.BASE_WORLD)
        val run = begin()
        assertEquals(HeroLocation.EXPEDITION, hero.location)
        assertEquals(MoveResult.HERO_BUSY, move(arlen, HeroLocation.LOBBY))
        fightWell(run)
        assertEquals(HeroLocation.LOBBY, hero.location)
    }

    private suspend fun begin(): Expedition =
        (start(floor, listOf(arlen)) as StartResult.Started).expedition

    /** Guards the announced blow and strikes hard whenever possible. */
    private suspend fun fightWell(run: Expedition): Expedition {
        var current = run
        while (current.status == ExpeditionStatus.IN_PROGRESS) {
            val state = current.battle
            val action = when {
                state.enemyCharging -> BattleAction.GUARD
                BattleEngine.canUse(state, BattleAction.POWER_STRIKE) -> BattleAction.POWER_STRIKE
                else -> BattleAction.ATTACK
            }
            current = requireNotNull(play(current.id, state.round, action)).expedition
        }
        return current
    }

    private suspend fun lose(run: Expedition): Expedition {
        var current = run
        // Guarding never damages the enemy, so the Hero must fall.
        while (current.status == ExpeditionStatus.IN_PROGRESS) {
            current = requireNotNull(play(current.id, current.battle.round, BattleAction.GUARD)).expedition
        }
        return current
    }

    @Test
    fun startingDeploysTheHeroOnce() = runBlocking {
        begin()
        assertEquals(HeroActivityState.EXPEDITION, hero.activityState)
        val again = start(floor, listOf(arlen))
        assertEquals(StartResult.Rejected(StartRejection.EXPEDITION_IN_PROGRESS), again)
        assertEquals(1, expeditions.runs.size)
    }

    @Test
    fun aRepeatedTapPlaysOnlyOneRound() = runBlocking {
        val run = begin()
        play(run.id, 0, BattleAction.ATTACK)
        assertNull(play(run.id, 0, BattleAction.ATTACK))
        assertEquals(1, expeditions.runs.getValue(run.id).battle.round)
    }

    @Test
    fun theFirstVictoryGrantsEverythingExactlyOnce() = runBlocking {
        val done = fightWell(begin())
        assertEquals(ExpeditionStatus.VICTORY, done.status)
        assertTrue(done.rewards.firstClear)
        assertEquals(2, hero.progression.level)
        assertEquals(10L, hero.progression.experience)
        assertEquals(HeroActivityState.AVAILABLE, hero.activityState)
        assertEquals(hero.condition.maxHp, hero.condition.currentHp)
        assertEquals(120L, wallet.wallet.balanceOf(ResourceType.GOLD))
        assertEquals(5L, wallet.wallet.balanceOf(ResourceType.MATERIAL))
        assertEquals(listOf("passage-blade"), inventory.items.values.map { it.template.id })
        assertEquals(1, progress.floors.single().clears)
        assertEquals(listOf(RoomType.TRAINING), done.rewards.unlockedRooms)
        assertEquals(RoomStatus.ACTIVE, rooms.status(RoomType.TRAINING))
        assertEquals(RoomStatus.LOCKED, rooms.status(RoomType.SUMMONING))

        assertNull(play(done.id, done.battle.round, BattleAction.ATTACK))
        acknowledge(done.id)
        acknowledge(done.id)
        assertEquals(120L, wallet.wallet.balanceOf(ResourceType.GOLD))
        assertEquals(10L, hero.progression.experience)
    }

    @Test
    fun aRepeatClearGivesTheSmallerRewardAndNoSecondBlade() = runBlocking {
        acknowledge(fightWell(begin()).id)
        val second = fightWell(begin())
        assertEquals(ExpeditionStatus.VICTORY, second.status)
        assertFalse(second.rewards.firstClear)
        assertEquals(30L, second.rewards.experience)
        assertTrue(second.rewards.unlockedRooms.isEmpty())
        assertEquals(160L, wallet.wallet.balanceOf(ResourceType.GOLD))
        assertEquals(1, inventory.items.values.count { it.template.id == "passage-blade" })
        assertEquals(2, progress.floors.single().clears)
    }

    @Test
    fun defeatInjuresTheHeroAndGrantsNothing() = runBlocking {
        val done = lose(begin())
        assertEquals(ExpeditionStatus.DEFEAT, done.status)
        assertEquals(HeroLifeState.INJURED, hero.lifeState)
        assertEquals(HeroActivityState.RESTING, hero.activityState)
        // The Recreation Room is still locked, so the Hero rests where the player can see them.
        assertEquals(HeroLocation.LOBBY, hero.location)
        assertTrue(wallet.wallet.snapshot().isEmpty())
        assertTrue(progress.floors.isEmpty())
        assertEquals(RoomStatus.LOCKED, rooms.status(RoomType.TRAINING))
        assertEquals(StartResult.Rejected(StartRejection.HERO_UNAVAILABLE), start(floor, listOf(arlen)))
    }

    @Test
    fun restingHealsOnlyAfterTheTimerRunsOut() = runBlocking {
        lose(begin())
        assertTrue(recovery.startRest(arlen))
        assertFalse("already resting", recovery.startRest(arlen))
        now += RecoverHeroesUseCase.REST_MILLIS - 1
        recovery.resolve()
        assertEquals(HeroLifeState.INJURED, hero.lifeState)
        now += 1
        recovery.resolve()
        assertEquals(HeroLifeState.ALIVE, hero.lifeState)
        assertEquals(HeroActivityState.AVAILABLE, hero.activityState)
        assertTrue(progress.rest.isEmpty())
    }

    @Test
    fun retreatingGrantsNothingAndFreesAHealthyHero() = runBlocking {
        val run = begin()
        assertTrue(retreat(run.id))
        assertFalse(retreat(run.id))
        assertEquals(HeroActivityState.AVAILABLE, hero.activityState)
        assertTrue(wallet.wallet.snapshot().isEmpty())
    }

    @Test
    fun gearRaisesAttackInBattleAndCannotChangeWhileDeployed() = runBlocking {
        acknowledge(fightWell(begin()).id)
        val blade = inventory.items.values.single()
        val bare = hero.stats.attack
        assertTrue(equipment.equip(blade.id, arlen))
        val run = begin()
        assertEquals(bare + 4, run.battle.party.single().stats.attack)
        assertFalse(equipment.unequip(blade.id))
        retreat(run.id)
        assertTrue(equipment.unequip(blade.id))
    }

    @Test
    fun syncingUnlocksIsIdempotentAndLeavesOtherStatesAlone() = runBlocking {
        fightWell(begin())
        assertTrue(unlocks().isEmpty())
        tx.seeding = true
        val training = rooms.all().first { it.type == RoomType.TRAINING }
        rooms.save(training.copy(status = RoomStatus.DISABLED))
        tx.seeding = false
        assertTrue(unlocks().isEmpty())
        assertEquals(RoomStatus.DISABLED, rooms.status(RoomType.TRAINING))
    }
}
