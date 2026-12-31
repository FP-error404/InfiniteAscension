package com.infiniteascension.game.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.infiniteascension.game.world.HudRegions

/**
 * Reports a HUD widget's bounds while it is on screen. The world view fills the window
 * from its origin, so root coordinates are view coordinates.
 */
@Composable
internal fun Modifier.hudRegion(regions: HudRegions, key: String): Modifier {
    DisposableEffect(regions, key) {
        onDispose { regions.remove(key) }
    }
    return onGloballyPositioned {
        val bounds = it.boundsInRoot()
        regions.set(key, bounds.left, bounds.top, bounds.right, bounds.bottom)
    }
}
