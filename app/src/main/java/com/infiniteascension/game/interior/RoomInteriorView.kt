package com.infiniteascension.game.interior

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.world.Hotspot
import com.infiniteascension.core.domain.world.nearestHotspot
import com.infiniteascension.game.world.Camera
import com.infiniteascension.game.world.FrameLoop
import com.infiniteascension.game.world.HeroLook
import com.infiniteascension.game.world.HotspotDef
import com.infiniteascension.game.world.HudRegions
import com.infiniteascension.game.world.InteriorDef
import com.infiniteascension.game.world.JoystickWidget
import com.infiniteascension.game.world.OccluderDef
import com.infiniteascension.game.world.StickVector
import com.infiniteascension.game.world.WorldAssets
import com.infiniteascension.game.world.WorldHeroActor
import com.infiniteascension.game.world.column
import com.infiniteascension.game.world.pixelPaint
import com.infiniteascension.game.world.row
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * One room: it draws the state it is given, owns touch input, the joystick and the frame
 * loop, and reports which object is in reach. Movement and collision live in
 * [PlayerSession]; target selection lives in [nearestHotspot].
 *
 * Frames are requested continuously only while the player is walking. Standing still, the
 * view redraws when the idle animation changes; while hidden or detached, not at all.
 */
@SuppressLint("ViewConstructor")
class RoomInteriorView(
    context: Context,
    private val assets: WorldAssets,
    private val hudRegions: HudRegions
) : View(context) {

    var onHeroTapped: (String) -> Unit = {}
    var onTargetChanged: (HotspotDef?) -> Unit = {}
    var onInteract: () -> Unit = {}

    private val manifest = assets.manifest
    private val look = HeroLook(manifest)
    private val shadow = manifest.sprite("shadows", "hero")
    private val sheet = manifest.playerSprite
    private val sheetAnchor = requireNotNull(manifest.assets.getValue(sheet.asset).anchor)

    private var room: RoomType? = null
    private var interior: InteriorDef? = null
    private var occluders: List<OccluderDef> = emptyList()
    private var hotspots: List<Hotspot> = emptyList()
    private var heroes: List<WorldHeroActor> = emptyList()
    private var session: PlayerSession? = null
    private var target: HotspotDef? = null
    private var inputBlocked = false
    private var camera: Camera? = null

    private val joystick = JoystickWidget(assets, resources.displayMetrics.density)
    private var stick = StickVector.ZERO
    private var stickPointer = NO_POINTER
    private var tapPointer = NO_POINTER
    private var downX = 0f
    private var downY = 0f
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    private val src = Rect()
    private val dst = RectF()
    private val paint = pixelPaint()
    private val ghost = pixelPaint().apply { alpha = GHOST_ALPHA }
    private val highlight = Paint().apply { color = manifest.selectionColor }

    private val nextIdleFrame = Runnable { invalidate() }
    private var frameNanos = 0L
    private val step: () -> Boolean = {
        val player = session
        if (player == null) {
            false
        } else {
            player.onFrame(frameNanos)
            refreshTarget()
            invalidate()
            player.isWalking
        }
    }
    private val frameCallback: Choreographer.FrameCallback = Choreographer.FrameCallback { nanos ->
        frameNanos = nanos
        loop.dispatch(step)
    }
    private val loop: FrameLoop = FrameLoop(
        post = { Choreographer.getInstance().postFrameCallback(frameCallback) },
        cancel = { Choreographer.getInstance().removeFrameCallback(frameCallback) }
    )

    init {
        isClickable = true
    }

    /**
     * [session] is null until the saved position has been read. [blocked] is true while a
     * panel is open: the walk stops and touches on the room are ignored.
     */
    fun show(type: RoomType, session: PlayerSession?, blocked: Boolean) {
        if (room != type) {
            halt()
            room = type
            heroes = emptyList()
            val next = manifest.interiors.getValue(type)
            interior = next
            occluders = next.occluders.sortedBy { it.depth }
            hotspots = InteriorWorld.hotspots(next)
            contentDescription = "${type.name.lowercase()} interior with movement joystick"
        }
        if (this.session !== session) {
            releaseJoystick()
            this.session = session
        }
        if (blocked && !inputBlocked) {
            tapPointer = NO_POINTER
            releaseJoystick()
        }
        inputBlocked = blocked
        refreshTarget()
        invalidate()
    }

    /** Called on every simulation tick while somebody moves. */
    fun setHeroes(value: List<WorldHeroActor>) {
        val sorted = value.sortedBy { it.position.y }
        if (heroes == sorted) return
        heroes = sorted
        invalidate()
    }

    private fun refreshTarget() {
        val current = interior
        val player = session
        val found = if (current == null || player == null) {
            null
        } else {
            nearestHotspot(player.x, player.y, hotspots)
        }
        val next = if (found == null) null else current?.hotspots?.get(hotspots.indexOf(found))
        if (next != target) {
            target = next
            onTargetChanged(next)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        camera = if (w > 0 && h > 0) Camera.fit(manifest, w, h) else null
        placeJoystick()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        placeJoystick()
        return super.onApplyWindowInsets(insets)
    }

    private fun placeJoystick() {
        if (width == 0 || height == 0) return
        val cutout = rootWindowInsets?.displayCutout
        val model = joystick.place(height, cutout?.safeInsetLeft ?: 0, cutout?.safeInsetBottom ?: 0)
        // Without this a drag starting near the edge can be taken as the system Back gesture.
        systemGestureExclusionRects = listOf(
            Rect(
                (model.centerX - model.radius).toInt(), (model.centerY - model.radius).toInt(),
                (model.centerX + model.radius).toInt(), (model.centerY + model.radius).toInt()
            )
        )
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val camera = camera ?: return
        val interior = interior ?: return
        val now = SystemClock.uptimeMillis()

        canvas.drawColor(SURROUND)
        canvas.save()
        canvas.translate(camera.offsetX, camera.offsetY)
        canvas.scale(camera.scale, camera.scale)
        canvas.drawBitmap(assets.bitmap(interior.asset), 0f, 0f, paint)
        drawByDepth(canvas, camera, interior, now)
        drawActionIcons(canvas, camera)
        drawHighlight(canvas, now)
        drawPlayerMarker(canvas, camera)
        canvas.restore()
        drawJoystick(canvas, camera)

        removeCallbacks(nextIdleFrame)
        if (!loop.isRunning) postDelayed(nextIdleFrame, look.untilNextFrame(now))
    }

    /** Heroes, the player and the furniture, merged from the back of the room to the front. */
    private fun drawByDepth(canvas: Canvas, camera: Camera, interior: InteriorDef, now: Long) {
        val player = session
        var furniture = 0
        var hero = 0
        var playerPending = player != null
        while (true) {
            val furnitureDepth = if (furniture < occluders.size) occluders[furniture].depth.toFloat() else NONE
            val heroDepth = if (hero < heroes.size) heroes[hero].position.y.toFloat() else NONE
            val playerDepth = if (playerPending && player != null) player.y else NONE
            val first = minOf(furnitureDepth, heroDepth, playerDepth)
            if (first == NONE) break
            when (first) {
                heroDepth -> drawHero(canvas, heroes[hero++], now)
                playerDepth -> {
                    drawPlayer(canvas, camera, now, paint, withShadow = true)
                    playerPending = false
                }
                else -> drawFurniture(canvas, interior, occluders[furniture++])
            }
        }
        // A faint copy keeps the player findable behind tall furniture.
        drawPlayer(canvas, camera, now, ghost, withShadow = false)
    }

    private fun drawFurniture(canvas: Canvas, interior: InteriorDef, piece: OccluderDef) {
        val area = piece.src
        src.set(area.x, area.y, area.x + area.w, area.y + area.h)
        val left = piece.pos.x.toFloat()
        val top = piece.pos.y.toFloat()
        dst.set(left, top, left + area.w, top + area.h)
        canvas.drawBitmap(assets.bitmap(interior.front), src, dst, paint)
    }

    private fun drawShadow(canvas: Canvas, feetX: Float, feetY: Float) {
        val area = shadow.src
        src.set(area.x, area.y, area.x + area.w, area.y + area.h)
        val left = feetX - shadow.anchor.x
        val top = feetY - 1f - shadow.anchor.y
        dst.set(left, top, left + area.w, top + area.h)
        canvas.drawBitmap(assets.bitmap(shadow.asset), src, dst, paint)
    }

    private fun drawActionIcons(canvas: Canvas, camera: Camera) {
        for (actor in heroes) {
            val icon = assets.actionIcons[actor.action] ?: continue
            val x = snap(camera, actor.position.x - icon.width / 2f)
            val y = snap(camera, actor.position.y - 33f - icon.height)
            canvas.drawBitmap(icon, x, y, paint)
        }
    }

    private fun drawHero(canvas: Canvas, actor: WorldHeroActor, now: Long) {
        val sprite = look.sprite(actor, now)
        val x = actor.position.x.toFloat()
        val y = actor.position.y.toFloat()
        drawShadow(canvas, x, y)
        val area = sprite.src
        src.set(area.x, area.y, area.x + area.w, area.y + area.h)
        val left = x - sprite.anchor.x
        val top = y - sprite.anchor.y - look.lift(actor, now)
        dst.set(left, top, left + area.w, top + area.h)
        canvas.save()
        if (actor.facingLeft) canvas.scale(-1f, 1f, x, 0f)
        canvas.drawBitmap(assets.bitmap(sprite.asset), src, dst, paint)
        canvas.restore()
    }

    private fun drawPlayer(canvas: Canvas, camera: Camera, now: Long, brush: Paint, withShadow: Boolean) {
        val player = session ?: return
        if (withShadow) drawShadow(canvas, snap(camera, player.x), snap(camera, player.y))
        val x = sheet.column(player.isWalking, player.walkSeconds, now) * sheet.frameWidth
        val y = sheet.row(player.facing) * sheet.frameHeight
        src.set(x, y, x + sheet.frameWidth, y + sheet.frameHeight)
        val left = snap(camera, player.x - sheetAnchor.x)
        val top = snap(camera, player.y - sheetAnchor.y)
        dst.set(left, top, left + sheet.frameWidth, top + sheet.frameHeight)
        canvas.drawBitmap(assets.bitmap(sheet.asset), src, dst, brush)
    }

    /** The same pointer as in the base world, so the player is not mistaken for a Hero. */
    private fun drawPlayerMarker(canvas: Canvas, camera: Camera) {
        val player = session ?: return
        val marker = assets.playerMarker
        val x = snap(camera, player.x - marker.width / 2f)
        val y = snap(camera, player.y - sheet.frameHeight - marker.height)
        canvas.drawBitmap(marker, x, y, paint)
    }

    /** Corner brackets around the object in reach. */
    private fun drawHighlight(canvas: Canvas, now: Long) {
        val area = target?.visual ?: return
        val grow = if ((now / PULSE_MS) % 2L == 0L) 1f else 2f
        val left = area.x - grow
        val top = area.y - grow
        val right = area.x + area.w + grow
        val bottom = area.y + area.h + grow
        canvas.drawRect(left, top, left + CORNER, top + LINE, highlight)
        canvas.drawRect(left, top, left + LINE, top + CORNER, highlight)
        canvas.drawRect(right - CORNER, top, right, top + LINE, highlight)
        canvas.drawRect(right - LINE, top, right, top + CORNER, highlight)
        canvas.drawRect(left, bottom - LINE, left + CORNER, bottom, highlight)
        canvas.drawRect(left, bottom - CORNER, left + LINE, bottom, highlight)
        canvas.drawRect(right - CORNER, bottom - LINE, right, bottom, highlight)
        canvas.drawRect(right - LINE, bottom - CORNER, right, bottom, highlight)
    }

    private fun drawJoystick(canvas: Canvas, camera: Camera) {
        val model = joystick.model ?: return
        val player = session ?: return
        if (inputBlocked) return
        // Fade out of the way when the player walks underneath it.
        val playerX = camera.offsetX + player.x * camera.scale
        val playerY = camera.offsetY + (player.y - sheet.frameHeight / 2f) * camera.scale
        val covering = hypot(playerX - model.centerX, playerY - model.centerY) < model.radius
        val alpha = when {
            covering -> COVERING_ALPHA
            stickPointer == NO_POINTER -> IDLE_ALPHA
            else -> ACTIVE_ALPHA
        }
        joystick.draw(canvas, stick, alpha)
    }

    private fun snap(camera: Camera, world: Float): Float =
        (world * camera.scale).roundToInt() / camera.scale

    private fun steer(x: Float, y: Float) {
        val model = joystick.model ?: return
        val player = session ?: return
        stick = model.vector(x, y)
        player.steer(stick.x, stick.y)
        if (player.isWalking) loop.start() else loop.stop()
        refreshTarget()
        invalidate()
    }

    private fun releaseJoystick() {
        stickPointer = NO_POINTER
        stick = StickVector.ZERO
        session?.release()
        loop.stop()
        invalidate()
    }

    private fun halt() {
        tapPointer = NO_POINTER
        releaseJoystick()
        removeCallbacks(nextIdleFrame)
    }

    /**
     * Priority: an open panel, then HUD buttons and the joystick, then the object in reach,
     * then a Hero. Pointers are tracked by id so a second finger works while walking.
     */
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    if (stickPointer != NO_POINTER) releaseJoystick()
                    tapPointer = NO_POINTER
                }
                val index = event.actionIndex
                val x = event.getX(index)
                val y = event.getY(index)
                if (inputBlocked || hudRegions.contains(x, y)) return true
                if (stickPointer == NO_POINTER && session != null && joystick.model?.captures(x, y) == true) {
                    stickPointer = event.getPointerId(index)
                    parent?.requestDisallowInterceptTouchEvent(true)
                    steer(x, y)
                } else if (tapPointer == NO_POINTER) {
                    tapPointer = event.getPointerId(index)
                    downX = x
                    downY = y
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val walking = event.findPointerIndex(stickPointer)
                if (walking >= 0) steer(event.getX(walking), event.getY(walking))
                val tapping = event.findPointerIndex(tapPointer)
                if (tapping >= 0 && movedTooFar(event.getX(tapping), event.getY(tapping))) {
                    tapPointer = NO_POINTER
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val index = event.actionIndex
                val id = event.getPointerId(index)
                if (id == stickPointer) {
                    releaseJoystick()
                } else if (id == tapPointer) {
                    tapPointer = NO_POINTER
                    val x = event.getX(index)
                    val y = event.getY(index)
                    if (!movedTooFar(x, y)) tap(x, y)
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                tapPointer = NO_POINTER
                releaseJoystick()
            }
        }
        return true
    }

    private fun movedTooFar(x: Float, y: Float) = abs(x - downX) > touchSlop || abs(y - downY) > touchSlop

    private fun tap(screenX: Float, screenY: Float) {
        val camera = camera ?: return
        if (inputBlocked) return
        performClick()
        val x = camera.toWorldX(screenX)
        val y = camera.toWorldY(screenY)
        if (target?.visual?.contains(x, y) == true) {
            onInteract()
            return
        }
        heroes.lastOrNull {
            abs(x - it.position.x) <= 12 && y >= it.position.y - 36 && y <= it.position.y
        }?.let { onHeroTapped(it.heroId) }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate() else halt()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) halt() else invalidate()
    }

    override fun onDetachedFromWindow() {
        halt()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val SURROUND = 0xFF101018.toInt()
        const val NO_POINTER = -1
        const val NONE = Float.MAX_VALUE
        const val GHOST_ALPHA = 110
        const val IDLE_ALPHA = 170
        const val ACTIVE_ALPHA = 230
        const val COVERING_ALPHA = 80
        const val PULSE_MS = 400L
        const val CORNER = 8f
        const val LINE = 2f
    }
}
