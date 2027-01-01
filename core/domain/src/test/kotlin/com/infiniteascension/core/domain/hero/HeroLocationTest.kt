package com.infiniteascension.core.domain.hero

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HeroLocationTest {
    private fun hero(activity: HeroActivityState = HeroActivityState.AVAILABLE) = Hero(
        HeroIdentity(HeroId("h"), HeroTemplateId("t"), "Ari", HeroRarity.COMMON, HeroClassType.WARRIOR),
        HeroProgression(),
        HeroCondition(currentHp = 100, maxHp = 100),
        activityState = activity
    )

    @Test
    fun aNewIdleHeroIsInTheLobby() {
        assertEquals(HeroLocation.LOBBY, hero().location)
    }

    @Test
    fun movingChangesOnlyTheLocation() {
        val moved = hero().moveTo(HeroLocation.BASE_WORLD)
        assertEquals(hero().copy(location = HeroLocation.BASE_WORLD), moved)
        assertEquals(HeroActivityState.AVAILABLE, moved.activityState)
    }

    @Test
    fun expeditionIsBothAnActivityAndALocationOrNeither() {
        assertThrows(IllegalArgumentException::class.java) { hero().copy(location = HeroLocation.EXPEDITION) }
        assertThrows(IllegalArgumentException::class.java) {
            hero(HeroActivityState.EXPEDITION).copy(location = HeroLocation.LOBBY)
        }
        assertThrows(IllegalArgumentException::class.java) { hero().moveTo(HeroLocation.EXPEDITION) }
        assertThrows(IllegalArgumentException::class.java) { hero().moveTo(HeroLocation.NONE) }
    }

    @Test
    fun busyHeroesCannotBeWalkedAway() {
        listOf(HeroActivityState.TRAINING, HeroActivityState.RESTING, HeroActivityState.EXPEDITION).forEach {
            assertThrows(IllegalArgumentException::class.java) { hero(it).moveTo(HeroLocation.BASE_WORLD) }
        }
    }

    @Test
    fun aLivingHeroAlwaysHasALocationAndADeadOneNever() {
        assertThrows(IllegalArgumentException::class.java) { hero().copy(location = HeroLocation.NONE) }
        val deadline = Instant.parse("2026-01-01T00:00:00Z")
        val dead = hero(HeroActivityState.EXPEDITION).markCritical(deadline).resolveCriticalDeadline(deadline)
        assertEquals(HeroLocation.NONE, dead.location)
    }

    @Test
    fun expeditionTransitionsKeepTheLocationInStep() {
        val out = hero().startActivity(HeroActivityState.EXPEDITION)
        assertEquals(HeroLocation.EXPEDITION, out.location)
        assertEquals(HeroLocation.LOBBY, out.returnFromExpedition().location)

        val hurt = out.markInjured(1).startActivity(HeroActivityState.RESTING, HeroLocation.LOBBY)
        assertEquals(HeroLocation.LOBBY, hurt.location)
        assertEquals(HeroLocation.LOBBY, hurt.recover().location)

        val deadline = Instant.parse("2026-01-01T00:00:00Z")
        val rescued = out.markCritical(deadline).rescueFromCritical(deadline.minusSeconds(1), 5)
        assertEquals(HeroLocation.RECREATION_ROOM, rescued.location)
    }

    @Test
    fun restingGoesToTheRecreationRoomOnlyWhenItIsOpen() {
        fun rooms(status: RoomStatus) =
            listOf(Room(RoomId("r"), RoomType.RECREATION, capacity = 0, status = status))
        assertEquals(HeroLocation.LOBBY, restingLocation(rooms(RoomStatus.LOCKED)))
        assertEquals(HeroLocation.RECREATION_ROOM, restingLocation(rooms(RoomStatus.ACTIVE)))
        assertEquals(HeroLocation.RECREATION_ROOM, restingLocation(rooms(RoomStatus.UPGRADING)))
    }

    @Test
    fun everyRoomHasExactlyOneLocation() {
        RoomType.entries.forEach { assertEquals(it, HeroLocation.of(it).room) }
    }
}
