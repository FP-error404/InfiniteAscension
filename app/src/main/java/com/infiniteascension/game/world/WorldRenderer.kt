package com.infiniteascension.game.world

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import kotlin.math.max
import kotlin.math.roundToInt

/** Where and how the player character is drawn this frame. Reused to avoid allocations. */
class PlayerPose {
    var visible = false
    var x = 0f
    var y = 0f
    var column = 0
    var row = 0
}

/**
 * Draws the base world in world coordinates. Ground, buildings and props are composed once
 * per room-state change. Characters are painted over that image and every object standing
 * further forward is then repainted inside the character's rectangle, which gives correct
 * depth without recomposing the world each frame.
 */
class WorldRenderer(private val assets: WorldAssets) {
    private val manifest = assets.manifest

    private var statuses: Map<RoomType, RoomStatus> = emptyMap()
    private var heroes: List<WorldHeroActor> = emptyList()
    private var occluders: Array<DrawItem> = emptyArray()
    private var dirty = true

    private val scene = worldBitmap()
    private val glowLayer = worldBitmap()

    private val src = Rect()
    private val dst = Rect()
    private val srcActor = Rect()
    private val dstActor = RectF()
    private val clip = RectF()

    private val plain = pixelPaint()
    private val tinted = pixelPaint().apply { colorFilter = filter(1f, 1f) }
    private val ghost = pixelPaint().apply {
        colorFilter = tinted.colorFilter
        alpha = GHOST_ALPHA
    }
    private val screen = pixelPaint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
    private val grass = pixelPaint().apply {
        shader = BitmapShader(assets.bitmap("grass"), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        colorFilter = tinted.colorFilter
    }
    private val vignette = pixelPaint().apply {
        shader = BitmapShader(assets.bitmap("vignette"), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    // Room-state filters are baked into the static image; the night tint is applied when drawn.
    private val dimmed = pixelPaint().apply { colorFilter = stateFilter(DIM_SATURATION, DIM_BRIGHTNESS) }
    private val locked = pixelPaint().apply { colorFilter = stateFilter(LOCK_SATURATION, LOCK_BRIGHTNESS) }

    // A repainted object needs its room-state filter and the night tint in one paint.
    private val dimmedTinted = pixelPaint().apply { colorFilter = filter(DIM_SATURATION, DIM_BRIGHTNESS) }
    private val lockedTinted = pixelPaint().apply { colorFilter = filter(LOCK_SATURATION, LOCK_BRIGHTNESS) }

    private val heroShadow = manifest.sprite("shadows", "hero")
    private val look = HeroLook(manifest)

    fun setStatuses(value: Map<RoomType, RoomStatus>) {
        if (statuses == value) return
        statuses = value
        dirty = true
    }

    fun setHeroes(value: List<WorldHeroActor>) {
        heroes = value.sortedBy { it.position.y }
    }

    /** [left], [top], [right] and [bottom] are the visible screen edges in world units. */
    fun draw(
        canvas: Canvas,
        camera: Camera,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        now: Long,
        player: PlayerPose,
        selected: RoomType?
    ) {
        if (dirty) rebuildLayers()

        canvas.drawRect(left, top, right, bottom, grass)
        canvas.drawBitmap(scene, 0f, 0f, tinted)

        // Heroes are sorted back to front; the player is slotted in by depth.
        var playerPending = player.visible
        for (i in heroes.indices) {
            val at = heroes[i].position
            if (playerPending && at.y > player.y) {
                drawPlayer(canvas, camera, player)
                playerPending = false
            }
            drawHero(canvas, camera, heroes[i], now)
        }
        if (playerPending) drawPlayer(canvas, camera, player)
        // A faint copy on top keeps the player findable behind tall buildings. Over the
        // fully drawn sprite it changes nothing.
        if (player.visible) drawPlayerSprite(canvas, camera, player, ghost)

        canvas.drawBitmap(glowLayer, 0f, 0f, screen)
        canvas.drawRect(left, top, right, bottom, vignette)
        drawMarkers(canvas, selected)
        drawActionIcons(canvas, camera)
        if (player.visible) {
            val marker = assets.playerMarker
            val x = snap(camera, player.x - marker.width / 2f)
            val y = snap(camera, player.y - manifest.playerSprite.frameHeight - marker.height)
            canvas.drawBitmap(marker, x, y, plain)
        }
    }

    private fun drawActionIcons(canvas: Canvas, camera: Camera) {
        for (actor in heroes) {
            val icon = assets.actionIcons[actor.action] ?: continue
            val x = snap(camera, actor.position.x - icon.width / 2f)
            val y = snap(camera, actor.position.y - 33f - icon.height)
            canvas.drawBitmap(icon, x, y, plain)
        }
    }

    private fun drawHero(canvas: Canvas, camera: Camera, actor: WorldHeroActor, now: Long) {
        val frame = look.sprite(actor, now)
        val at = actor.position
        val area = frame.src
        assets.setSourceRect(frame.asset, area.x, area.y, area.w, area.h, srcActor)
        val left = at.x - frame.anchor.x.toFloat()
        val top = at.y - frame.anchor.y.toFloat() - look.lift(actor, now)
        dstActor.set(left, top, left + area.w, top + area.h)
        drawActor(
            canvas, camera, assets.bitmap(frame.asset), at.x.toFloat(), at.y.toFloat(), actor.facingLeft
        )
    }

    private fun drawPlayer(canvas: Canvas, camera: Camera, player: PlayerPose) {
        placePlayer(camera, player)
        drawActor(canvas, camera, assets.bitmap(manifest.playerSprite.asset), player.x, player.y)
    }

    private fun drawPlayerSprite(canvas: Canvas, camera: Camera, player: PlayerPose, paint: Paint) {
        placePlayer(camera, player)
        canvas.drawBitmap(assets.bitmap(manifest.playerSprite.asset), srcActor, dstActor, paint)
    }

    private fun placePlayer(camera: Camera, player: PlayerPose) {
        val sheet = manifest.playerSprite
        val anchor = requireNotNull(manifest.assets.getValue(sheet.asset).anchor)
        val x = player.column * sheet.frameWidth
        val y = player.row * sheet.frameHeight
        assets.setSourceRect(
            sheet.asset, x, y, sheet.frameWidth, sheet.frameHeight, srcActor
        )
        val left = snap(camera, player.x - anchor.x)
        val top = snap(camera, player.y - anchor.y)
        dstActor.set(left, top, left + sheet.frameWidth, top + sheet.frameHeight)
    }

    /** Draws the shadow and [srcActor] at [dstActor], then whatever stands in front. */
    private fun drawActor(
        canvas: Canvas,
        camera: Camera,
        bitmap: Bitmap,
        feetX: Float,
        feetY: Float,
        mirrored: Boolean = false
    ) {
        val shadow = heroShadow.src
        assets.setSourceRect(
            heroShadow.asset, shadow.x, shadow.y, shadow.w, shadow.h, src
        )
        val shadowLeft = snap(camera, feetX - heroShadow.anchor.x)
        val shadowTop = snap(camera, feetY - 1f - heroShadow.anchor.y)
        clip.set(shadowLeft, shadowTop, shadowLeft + shadow.w, shadowTop + shadow.h)
        canvas.drawBitmap(assets.bitmap(heroShadow.asset), src, clip, tinted)
        canvas.save()
        if (mirrored) canvas.scale(-1f, 1f, feetX, 0f)
        canvas.drawBitmap(bitmap, srcActor, dstActor, tinted)
        canvas.restore()

        clip.union(dstActor)
        clip.bottom = max(clip.bottom, feetY + 2f)
        canvas.save()
        canvas.clipRect(clip)
        for (item in occluders) {
            if (item.depth <= feetY) continue
            val area = item.sprite.src
            if (item.x >= clip.right || item.x + area.w <= clip.left ||
                item.y >= clip.bottom || item.y + area.h <= clip.top
            ) continue
            blit(canvas, item, occluderPaint(item.appearance))
        }
        canvas.restore()
    }

    private fun occluderPaint(appearance: BuildingAppearance) = when (appearance) {
        BuildingAppearance.NORMAL -> tinted
        BuildingAppearance.DIMMED -> dimmedTinted
        BuildingAppearance.LOCKED -> lockedTinted
    }

    /** Lock badges and the selection outline sit above lighting so they stay readable. */
    private fun drawMarkers(canvas: Canvas, selected: RoomType?) {
        for (building in manifest.buildings) {
            if (building.type == selected) {
                val anchor = manifest.sprite(building.asset).anchor
                canvas.drawBitmap(
                    requireNotNull(assets.outlines[building.type]),
                    (building.pos.x - anchor.x - WorldAssets.OUTLINE).toFloat(),
                    (building.pos.y - anchor.y - WorldAssets.OUTLINE).toFloat(),
                    plain
                )
            }
            if (appearanceOf(statuses[building.type]) == BuildingAppearance.LOCKED) {
                val area = building.hitArea
                canvas.drawBitmap(
                    assets.lockIcon,
                    (area.x + (area.w - assets.lockIcon.width) / 2).toFloat(),
                    (area.y + (area.h - assets.lockIcon.height) / 2).toFloat(),
                    plain
                )
            }
        }
    }

    private fun rebuildLayers() {
        val layers = WorldScene.layers(manifest, statuses)
        val statics = layers.behindHero + layers.inFrontOfHero

        scene.eraseColor(0)
        val sceneCanvas = Canvas(scene)
        statics.forEach {
            val paint = when (it.appearance) {
                BuildingAppearance.NORMAL -> plain
                BuildingAppearance.DIMMED -> dimmed
                BuildingAppearance.LOCKED -> locked
            }
            blit(sceneCanvas, it, paint)
        }
        // Flat ground details have no depth and can never cover a character.
        occluders = statics.filter { it.depth > 0 }.toTypedArray()

        glowLayer.eraseColor(0)
        val glowCanvas = Canvas(glowLayer)
        val glowPaint = pixelPaint().apply { xfermode = screen.xfermode }
        layers.glows.forEach {
            glowPaint.alpha = (it.alpha * 255).roundToInt()
            blit(glowCanvas, it, glowPaint)
        }
        dirty = false
    }

    private fun blit(canvas: Canvas, item: DrawItem, paint: Paint) {
        val area = item.sprite.src
        assets.setSourceRect(item.sprite.asset, area.x, area.y, area.w, area.h, src)
        dst.set(item.x, item.y, item.x + area.w, item.y + area.h)
        canvas.drawBitmap(assets.bitmap(item.sprite.asset), src, dst, paint)
    }

    /** Whole device pixels keep a moving sprite's pixels from shimmering. */
    private fun snap(camera: Camera, world: Float): Float =
        (world * camera.scale).roundToInt() / camera.scale

    private fun worldBitmap(): Bitmap =
        Bitmap.createBitmap(manifest.width, manifest.height, Bitmap.Config.ARGB_8888)

    private fun stateMatrix(saturation: Float, brightness: Float) = ColorMatrix().apply {
        setSaturation(saturation)
        postConcat(ColorMatrix().apply { setScale(brightness, brightness, brightness, 1f) })
    }

    private fun stateFilter(saturation: Float, brightness: Float) =
        ColorMatrixColorFilter(stateMatrix(saturation, brightness))

    /** A room-state filter followed by the night tint. (1, 1) is the tint alone. */
    private fun filter(saturation: Float, brightness: Float): ColorMatrixColorFilter {
        val tint = manifest.nightTint
        val matrix = stateMatrix(saturation, brightness)
        matrix.postConcat(
            ColorMatrix().apply {
                setScale(
                    (tint shr 16 and 0xFF) / 255f,
                    (tint shr 8 and 0xFF) / 255f,
                    (tint and 0xFF) / 255f,
                    1f
                )
            }
        )
        return ColorMatrixColorFilter(matrix)
    }

    private companion object {
        const val DIM_SATURATION = 0.55f
        const val DIM_BRIGHTNESS = 0.85f
        const val LOCK_SATURATION = 0.25f
        const val LOCK_BRIGHTNESS = 0.75f
        const val GHOST_ALPHA = 130
    }
}

/** Nearest-neighbour, no anti-aliasing, no dithering. */
internal fun pixelPaint() = Paint().apply {
    isAntiAlias = false
    isFilterBitmap = false
    isDither = false
}
