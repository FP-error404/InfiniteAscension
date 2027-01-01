package com.infiniteascension.game.battle

import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.game.world.WorldManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BattleAssetsTest {
    private val manifest =
        WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private val battle = manifest.battle

    private fun checkSheet(def: BattleSpriteDef, names: Set<String>) {
        assertEquals(names, def.animations.keys)
        val sheet = manifest.assets.getValue(def.asset)
        def.animations.values.forEach { animation ->
            assertTrue(animation.durationsMs.all { it > 0 })
            assertTrue(animation.durationsMs.size * def.frameWidth <= sheet.width)
            assertTrue((animation.row + 1) * def.frameHeight <= sheet.height)
        }
        assertEquals(def.animations.size, def.animations.values.map { it.row }.toSet().size)
        assertTrue(def.anchor.x in 0..def.frameWidth && def.anchor.y in 0..def.frameHeight)
    }

    @Test
    fun theHeroSheetHasEveryBattlePose() {
        checkSheet(battle.hero, setOf("idle", "attack", "guard", "hurt", "victory", "death"))
    }

    @Test
    fun everyFloorHasAnArenaAndAMonsterSheet() {
        FloorCatalog.all.forEach { floor ->
            val arena = manifest.assets.getValue(battle.floors.getValue(floor.id.value).background)
            assertEquals(battle.width, arena.width)
            assertEquals(battle.height, arena.height)
            checkSheet(
                battle.monsters.getValue(floor.enemy.id),
                setOf("idle", "charge", "attack", "hurt", "death")
            )
        }
    }

    @Test
    fun missionArtAndIconsUsedByTheScreensExist() {
        listOf("floor01", "expedition", "training_locked", "training_open")
            .forEach { manifest.sprite("mission_art", it) }
        listOf(
            "hp", "exp", "gold", "attack", "defense", "speed", "equipment",
            "victory", "defeat", "lock", "material", "blade", "charm"
        ).forEach { manifest.sprite("ui_icons", it) }
    }

    @Test
    fun animationsPickFramesByTime() {
        val animation = AnimationDef(0, listOf(100, 200))
        assertEquals(0, animation.frameAt(99, loop = false))
        assertEquals(1, animation.frameAt(100, loop = false))
        assertEquals(1, animation.frameAt(5_000, loop = false))
        assertEquals(0, animation.frameAt(300, loop = true))
        assertEquals(300L, animation.totalMs)
        assertEquals(100L, animation.startOf(1))
    }
}
