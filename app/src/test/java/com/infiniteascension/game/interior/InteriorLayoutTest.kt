package com.infiniteascension.game.interior

import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.PlayerBaseState
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.nearestHotspot
import com.infiniteascension.game.world.Point
import com.infiniteascension.game.world.WorldManifest
import java.io.File
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the six rooms of the real manifest through the collision and interaction models. */
class InteriorLayoutTest {
    private val manifest = WorldManifest.parse(File("src/main/assets/game/manifest.json").readText())
    private var clock = 0L

    private fun room(type: RoomType) = manifest.interiors.getValue(type)
    private fun world(type: RoomType) = InteriorWorld.collision(manifest, room(type))

    /** Every free grid point that can be walked to from the door. */
    private fun reachable(type: RoomType): Set<Point> {
        val world = world(type)
        val door = room(type).player
        val seen = hashSetOf(door)
        val queue = ArrayDeque(listOf(door))
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            val around = listOf(
                Point(p.x + STEP, p.y), Point(p.x - STEP, p.y),
                Point(p.x, p.y + STEP), Point(p.x, p.y - STEP)
            )
            for (next in around) {
                if (world.isFree(next.x.toFloat(), next.y.toFloat()) && seen.add(next)) queue.add(next)
            }
        }
        return seen
    }

    private fun PlayerSession.walk(x: Float, y: Float, frames: Int) {
        steer(x, y)
        repeat(frames) {
            onFrame(clock)
            clock += 1_000_000_000L / 60
        }
        release()
    }

    private fun lobbySession(x: Float, y: Float) =
        PlayerSession(world(RoomType.LOBBY), PlayerBaseState(WorldPosition(x, y))) {}

    @Test
    fun eachRoomOffersExactlyItsOwnObjects() {
        RoomType.entries.forEach { type ->
            val spots = room(type).hotspots
            assertEquals(
                type.name,
                HotspotKind.entries.filter { it.room == type }.toSet(),
                spots.map { it.kind }.toSet()
            )
            assertEquals(type.name, spots.size, spots.map { it.id }.toSet().size)
        }
    }

    @Test
    fun theDoorIsAFreeSpawnWithNothingInReach() {
        RoomType.entries.forEach { type ->
            val door = room(type).player
            assertTrue(type.name, world(type).isFree(door.x.toFloat(), door.y.toFloat()))
            assertNull(
                type.name,
                nearestHotspot(door.x.toFloat(), door.y.toFloat(), InteriorWorld.hotspots(room(type)))
            )
        }
    }

    @Test
    fun furnitureCannotBeStoodOn() {
        RoomType.entries.forEach { type ->
            val world = world(type)
            room(type).collision.forEach { box ->
                assertFalse("$type $box", world.isFree(box.x + box.w / 2f, box.y + box.h / 2f))
            }
        }
    }

    @Test
    fun everyObjectCanBeWalkedUpToAndBecomesTheTarget() {
        RoomType.entries.forEach { type ->
            val spots = InteriorWorld.hotspots(room(type))
            val floor = reachable(type)
            spots.forEach { spot ->
                assertTrue(
                    "$type ${spot.id}",
                    floor.any { nearestHotspot(it.x.toFloat(), it.y.toFloat(), spots)?.id == spot.id }
                )
            }
        }
    }

    @Test
    fun noPartOfAFloorIsCutOffFromTheDoor() {
        RoomType.entries.forEach { type ->
            val world = world(type)
            val floor = reachable(type)
            val area = room(type).walkable
            val door = room(type).player
            var cutOff = 0
            for (x in area.x..area.x + area.w) for (y in area.y..area.y + area.h) {
                val onGrid = (x - door.x).mod(STEP) == 0 && (y - door.y).mod(STEP) == 0
                if (onGrid && world.isFree(x.toFloat(), y.toFloat()) && Point(x, y) !in floor) cutOff++
            }
            assertEquals(type.name, 0, cutOff)
        }
    }

    @Test
    fun heroSpotsAreOnFreeFloor() {
        RoomType.entries.forEach { type ->
            val world = world(type)
            room(type).heroSlots.forEach {
                assertTrue("$type $it", world.isFree(it.x.toFloat(), it.y.toFloat()))
            }
        }
    }

    @Test
    fun furnitureCutOutsFitTheirAtlasAndTheRoom() {
        RoomType.entries.forEach { type ->
            val interior = room(type)
            val atlas = manifest.assets.getValue(interior.front)
            interior.occluders.forEach {
                assertTrue("$type $it", it.src.x >= 0 && it.src.y >= 0)
                assertTrue("$type $it", it.src.x + it.src.w <= atlas.width && it.src.y + it.src.h <= atlas.height)
                assertTrue("$type $it", it.pos.x >= 0 && it.pos.x + it.src.w <= manifest.width)
                assertTrue("$type $it", it.pos.y >= 0 && it.pos.y + it.src.h <= manifest.height)
            }
        }
    }

    @Test
    fun walkingUpFromTheHallStopsAtTheReceptionDesk() {
        val session = lobbySession(300f, 300f)
        session.walk(0f, -1f, frames = 120)
        assertEquals(219f, session.y, 0.001f)
        assertEquals(300f, session.x, 0.001f)
    }

    @Test
    fun aDiagonalIsNotFasterAndSlidesAlongTheBackWall() {
        val session = lobbySession(560f, 200f)
        session.walk(1f, -1f, frames = 21)
        assertEquals(28f, hypot(session.x - 560f, session.y - 200f), 0.05f)
        assertEquals(session.x - 560f, 200f - session.y, 0.01f)

        session.walk(1f, -1f, frames = 61)
        assertEquals(157f, session.y, 0.001f)
        assertTrue(session.x > 610f)
    }

    @Test
    fun aSavedPositionInsideFurnitureIsMovedOut() {
        val session = lobbySession(300f, 180f)
        assertTrue(world(RoomType.LOBBY).isFree(session.x, session.y))
    }

    private companion object {
        const val STEP = 2
    }
}
