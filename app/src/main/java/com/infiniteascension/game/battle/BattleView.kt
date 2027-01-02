package com.infiniteascension.game.battle

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import com.infiniteascension.core.domain.combat.BattleEvent
import com.infiniteascension.core.domain.combat.BattleOutcome
import com.infiniteascension.game.world.FrameLoop
import com.infiniteascension.game.world.Point
import com.infiniteascension.game.world.WorldAssets
import com.infiniteascension.game.world.pixelPaint
import kotlin.math.min
import kotlin.math.roundToInt

/** One round to animate. [id] tells a new round apart from a redraw of the same one. */
data class Playback(
    val id: Int,
    val events: List<BattleEvent>,
    val heroHpBefore: Int,
    val enemyHpBefore: Int
)

/** Everything the arena shows. The HP values are those after the round. */
data class BattleScene(
    val floorId: String,
    val monsterId: String,
    val heroHp: Int,
    val enemyHp: Int,
    val charging: Boolean,
    val outcome: BattleOutcome,
    val playback: Playback?
)

/**
 * Draws the arena and plays the script of a round. It decides nothing: every number comes
 * from the battle events. Frames run every refresh while a round plays and only a few times
 * a second while both sides idle; none while hidden.
 */
@SuppressLint("ViewConstructor")
class BattleView(
    context: Context,
    private val assets: WorldAssets
) : View(context) {

    /** The HP shown right now; it drops when a blow lands, not when the button is pressed. */
    var onHealthChanged: (hero: Int, enemy: Int) -> Unit = { _, _ -> }
    var onPlaybackFinished: (id: Int) -> Unit = {}

    private val battle = assets.manifest.battle
    private var scene: BattleScene? = null
    private var timeline: BattleTimeline? = null
    private var playingId = NONE
    private var finishedId = NONE
    private var startedAt = 0L
    private val restingSince = SystemClock.uptimeMillis()
    private var reportedHero = -1
    private var reportedEnemy = -1

    private val src = Rect()
    private val dst = RectF()
    private val sprite = pixelPaint()
    private val flashed = pixelPaint().apply {
        colorFilter = PorterDuffColorFilter(Color.argb(210, 255, 255, 255), PorterDuff.Mode.SRC_ATOP)
    }
    private val shadow = Paint().apply { color = Color.argb(110, 7, 5, 13) }
    private val pixel = Paint()

    private val tick = Runnable { onTick() }
    private val loop: FrameLoop = FrameLoop(
        post = { postDelayed(tick, if (timeline != null) ACTIVE_FRAME_MS else IDLE_FRAME_MS) },
        cancel = { removeCallbacks(tick) }
    )

    fun show(next: BattleScene) {
        scene = next
        contentDescription = "Battle arena, floor ${next.floorId}"
        val playback = next.playback
        when {
            playback == null -> {
                timeline = null
                report(next.heroHp, next.enemyHp)
            }
            playback.id != playingId && playback.id != finishedId -> {
                playingId = playback.id
                startedAt = SystemClock.uptimeMillis()
                timeline = BattleTimeline.of(
                    playback.events, battle.hero, battle.monsters.getValue(next.monsterId)
                )
                report(playback.heroHpBefore, playback.enemyHpBefore)
                // Restart so that the first animation frame is not an idle delay away.
                loop.stop()
                if (isAttachedToWindow) loop.start()
            }
        }
        invalidate()
    }

    private fun onTick() {
        loop.dispatch {
            advance()
            invalidate()
            true
        }
    }

    private fun advance() {
        val script = timeline ?: return
        val playback = scene?.playback ?: return
        val t = SystemClock.uptimeMillis() - startedAt
        report(
            script.hp(Side.HERO, t, playback.heroHpBefore),
            script.hp(Side.ENEMY, t, playback.enemyHpBefore)
        )
        if (t >= script.durationMs) {
            timeline = null
            finishedId = playback.id
            onPlaybackFinished(playback.id)
        }
    }

    private fun report(hero: Int, enemy: Int) {
        if (hero == reportedHero && enemy == reportedEnemy) return
        reportedHero = hero
        reportedEnemy = enemy
        onHealthChanged(hero, enemy)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(BACKDROP)
        val current = scene ?: return
        val floor = battle.floors.getValue(current.floorId)
        val monster = battle.monsters.getValue(current.monsterId)
        val now = SystemClock.uptimeMillis()
        val script = timeline
        val t = now - startedAt

        val safe = battle.safeArea
        val scale = min(width / safe.w.toFloat(), height / safe.h.toFloat())
        canvas.save()
        // Whole device pixels keep nearest-neighbour edges stable.
        canvas.translate(
            (width / 2f - (safe.x + safe.w / 2f) * scale).roundToInt().toFloat(),
            (height / 2f - (safe.y + safe.h / 2f) * scale).roundToInt().toFloat()
        )
        canvas.scale(scale, scale)
        if (script != null) canvas.translate(script.shake(t).toFloat(), 0f)

        val arena = assets.bitmap(floor.background)
        src.set(0, 0, arena.width, arena.height)
        dst.set(0f, 0f, battle.width.toFloat(), battle.height.toFloat())
        canvas.drawBitmap(arena, src, dst, sprite)

        val heroPose = script?.pose(Side.HERO, t) ?: resting(battle.hero, heroRest(current), now)
        val enemyPose = script?.pose(Side.ENEMY, t) ?: resting(monster, enemyRest(current), now)
        val reach = floor.enemySpot.x - floor.heroSpot.x
        val heroX = floor.heroSpot.x + ((reach - HERO_REACH) * heroPose.lunge).roundToInt()
        val enemyX = floor.enemySpot.x - ((reach - ENEMY_REACH) * enemyPose.lunge).roundToInt()

        val drawHero = { drawFighter(canvas, battle.hero, heroPose, heroX, floor.heroSpot.y, 11f) }
        val drawEnemy = { drawFighter(canvas, monster, enemyPose, enemyX, floor.enemySpot.y, 27f) }
        // Whoever is stepping in is drawn in front.
        if (enemyPose.lunge > 0f) {
            drawHero()
            drawEnemy()
        } else {
            drawEnemy()
            drawHero()
        }

        if (script == null && current.charging && current.outcome == BattleOutcome.ONGOING) {
            if ((now / 300L) % 2L == 0L) {
                drawText(canvas, "!", floor.enemySpot.x, floor.enemySpot.y - 76, ALERT, 3)
            }
        }
        script?.popups(t)?.forEach { (impact, age) ->
            val spot = if (impact.target == Side.HERO) floor.heroSpot else floor.enemySpot
            drawPopup(canvas, impact, age, spot)
        }
        canvas.restore()
    }

    private fun heroRest(current: BattleScene) = when (current.outcome) {
        BattleOutcome.VICTORY -> "victory"
        BattleOutcome.DEFEAT -> "death"
        BattleOutcome.ONGOING -> "idle"
    }

    private fun enemyRest(current: BattleScene) = when {
        current.outcome == BattleOutcome.VICTORY -> "death"
        current.charging -> "charge"
        else -> "idle"
    }

    private fun resting(def: BattleSpriteDef, name: String, now: Long): BattleTimeline.Pose {
        val animation = def.animation(name)
        val frame = when (name) {
            "death" -> animation.durationsMs.lastIndex
            "victory" -> animation.durationsMs.lastIndex
            else -> animation.frameAt(now - restingSince, loop = true)
        }
        return BattleTimeline.Pose(name, frame, 0f, false)
    }

    private fun drawFighter(
        canvas: Canvas,
        def: BattleSpriteDef,
        pose: BattleTimeline.Pose,
        x: Int,
        y: Int,
        shadowRadius: Float
    ) {
        canvas.drawOval(x - shadowRadius, y - 4f, x + shadowRadius, y + 3f, shadow)
        val left = pose.frame * def.frameWidth
        val top = def.animation(pose.animation).row * def.frameHeight
        assets.setSourceRect(
            def.asset, left, top, def.frameWidth, def.frameHeight, src
        )
        val dx = (x - def.anchor.x).toFloat()
        val dy = (y - def.anchor.y).toFloat()
        dst.set(dx, dy, dx + def.frameWidth, dy + def.frameHeight)
        canvas.drawBitmap(assets.bitmap(def.asset), src, dst, if (pose.flash) flashed else sprite)
    }

    private fun drawPopup(canvas: Canvas, impact: Impact, age: Float, spot: Point) {
        val color = when (impact.style) {
            PopupStyle.NORMAL -> Color.WHITE
            PopupStyle.SKILL -> SKILL
            PopupStyle.CRITICAL -> CRITICAL
            PopupStyle.HEAVY -> ALERT
            PopupStyle.GUARDED -> GUARDED
        }
        val size = when (impact.style) {
            PopupStyle.CRITICAL, PopupStyle.HEAVY -> 3
            else -> 2
        }
        val head = if (impact.target == Side.HERO) 38 else 64
        // Quick rise that settles, so the number can be read.
        val rise = (18 * (1f - (1f - age) * (1f - age))).roundToInt()
        val text = if (impact.style == PopupStyle.CRITICAL) "${impact.amount}!" else "${impact.amount}"
        drawText(canvas, text, spot.x, spot.y - head - rise, color, size)
    }

    /** A five by seven pixel font, centred on [x], with a dark rim. */
    private fun drawText(canvas: Canvas, text: String, x: Int, y: Int, color: Int, size: Int) {
        val advance = 6 * size
        var left = x - (text.length * advance - size) / 2
        for (char in text) {
            val rows = GLYPHS[char] ?: continue
            for ((dx, dy) in RIM) drawGlyph(canvas, rows, left + dx, y + dy, INK, size)
            drawGlyph(canvas, rows, left, y, color, size)
            left += advance
        }
    }

    private fun drawGlyph(canvas: Canvas, rows: IntArray, x: Int, y: Int, color: Int, size: Int) {
        pixel.color = color
        for (row in rows.indices) {
            for (column in 0 until 5) {
                if (rows[row] and (16 shr column) == 0) continue
                val left = (x + column * size).toFloat()
                val top = (y + row * size).toFloat()
                canvas.drawRect(left, top, left + size, top + size, pixel)
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        loop.start()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE && isAttachedToWindow) loop.start() else loop.stop()
    }

    override fun onDetachedFromWindow() {
        loop.stop()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val NONE = -1
        const val ACTIVE_FRAME_MS = 16L
        const val IDLE_FRAME_MS = 80L

        /** Distance kept between the two fighters at the end of a step. */
        const val HERO_REACH = 46
        const val ENEMY_REACH = 40

        val BACKDROP = Color.rgb(10, 8, 18)
        val INK = Color.rgb(20, 17, 31)
        val SKILL = Color.rgb(196, 160, 255)
        val CRITICAL = Color.rgb(255, 227, 160)
        val ALERT = Color.rgb(240, 100, 110)
        val GUARDED = Color.rgb(159, 220, 224)
        val RIM = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1, 1 to 1)

        val GLYPHS: Map<Char, IntArray> = mapOf(
            '0' to intArrayOf(14, 17, 19, 21, 25, 17, 14),
            '1' to intArrayOf(4, 12, 4, 4, 4, 4, 14),
            '2' to intArrayOf(14, 17, 1, 2, 4, 8, 31),
            '3' to intArrayOf(30, 1, 1, 14, 1, 1, 30),
            '4' to intArrayOf(2, 6, 10, 18, 31, 2, 2),
            '5' to intArrayOf(31, 16, 30, 1, 1, 17, 14),
            '6' to intArrayOf(6, 8, 16, 30, 17, 17, 14),
            '7' to intArrayOf(31, 1, 2, 4, 8, 8, 8),
            '8' to intArrayOf(14, 17, 17, 14, 17, 17, 14),
            '9' to intArrayOf(14, 17, 17, 15, 1, 2, 12),
            '!' to intArrayOf(4, 4, 4, 4, 4, 0, 4)
        )
    }
}
