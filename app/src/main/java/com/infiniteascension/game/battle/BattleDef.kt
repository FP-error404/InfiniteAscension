package com.infiniteascension.game.battle

import com.infiniteascension.game.world.Area
import com.infiniteascension.game.world.Point
import org.json.JSONArray
import org.json.JSONObject

/** One row of a sprite sheet, one column per frame. */
data class AnimationDef(val row: Int, val durationsMs: List<Long>) {
    val totalMs: Long = durationsMs.sum()

    /** Time at which [frame] starts. */
    fun startOf(frame: Int): Long = durationsMs.take(frame).sum()

    /** A looping animation wraps around; any other holds its last frame. */
    fun frameAt(elapsedMs: Long, loop: Boolean): Int {
        var left = if (loop) elapsedMs.coerceAtLeast(0) % totalMs else elapsedMs.coerceAtLeast(0)
        durationsMs.forEachIndexed { index, duration ->
            if (left < duration) return index
            left -= duration
        }
        return durationsMs.lastIndex
    }
}

/** [anchor] is the feet point inside one frame. */
data class BattleSpriteDef(
    val asset: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val anchor: Point,
    val animations: Map<String, AnimationDef>
) {
    fun animation(name: String): AnimationDef =
        requireNotNull(animations[name]) { "$asset has no animation $name" }
}

data class BattleFloorDef(val background: String, val heroSpot: Point, val enemySpot: Point)

/** The "battle" section of the manifest: arena camera, sprite sheets and floors. */
data class BattleDef(
    val width: Int,
    val height: Int,
    val safeArea: Area,
    val hero: BattleSpriteDef,
    val monsters: Map<String, BattleSpriteDef>,
    val floors: Map<String, BattleFloorDef>
) {
    companion object {
        fun parse(json: JSONObject): BattleDef {
            val world = json.getJSONObject("world")
            val safe = world.getJSONObject("safeArea")
            val monsters = json.getJSONObject("monsters")
            val floors = json.getJSONObject("floors")
            return BattleDef(
                width = world.getInt("width"),
                height = world.getInt("height"),
                safeArea = Area(safe.getInt("x"), safe.getInt("y"), safe.getInt("width"), safe.getInt("height")),
                hero = sprite(json.getJSONObject("hero")),
                monsters = buildMap {
                    monsters.keys().forEach { put(it, sprite(monsters.getJSONObject(it))) }
                },
                floors = buildMap {
                    floors.keys().forEach {
                        val floor = floors.getJSONObject(it)
                        put(
                            it,
                            BattleFloorDef(
                                floor.getString("background"),
                                floor.getJSONArray("heroSpot").point(),
                                floor.getJSONArray("enemySpot").point()
                            )
                        )
                    }
                }
            )
        }

        private fun sprite(json: JSONObject): BattleSpriteDef {
            val size = json.getJSONArray("frameSize")
            val animations = json.getJSONObject("animations")
            return BattleSpriteDef(
                asset = json.getString("asset"),
                frameWidth = size.getInt(0),
                frameHeight = size.getInt(1),
                anchor = json.getJSONArray("anchor").point(),
                animations = buildMap {
                    animations.keys().forEach { name ->
                        val animation = animations.getJSONObject(name)
                        val durations = animation.getJSONArray("durationsMs")
                        put(
                            name,
                            AnimationDef(
                                animation.getInt("row"),
                                List(durations.length()) { durations.getLong(it) }
                            )
                        )
                    }
                }
            )
        }

        private fun JSONArray.point() = Point(getInt(0), getInt(1))
    }
}
