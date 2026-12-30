package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import kotlin.math.min
import kotlin.math.roundToInt

/** Screen = world * scale + offset. Follows the manifest's safe-area contract. */
data class Camera(val scale: Float, val offsetX: Float, val offsetY: Float) {
    fun toWorldX(screenX: Float): Float = (screenX - offsetX) / scale
    fun toWorldY(screenY: Float): Float = (screenY - offsetY) / scale

    companion object {
        fun fit(manifest: WorldManifest, canvasWidth: Int, canvasHeight: Int): Camera {
            val scale = min(
                canvasWidth / manifest.safeArea.w.toFloat(),
                canvasHeight / manifest.safeArea.h.toFloat()
            )
            // Whole device pixels keep nearest-neighbour edges stable.
            return Camera(
                scale = scale,
                offsetX = (canvasWidth / 2f - manifest.center.x * scale).roundToInt().toFloat(),
                offsetY = (canvasHeight / 2f - manifest.center.y * scale).roundToInt().toFloat()
            )
        }
    }
}

enum class BuildingAppearance { NORMAL, DIMMED, LOCKED }

/** A null status means the room has not been loaded from application state yet. */
fun appearanceOf(status: RoomStatus?): BuildingAppearance = when (status) {
    RoomStatus.ACTIVE, RoomStatus.UPGRADING -> BuildingAppearance.NORMAL
    RoomStatus.LOCKED -> BuildingAppearance.LOCKED
    RoomStatus.BUILDING, RoomStatus.DISABLED, null -> BuildingAppearance.DIMMED
}

/** One bitmap blit in world units; [x] and [y] are already anchor-adjusted. */
data class DrawItem(
    val sprite: Sprite,
    val x: Int,
    val y: Int,
    val alpha: Float = 1f,
    val appearance: BuildingAppearance = BuildingAppearance.NORMAL,
    val depth: Int = 0
)

/**
 * Everything that only changes when room state changes. The animated hero is
 * drawn between [behindHero] and [inFrontOfHero].
 */
data class SceneLayers(
    val behindHero: List<DrawItem>,
    val inFrontOfHero: List<DrawItem>,
    val glows: List<DrawItem>
)

object WorldScene {
    fun hitTest(manifest: WorldManifest, worldX: Float, worldY: Float): RoomType? =
        manifest.buildings.firstOrNull { it.hitArea.contains(worldX, worldY) }?.type

    /** Frame index at [elapsedMs] and the milliseconds left until the next frame. */
    fun frameAt(frames: List<AnimationFrame>, elapsedMs: Long): Pair<Int, Long> {
        require(frames.isNotEmpty() && frames.all { it.durationMs > 0 })
        var time = elapsedMs.mod(frames.sumOf { it.durationMs })
        var index = 0
        while (time >= frames[index].durationMs) {
            time -= frames[index].durationMs
            index++
        }
        return index to frames[index].durationMs - time
    }

    /**
     * The building a glow belongs to, or null for lantern, crystal and ambient
     * light. A glow with a prop straight below it belongs to that prop.
     */
    fun glowOwner(manifest: WorldManifest, glow: Placement): RoomType? {
        val fromProp = manifest.props.any {
            it.pos.x == glow.pos.x && it.pos.y - glow.pos.y in 0..32
        }
        if (fromProp) return null
        return hitTest(manifest, glow.pos.x.toFloat(), glow.pos.y.toFloat())
    }

    fun layers(manifest: WorldManifest, statuses: Map<RoomType, RoomStatus>): SceneLayers {
        fun item(sprite: Sprite, pos: Point, alpha: Float = 1f) =
            DrawItem(sprite, pos.x - sprite.anchor.x, pos.y - sprite.anchor.y, alpha)

        fun item(p: Placement) = item(manifest.sprite(p.asset, p.frame), p.pos, p.alpha)

        val ground = DrawItem(manifest.sprite("base_ground"), 0, 0)
        val flat = listOf(ground) + (manifest.groundDecor + manifest.shadows).map(::item)

        // Same stable order as the art preview: buildings, props, hero; sorted by pos.y.
        val actors: List<Pair<Int, DrawItem?>> =
            manifest.buildings.map { b ->
                b.pos.y to item(manifest.sprite(b.asset), b.pos)
                    .copy(appearance = appearanceOf(statuses[b.type]), depth = b.pos.y)
            } + manifest.props.map { it.pos.y to item(it).copy(depth = it.pos.y) } +
                listOf(manifest.hero.pos.y to null)
        val sorted = actors.sortedBy { it.first }.map { it.second }
        val heroIndex = sorted.indexOf(null)

        val glows = manifest.glows.filter { glow ->
            val owner = glowOwner(manifest, glow)
            owner == null || appearanceOf(statuses[owner]) == BuildingAppearance.NORMAL
        }.map(::item)

        return SceneLayers(
            behindHero = flat + sorted.subList(0, heroIndex).filterNotNull(),
            inFrontOfHero = sorted.subList(heroIndex + 1, sorted.size).filterNotNull(),
            glows = glows
        )
    }

    /**
     * Selection outline built from sprite alpha. The result is padded by
     * [thickness] on every side: size (w + 2t) x (h + 2t).
     */
    fun outlineMask(opaque: BooleanArray, w: Int, h: Int, thickness: Int = 2): BooleanArray {
        fun solid(x: Int, y: Int) = x in 0 until w && y in 0 until h && opaque[y * w + x]
        val outW = w + 2 * thickness
        return BooleanArray(outW * (h + 2 * thickness)) { i ->
            val x = i % outW - thickness
            val y = i / outW - thickness
            !solid(x, y) && (1..thickness).any { d ->
                solid(x - d, y) || solid(x + d, y) || solid(x, y - d) || solid(x, y + d)
            }
        }
    }
}
