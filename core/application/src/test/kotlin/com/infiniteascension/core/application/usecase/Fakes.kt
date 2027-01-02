package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.RelationshipRepository
import com.infiniteascension.core.application.repository.TrainingRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.*
import com.infiniteascension.core.domain.progression.FloorRecord
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.Relationship
import com.infiniteascension.core.domain.training.TrainingSession
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

/** In-memory stand-ins. Transactions run one at a time and may be nested, as with Room. */
internal class FakeWorld {
    var now = 1_000_000L

    private object Inside : CoroutineContext.Key<InsideElement>
    private class InsideElement : AbstractCoroutineContextElement(Inside)

    private val lock = Mutex()

    val transaction = object : TransactionRunner {
        override suspend fun <T> inTransaction(block: suspend () -> T): T =
            if (currentCoroutineContext()[Inside] != null) {
                block()
            } else {
                lock.withLock { withContext(InsideElement()) { block() } }
            }
    }

    private val heroRows = MutableStateFlow<Map<HeroId, Hero>>(emptyMap())
    var heroSaves = 0

    val heroes = object : HeroRepository {
        override suspend fun save(hero: Hero) {
            heroSaves++
            heroRows.value = heroRows.value + (hero.id to hero)
        }
        // A suspension point, so unguarded concurrent callers would interleave here.
        override suspend fun findById(id: HeroId): Hero? {
            yield()
            return heroRows.value[id]
        }
        override fun observeAll() = heroRows.map { it.values.toList() }
        override suspend fun delete(id: HeroId) { heroRows.value = heroRows.value - id }
    }

    val recoveryRows = MutableStateFlow<Map<HeroId, Long>>(emptyMap())

    val progress = object : ProgressRepository {
        override suspend fun floorRecords() = emptyList<FloorRecord>()
        override fun observeFloorRecords() = MutableStateFlow(emptyList<FloorRecord>())
        override suspend fun saveFloorRecord(record: FloorRecord) = Unit
        override suspend fun recoveries(): Map<HeroId, Long> {
            yield()
            return recoveryRows.value
        }
        override fun observeRecoveries() = recoveryRows
        override suspend fun saveRecovery(heroId: HeroId, readyAtEpochMs: Long) {
            recoveryRows.value = recoveryRows.value + (heroId to readyAtEpochMs)
        }
        override suspend fun clearRecovery(heroId: HeroId) { recoveryRows.value = recoveryRows.value - heroId }
    }

    val trainingRows = MutableStateFlow<Map<HeroId, TrainingSession>>(emptyMap())

    val training = object : TrainingRepository {
        override suspend fun all() = trainingRows.value.values.toList()
        override fun observeAll() = trainingRows.map { it.values.toList() }
        override suspend fun find(heroId: HeroId) = trainingRows.value[heroId]
        override suspend fun save(session: TrainingSession) {
            trainingRows.value = trainingRows.value + (session.heroId to session)
        }
        override suspend fun delete(heroId: HeroId) { trainingRows.value = trainingRows.value - heroId }
    }

    val relationshipRows = MutableStateFlow<Map<HeroPair, Relationship>>(emptyMap())

    val relationshipRepository = object : RelationshipRepository {
        override suspend fun find(pair: HeroPair) = relationshipRows.value[pair]
        override suspend fun save(relationship: Relationship) {
            relationshipRows.value = relationshipRows.value + (relationship.pair to relationship)
        }
        override fun observeAll() = relationshipRows.map { it.values.toList() }
    }

    val roomRows = RoomType.entries.associateWith {
        val open = it == RoomType.LOBBY || it == RoomType.TRAINING
        Room(RoomId("room-$it"), it, 1, 0, if (open) RoomStatus.ACTIVE else RoomStatus.LOCKED)
    }.toMutableMap()

    val rooms = object : BaseRepository {
        override suspend fun save(room: Room) { roomRows[room.type] = room }
        override suspend fun saveAll(rooms: List<Room>) = rooms.forEach { save(it) }
        override suspend fun findById(id: RoomId) = roomRows.values.firstOrNull { it.id == id }
        override fun observeRooms() = MutableStateFlow(roomRows.values.toList())
        override suspend fun all() = roomRows.values.toList()
        override suspend fun count() = roomRows.size
    }

    val clock: () -> Long = { now }
    val relationships = RecordRelationshipUseCase(transaction, heroes, relationshipRepository, clock)
    val recovery = RecoverHeroesUseCase(transaction, heroes, progress, rooms, clock)
    val trainer = TrainingUseCase(transaction, heroes, rooms, training, progress, relationships, clock)

    fun hero(id: String): Hero = heroRows.value.getValue(HeroId(id))

    fun add(
        id: String,
        vararg traits: PersonalityTrait,
        fatigue: Int = 0,
        stress: Int = 0,
        location: HeroLocation = HeroLocation.LOBBY
    ): HeroId {
        val hero = Hero(
            HeroIdentity(
                HeroId(id), HeroTemplateId("t"), id, HeroRarity.COMMON, HeroClassType.WARRIOR, traits.toSet()
            ),
            HeroProgression(),
            HeroCondition(100, 100, fatigue, stress, 50),
            location = location
        )
        heroRows.value = heroRows.value + (hero.id to hero)
        return hero.id
    }

    fun put(hero: Hero) { heroRows.value = heroRows.value + (hero.id to hero) }
}
