package com.infiniteascension.game.ui

import com.infiniteascension.core.domain.hero.HeroActivityState.*
import com.infiniteascension.core.domain.hero.HeroLifeState.*
import com.infiniteascension.game.world.hero
import org.junit.Assert.assertEquals
import org.junit.Test

class HeroSummaryTest {
    @Test
    fun countsEveryLifeAndActivityState() {
        val roster = listOf(
            hero("a", AVAILABLE), hero("b", TRAINING), hero("c", RESTING), hero("d", EXPEDITION),
            hero("e", RESTING, INJURED), hero("f", EXPEDITION, CRITICAL), hero("g", NONE, DEAD)
        )
        assertEquals(HeroSummary(7, 6, 1, 1, 2, 2, 1, 1, 1), summarize(roster))
    }

    @Test
    fun emptyRosterHasZeroCounts() {
        assertEquals(HeroSummary(0, 0, 0, 0, 0, 0, 0, 0, 0), summarize(emptyList()))
    }
}
