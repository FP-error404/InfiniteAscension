package com.infiniteascension.game.life

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.life.AmbientRules
import com.infiniteascension.core.domain.life.PathFinder
import com.infiniteascension.core.domain.life.Scene
import com.infiniteascension.core.domain.life.SpotKind
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.game.interior.InteriorWorld
import com.infiniteascension.game.world.Area
import com.infiniteascension.game.world.InteriorDef
import com.infiniteascension.game.world.Point
import com.infiniteascension.game.world.WorldCollisionData
import com.infiniteascension.game.world.WorldManifest
import com.infiniteascension.game.world.hiddenByBuilding
import com.infiniteascension.game.world.yardSpots

/** Builds the floor of every place in the base from the manifest. */
object HeroScenes {
    /** Indoor spots stay left of the side panel. */
    private val INDOOR_X = 92f..500f

    fun build(manifest: WorldManifest): Map<HeroLocation, Scene> = buildMap {
        put(HeroLocation.BASE_WORLD, yard(manifest))
        manifest.interiors.forEach { (type, interior) ->
            put(HeroLocation.of(type), room(manifest, type, interior))
        }
    }

    private fun yard(manifest: WorldManifest): Scene {
        val collision = WorldCollisionData.create(manifest)
        val spawn = position(manifest.playerSpawn)
        fun open(at: WorldPosition) = collision.isFree(at.x, at.y) &&
            !hiddenByBuilding(manifest, Point(at.x.toInt(), at.y.toInt())) &&
            !AmbientRules.crowds(at, spawn)

        val doors = manifest.buildings.associate {
            HeroLocation.of(it.type) to
                collision.nearestFree(WorldPosition(it.pos.x.toFloat(), it.pos.y + 12f))
        }
        fun around(type: RoomType): List<WorldPosition> {
            val door = doors.getValue(HeroLocation.of(type))
            return AROUND_DOOR.map { (dx, dy) -> WorldPosition(door.x + dx, door.y + dy) }.filter(::open)
        }
        val spots = mapOf(
            SpotKind.FLOOR to grid(manifest.walkable, 30, 38).filter(::open),
            SpotKind.FACILITY to manifest.buildings.flatMap { around(it.type) },
            SpotKind.TRAINING to around(RoomType.TRAINING),
            SpotKind.REST to around(RoomType.RECREATION)
        )
        val from = doors.getValue(HeroLocation.LOBBY)
        return Scene(
            collision,
            reachable(collision, from, yardSpots(manifest, collision).map(::position)),
            spots.mapValues { reachable(collision, from, it.value) },
            doors
        )
    }

    private fun room(manifest: WorldManifest, type: RoomType, interior: InteriorDef): Scene {
        val collision = InteriorWorld.collision(manifest, interior)
        val door = position(interior.player)
        fun open(at: WorldPosition) = at.x in INDOOR_X && collision.isFree(at.x, at.y) &&
            !covered(interior, at) && !AmbientRules.crowds(at, door)

        val slots = interior.heroSlots.map(::position)
        // The open point of each object's zone nearest to its middle.
        val facilities = interior.hotspots.mapNotNull { hotspot ->
            val middle = WorldPosition(
                hotspot.zone.x + hotspot.zone.w / 2f, hotspot.zone.y + hotspot.zone.h / 2f
            )
            grid(hotspot.zone, 4, 4).filter(::open).minByOrNull {
                (it.x - middle.x) * (it.x - middle.x) + (it.y - middle.y) * (it.y - middle.y)
            }
        }
        val training = if (type == RoomType.TRAINING) {
            interior.hotspots.flatMap { grid(it.zone, 26, 30).filter(::open) }
        } else {
            slots
        }
        val spots = mapOf(
            SpotKind.FLOOR to grid(interior.walkable, 26, 30).filter(::open),
            SpotKind.FACILITY to facilities,
            SpotKind.TRAINING to training,
            SpotKind.REST to slots
        )
        return Scene(
            collision,
            slots,
            // Furniture can shut off a corner of a room; nobody is sent there.
            spots.mapValues { reachable(collision, door, it.value) },
            mapOf(HeroLocation.BASE_WORLD to door)
        )
    }

    private fun reachable(
        collision: CollisionWorld,
        door: WorldPosition,
        spots: List<WorldPosition>
    ): List<WorldPosition> {
        val finder = PathFinder(collision)
        return spots.filter { finder.find(door, it) != null }
    }

    private fun grid(area: Area, stepX: Int, stepY: Int): List<WorldPosition> =
        (area.y..area.y + area.h step stepY).flatMap { y ->
            (area.x..area.x + area.w step stepX).map { x -> WorldPosition(x.toFloat(), y.toFloat()) }
        }

    /** True when furniture standing further forward would be drawn over a Hero at [at]. */
    private fun covered(interior: InteriorDef, at: WorldPosition): Boolean =
        interior.occluders.any {
            it.depth > at.y &&
                at.x - 12 < it.pos.x + it.src.w && at.x + 12 > it.pos.x &&
                at.y - 31 < it.pos.y + it.src.h && at.y > it.pos.y
        }

    private fun position(point: Point) = WorldPosition(point.x.toFloat(), point.y.toFloat())

    private val AROUND_DOOR = listOf(-28f to 10f, 28f to 10f, -56f to 6f, 56f to 6f, 0f to 22f)
}
