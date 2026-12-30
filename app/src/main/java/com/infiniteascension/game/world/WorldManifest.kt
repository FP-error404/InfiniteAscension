package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomType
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

data class BuildingDef(val type: RoomType, val asset: String, val pos: Point, val hitArea: Area)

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
    val hero: Placement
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
                        hitArea = Area(hit.getInt(0), hit.getInt(1), hit.getInt(2), hit.getInt(3))
                    )
                },
                props = root.getJSONArray("props").objects().map(::parsePlacement),
                glows = root.getJSONArray("glows").objects().map(::parsePlacement),
                hero = parsePlacement(root.getJSONObject("heroSpawn"))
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

        private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

        private fun JSONObject.toArea() = Area(getInt("x"), getInt("y"), getInt("w"), getInt("h"))
    }
}
