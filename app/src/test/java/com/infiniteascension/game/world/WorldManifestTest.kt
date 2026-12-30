package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.DataInputStream
import java.io.File

class WorldManifestTest {
    // Gradle runs unit tests from the module directory.
    private val root = File("src/main/assets/game")
    private val manifest = WorldManifest.parse(File(root, "manifest.json").readText())

    @Test
    fun followsTheApprovedContract() {
        assertEquals(800, manifest.width)
        assertEquals(450, manifest.height)
        assertEquals(Area(80, 45, 640, 360), manifest.safeArea)
        assertEquals(RoomType.entries, manifest.buildings.map { it.type }.sortedBy { it.ordinal })
        val hero = manifest.assets.getValue(manifest.hero.asset)
        assertEquals(listOf(450L, 200L, 220L, 260L), hero.animation.map { it.durationMs })
        assertEquals(listOf(0, 24, 48, 72), hero.animation.map { it.sprite.src.x })
    }

    @Test
    fun everyPlacementResolvesToASprite() {
        (manifest.groundDecor + manifest.shadows + manifest.props + manifest.glows)
            .forEach { manifest.sprite(it.asset, it.frame) }
        manifest.buildings.forEach { manifest.sprite(it.asset) }
    }

    @Test
    fun pngSizesMatchTheManifest() {
        manifest.assets.forEach { (name, asset) ->
            DataInputStream(File(root, asset.file).inputStream()).use {
                it.skipBytes(16) // PNG signature and IHDR header
                assertEquals("$name width", asset.width, it.readInt())
                assertEquals("$name height", asset.height, it.readInt())
            }
        }
    }

    @Test
    fun eachBuildingHasItsOwnHitArea() {
        manifest.buildings.forEach { building ->
            val area = building.hitArea
            assertEquals(
                building.type,
                WorldScene.hitTest(manifest, area.x + area.w / 2f, area.y + area.h / 2f)
            )
            assertEquals(
                1,
                manifest.buildings.count {
                    it.hitArea.contains(area.x.toFloat(), area.y.toFloat())
                }
            )
        }
        assertNull(WorldScene.hitTest(manifest, 0f, 0f))
    }
}
