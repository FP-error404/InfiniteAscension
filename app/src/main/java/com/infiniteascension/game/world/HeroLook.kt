package com.infiniteascension.game.world

import com.infiniteascension.core.domain.life.HeroAction

/** Which picture shows what a Hero is doing. Used by the yard and the rooms alike. */
class HeroLook(manifest: WorldManifest) {
    private val idle = manifest.assets.getValue(manifest.hero.asset).animation
    private val walk = manifest.assets.getValue(WALK_ASSET).animation

    fun sprite(actor: WorldHeroActor, now: Long): Sprite {
        val frames = if (actor.action == HeroAction.WALKING) walk else idle
        return frames[WorldScene.frameAt(frames, now).first].sprite
    }

    /** A Hero at training hops in place. */
    fun lift(actor: WorldHeroActor, now: Long): Int =
        if (actor.action == HeroAction.TRAINING && (now / HOP_MS) % 2L == 0L) 2 else 0

    /** Milliseconds until the idle picture changes. */
    fun untilNextFrame(now: Long): Long = WorldScene.frameAt(idle, now).second

    private companion object {
        const val WALK_ASSET = "hero_walk"
        const val HOP_MS = 220L
    }
}
