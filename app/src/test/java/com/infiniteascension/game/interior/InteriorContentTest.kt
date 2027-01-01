package com.infiniteascension.game.interior

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.game.world.WorldManifest
import com.infiniteascension.game.world.hero
import com.infiniteascension.game.world.placeHeroes
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InteriorContentTest {
    private val root = File("src/main/assets/game")
    private val manifest = WorldManifest.parse(File(root, "manifest.json").readText())

    private val roster = listOf(
        hero("a", HeroActivityState.AVAILABLE),
        hero("b", HeroActivityState.TRAINING),
        hero("c", HeroActivityState.RESTING),
        hero("d", HeroActivityState.EXPEDITION),
        hero("e", HeroActivityState.RESTING, HeroLifeState.INJURED),
        hero("f", HeroActivityState.NONE, HeroLifeState.DEAD)
    )

    private fun inside(type: RoomType) = heroesInside(type, roster).map { it.id.value }

    @Test
    fun sixRoomsHaveSixDifferentBackgrounds() {
        val pictures = RoomType.entries.map { type ->
            val asset = manifest.interiors.getValue(type).asset
            val file = File(root, manifest.assets.getValue(asset).file)
            MessageDigest.getInstance("SHA-256").digest(file.readBytes()).toList()
        }
        assertEquals(6, pictures.toSet().size)
    }

    @Test
    fun eachRoomShowsOnlyTheHeroesDoingThatActivity() {
        assertEquals(listOf("a"), inside(RoomType.LOBBY))
        assertEquals(listOf("b"), inside(RoomType.TRAINING))
        assertEquals(listOf("c", "e"), inside(RoomType.RECREATION))
        listOf(RoomType.SYNTHESIS, RoomType.BLACKSMITH, RoomType.SUMMONING).forEach {
            assertTrue(inside(it).isEmpty())
        }
    }

    @Test
    fun aHeroIsDrawnInExactlyTheSceneTheyAreIn() {
        HeroLocation.entries.filter { it.isAtBase }.forEach { location ->
            val arlen = listOf(hero("arlen", HeroActivityState.AVAILABLE, location = location))
            val outside = placeHeroes(arlen, manifest).size
            val indoors = RoomType.entries.filter { type ->
                placeInside(type, arlen, manifest.interiors.getValue(type)).isNotEmpty()
            }
            assertEquals(location.name, 1, outside + indoors.size)
            assertEquals(location.name, listOfNotNull(location.room), indoors)
        }
    }

    @Test
    fun theLobbyListsTheWholeRoster() {
        assertEquals(roster, rosterFor(RoomType.LOBBY, roster))
        assertEquals(heroesInside(RoomType.TRAINING, roster), rosterFor(RoomType.TRAINING, roster))
    }

    @Test
    fun heroSpotsDoNotOverlapEachOtherOrTheDoor() {
        manifest.interiors.forEach { (type, interior) ->
            val spots = interior.heroSlots
            spots.forEachIndexed { i, a ->
                assertTrue("$type $a", a.x in 92..500 && a.y in 100..392)
                assertTrue("$type $a is on the player", abs(a.x - interior.player.x) >= 24 || abs(a.y - interior.player.y) > 36)
                spots.drop(i + 1).forEach { b ->
                    assertTrue("$type $a $b", abs(a.x - b.x) >= 24 || abs(a.y - b.y) > 36)
                }
            }
        }
        listOf(RoomType.LOBBY, RoomType.TRAINING, RoomType.RECREATION).forEach {
            assertTrue(manifest.interiors.getValue(it).heroSlots.size >= 12)
        }
        RoomType.entries.forEach {
            assertTrue(it.name, manifest.interiors.getValue(it).heroSlots.size >= 8)
        }
    }

    @Test
    fun placementIsStableAndLimitedToTheSpots() {
        val crowd = (100..139).map { hero("h$it", HeroActivityState.TRAINING) }
        val interior = manifest.interiors.getValue(RoomType.TRAINING)
        val placed = placeInside(RoomType.TRAINING, crowd, interior)
        assertEquals(interior.heroSlots.size, placed.size)
        assertEquals(placed, placeInside(RoomType.TRAINING, crowd.reversed(), interior))
        assertEquals("h100", placed.first().heroId)
    }
}
