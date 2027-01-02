package com.infiniteascension.game.life

import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.life.AmbientRules
import com.infiniteascension.core.domain.life.AmbientSimulation
import com.infiniteascension.core.domain.life.HeroAction
import com.infiniteascension.core.domain.life.PathFinder
import com.infiniteascension.core.domain.life.Scene
import com.infiniteascension.core.domain.life.SpotKind
import com.infiniteascension.game.world.WorldManifest
import com.infiniteascension.game.world.hero
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ambient simulation on the real floors of the game. */
class HeroScenesTest {
    private val manifest = WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private val scenes = HeroScenes.build(manifest)
    private val places = HeroLocation.entries.filter { it.isAtBase }

    private fun Scene.targets() = slots + doors.values + SpotKind.entries.flatMap { spots(it) }

    /** Free, allowing for rounding while grazing a corner. */
    private fun Scene.allows(x: Float, y: Float): Boolean {
        val nudges = listOf(0f, 0.01f, -0.01f)
        return nudges.any { dx -> nudges.any { dy -> collision.isFree(x + dx, y + dy) } }
    }

    @Test
    fun everyPlaceInTheBaseHasAFloorAndADoor() {
        assertEquals(places.toSet(), scenes.keys)
        scenes.forEach { (location, scene) ->
            assertTrue(location.name, scene.slots.size >= 8)
            assertTrue(location.name, scene.spots(SpotKind.FLOOR).size >= 8)
            assertTrue(location.name, scene.spots(SpotKind.FACILITY).isNotEmpty())
            assertTrue(location.name, scene.doors.isNotEmpty())
        }
        assertEquals(places.toSet() - HeroLocation.BASE_WORLD, scenes.getValue(HeroLocation.BASE_WORLD).doors.keys)
    }

    @Test
    fun everySpotCanBeWalkedToFromADoor() {
        scenes.forEach { (location, scene) ->
            val finder = PathFinder(scene.collision)
            val door = scene.doors.values.first()
            scene.targets().forEach {
                assertTrue("$location $it", finder.find(door, it) != null)
            }
        }
    }

    @Test
    fun heroesLivingInEachPlaceStayOnTheFloor() {
        places.forEach { location ->
            val simulation = AmbientSimulation(scenes, 11L)
            val heroes = listOf("a", "b", "c").map { hero(it, HeroActivityState.AVAILABLE, location = location) }
            simulation.sync(heroes, setOf(location))
            var walked = false
            repeat(90 * AmbientRules.TICKS_PER_SECOND) {
                simulation.tick()
                simulation.actors().forEach {
                    walked = walked || it.action == HeroAction.WALKING
                    assertTrue("$location ${it.position}", scenes.getValue(location).allows(it.position.x, it.position.y))
                }
            }
            assertTrue(location.name, walked)
        }
    }

    @Test
    fun aHeroIsInExactlyOnePlace() {
        places.forEach { location ->
            val simulation = AmbientSimulation(scenes, 11L)
            simulation.sync(listOf(hero("arlen", HeroActivityState.AVAILABLE, location = location)), places.toSet())
            assertEquals(listOf(location), simulation.actors().map { it.location })
        }
    }
}
