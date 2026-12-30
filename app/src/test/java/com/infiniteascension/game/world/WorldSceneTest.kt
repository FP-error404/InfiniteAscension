package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorldSceneTest {
    private val manifest =
        WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())

    private val starter = RoomType.entries.associateWith {
        if (it == RoomType.LOBBY) RoomStatus.ACTIVE else RoomStatus.LOCKED
    }

    @Test
    fun cameraShowsTheSafeAreaCentred() {
        assertEquals(Camera(3f, -240f, -135f), Camera.fit(manifest, 1920, 1080))
        assertEquals(Camera(3f, 0f, -135f), Camera.fit(manifest, 2400, 1080))
        val tablet = Camera.fit(manifest, 2048, 1536)
        assertEquals(3.2f, tablet.scale, 0.0001f)
        assertEquals(400f, tablet.toWorldX(1024f), 0.5f)
        assertEquals(225f, tablet.toWorldY(768f), 0.5f)
    }

    @Test
    fun heroCyclesThroughFourFrames() {
        val frames = manifest.assets.getValue("hero_idle").animation
        assertEquals(0 to 450L, WorldScene.frameAt(frames, 0))
        assertEquals(0 to 1L, WorldScene.frameAt(frames, 449))
        assertEquals(1 to 200L, WorldScene.frameAt(frames, 450))
        assertEquals(2 to 220L, WorldScene.frameAt(frames, 650))
        assertEquals(3 to 260L, WorldScene.frameAt(frames, 870))
        assertEquals(0 to 450L, WorldScene.frameAt(frames, 1130))
    }

    @Test
    fun appearanceComesFromRoomStatus() {
        assertEquals(BuildingAppearance.NORMAL, appearanceOf(RoomStatus.ACTIVE))
        assertEquals(BuildingAppearance.NORMAL, appearanceOf(RoomStatus.UPGRADING))
        assertEquals(BuildingAppearance.LOCKED, appearanceOf(RoomStatus.LOCKED))
        assertEquals(BuildingAppearance.DIMMED, appearanceOf(RoomStatus.BUILDING))
        assertEquals(BuildingAppearance.DIMMED, appearanceOf(RoomStatus.DISABLED))
        assertEquals(BuildingAppearance.DIMMED, appearanceOf(null))
    }

    @Test
    fun lockedBuildingsAreMarkedAndUnlit() {
        val layers = WorldScene.layers(manifest, starter)
        val items = layers.behindHero + layers.inFrontOfHero
        assertEquals(5, items.count { it.appearance == BuildingAppearance.LOCKED })

        val all = WorldScene.layers(manifest, RoomType.entries.associateWith { RoomStatus.ACTIVE })
        assertEquals(manifest.glows.size, all.glows.size)
        // Forge 1, synthesis 2, summoning 2, recreation 2.
        assertEquals(manifest.glows.size - 7, layers.glows.size)
    }

    @Test
    fun actorsAreSplitAroundTheHeroByDepth() {
        val layers = WorldScene.layers(manifest, starter)
        fun has(items: List<DrawItem>, asset: String) = items.any { it.sprite.asset == asset }
        assertTrue(has(layers.behindHero, "building_lobby"))
        assertTrue(has(layers.inFrontOfHero, "building_summoning"))
        assertTrue(layers.inFrontOfHero.all { it.y + it.sprite.anchor.y >= manifest.hero.pos.y })
    }

    @Test
    fun outlineSurroundsOpaquePixels() {
        val mask = WorldScene.outlineMask(booleanArrayOf(true), 1, 1, thickness = 1)
        val expected = booleanArrayOf(
            false, true, false,
            true, false, true,
            false, true, false
        )
        assertArrayEquals(expected, mask)
    }
}
