package com.infiniteascension.core.domain.progression

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.dungeon.FloorCatalog
import com.infiniteascension.core.domain.dungeon.MissionStatus
import com.infiniteascension.core.domain.dungeon.missionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FacilityUnlocksTest {
    @Test
    fun aNewGameHasEarnedNothing() {
        assertTrue(FacilityUnlocks.earned(ProgressSnapshot()).isEmpty())
    }

    @Test
    fun clearingFloorOneOpensOnlyTheTrainingRoom() {
        assertEquals(setOf(RoomType.TRAINING), FacilityUnlocks.earned(ProgressSnapshot(setOf(1))))
    }

    @Test
    fun chapterProgressCountsClearedFloors() {
        val progress = FacilityUnlocks.progress(
            FacilityUnlocks.rules.getValue(RoomType.BLACKSMITH), ProgressSnapshot(setOf(1))
        )
        assertEquals(1, progress.current)
        assertEquals(FloorCatalog.CHAPTER_LENGTH, progress.target)
        assertFalse(progress.met)
        assertFalse("chapter 1 is not complete in this version", progress.reachable)
    }

    @Test
    fun everyClosableRoomHasARule() {
        assertEquals(RoomType.entries.toSet() - RoomType.LOBBY, FacilityUnlocks.rules.keys)
    }

    @Test
    fun missionStatusFollowsProgress() {
        val floor = FloorCatalog.FLOOR_01
        assertEquals(MissionStatus.AVAILABLE, missionStatus(floor, emptySet()))
        assertEquals(MissionStatus.CLEARED, missionStatus(floor, setOf(1)))
        val second = floor.copy(number = 2, requiredFloor = 1)
        assertEquals(MissionStatus.LOCKED, missionStatus(second, emptySet()))
        assertEquals(MissionStatus.AVAILABLE, missionStatus(second, setOf(1)))
    }
}
