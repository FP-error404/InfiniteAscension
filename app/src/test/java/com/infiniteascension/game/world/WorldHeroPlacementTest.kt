package com.infiniteascension.game.world

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.*
import java.io.File
import java.time.Instant
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

internal fun hero(
    id: String,
    activity: HeroActivityState,
    life: HeroLifeState = HeroLifeState.ALIVE,
    location: HeroLocation = HeroLocation.defaultFor(life, activity)
): Hero {
    val down = life == HeroLifeState.CRITICAL || life == HeroLifeState.DEAD
    val deadline = if (life == HeroLifeState.CRITICAL) Instant.EPOCH else null
    return Hero(
        HeroIdentity(HeroId(id), HeroTemplateId("t"), id, HeroRarity.COMMON, HeroClassType.WARRIOR),
        HeroProgression(),
        HeroCondition(if (down) 0 else 100, 100, criticalDeadline = deadline),
        life,
        activity,
        location = location
    )
}

class WorldHeroPlacementTest {
    private val manifest = WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private fun building(type: RoomType) = manifest.buildings.first { it.type == type }

    private val yard = yardSpots(manifest, WorldCollisionData.create(manifest))

    @Test
    fun yardSpotsStartAtThePlazaAndStayOnFreeGroundAwayFromTheSpawn() {
        val world = WorldCollisionData.create(manifest)
        assertEquals(manifest.hero.pos, yard.first())
        assertTrue("the yards are too small", yard.size >= 20)
        yard.forEach {
            assertTrue("$it is blocked", world.isFree(it.x.toFloat(), it.y.toFloat()))
            val spawn = manifest.playerSpawn
            assertTrue(abs(it.x - spawn.x) >= 24 || abs(it.y - spawn.y) > 36)
        }
    }

    @Test
    fun tappingAHeroPicksThatHero() {
        val actors = yard.take(3).mapIndexed { i, at -> WorldHeroActor("h$i", at) }
        actors.forEach {
            val hit = worldHit(manifest, actors, it.position.x.toFloat(), it.position.y - 10f)
            assertEquals(WorldHitTarget.HeroTarget(it.heroId), hit)
        }
    }

    @Test
    fun tapsResolveHeroBuildingOrNothing() {
        val pos = building(RoomType.LOBBY).pos
        val actors = listOf(WorldHeroActor("a", pos))
        assertEquals(WorldHitTarget.HeroTarget("a"), worldHit(manifest, actors, pos.x.toFloat(), pos.y - 1f))
        val area = building(RoomType.TRAINING).hitArea
        val hit = worldHit(manifest, emptyList(), area.x + area.w / 2f, area.y + area.h / 2f)
        assertEquals(WorldHitTarget.Building(RoomType.TRAINING), hit)
        assertEquals(WorldHitTarget.None, worldHit(manifest, actors, -1f, -1f))
    }

    @Test
    fun screenToWorldInvertsCameraTransform() {
        val camera = Camera.fit(manifest, 1600, 900)
        assertEquals(100f, camera.toWorldX(100f * camera.scale + camera.offsetX), 0.01f)
        assertEquals(50f, camera.toWorldY(50f * camera.scale + camera.offsetY), 0.01f)
    }
}
