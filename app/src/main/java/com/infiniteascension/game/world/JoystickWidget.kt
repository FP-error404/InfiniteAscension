package com.infiniteascension.game.world

import android.graphics.Canvas
import android.graphics.RectF
import kotlin.math.min
import kotlin.math.roundToInt

/** Placement and drawing of the virtual joystick. The view that owns it handles the touches. */
internal class JoystickWidget(assets: WorldAssets, private val density: Float) {
    private val base = assets.bitmap("joystick_base")
    private val knob = assets.bitmap("joystick_knob")
    private val paint = pixelPaint()
    private val target = RectF()
    private var pixelScale = 1

    var model: JoystickModel? = null
        private set

    /** Bottom-left, clear of a display cutout, at a whole multiple of the art's size. */
    fun place(viewHeight: Int, insetLeft: Int, insetBottom: Int): JoystickModel {
        // Small screens get a smaller stick so that it does not eat into the room.
        val size = min(MAX_DP * density, viewHeight * MAX_HEIGHT_SHARE)
        pixelScale = (size / base.width).roundToInt().coerceAtLeast(1)
        val radius = base.width * pixelScale / 2f
        val margin = MARGIN_DP * density
        return JoystickModel(
            centerX = insetLeft + margin + radius,
            centerY = viewHeight - insetBottom - margin - radius,
            radius = radius
        ).also { model = it }
    }

    fun draw(canvas: Canvas, stick: StickVector, alpha: Int) {
        val current = model ?: return
        paint.alpha = alpha
        target.set(
            current.centerX - current.radius, current.centerY - current.radius,
            current.centerX + current.radius, current.centerY + current.radius
        )
        canvas.drawBitmap(base, null, target, paint)
        val half = knob.width * pixelScale / 2f
        val x = current.centerX + stick.x * current.radius * KNOB_TRAVEL
        val y = current.centerY + stick.y * current.radius * KNOB_TRAVEL
        target.set(x - half, y - half, x + half, y + half)
        canvas.drawBitmap(knob, null, target, paint)
    }

    private companion object {
        const val MAX_DP = 112f
        const val MAX_HEIGHT_SHARE = 0.3f
        const val MARGIN_DP = 12f
        const val KNOB_TRAVEL = 0.6f
    }
}
