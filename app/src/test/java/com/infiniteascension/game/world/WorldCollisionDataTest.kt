package com.infiniteascension.game.world

import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.WorldBox
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the real manifest through the collision model: what the player can actually walk. */
class WorldCollisionDataTest {
    private val manifest = WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private val world = WorldCollisionData.create(manifest)
    private val spawn = manifest.playerSpawn

    private fun free(x: Int, y: Int) = world.isFree(x.toFloat(), y.toFloat())

    /** Every free grid point that can be walked to from the spawn. */
    private val reachable: Set<Point> by lazy {
        val seen = hashSetOf(spawn)
        val queue = ArrayDeque(listOf(spawn))
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            for (next in listOf(Point(p.x + STEP, p.y), Point(p.x - STEP, p.y), Point(p.x, p.y + STEP), Point(p.x, p.y - STEP))) {
                if (free(next.x, next.y) && seen.add(next)) queue.add(next)
            }
        }
        seen
    }

    private fun footprint(type: RoomType): WorldBox {
        val building = manifest.buildings.first { it.type == type }
        val boxes = building.collision
        return WorldBox(
            (building.pos.x + boxes.minOf { it.x }).toFloat(),
            (building.pos.y + boxes.minOf { it.y }).toFloat(),
            (building.pos.x + boxes.maxOf { it.x + it.w }).toFloat(),
            (building.pos.y + boxes.maxOf { it.y + it.h }).toFloat()
        )
    }

    @Test
    fun spawnIsOnFreeGround() {
        assertTrue(free(spawn.x, spawn.y))
    }

    @Test
    fun noBuildingCanBeWalkedThrough() {
        manifest.buildings.forEach { building ->
            building.collision.forEach { box ->
                val x = building.pos.x + box.x + box.w / 2
                val y = building.pos.y + box.y + box.h / 2
                assertFalse("${building.type} at $x,$y", free(x, y))
            }
        }
    }

    @Test
    fun collisionBoxesStayInsideTheSpriteTheyBelongTo() {
        manifest.buildings.forEach { building ->
            val sprite = manifest.sprite(building.asset)
            val box = footprint(building.type)
            assertTrue(building.type.name, box.left >= building.pos.x - sprite.anchor.x)
            assertTrue(building.type.name, box.right <= building.pos.x - sprite.anchor.x + sprite.src.w)
            assertTrue(building.type.name, box.top >= building.pos.y - sprite.anchor.y)
            assertTrue(building.type.name, box.bottom <= building.pos.y - sprite.anchor.y + sprite.src.h)
            // The footprint is the ground part only, not the whole picture.
            val footprintArea = (box.right - box.left) * (box.bottom - box.top)
            assertTrue(building.type.name, footprintArea < sprite.src.w * sprite.src.h * 0.75f)
        }
    }

    @Test
    fun everyBuildingCanBeApproachedFromAllFourSides() {
        RoomType.entries.forEach { type ->
            val box = footprint(type)
            fun near(label: String, match: (Point) -> Boolean) =
                assertTrue("$type has no reachable ground $label", reachable.any(match))
            near("to the north") { it.y <= box.top && it.y > box.top - 30 && it.x > box.left && it.x < box.right }
            near("to the south") { it.y >= box.bottom && it.y < box.bottom + 30 && it.x > box.left && it.x < box.right }
            near("to the west") { it.x <= box.left && it.x > box.left - 30 && it.y > box.top && it.y < box.bottom }
            near("to the east") { it.x >= box.right && it.x < box.right + 30 && it.y > box.top && it.y < box.bottom }
        }
    }

    @Test
    fun noLargePocketIsCutOffFromTheSpawn() {
        val area = manifest.walkable
        var open = 0
        var unreachable = 0
        for (x in area.x..area.x + area.w) for (y in area.y..area.y + area.h) {
            val onGrid = (x - spawn.x).mod(STEP) == 0 && (y - spawn.y).mod(STEP) == 0
            if (!onGrid || !free(x, y)) continue
            open++
            if (Point(x, y) !in reachable) unreachable++
        }
        assertTrue("$unreachable of $open free points are cut off", unreachable < open / 100)
    }

    @Test
    fun walkingIntoABuildingStopsAtItsEdge() {
        val box = footprint(RoomType.LOBBY)
        val start = PlayerBaseState(WorldPosition((box.left + box.right) / 2, box.bottom + 30))
        val session = PlayerSession(world, start) {}
        session.steer(0f, -1f)
        var clock = 0L
        repeat(120) {
            session.onFrame(clock)
            clock += 1_000_000_000L / 60
        }
        session.release()
        assertEquals(box.bottom + manifest.playerBody.above, session.y, 0.001f)
        assertEquals((box.left + box.right) / 2, session.x, 0.001f)
    }

    @Test
    fun aSavedPositionInsideABuildingIsMovedOutOfIt() {
        val pos = manifest.buildings.first { it.type == RoomType.TRAINING }.pos
        val session = PlayerSession(world, PlayerBaseState(WorldPosition(pos.x.toFloat(), pos.y - 30f))) {}
        assertTrue(world.isFree(session.x, session.y))
    }

    @Test
    fun theWalkableAreaIsOnScreenOnALandscapePhone() {
        val area = manifest.walkable
        val safe = manifest.safeArea
        assertTrue(area.x >= safe.x && area.x + area.w <= safe.x + safe.w)
        assertTrue(area.y >= safe.y && area.y + area.h <= safe.y + safe.h)
    }

    private companion object {
        const val STEP = 2
    }
}
