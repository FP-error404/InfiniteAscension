package com.infiniteascension.game.world

import com.infiniteascension.core.domain.base.RoomType
import org.junit.Assert.assertEquals
import org.junit.Test

class WorldHeroPlacementTest {
    @Test
    fun heroWinsOverOverlappingBuilding() {
        val manifest = WorldManifest.parse(java.io.File("src/main/assets/game/manifest.json").readText())
        val pos = manifest.buildings.first { it.type == RoomType.LOBBY }.pos
        val hit = worldHit(manifest, listOf(WorldHeroActor("a", pos)), pos.x.toFloat(), pos.y - 1f)
        assertEquals(WorldHitTarget.HeroTarget("a"), hit)
    }
}
