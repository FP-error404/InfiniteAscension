package com.infiniteascension.game.world

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Native view of the base world: it owns touch input, the virtual joystick and the frame
 * loop. Movement rules live in [PlayerSession] and drawing in [WorldRenderer].
 *
 * Frames are requested continuously only while the player is walking. Standing still, the
 * view redraws when the idle animation changes; while inactive or hidden, not at all.
 */
@SuppressLint("ViewConstructor")
class BaseWorldView(
    context: Context,
    private val assets: WorldAssets,
    private val hudRegions: HudRegions
) : View(context) {

    var onBuildingTapped: (RoomType?) -> Unit = {}
    var onHeroTapped: (String) -> Unit = {}

    var session: PlayerSession? = null
        set(value) {
            if (field === value) return
            releaseJoystick()
            field = value
            invalidate()
        }

    private val manifest = assets.manifest
    private val renderer = WorldRenderer(assets)
    private val heroFrames = requireNotNull(manifest.assets[manifest.hero.asset]).animation
    private val pose = PlayerPose()

    private var selected: RoomType? = null
    private var actors: List<WorldHeroActor> = emptyList()
    private var camera: Camera? = null
    private var active = true

    private var joystick: JoystickModel? = null
    private var stick = StickVector.ZERO
    private var stickPointer = NO_POINTER
    private var tapPointer = NO_POINTER
    private var downX = 0f
    private var downY = 0f

    private val density = resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val joystickBase = assets.bitmap("joystick_base")
    private val joystickKnob = assets.bitmap("joystick_knob")
    private val joystickPaint = pixelPaint()
    private val screenRect = RectF()
    private var joystickScale = 1

    private val nextIdleFrame = Runnable { invalidate() }
    private var frameNanos = 0L
    private val step: () -> Boolean = {
        val player = session
        if (player == null) {
            false
        } else {
            player.onFrame(frameNanos)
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
        contentDescription = "Guild base world with movement joystick"
    }

    fun update(statuses: Map<RoomType, RoomStatus>, selected: RoomType?, actors: List<WorldHeroActor>) {
        this.selected = selected
        this.actors = actors
        renderer.setStatuses(statuses)
        renderer.setHeroes(actors)
        invalidate()
    }

    /** Inactive means covered by another screen: input is dropped and no frame is requested. */
    fun setActive(value: Boolean) {
        if (active == value) return
        active = value
        if (value) invalidate() else halt()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        camera = if (w > 0 && h > 0) Camera.fit(manifest, w, h) else null
        placeJoystick()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        placeJoystick()
        return super.onApplyWindowInsets(insets)
    }

    /** Bottom-left, clear of a display cutout, at a whole multiple of the art's size. */
    private fun placeJoystick() {
        if (width == 0 || height == 0) return
        joystickScale = (JOYSTICK_DP * density / joystickBase.width).roundToInt().coerceAtLeast(1)
        val radius = joystickBase.width * joystickScale / 2f
        val cutout = rootWindowInsets?.displayCutout
        val margin = JOYSTICK_MARGIN_DP * density
        val model = JoystickModel(
            centerX = (cutout?.safeInsetLeft ?: 0) + margin + radius,
            centerY = height - (cutout?.safeInsetBottom ?: 0) - margin - radius,
            radius = radius
        )
        joystick = model
        // Without this a drag starting near the edge can be taken as the system Back gesture.
        systemGestureExclusionRects = listOf(
            Rect(
                (model.centerX - radius).toInt(), (model.centerY - radius).toInt(),
                (model.centerX + radius).toInt(), (model.centerY + radius).toInt()
            )
        )
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val camera = camera ?: return
        val now = SystemClock.uptimeMillis()
        val (frame, untilNextFrame) = WorldScene.frameAt(heroFrames, now)
        updatePose(now)

        canvas.save()
        canvas.translate(camera.offsetX, camera.offsetY)
        canvas.scale(camera.scale, camera.scale)
        renderer.draw(
            canvas, camera,
            left = camera.toWorldX(0f) - 1f,
            top = camera.toWorldY(0f) - 1f,
            right = camera.toWorldX(width.toFloat()) + 1f,
            bottom = camera.toWorldY(height.toFloat()) + 1f,
            heroFrame = heroFrames[frame].sprite,
            player = pose,
            selected = selected
        )
        canvas.restore()
        drawJoystick(canvas)

        removeCallbacks(nextIdleFrame)
        if (active && !loop.isRunning) postDelayed(nextIdleFrame, untilNextFrame)
    }

    private fun updatePose(now: Long) {
        val player = session
        pose.visible = player != null
        if (player == null) return
        val sheet = manifest.playerSprite
        pose.x = player.x
        pose.y = player.y
        pose.row = sheet.row(player.facing)
        pose.column = sheet.column(player.isWalking, player.walkSeconds, now)
    }

    private fun drawJoystick(canvas: Canvas) {
        val model = joystick ?: return
        if (session == null) return
        joystickPaint.alpha = if (stickPointer == NO_POINTER) IDLE_ALPHA else 255
        screenRect.set(
            model.centerX - model.radius, model.centerY - model.radius,
            model.centerX + model.radius, model.centerY + model.radius
        )
        canvas.drawBitmap(joystickBase, null, screenRect, joystickPaint)
        val half = joystickKnob.width * joystickScale / 2f
        val x = model.centerX + stick.x * model.radius * KNOB_TRAVEL
        val y = model.centerY + stick.y * model.radius * KNOB_TRAVEL
        screenRect.set(x - half, y - half, x + half, y + half)
        canvas.drawBitmap(joystickKnob, null, screenRect, joystickPaint)
    }

    private fun steer(x: Float, y: Float) {
        val model = joystick ?: return
        val player = session ?: return
        stick = model.vector(x, y)
        player.steer(stick.x, stick.y)
        if (player.isWalking) loop.start() else loop.stop()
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

    /** Pointers are tracked by id so one finger can walk while another taps a building. */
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
                if (!active || hudRegions.contains(x, y)) return true
                if (stickPointer == NO_POINTER && session != null && joystick?.captures(x, y) == true) {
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
        performClick()
        when (val hit = worldHit(manifest, actors, camera.toWorldX(screenX), camera.toWorldY(screenY))) {
            is WorldHitTarget.HeroTarget -> onHeroTapped(hit.heroId)
            is WorldHitTarget.Building -> onBuildingTapped(hit.type)
            WorldHitTarget.None -> onBuildingTapped(null)
        }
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
        const val NO_POINTER = -1
        const val JOYSTICK_DP = 112f
        const val JOYSTICK_MARGIN_DP = 12f
        const val KNOB_TRAVEL = 0.6f
        const val IDLE_ALPHA = 190
    }
}
