package com.infiniteascension.game.world

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Shader
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native Canvas renderer for the base world. Static content is composed once into
 * world-sized bitmaps; a redraw happens only when the hero frame or state changes.
 */
@SuppressLint("ViewConstructor")
class BaseWorldView(
    context: Context,
    private val assets: WorldAssets
) : View(context) {

    var onBuildingTapped: (RoomType?) -> Unit = {}

    private val manifest = assets.manifest
    private val heroFrames = requireNotNull(manifest.assets[manifest.hero.asset]).animation

    private var statuses: Map<RoomType, RoomStatus> = emptyMap()
    private var selected: RoomType? = null
    private var camera: Camera? = null
    private var dirty = true

    var onHeroTapped: (String) -> Unit = {}
    private var actors: List<WorldHeroActor> = emptyList()
    private var statics: List<DrawItem> = emptyList()
    private var drawnFrame = -1
    private val scene = worldBitmap()
    private val glowLayer = worldBitmap()

    private val src = Rect()
    private val dst = Rect()

    private val plain = pixelPaint()
    private val tinted = pixelPaint().apply { colorFilter = nightFilter() }
    private val screen = pixelPaint().apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    private val grass = pixelPaint().apply {
        shader = BitmapShader(assets.bitmap("grass"), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        colorFilter = tinted.colorFilter
    }
    private val vignette = pixelPaint().apply {
        shader = BitmapShader(assets.bitmap("vignette"), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    // Room-state filters are baked into the layers; the night tint is applied afterwards.
    private val dimmed = pixelPaint().apply { colorFilter = stateFilter(0.55f, 0.85f) }
    private val locked = pixelPaint().apply { colorFilter = stateFilter(0.25f, 0.75f) }

    private val nextFrame = Runnable { invalidate() }
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    init {
        isClickable = true
        contentDescription = "Guild base world"
    }

    fun update(statuses: Map<RoomType, RoomStatus>, selected: RoomType?, actors: List<WorldHeroActor>) {
        if (this.statuses != statuses || this.actors != actors) {
            this.actors = actors
            this.statuses = statuses
            dirty = true
        } else if (this.selected == selected) {
            return
        }
        this.selected = selected
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        camera = if (w > 0 && h > 0) Camera.fit(manifest, w, h) else null
    }

    override fun onDraw(canvas: Canvas) {
        val camera = camera ?: return
        if (dirty) rebuildLayers()

        canvas.save()
        canvas.translate(camera.offsetX, camera.offsetY)
        canvas.scale(camera.scale, camera.scale)

        val left = camera.toWorldX(0f) - 1f
        val top = camera.toWorldY(0f) - 1f
        val right = camera.toWorldX(width.toFloat()) + 1f
        val bottom = camera.toWorldY(height.toFloat()) + 1f

        canvas.drawRect(left, top, right, bottom, grass)
        canvas.drawBitmap(behindHero, 0f, 0f, tinted)

        val (index, remaining) = WorldScene.frameAt(heroFrames, SystemClock.uptimeMillis())
        if (index != drawnFrame) {
            val sprite = heroFrames[index].sprite
            val items = statics + actors.map {
                DrawItem(sprite, it.position.x - sprite.anchor.x, it.position.y - sprite.anchor.y, depth = it.position.y)
            }
            // Stable sort: ground (depth 0) stays first, then back to front.
            compose(scene, items.sortedBy { it.depth })
            drawnFrame = index
        }
        canvas.drawBitmap(scene, 0f, 0f, tinted)
        canvas.drawBitmap(glowLayer, 0f, 0f, screen)
        canvas.drawRect(left, top, right, bottom, vignette)
        drawMarkers(canvas)
        canvas.restore()

        removeCallbacks(nextFrame)
        postDelayed(nextFrame, remaining)
    }

    /** Restarts the idle loop when the app returns to the foreground. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(nextFrame)
        super.onDetachedFromWindow()
    }

    /** Lock badges and the selection outline sit above lighting so they stay readable. */
    private fun drawMarkers(canvas: Canvas) {
        manifest.buildings.forEach { building ->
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
        statics = layers.behindHero + layers.inFrontOfHero
        drawnFrame = -1

        glowLayer.eraseColor(0)
        val glowCanvas = Canvas(glowLayer)
        val glowPaint = pixelPaint().apply { xfermode = screen.xfermode }
        layers.glows.forEach {
            glowPaint.alpha = (it.alpha * 255).roundToInt()
            blit(glowCanvas, it, glowPaint)
        }
        dirty = false
    }

    private fun compose(target: Bitmap, items: List<DrawItem>) {
        target.eraseColor(0)
        val canvas = Canvas(target)
        items.forEach {
            val paint = when (it.appearance) {
                BuildingAppearance.NORMAL -> plain
                BuildingAppearance.DIMMED -> dimmed
                BuildingAppearance.LOCKED -> locked
            }
            blit(canvas, it, paint)
        }
    }

    private fun blit(canvas: Canvas, item: DrawItem, paint: Paint) {
        val area = item.sprite.src
        src.set(area.x, area.y, area.x + area.w, area.y + area.h)
        dst.set(item.x, item.y, item.x + area.w, item.y + area.h)
        canvas.drawBitmap(assets.bitmap(item.sprite.asset), src, dst, paint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
            }
            MotionEvent.ACTION_UP -> {
                val camera = camera ?: return true
                if (abs(event.x - downX) <= touchSlop && abs(event.y - downY) <= touchSlop) {
                    performClick()
                    val x = camera.toWorldX(event.x)
                    val y = camera.toWorldY(event.y)
                    when (val hit = worldHit(manifest, actors, x, y)) {
                        is WorldHitTarget.HeroTarget -> onHeroTapped(hit.heroId)
                        is WorldHitTarget.Building -> onBuildingTapped(hit.type)
                        WorldHitTarget.None -> onBuildingTapped(null)
                    }
                }
            }
        }
        return true
    }

    private fun worldBitmap(): Bitmap =
        Bitmap.createBitmap(manifest.width, manifest.height, Bitmap.Config.ARGB_8888)

    /** Nearest-neighbour, no anti-aliasing, no dithering. */
    private fun pixelPaint() = Paint().apply {
        isAntiAlias = false
        isFilterBitmap = false
        isDither = false
    }

    private fun stateFilter(saturation: Float, brightness: Float): ColorMatrixColorFilter {
        val matrix = ColorMatrix().apply { setSaturation(saturation) }
        matrix.postConcat(ColorMatrix().apply { setScale(brightness, brightness, brightness, 1f) })
        return ColorMatrixColorFilter(matrix)
    }

    private fun nightFilter(): ColorMatrixColorFilter {
        val tint = manifest.nightTint
        val matrix = ColorMatrix().apply {
            setScale(
                (tint shr 16 and 0xFF) / 255f,
                (tint shr 8 and 0xFF) / 255f,
                (tint and 0xFF) / 255f,
                1f
            )
        }
        return ColorMatrixColorFilter(matrix)
    }
}
