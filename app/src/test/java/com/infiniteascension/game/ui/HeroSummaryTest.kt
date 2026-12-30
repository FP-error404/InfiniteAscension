package com.infiniteascension.game.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HeroSummaryTest {
    @Test
    fun emptyRosterHasZeroCounts() {
        assertEquals(HeroSummary(0, 0, 0, 0, 0, 0, 0, 0, 0), summarize(emptyList()))
    }
}
