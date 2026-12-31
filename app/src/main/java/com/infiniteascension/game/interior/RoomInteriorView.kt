package com.infiniteascension.game.interior

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.player.FacingDirection
import com.infiniteascension.game.world.Camera
import com.infiniteascension.game.world.Point
import com.infiniteascension.game.world.WorldAssets
import com.infiniteascension.game.world.WorldHeroActor
import com.infiniteascension.game.world.WorldScene
import com.infiniteascension.game.world.column
import com.infiniteascension.game.world.pixelPaint
import com.infiniteascension.game.world.row
import kotlin.math.abs

/**
 * One room: its background, the Heroes in it and the player character at the door. There
 * is no movement in here; the only work is the idle animation, and it stops when the view
 * is hidden or detached.
 */
@SuppressLint("ViewConstructor")
class RoomInteriorView(context: Context, private val assets: WorldAssets) : View(context) {

    var onHeroTapped: (String) -> Unit = {}

    private val manifest = assets.manifest
    private val heroFrames = requireNotNull(manifest.assets[manifest.hero.asset]).animation
    private val shadow = manifest.sprite("shadows", "hero")
    private var room: RoomType? = null
    private var heroes: List<WorldHeroActor> = emptyList()
    private var camera: Camera? = null

    private val src = Rect()
    private val dst = RectF()
    private val paint = pixelPaint()
    private val nextFrame = Runnable { invalidate() }
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f

    init {
        isClickable = true
    }

    fun show(type: RoomType, actors: List<WorldHeroActor>) {
        room = type
        heroes = actors.sortedBy { it.position.y }
        contentDescription = "${type.name.lowercase()} interior"
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        camera = if (w > 0 && h > 0) Camera.fit(manifest, w, h) else null
    }

    override fun onDraw(canvas: Canvas) {
        val camera = camera ?: return
        val interior = manifest.interiors[room] ?: return
        val now = SystemClock.uptimeMillis()
        val (frame, untilNextFrame) = WorldScene.frameAt(heroFrames, now)
        val hero = heroFrames[frame].sprite

        canvas.drawColor(SURROUND)
        canvas.save()
        canvas.translate(camera.offsetX, camera.offsetY)
        canvas.scale(camera.scale, camera.scale)
        canvas.drawBitmap(assets.bitmap(interior.asset), 0f, 0f, paint)

        // Heroes further back first; the player stands at the door, in front of the room.
        for (actor in heroes) {
            drawShadow(canvas, actor.position)
            src.set(hero.src.x, hero.src.y, hero.src.x + hero.src.w, hero.src.y + hero.src.h)
            blit(canvas, hero.asset, actor.position, hero.anchor, hero.src.w, hero.src.h)
        }

        val sheet = manifest.playerSprite
        val x = sheet.column(false, 0f, now) * sheet.frameWidth
        val y = sheet.row(FacingDirection.UP) * sheet.frameHeight
        drawShadow(canvas, interior.player)
        src.set(x, y, x + sheet.frameWidth, y + sheet.frameHeight)
        blit(
            canvas, sheet.asset, interior.player,
            requireNotNull(manifest.assets.getValue(sheet.asset).anchor),
            sheet.frameWidth, sheet.frameHeight
        )
        canvas.restore()

        removeCallbacks(nextFrame)
        postDelayed(nextFrame, untilNextFrame)
    }

    private fun drawShadow(canvas: Canvas, feet: Point) {
        val area = shadow.src
        src.set(area.x, area.y, area.x + area.w, area.y + area.h)
        blit(canvas, shadow.asset, Point(feet.x, feet.y - 1), shadow.anchor, area.w, area.h)
    }

    private fun blit(canvas: Canvas, asset: String, feet: Point, anchor: Point, width: Int, height: Int) {
        val left = (feet.x - anchor.x).toFloat()
        val top = (feet.y - anchor.y).toFloat()
        dst.set(left, top, left + width, top + height)
        canvas.drawBitmap(assets.bitmap(asset), src, dst, paint)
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
                    heroes.lastOrNull {
                        abs(x - it.position.x) <= 12 && y >= it.position.y - 36 && y <= it.position.y
                    }?.let { onHeroTapped(it.heroId) }
                }
            }
        }
        return true
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate() else removeCallbacks(nextFrame)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(nextFrame)
        super.onDetachedFromWindow()
    }

    private companion object {
        const val SURROUND = 0xFF101018.toInt()
    }
}
