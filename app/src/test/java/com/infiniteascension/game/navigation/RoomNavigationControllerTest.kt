package com.infiniteascension.game.navigation

import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import org.junit.Assert.assertEquals
import org.junit.Test

class RoomNavigationControllerTest {
    private val navigator = RoomNavigationController()
    private val outside = NavigationState()

    private fun rooms(status: RoomStatus) = RoomType.entries.map {
        Room(RoomId("room-${it.name}"), it, capacity = 0, status = status)
    }

    @Test
    fun anOpenBuildingLeadsToItsOwnInterior() {
        listOf(RoomStatus.ACTIVE, RoomStatus.UPGRADING).forEach { status ->
            RoomType.entries.forEach { type ->
                assertEquals(NavigationState(interior = type), navigator.tap(outside, type, rooms(status)))
            }
        }
    }

    @Test
    fun aClosedBuildingOnlyShowsItsStatus() {
        listOf(RoomStatus.LOCKED, RoomStatus.BUILDING, RoomStatus.DISABLED).forEach { status ->
            assertEquals(
                NavigationState(inspected = RoomType.TRAINING),
                navigator.tap(outside, RoomType.TRAINING, rooms(status))
            )
        }
        assertEquals(
            NavigationState(inspected = RoomType.LOBBY),
            navigator.tap(outside, RoomType.LOBBY, emptyList())
        )
    }

    @Test
    fun backReturnsOutsideAndOpenGroundClosesThePanel() {
        val inside = navigator.tap(outside, RoomType.LOBBY, rooms(RoomStatus.ACTIVE))
        assertEquals(inside, navigator.tap(inside, RoomType.TRAINING, rooms(RoomStatus.ACTIVE)))
        assertEquals(outside, navigator.back())

        val panel = navigator.tap(outside, RoomType.TRAINING, rooms(RoomStatus.LOCKED))
        assertEquals(outside, navigator.tap(panel, null, rooms(RoomStatus.LOCKED)))
    }
}
