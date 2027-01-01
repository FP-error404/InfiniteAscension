package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.game.battle.BattleDef
import com.infiniteascension.game.interior.HotspotKind
import org.json.JSONArray
import org.json.JSONObject

data class Point(val x: Int, val y: Int)

data class Area(val x: Int, val y: Int, val w: Int, val h: Int) {
    fun contains(px: Float, py: Float): Boolean =
        px >= x && px < x + w && py >= y && py < y + h
}

/** Source rectangle inside a PNG. [anchor] is relative to the rectangle. */
data class Sprite(val asset: String, val src: Area, val anchor: Point)

data class AnimationFrame(val sprite: Sprite, val durationMs: Long)

data class AssetDef(
    val file: String,
    val width: Int,
    val height: Int,
    val anchor: Point?,
    val frames: Map<String, Sprite>,
    val animation: List<AnimationFrame>
)

data class Placement(val asset: String, val frame: String?, val pos: Point, val alpha: Float = 1f)

/**
 * Three separate shapes: the sprite (visual bounds), [hitArea] (tap bounds) and
 * [collision] (ground footprint, relative to [pos]).
 */
data class BuildingDef(
    val type: RoomType,
    val asset: String,
    val pos: Point,
    val hitArea: Area,
    val collision: List<Area>
)

/** The walker's footprint around its feet anchor. */
data class BodyDef(val halfWidth: Int, val above: Int, val below: Int)

/** Ground footprint, relative to the placement, of every prop using this atlas frame. */
data class PropCollision(val asset: String, val frame: String, val box: Area)

/** Sheet layout of the player character: one row per facing, idle columns then walk columns. */
data class PlayerSpriteDef(
    val asset: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val rows: Map<FacingDirection, Int>,
    val idleFirstColumn: Int,
    val idleDurationsMs: List<Long>,
    val walkFirstColumn: Int,
    val walkFrames: Int,
    val walkFrameMs: Long
)

/** [visual] is highlighted while the player's feet are inside [zone]. */
data class HotspotDef(val id: String, val kind: HotspotKind, val visual: Area, val zone: Area)

/**
 * A piece of furniture cut out of the room background: [src] in the front atlas, drawn at
 * [pos] over every character whose feet are above [depth].
 */
data class OccluderDef(val src: Area, val pos: Point, val depth: Int)

/**
 * One room. [player] is the door spawn and [heroSlots] are feet positions. [walkable] and
 * [collision] limit the player's feet; they are independent of what the pictures cover.
 */
data class InteriorDef(
    val asset: String,
    val front: String,
    val player: Point,
    val walkable: Area,
    val collision: List<Area>,
    val occluders: List<OccluderDef>,
    val hotspots: List<HotspotDef>,
    val heroSlots: List<Point>
)

data class WorldManifest(
    val width: Int,
    val height: Int,
    val safeArea: Area,
    val center: Point,
    val nightTint: Int,
    val selectionColor: Int,
    val assets: Map<String, AssetDef>,
    val groundDecor: List<Placement>,
    val shadows: List<Placement>,
    val buildings: List<BuildingDef>,
    val props: List<Placement>,
    val glows: List<Placement>,
    val hero: Placement,
    val walkable: Area,
    val playerSpawn: Point,
    val playerBody: BodyDef,
    val playerSprite: PlayerSpriteDef,
    val propCollision: List<PropCollision>,
    val interiors: Map<RoomType, InteriorDef>,
    val battle: BattleDef
) {
    /** Sprite for a static placement: a named atlas frame, or the whole image. */
    fun sprite(asset: String, frame: String? = null): Sprite {
        val def = requireNotNull(assets[asset]) { "Unknown asset $asset" }
        if (frame != null) {
            return requireNotNull(def.frames[frame]) { "Unknown frame $asset/$frame" }
        }
        val anchor = requireNotNull(def.anchor) { "Asset $asset has no anchor" }
        return Sprite(asset, Area(0, 0, def.width, def.height), anchor)
    }

    companion object {
        fun parse(json: String): WorldManifest {
            val root = JSONObject(json)
            require(root.getInt("version") == 1) { "Unsupported manifest version" }
            val world = root.getJSONObject("world")
            val safe = world.getJSONObject("safeArea")
            val lighting = root.getJSONObject("lighting")
            val assetsJson = root.getJSONObject("assets")
            val assets = buildMap {
                assetsJson.keys().forEach { key ->
                    put(key, parseAsset(key, assetsJson.getJSONObject(key)))
                }
            }
            return WorldManifest(
                width = world.getInt("width"),
                height = world.getInt("height"),
                safeArea = Area(
                    safe.getInt("x"), safe.getInt("y"),
                    safe.getInt("width"), safe.getInt("height")
                ),
                center = world.getJSONArray("center").toPoint(),
                nightTint = parseColor(lighting.getJSONObject("nightTint").getString("color")),
                selectionColor = parseColor(lighting.getString("selectionColor")),
                assets = assets,
                groundDecor = root.getJSONArray("groundDecor").objects().map(::parsePlacement),
                shadows = root.getJSONArray("shadows").objects().map(::parsePlacement),
                buildings = root.getJSONArray("buildings").objects().map { item ->
                    val hit = item.getJSONArray("hitArea")
                    BuildingDef(
                        type = RoomType.valueOf(item.getString("roomType")),
                        asset = item.getString("asset"),
                        pos = item.getJSONArray("pos").toPoint(),
                        hitArea = hit.toBox(),
                        collision = item.getJSONArray("collision").arrays().map { it.toBox() }
                    )
                },
                props = root.getJSONArray("props").objects().map(::parsePlacement),
                glows = root.getJSONArray("glows").objects().map(::parsePlacement),
                hero = parsePlacement(root.getJSONObject("heroSpawn")),
                walkable = root.getJSONArray("walkable").toBox(),
                playerSpawn = root.getJSONArray("playerSpawn").toPoint(),
                playerBody = root.getJSONObject("playerBody").let {
                    BodyDef(it.getInt("halfWidth"), it.getInt("above"), it.getInt("below"))
                },
                playerSprite = parsePlayerSprite(root.getJSONObject("playerSprite")),
                propCollision = root.getJSONArray("propCollision").objects().map {
                    PropCollision(it.getString("asset"), it.getString("frame"), it.getJSONArray("box").toBox())
                },
                interiors = parseInteriors(root.getJSONObject("interiors")),
                battle = BattleDef.parse(root.getJSONObject("battle"))
            )
        }

        private fun parsePlayerSprite(json: JSONObject): PlayerSpriteDef {
            val size = json.getJSONArray("frameSize")
            val rows = json.getJSONObject("rows")
            val idle = json.getJSONObject("idle")
            val walk = json.getJSONObject("walk")
            val durations = idle.getJSONArray("durationsMs")
            return PlayerSpriteDef(
                asset = json.getString("asset"),
                frameWidth = size.getInt(0),
                frameHeight = size.getInt(1),
                rows = FacingDirection.entries.associateWith { rows.getInt(it.name) },
                idleFirstColumn = idle.getInt("firstColumn"),
                idleDurationsMs = List(durations.length()) { durations.getLong(it) },
                walkFirstColumn = walk.getInt("firstColumn"),
                walkFrames = walk.getInt("frames"),
                walkFrameMs = walk.getLong("frameDurationMs")
            )
        }

        private fun parseInteriors(json: JSONObject): Map<RoomType, InteriorDef> =
            RoomType.entries.associateWith { type ->
                val interior = json.getJSONObject(type.name)
                InteriorDef(
                    asset = interior.getString("asset"),
                    front = interior.getString("front"),
                    player = interior.getJSONArray("player").toPoint(),
                    walkable = interior.getJSONArray("walkable").toBox(),
                    collision = interior.getJSONArray("collision").arrays().map { it.toBox() },
                    occluders = interior.getJSONArray("occluders").objects().map {
                        OccluderDef(
                            it.getJSONArray("src").toBox(),
                            it.getJSONArray("pos").toPoint(),
                            it.getInt("depth")
                        )
                    },
                    hotspots = interior.getJSONArray("hotspots").objects().map {
                        HotspotDef(
                            it.getString("id"),
                            HotspotKind.valueOf(it.getString("kind")),
                            it.getJSONArray("visual").toBox(),
                            it.getJSONArray("zone").toBox()
                        )
                    },
                    heroSlots = interior.getJSONArray("heroSlots").arrays().map { it.toPoint() }
                )
            }

        private fun parseAsset(key: String, json: JSONObject): AssetDef {
            val size = json.getJSONArray("size")
            val anchor = json.optJSONArray("anchor")?.toPoint()
            val named = json.optJSONObject("frames")
            val frames = buildMap {
                named?.keys()?.forEach { name ->
                    val frame = named.getJSONObject(name)
                    put(name, Sprite(key, frame.toArea(), frame.getJSONArray("anchor").toPoint()))
                }
            }
            // An animated asset lists its frames as an array and shares one anchor.
            val animation = json.optJSONArray("frames")?.objects()?.map { frame ->
                AnimationFrame(
                    Sprite(key, frame.toArea(), requireNotNull(anchor)),
                    frame.getLong("durationMs")
                )
            }.orEmpty()
            return AssetDef(
                json.getString("file"), size.getInt(0), size.getInt(1), anchor, frames, animation
            )
        }

        private fun parsePlacement(json: JSONObject) = Placement(
            asset = json.getString("asset"),
            frame = if (json.has("frame")) json.getString("frame") else null,
            pos = json.getJSONArray("pos").toPoint(),
            alpha = json.optDouble("alpha", 1.0).toFloat()
        )

        private fun parseColor(hex: String): Int =
            (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()

        private fun JSONArray.toPoint() = Point(getInt(0), getInt(1))

        private fun JSONArray.toBox() = Area(getInt(0), getInt(1), getInt(2), getInt(3))

        private fun JSONArray.arrays(): List<JSONArray> = List(length()) { getJSONArray(it) }

        private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

        private fun JSONObject.toArea() = Area(getInt("x"), getInt("y"), getInt("w"), getInt("h"))
    }
}
