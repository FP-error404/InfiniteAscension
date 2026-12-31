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

internal fun hero(id: String, activity: HeroActivityState, life: HeroLifeState = HeroLifeState.ALIVE): Hero {
    val down = life == HeroLifeState.CRITICAL || life == HeroLifeState.DEAD
    val deadline = if (life == HeroLifeState.CRITICAL) Instant.EPOCH else null
    return Hero(
        HeroIdentity(HeroId(id), HeroTemplateId("t"), id, HeroRarity.COMMON, HeroClassType.WARRIOR),
        HeroProgression(),
        HeroCondition(if (down) 0 else 100, 100, criticalDeadline = deadline),
        life,
        activity
    )
}

class WorldHeroPlacementTest {
    private val manifest = WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private fun building(type: RoomType) = manifest.buildings.first { it.type == type }
    private fun place(h: Hero) = placeHeroes(listOf(h), manifest).map { it.position }

    @Test
    fun eachStateUsesItsZone() {
        fun below(type: RoomType) = building(type).pos.let { Point(it.x, it.y + 24) }
        assertEquals(listOf(manifest.hero.pos), place(hero("a", HeroActivityState.AVAILABLE)))
        assertEquals(listOf(below(RoomType.TRAINING)), place(hero("a", HeroActivityState.TRAINING)))
        assertEquals(listOf(below(RoomType.RECREATION)), place(hero("a", HeroActivityState.RESTING)))
        assertEquals(listOf(below(RoomType.RECREATION)), place(hero("a", HeroActivityState.RESTING, HeroLifeState.INJURED)))
        assertTrue(place(hero("a", HeroActivityState.EXPEDITION)).isEmpty())
        assertTrue(place(hero("a", HeroActivityState.EXPEDITION, HeroLifeState.CRITICAL)).isEmpty())
        assertTrue(place(hero("a", HeroActivityState.NONE, HeroLifeState.DEAD)).isEmpty())
    }

    @Test
    fun placementIsDeterministicAndDoesNotOverlap() {
        val heroes = (10..21).map { hero("h$it", HeroActivityState.AVAILABLE) }
        val actors = placeHeroes(heroes, manifest)
        assertEquals(actors, placeHeroes(heroes.reversed(), manifest))
        actors.forEachIndexed { i, a ->
            actors.drop(i + 1).forEach { b ->
                assertTrue(abs(a.position.x - b.position.x) >= 24 || abs(a.position.y - b.position.y) > 36)
            }
        }
    }

    @Test
    fun heroesStandOnFreeVisibleGroundAndNeverOnTheSpawn() {
        val activities = listOf(HeroActivityState.AVAILABLE, HeroActivityState.TRAINING, HeroActivityState.RESTING)
        val heroes = (100..129).map { hero("h$it", activities[it % 3]) }
        val actors = placeHeroes(heroes, manifest)
        val world = WorldCollisionData.create(manifest)

        activities.forEachIndexed { index, activity ->
            val ids = heroes.filter { it.activityState == activity }.map { it.id.value }.toSet()
            assertTrue("zone $index is too small", actors.count { it.heroId in ids } >= 8)
        }
        actors.forEachIndexed { i, actor ->
            val at = actor.position
            assertTrue("$at is blocked", world.isFree(at.x.toFloat(), at.y.toFloat()))
            val spawn = manifest.playerSpawn
            assertTrue(abs(at.x - spawn.x) >= 24 || abs(at.y - spawn.y) > 36)
            actors.drop(i + 1).forEach { other ->
                assertTrue(abs(at.x - other.position.x) >= 24 || abs(at.y - other.position.y) > 36)
            }
        }
    }

    @Test
    fun placingHeroesNeverChangesThem() {
        val heroes = listOf(hero("a", HeroActivityState.TRAINING), hero("b", HeroActivityState.RESTING))
        val before = heroes.map { it.copy() }
        placeHeroes(heroes, manifest)
        assertEquals(before, heroes)
    }

    @Test
    fun tappingAHeroPicksThatHero() {
        val actors = placeHeroes((10..13).map { hero("h$it", HeroActivityState.AVAILABLE) }, manifest)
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
