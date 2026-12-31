package com.infiniteascension.game.world

import com.infiniteascension.core.domain.player.FacingDirection
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSpriteTest {
    private val manifest = WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private val sheet = manifest.playerSprite

    @Test
    fun everyFacingHasItsOwnRow() {
        assertEquals(4, FacingDirection.entries.map { sheet.row(it) }.toSet().size)
    }

    @Test
    fun theSheetMatchesTheImage() {
        val image = manifest.assets.getValue(sheet.asset)
        val columns = sheet.walkFirstColumn + sheet.walkFrames
        assertEquals(image.width, columns * sheet.frameWidth)
        assertEquals(image.height, FacingDirection.entries.size * sheet.frameHeight)
    }

    @Test
    fun walkingCyclesThroughItsOwnColumns() {
        val seen = (0 until 12).map { sheet.column(true, it * sheet.walkFrameMs / 1000f + 0.001f, 0) }
        assertEquals(listOf(4, 5, 6, 7, 8, 9, 4, 5, 6, 7, 8, 9), seen)
    }

    @Test
    fun standingCyclesThroughTheIdleColumns() {
        assertEquals(0, sheet.column(false, 3f, 0))
        assertEquals(1, sheet.column(false, 0f, 450))
        assertEquals(2, sheet.column(false, 0f, 650))
        assertEquals(3, sheet.column(false, 0f, 870))
        assertEquals(0, sheet.column(false, 0f, 1130))
    }
}
