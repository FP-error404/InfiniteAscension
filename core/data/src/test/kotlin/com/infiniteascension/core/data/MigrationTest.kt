package com.infiniteascension.core.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.data.local.GameDatabase
import com.infiniteascension.core.data.local.VERSION_4_SQL
import com.infiniteascension.core.data.local.VERSION_5_SQL
import com.infiniteascension.core.data.local.VERSION_6_SQL
import com.infiniteascension.core.data.repository.RoomBaseRepository
import com.infiniteascension.core.data.repository.RoomExpeditionRepository
import com.infiniteascension.core.data.repository.RoomHeroRepository
import com.infiniteascension.core.data.repository.RoomHeroPositionRepository
import com.infiniteascension.core.data.repository.RoomInteriorPositionRepository
import com.infiniteascension.core.data.repository.RoomInventoryRepository
import com.infiniteascension.core.data.repository.RoomPlayerBaseRepository
import com.infiniteascension.core.data.repository.RoomProgressRepository
import com.infiniteascension.core.data.repository.RoomRelationshipRepository
import com.infiniteascension.core.data.repository.RoomResourceRepository
import com.infiniteascension.core.data.repository.RoomTrainingRepository
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.HeroStats
import com.infiniteascension.core.domain.hero.PersonalityTrait
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.resource.ResourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Builds a version 1 database by hand (the schema shipped by M01) and opens it with the
 * production factory. Room validates every table after migrating, and the assertions
 * prove that no row was lost, so a destructive fallback would fail this test.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    private lateinit var app: Application
    private var database: GameDatabase? = null

    @Before
    fun createVersionOne() {
        app = RuntimeEnvironment.getApplication()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
        val db: SQLiteDatabase =
            app.openOrCreateDatabase(GameDatabase.DATABASE_NAME, Context.MODE_PRIVATE, null)
        VERSION_1_SCHEMA.forEach(db::execSQL)
        VERSION_1_ROWS.forEach(db::execSQL)
        db.version = 1
        db.close()
    }

    @After
    fun tearDown() {
        database?.close()
        app.deleteDatabase(GameDatabase.DATABASE_NAME)
    }

    @Test
    fun upgradingKeepsEveryExistingRow() = runBlocking {
        val db = GameDatabase.create(app).also { database = it }

        val hero = requireNotNull(RoomHeroRepository(db).findById(HeroId("hero-1")))
        assertEquals("Astra", hero.identity.name)
        assertEquals(HeroActivityState.TRAINING, hero.activityState)
        assertEquals(1, hero.identity.personalityTraits.size)
        assertEquals(1, hero.progression.skillLevels.size)

        val room = requireNotNull(RoomBaseRepository(db).findById(RoomId("room-lobby")))
        assertEquals(RoomStatus.ACTIVE, room.status)

        val wallet = RoomResourceRepository(db).observeWallet().first()
        assertEquals(12_500L, wallet.balanceOf(ResourceType.GOLD))
        assertEquals(7, db.openHelper.readableDatabase.version)
    }

    @Test
    fun upgradingAddsAnEmptyUsablePlayerTable() = runBlocking {
        val db = GameDatabase.create(app).also { database = it }
        val players = RoomPlayerBaseRepository(db)

        assertNull(players.load())
        players.save(PlayerBaseState(WorldPosition(5f, 6f)))
        assertEquals(WorldPosition(5f, 6f), players.load()?.position)
    }

    @Test
    fun upgradingFromVersionTwoKeepsTheBasePositionAndAddsRoomPositions() = runBlocking {
        // Turn the version 1 database into the version 2 shape that app 0.5.0 shipped.
        val raw = app.openOrCreateDatabase(GameDatabase.DATABASE_NAME, Context.MODE_PRIVATE, null)
        VERSION_2_ADDITIONS.forEach(raw::execSQL)
        raw.version = 2
        raw.close()

        val db = GameDatabase.create(app).also { database = it }
        assertEquals(WorldPosition(321f, 222f), RoomPlayerBaseRepository(db).load()?.position)
        val rooms = RoomInteriorPositionRepository(db)
        assertNull(rooms.load(RoomType.LOBBY))
        rooms.save(RoomType.LOBBY, PlayerBaseState(WorldPosition(5f, 6f)))
        assertEquals(WorldPosition(5f, 6f), rooms.load(RoomType.LOBBY)?.position)
        assertEquals("Astra", RoomHeroRepository(db).findById(HeroId("hero-1"))?.identity?.name)
        assertEquals(7, db.openHelper.readableDatabase.version)
    }

    @Test
    fun upgradingToVersionFourGivesOldHeroesAttributesAndEmptyProgress() = runBlocking {
        val db = GameDatabase.create(app).also { database = it }

        val heroes = RoomHeroRepository(db)
        val hero = requireNotNull(heroes.findById(HeroId("hero-1")))
        assertEquals(HeroStats.baseline(HeroClassType.MAGE, 3), hero.stats)
        assertTrue(RoomProgressRepository(db).floorRecords().isEmpty())
        assertTrue(RoomProgressRepository(db).recoveries().isEmpty())
        assertTrue(RoomInventoryRepository(db).all().isEmpty())
        assertNull(RoomExpeditionRepository(db).findOpen())

        heroes.save(hero)
        assertEquals(hero, heroes.findById(HeroId("hero-1")))
    }

    /** The version 4 shape of app 0.7.0, with one Hero in every state. */
    private fun upgradeFixtureToVersionFour(recreationStatus: String) {
        val raw = app.openOrCreateDatabase(GameDatabase.DATABASE_NAME, Context.MODE_PRIVATE, null)
        VERSION_2_ADDITIONS.forEach(raw::execSQL)
        raw.execSQL(VERSION_3_TABLE)
        VERSION_4_SQL.forEach(raw::execSQL)
        fun insert(id: String, hp: Int, life: String, activity: String) = raw.execSQL(
            "INSERT INTO heroes VALUES ('$id','t','$id','COMMON','WARRIOR',1,0,0,$hp,100,0,0,100,NULL,'$life','$activity')"
        )
        insert("idle", 100, "ALIVE", "AVAILABLE")
        insert("resting", 1, "INJURED", "RESTING")
        insert("away", 100, "ALIVE", "EXPEDITION")
        insert("fallen", 0, "DEAD", "NONE")
        raw.execSQL("INSERT INTO base_rooms VALUES ('room-recreation','RECREATION',1,0,'$recreationStatus',0)")
        raw.version = 4
        raw.close()
    }

    private suspend fun locations(db: GameDatabase) =
        RoomHeroRepository(db).observeAll().first().associate { it.id.value to it.location }

    @Test
    fun upgradingAVersionFourSaveGivesEveryHeroExactlyOneLocation() = runBlocking {
        upgradeFixtureToVersionFour("LOCKED")
        val db = GameDatabase.create(app).also { database = it }

        assertEquals(
            mapOf(
                "hero-1" to HeroLocation.TRAINING_ROOM,
                "idle" to HeroLocation.LOBBY,
                "resting" to HeroLocation.LOBBY,
                "away" to HeroLocation.EXPEDITION,
                "fallen" to HeroLocation.NONE
            ),
            locations(db)
        )
        assertEquals(WorldPosition(321f, 222f), RoomPlayerBaseRepository(db).load()?.position)
        assertTrue(RoomHeroPositionRepository(db).all().isEmpty())
        assertEquals(7, db.openHelper.readableDatabase.version)
    }

    @Test
    fun aRestingHeroMigratesIntoAnOpenRecreationRoom() = runBlocking {
        upgradeFixtureToVersionFour("ACTIVE")
        val db = GameDatabase.create(app).also { database = it }

        assertEquals(HeroLocation.RECREATION_ROOM, locations(db)["resting"])
    }

    @Test
    fun upgradingAVersionSixSaveKeepsItsStateAndAddsEmptyLifeTables() = runBlocking {
        upgradeFixtureToVersionFour("ACTIVE")
        val raw = app.openOrCreateDatabase(GameDatabase.DATABASE_NAME, Context.MODE_PRIVATE, null)
        (VERSION_5_SQL + VERSION_6_SQL).forEach(raw::execSQL)
        raw.execSQL("INSERT INTO hero_recovery VALUES ('resting', 123456789)")
        raw.execSQL("INSERT INTO hero_positions VALUES ('idle','LOBBY',10.0,20.0,1)")
        raw.version = 6
        raw.close()

        val db = GameDatabase.create(app).also { database = it }

        assertEquals(7, db.openHelper.readableDatabase.version)
        val heroes = RoomHeroRepository(db)
        assertEquals(5, heroes.observeAll().first().size)
        assertEquals(setOf(PersonalityTrait.BRAVE), heroes.findById(HeroId("hero-1"))?.identity?.personalityTraits)
        assertEquals(80, heroes.findById(HeroId("hero-1"))?.condition?.loyalty)
        assertEquals(mapOf(HeroId("resting") to 123456789L), RoomProgressRepository(db).recoveries())
        assertEquals(1, RoomHeroPositionRepository(db).all().size)
        assertTrue(RoomTrainingRepository(db).all().isEmpty())
        assertTrue(RoomRelationshipRepository(db).observeAll().first().isEmpty())
    }

    @Test
    fun versionOneTriggersStillGuardResources() {
        val db = GameDatabase.create(app).also { database = it }
        val error = assertThrows(SQLiteConstraintException::class.java) {
            db.openHelper.writableDatabase.execSQL(
                "UPDATE resource_balances SET amount = -1 WHERE resourceType = 'GOLD'"
            )
        }
        assertTrue(error.message.orEmpty().contains("resource balance"))
    }

    private companion object {
        const val VERSION_3_TABLE =
            "CREATE TABLE IF NOT EXISTS `interior_player_positions` (`roomType` TEXT NOT NULL, `worldX` REAL NOT NULL, `worldY` REAL NOT NULL, `facing` TEXT NOT NULL, PRIMARY KEY(`roomType`))"

        val VERSION_2_ADDITIONS = listOf(
            "CREATE TABLE IF NOT EXISTS `player_base_state` (`id` TEXT NOT NULL, `worldX` REAL NOT NULL, `worldY` REAL NOT NULL, `facing` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "INSERT INTO player_base_state VALUES ('player', 321.0, 222.0, 'LEFT')"
        )

        val VERSION_1_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `heroes` (`id` TEXT NOT NULL, `templateId` TEXT NOT NULL, `name` TEXT NOT NULL, `rarity` TEXT NOT NULL, `classType` TEXT NOT NULL, `level` INTEGER NOT NULL, `experience` INTEGER NOT NULL, `advancementRank` INTEGER NOT NULL, `currentHp` INTEGER NOT NULL, `maxHp` INTEGER NOT NULL, `fatigue` INTEGER NOT NULL, `stress` INTEGER NOT NULL, `loyalty` INTEGER NOT NULL, `criticalDeadline` TEXT, `lifeState` TEXT NOT NULL, `activityState` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_heroes_lifeState` ON `heroes` (`lifeState`)",
            "CREATE INDEX IF NOT EXISTS `index_heroes_activityState` ON `heroes` (`activityState`)",
            "CREATE TABLE IF NOT EXISTS `hero_traits` (`heroId` TEXT NOT NULL, `trait` TEXT NOT NULL, PRIMARY KEY(`heroId`, `trait`), FOREIGN KEY(`heroId`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_hero_traits_heroId` ON `hero_traits` (`heroId`)",
            "CREATE TABLE IF NOT EXISTS `hero_skills` (`heroId` TEXT NOT NULL, `skillId` TEXT NOT NULL, `level` INTEGER NOT NULL, PRIMARY KEY(`heroId`, `skillId`), FOREIGN KEY(`heroId`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_hero_skills_heroId` ON `hero_skills` (`heroId`)",
            "CREATE TABLE IF NOT EXISTS `base_rooms` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `level` INTEGER NOT NULL, `capacity` INTEGER NOT NULL, `status` TEXT NOT NULL, `occupantCount` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_base_rooms_type` ON `base_rooms` (`type`)",
            "CREATE TABLE IF NOT EXISTS `resource_balances` (`resourceType` TEXT NOT NULL, `amount` INTEGER NOT NULL, PRIMARY KEY(`resourceType`))",
            "CREATE TRIGGER IF NOT EXISTS resource_balance_non_negative_insert BEFORE INSERT ON resource_balances WHEN NEW.amount < 0 BEGIN SELECT RAISE(ABORT, 'resource balance cannot be negative'); END",
            "CREATE TRIGGER IF NOT EXISTS resource_balance_non_negative_update BEFORE UPDATE OF amount ON resource_balances WHEN NEW.amount < 0 BEGIN SELECT RAISE(ABORT, 'resource balance cannot be negative'); END"
        )

        val VERSION_1_ROWS = listOf(
            "INSERT INTO heroes VALUES ('hero-1','template-1','Astra','RARE','MAGE',3,120,0,90,100,5,5,80,NULL,'ALIVE','TRAINING')",
            "INSERT INTO hero_traits VALUES ('hero-1','BRAVE')",
            "INSERT INTO hero_skills VALUES ('hero-1','arcane-bolt',2)",
            "INSERT INTO base_rooms VALUES ('room-lobby','LOBBY',1,0,'ACTIVE',0)",
            "INSERT INTO resource_balances VALUES ('GOLD',12500)"
        )
    }
}
