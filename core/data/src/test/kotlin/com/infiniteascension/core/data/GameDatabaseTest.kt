package com.infiniteascension.core.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.common.SkillId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.core.domain.base.Room as DomainRoom
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroCondition
import com.infiniteascension.core.domain.hero.HeroIdentity
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroProgression
import com.infiniteascension.core.domain.hero.HeroRarity
import com.infiniteascension.core.domain.hero.PersonalityTrait
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GameDatabaseTest {
    private lateinit var database: GameDatabase
    private lateinit var databaseName: String

    @Before
    fun setUp() {
        databaseName = "infinite-ascension-test-${UUID.randomUUID()}.db"
        database = Room.databaseBuilder(
            RuntimeEnvironment.getApplication(),
            GameDatabase::class.java,
            databaseName
        ).addCallback(GameDatabase.invariantsCallback()).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
        RuntimeEnvironment.getApplication().deleteDatabase(databaseName)
    }

    @Test
    fun databaseCreatesVersionFiveSchema() {
        val sqlite = database.openHelper.readableDatabase
        assertEquals(5, sqlite.version)

        var hasLocationColumn = false
        sqlite.query("PRAGMA table_info(`heroes`)").use { cursor ->
            val nameColumn = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameColumn) == "location") {
                    hasLocationColumn = true
                    break
                }
            }
        }
        assertTrue("Heroes table must include location in schema v5", hasLocationColumn)

        sqlite.query(
            "SELECT 1 FROM sqlite_master " +
                "WHERE type = 'table' AND name = 'interior_player_positions'"
        ).use { cursor ->
            assertTrue("Interior position table must be retained in schema v5", cursor.moveToFirst())
        }
    }

    @Test
    fun heroRoundTripsTraitsSkillsAndNanosecondCriticalDeadline() = runBlocking {
        val deadline = Instant.parse("2026-12-30T12:34:56.123456789Z")
        val hero = Hero(
            identity = HeroIdentity(
                id = HeroId("hero-001"),
                templateId = HeroTemplateId("template-mage-001"),
                name = "Astra",
                rarity = HeroRarity.LEGENDARY,
                classType = HeroClassType.MAGE,
                personalityTraits = setOf(PersonalityTrait.BRAVE, PersonalityTrait.DISCIPLINED)
            ),
            progression = HeroProgression(
                level = 8,
                experience = 4_250L,
                advancementRank = 1,
                skillLevels = mapOf(SkillId("arcane-bolt") to 3)
            ),
            condition = HeroCondition(
                currentHp = 0,
                maxHp = 120,
                fatigue = 15,
                stress = 20,
                loyalty = 90,
                criticalDeadline = deadline
            ),
            lifeState = HeroLifeState.CRITICAL,
            activityState = HeroActivityState.EXPEDITION
        )

        val repository = RoomHeroRepository(database)
        repository.save(hero)

        assertEquals(hero, repository.findById(hero.id))
        assertEquals(listOf(hero), repository.observeAll().first())

        repository.delete(hero.id)
        assertNull(repository.findById(hero.id))
    }

    @Test
    fun resourceWalletSaveReplacesWholeSnapshotAtomically() = runBlocking {
        val repository = RoomResourceRepository(database)
        repository.save(
            ResourceWallet.of(
                mapOf(
                    ResourceType.GOLD to 12_500L,
                    ResourceType.CRYSTAL to 250L,
                    ResourceType.SUMMON_TICKET to 3L
                )
            )
        )
        repository.save(ResourceWallet.of(mapOf(ResourceType.GOLD to 99L)))

        val restored = repository.observeWallet().first()
        assertEquals(99L, restored.balanceOf(ResourceType.GOLD))
        assertEquals(0L, restored.balanceOf(ResourceType.CRYSTAL))
        assertEquals(0L, restored.balanceOf(ResourceType.SUMMON_TICKET))
        assertTrue(!repository.isEmpty())
    }

    @Test
    fun baseRoomCanBeSavedAndLoaded() = runBlocking {
        val repository = RoomBaseRepository(database)
        val lobby = DomainRoom(
            id = RoomId("room-lobby"),
            type = RoomType.LOBBY,
            level = 1,
            capacity = 12,
            status = RoomStatus.ACTIVE,
            occupantCount = 2
        )

        repository.save(lobby)

        assertEquals(lobby, repository.findById(lobby.id))
        assertEquals(listOf(lobby), repository.observeRooms().first())
        assertEquals(1, repository.count())
    }


    @Test
    fun databaseRejectsNegativeResourceBalance() {
        assertThrows(SQLiteConstraintException::class.java) {
            database.openHelper.writableDatabase.execSQL(
                "INSERT INTO resource_balances (resourceType, amount) VALUES ('GOLD', -1)"
            )
        }
    }

    @Test
    fun dataSurvivesDatabaseReopen() = runBlocking {
        val repository = RoomResourceRepository(database)
        repository.save(ResourceWallet.of(mapOf(ResourceType.ESSENCE to 42L)))
        database.close()

        database = Room.databaseBuilder(
            RuntimeEnvironment.getApplication(),
            GameDatabase::class.java,
            databaseName
        ).allowMainThreadQueries().build()

        val restored = RoomResourceRepository(database).observeWallet().first()
        assertEquals(42L, restored.balanceOf(ResourceType.ESSENCE))
    }
}
