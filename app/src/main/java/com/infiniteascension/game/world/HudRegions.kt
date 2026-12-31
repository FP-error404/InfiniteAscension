package com.infiniteascension.game.world

/**
 * Screen rectangles of the HUD widgets floating over the world view. While one finger is
 * on the joystick the view also hears about a second finger on a button, which must not
 * be read as a tap on the building underneath.
 */
class HudRegions {
    private class Region(val left: Float, val top: Float, val right: Float, val bottom: Float)

    private val regions = HashMap<String, Region>()

    fun set(key: String, left: Float, top: Float, right: Float, bottom: Float) {
        regions[key] = Region(left, top, right, bottom)
    }

    fun remove(key: String) {
        regions.remove(key)
    }

    fun contains(x: Float, y: Float): Boolean =
        regions.values.any { x >= it.left && x < it.right && y >= it.top && y < it.bottom }
}
